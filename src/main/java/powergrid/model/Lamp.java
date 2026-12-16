package powergrid.model;

// Лампочка: потребляет заданную мощность, пока включена и есть напряжение
class Lamp extends PowerConsumer {

    Lamp(int id, String name, double power, SimEnvironment env) {
        super(id, name, power, env);
    }

    @Override
    protected void step(double dt) {
        // у лампочки нет собственной динамики
    }

    @Override
    public double getGridPower() {
        return (on && voltage) ? ratedPower : 0;
    }
}
