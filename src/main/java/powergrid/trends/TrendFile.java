package powergrid.trends;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//Сохранение и загрузка трендов произвольного набора в двоичном файле
public final class TrendFile {

    private static final int MAGIC = 0x54524E44; // "TRND"

    private TrendFile() {
    }

    public static void save(File file, Map<String, List<TrendPoint>> data) throws IOException {
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(file)))) {
            out.writeInt(MAGIC);
            out.writeInt(data.size());
            for (Map.Entry<String, List<TrendPoint>> e : data.entrySet()) {
                out.writeUTF(e.getKey());
                out.writeInt(e.getValue().size());
                for (TrendPoint p : e.getValue()) {
                    out.writeDouble(p.t());
                    out.writeDouble(p.value());
                }
            }
        }
    }

    public static Map<String, List<TrendPoint>> load(File file) throws IOException {
        Map<String, List<TrendPoint>> data = new LinkedHashMap<>();
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new FileInputStream(file)))) {
            if (in.readInt() != MAGIC) {
                throw new IOException("Файл не является файлом трендов");
            }
            int series = in.readInt();
            for (int i = 0; i < series; i++) {
                String name = in.readUTF();
                int n = in.readInt();
                List<TrendPoint> points = new ArrayList<>(n);
                for (int j = 0; j < n; j++) {
                    points.add(new TrendPoint(in.readDouble(), in.readDouble()));
                }
                data.put(name, points);
            }
        }
        return data;
    }
}
