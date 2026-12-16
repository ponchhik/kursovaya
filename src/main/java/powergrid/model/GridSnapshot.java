package powergrid.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//описывает всю систему
public record GridSnapshot(double simTime, boolean gridOn, double powerLimit,
                           double totalPower, double energyWh, List<ConsumerInfo> consumers) {

    public static final String TOTAL_KEY = "Сеть: общая мощность, Вт";
    public static final String ENERGY_KEY = "Сеть: энергия, Вт·ч";

    // превращает снимок модели в набор числовых параметров, пригодных для сбора трендов
    public Map<String, Double> toTrendValues() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put(TOTAL_KEY, totalPower);
        m.put(ENERGY_KEY, energyWh);
        for (ConsumerInfo c : consumers) {
            m.put(c.name() + ": мощность, Вт", c.gridPower());
            for (Map.Entry<String, Double> p : c.params().entrySet()) {
                m.put(c.name() + ": " + p.getKey(), p.getValue());
            }
        }
        return m;
    }

    public ConsumerInfo findConsumer(int id) {
        for (ConsumerInfo c : consumers) {
            if (c.id() == id) {
                return c;
            }
        }
        return null;
    }
}
