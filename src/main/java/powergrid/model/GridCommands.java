package powergrid.model;

//Интерфейс команд управления моделью
public interface GridCommands {

    int addConsumer(ConsumerType type, String name, double ratedPower);

    boolean removeConsumer(int id);

    void setConsumerOn(int id, boolean on);

    void setConsumerPower(int id, double watts);

    // Включает/отключает сеть
    void setGridOn(boolean on);

    // Максимально допустимая суммарная мощность
    void setPowerLimit(double watts);

    // Ускорение модельного времени относительно реального
    void setTimeScale(double scale);

    GridSnapshot getSnapshot();
}
