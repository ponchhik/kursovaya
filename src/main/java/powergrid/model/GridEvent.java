package powergrid.model;

// Событие модели
public record GridEvent(double simTime, Type type, String message) {

    public enum Type {
        CONSUMER_ADDED("Подключение потребителя"),
        CONSUMER_REMOVED("Отключение потребителя"),
        GRID_ON("Сеть включена"),
        GRID_OFF("Сеть отключена"),
        OVERLOAD("Перегрузка сети"),
        KETTLE_BOILED("Чайник закипел"),
        UPS_ON_BATTERY("ИБП: работа от батареи"),
        UPS_MAINS_RESTORED("ИБП: питание восстановлено"),
        UPS_EMPTY("ИБП: батарея разряжена");

        private final String title;

        Type(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    @Override
    public String toString() {
        return String.format("[%8.1f с] %s: %s", simTime, type.title(), message);
    }
}
