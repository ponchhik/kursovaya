package powergrid.server;

import powergrid.model.GridEvent;
import powergrid.model.GridListener;
import powergrid.model.GridSnapshot;
import powergrid.net.EventsResponse;

import java.util.ArrayList;
import java.util.List;

// Журнал событий модели на сервере: подписчик контроллера, хранит последние события для клиентов
public class EventLog implements GridListener {

    private static final int MAX_EVENTS = 1000;

    private final List<GridEvent> events = new ArrayList<>();
    private long first = 0;   // порядковый номер events.get(0)

    @Override
    public void onUpdate(GridSnapshot snapshot) {
        // периодические данные клиенты запрашивают сами
    }

    @Override
    public synchronized void onEvent(GridEvent event) {
        events.add(event);
        if (events.size() > MAX_EVENTS) {
            events.remove(0);
            first++;
        }
    }

    // События, начиная с порядкового номера from
    public synchronized EventsResponse after(long from) {
        long start = Math.max(from, first);
        int offset = (int) Math.min(start - first, events.size());
        return new EventsResponse(first + events.size(), new ArrayList<>(events.subList(offset, events.size())));
    }
}
