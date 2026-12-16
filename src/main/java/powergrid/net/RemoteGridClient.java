package powergrid.net;

import com.fasterxml.jackson.databind.ObjectMapper;
import powergrid.model.ConsumerType;
import powergrid.model.GridEvent;
import powergrid.model.GridListener;
import powergrid.model.GridModel;
import powergrid.model.GridSnapshot;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// Клиент модели, работающей на сервере. Команды передаются HTTP-запросами
public class RemoteGridClient implements GridModel, Runnable {

    private static final int POLL_MS = 100;

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final List<GridListener> listeners = new CopyOnWriteArrayList<>();
    private final Thread thread = new Thread(this, "remote-grid");

    private volatile GridSnapshot snapshot = new GridSnapshot(0, true, 0, 0, 0, List.of());
    private volatile boolean running = true;
    private long eventsNext = 0;

    public RemoteGridClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        thread.setDaemon(true);
    }

    @Override
    public void start() {
        thread.start();
    }

    @Override
    public void stop() {
        running = false;
        thread.interrupt();
    }

    @Override
    public void addListener(GridListener l) {
        listeners.add(l);
    }

    @Override
    public void removeListener(GridListener l) {
        listeners.remove(l);
    }

    @Override
    public void run() {
        while (running) {
            try {
                snapshot = mapper.readValue(send("GET", "/api/snapshot", null), GridSnapshot.class);
                EventsResponse er = mapper.readValue(
                        send("GET", "/api/events?after=" + eventsNext, null), EventsResponse.class);
                eventsNext = er.next();
                for (GridEvent e : er.events()) {
                    for (GridListener l : listeners) {
                        l.onEvent(e);
                    }
                }
                for (GridListener l : listeners) {
                    l.onUpdate(snapshot);
                }
            } catch (IOException e) {
                // сервер недоступен - следующая попытка через период опроса
            }
            try {
                Thread.sleep(POLL_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    @Override
    public GridSnapshot getSnapshot() {
        return snapshot;
    }

    @Override
    public int addConsumer(ConsumerType type, String name, double ratedPower) {
        try {
            String body = mapper.writeValueAsString(new AddConsumerRequest(type, name, ratedPower));
            return mapper.readValue(send("POST", "/api/consumers", body), IdResponse.class).id();
        } catch (IOException e) {
            throw new IllegalStateException("Сервер недоступен: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean removeConsumer(int id) {
        return Boolean.parseBoolean(command("DELETE", "/api/consumers/" + id));
    }

    @Override
    public void setConsumerOn(int id, boolean on) {
        command("POST", "/api/consumers/" + id + "/on?value=" + on);
    }

    @Override
    public void setConsumerPower(int id, double watts) {
        command("POST", "/api/consumers/" + id + "/power?watts=" + watts);
    }

    @Override
    public void setGridOn(boolean on) {
        command("POST", "/api/grid/on?value=" + on);
    }

    @Override
    public void setPowerLimit(double watts) {
        command("POST", "/api/grid/limit?watts=" + watts);
    }

    @Override
    public void setTimeScale(double scale) {
        command("POST", "/api/grid/timescale?scale=" + scale);
    }

    private String command(String method, String path) {
        try {
            return send(method, path, null);
        } catch (IOException e) {
            throw new IllegalStateException("Сервер недоступен: " + e.getMessage(), e);
        }
    }

    private String send(String method, String path, String jsonBody) throws IOException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(3));
        if (jsonBody != null) {
            b.header("Content-Type", "application/json");
            b.method(method, HttpRequest.BodyPublishers.ofString(jsonBody));
        } else {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        }
        try {
            HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() / 100 != 2) {
                throw new IOException("HTTP " + r.statusCode() + " " + path);
            }
            return r.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("запрос прерван", e);
        }
    }
}
