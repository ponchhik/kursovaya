package powergrid.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//Потребитель электроэнергии
public abstract class PowerConsumer implements Runnable {

    private static final int TICK_MS = 50;

    private final int id;
    private final String name;
    private final SimEnvironment env;
    private final Thread thread;
    private final List<PendingEvent> pending = new ArrayList<>();
    private volatile boolean running = true;

    protected double ratedPower;   // устанавливаемая мощность
    protected boolean on;          // состояние включено/выключено
    protected boolean voltage;     // есть ли напряжение в сети

    private record PendingEvent(GridEvent.Type type, String message) {
    }

    protected PowerConsumer(int id, String name, double ratedPower, SimEnvironment env) {
        this.id = id;
        this.name = name;
        this.ratedPower = ratedPower;
        this.env = env;
        this.thread = new Thread(this, "consumer-" + name);
        this.thread.setDaemon(true);
    }

    void start() {
        thread.start();
    }

    void stop() {
        running = false;
        thread.interrupt();
    }

    @Override
    public void run() {
        double last = env.now();
        while (running) {
            try {
                Thread.sleep(TICK_MS);
            } catch (InterruptedException e) {
                return;
            }
            double now = env.now();
            List<PendingEvent> toFire;
            synchronized (this) {
                step(now - last);
                toFire = new ArrayList<>(pending);
                pending.clear();
            }
            last = now;
            for (PendingEvent e : toFire) {
                env.publish(e.type(), e.message());
            }
        }
    }

    // Один шаг модели поведения; dt - прошедшее модельное время
    protected abstract void step(double dt);

    //Мощность, потребляемая из сети
    public abstract double getGridPower();

    // температура, заряд и т.п.
    protected Map<String, Double> getParams() {
        return new LinkedHashMap<>();
    }

    protected final void raise(GridEvent.Type type, String message) {
        pending.add(new PendingEvent(type, message));
    }

    public synchronized void setOn(boolean on) {
        this.on = on;
    }

    public synchronized void setVoltage(boolean voltage) {
        this.voltage = voltage;
    }

    public synchronized void setRatedPower(double ratedPower) {
        this.ratedPower = Math.max(0, ratedPower);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public synchronized ConsumerInfo getInfo(ConsumerType type) {
        return new ConsumerInfo(id, name, type, ratedPower, on, voltage, getGridPower(), getParams());
    }
}
