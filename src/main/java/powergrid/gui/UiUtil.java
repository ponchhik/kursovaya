package powergrid.gui;

import javafx.embed.swing.SwingNode;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.util.StringConverter;
import powergrid.model.ConsumerInfo;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.util.Map;

//Вспомогательные функции для отображения состояния потребителей и создания элементов управления
final class UiUtil {

    private UiUtil() {
    }

    static String stateText(ConsumerInfo c) {
        if (!c.voltage()) {
            return c.on() ? "работа от батареи / нет напряжения" : "нет напряжения, выключен";
        }
        return c.on() ? "включён" : "выключен";
    }

    static String paramsText(ConsumerInfo c) {
        if (c.params().isEmpty()) {
            return " ";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Double> e : c.params().entrySet()) {
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(String.format("%s: %.1f", e.getKey(), e.getValue()));
        }
        return sb.toString();
    }

    //Единица измерения из ключа вида «температура, °C»
    static String unitOf(String key) {
        int i = key.lastIndexOf(", ");
        return i >= 0 ? key.substring(i + 2) : "";
    }

    // Встраивает компонент Swing (LevelIndicator на основе JPanel) в сцену JavaFX
    static SwingNode swing(JComponent component) {
        SwingNode node = new SwingNode();
        SwingUtilities.invokeLater(() -> node.setContent(component));
        return node;
    }

    // Компонентами Swing можно пользоваться только из потока Swing
    static void onSwing(Runnable action) {
        SwingUtilities.invokeLater(action);
    }

    static Spinner<Double> doubleSpinner(double value, double min, double max, double step) {
        Spinner<Double> s = new Spinner<>(new SpinnerValueFactory.DoubleSpinnerValueFactory(min, max, value, step));
        prepare(s);
        return s;
    }

    static Spinner<Integer> intSpinner(int value, int min, int max, int step) {
        Spinner<Integer> s = new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, value, step));
        prepare(s);
        return s;
    }

    // Редактируемый спиннер
    private static <T> void prepare(Spinner<T> s) {
        s.setEditable(true);
        s.setPrefWidth(110);
        s.focusedProperty().addListener((o, was, focused) -> {
            if (focused) {
                return;
            }
            SpinnerValueFactory<T> f = s.getValueFactory();
            StringConverter<T> conv = f.getConverter();
            try {
                f.setValue(conv.fromString(s.getEditor().getText()));
            } catch (RuntimeException ex) {
                s.getEditor().setText(conv.toString(f.getValue()));
            }
        });
    }
}
