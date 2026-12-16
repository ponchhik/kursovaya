package powergrid.model;

import java.util.Map;

// информация об одном устройстве
public record ConsumerInfo(int id, String name, ConsumerType type, double ratedPower,
                           boolean on, boolean voltage, double gridPower,
                           Map<String, Double> params) {
}
