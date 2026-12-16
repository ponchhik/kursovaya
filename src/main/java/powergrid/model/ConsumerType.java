package powergrid.model;

//Типы потребителей электроэнергии
public enum ConsumerType {
    KETTLE("Чайник", 2000),
    LAMP("Лампочка", 60),
    COMPUTER("Компьютер с ИБП", 300);

    private final String label;
    private final double defaultPower;

    ConsumerType(String label, double defaultPower) {
        this.label = label;
        this.defaultPower = defaultPower;
    }

    public String label() {
        return label;
    }

    public double defaultPower() {
        return defaultPower;
    }

    PowerConsumer create(int id, String name, double power, SimEnvironment env) {
        return switch (this) {
            case KETTLE -> new Kettle(id, name, power, env);
            case LAMP -> new Lamp(id, name, power, env);
            case COMPUTER -> new Computer(id, name, power, env);
        };
    }

    @Override
    public String toString() {
        return label;
    }
}
