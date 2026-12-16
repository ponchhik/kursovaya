package powergrid.model;

import java.util.LinkedHashMap;
import java.util.Map;

//Чайник: нагрев воды при включении, остывание, автоматическое выключение при закипании
class Kettle extends PowerConsumer {

    static final double WATER_MASS = 1.0;
    static final double HEAT_CAPACITY = 4200;
    static final double AMBIENT = 20;          //температура окружающей среды
    static final double BOIL = 100;
    static final double LOSS = 2.0;            // теплоотдача

    private double temperature = AMBIENT;

    Kettle(int id, String name, double power, SimEnvironment env) {
        super(id, name, power, env);
    }

    @Override
    protected void step(double dt) {
        boolean heating = on && voltage;
        double heat = heating ? ratedPower : 0;
        double loss = LOSS * (temperature - AMBIENT); //тепловые потери
        temperature += (heat - loss) * dt / (WATER_MASS * HEAT_CAPACITY);  //изменение температуры
        if (temperature < AMBIENT) {
            temperature = AMBIENT;
        }
        if (heating && temperature >= BOIL) {
            temperature = BOIL;
            on = false; // автоотключение при закипании
            raise(GridEvent.Type.KETTLE_BOILED, getName() + ": вода закипела, чайник выключен");
        }
    }

    @Override
    public double getGridPower() {
        return (on && voltage) ? ratedPower : 0;
    }

    @Override
    protected Map<String, Double> getParams() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("температура, °C", temperature);
        return m;
    }
}
