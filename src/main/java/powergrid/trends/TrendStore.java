package powergrid.trends;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Хранилище трендов в памяти: имя параметра -> список точек
public class TrendStore {

    private final Map<String, List<TrendPoint>> data = new LinkedHashMap<>();

    public void add(String name, double t, double value) {
        data.computeIfAbsent(name, k -> new ArrayList<>()).add(new TrendPoint(t, value));
    }

    public List<TrendPoint> get(String name) {
        return data.getOrDefault(name, List.of());
    }

    public List<String> names() {
        return new ArrayList<>(data.keySet());
    }

    public void clear() {
        data.clear();
    }

    // Копия данных для сохранения
    public Map<String, List<TrendPoint>> copy(List<String> only) {
        Map<String, List<TrendPoint>> r = new LinkedHashMap<>();
        for (Map.Entry<String, List<TrendPoint>> e : data.entrySet()) {
            if (only == null || only.contains(e.getKey())) {
                r.put(e.getKey(), new ArrayList<>(e.getValue()));
            }
        }
        return r;
    }

    //Загружает данные
    public void putAll(Map<String, List<TrendPoint>> loaded) {
        for (Map.Entry<String, List<TrendPoint>> e : loaded.entrySet()) {
            data.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
    }
}
