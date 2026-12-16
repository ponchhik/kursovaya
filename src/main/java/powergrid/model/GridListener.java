package powergrid.model;

// уведомляет всех подписчиков
public interface GridListener {

    // периодические обновления состояния
    void onUpdate(GridSnapshot snapshot);

    // отдельные события
    void onEvent(GridEvent event);
}
