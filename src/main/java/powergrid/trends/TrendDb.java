package powergrid.trends;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Сохранение и загрузка трендов произвольного набора в БД SQLite
public final class TrendDb {

    private TrendDb() {
    }

    private static Connection open(String path) throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS trend ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "name TEXT NOT NULL, t REAL NOT NULL, value REAL NOT NULL)");
            st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_trend_name ON trend(name)");
        }
        return c;
    }

    //Сохраняет серии; ранее сохранённые серии с теми же именами замещаются
    public static void save(String path, Map<String, List<TrendPoint>> data) throws SQLException {
        try (Connection c = open(path)) {
            c.setAutoCommit(false);
            try (PreparedStatement del = c.prepareStatement("DELETE FROM trend WHERE name = ?");
                 PreparedStatement ins = c.prepareStatement("INSERT INTO trend(name, t, value) VALUES (?, ?, ?)")) {
                for (Map.Entry<String, List<TrendPoint>> e : data.entrySet()) {
                    del.setString(1, e.getKey());
                    del.executeUpdate();
                    for (TrendPoint p : e.getValue()) {
                        ins.setString(1, e.getKey());
                        ins.setDouble(2, p.t());
                        ins.setDouble(3, p.value());
                        ins.addBatch();
                    }
                }
                ins.executeBatch();
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    //Список имён трендов, имеющихся в БД
    public static List<String> names(String path) throws SQLException {
        List<String> r = new ArrayList<>();
        try (Connection c = open(path);
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT DISTINCT name FROM trend ORDER BY name")) {
            while (rs.next()) {
                r.add(rs.getString(1));
            }
        }
        return r;
    }

    // Загружает все серии из БД
    public static Map<String, List<TrendPoint>> load(String path) throws SQLException {
        Map<String, List<TrendPoint>> data = new LinkedHashMap<>();
        try (Connection c = open(path);
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT name, t, value FROM trend ORDER BY name, t")) {
            while (rs.next()) {
                data.computeIfAbsent(rs.getString(1), k -> new ArrayList<>())
                        .add(new TrendPoint(rs.getDouble(2), rs.getDouble(3)));
            }
        }
        return data;
    }
}
