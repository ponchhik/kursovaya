package powergrid.gui;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Spinner;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import powergrid.model.GridModel;
import powergrid.model.GridSnapshot;
import powergrid.trends.TrendDb;
import powergrid.trends.TrendFile;
import powergrid.trends.TrendPoint;
import powergrid.trends.TrendStore;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

//Окно трендов : выбор параметров модели из списка, периодический сбор
//значений, визуализация за заданный период, сохранение/загрузка в двоичный файл и БД SQLite
public class TrendsWindow extends Stage {

    private final GridModel ctrl;
    private final TrendStore store = new TrendStore();
    private final ObservableList<String> listModel = FXCollections.observableArrayList();
    private final ListView<String> list = new ListView<>(listModel);
    private final Spinner<Integer> intervalSpinner = UiUtil.intSpinner(500, 100, 60000, 100);
    private final Spinner<Integer> periodSpinner = UiUtil.intSpinner(300, 10, 100000, 10);
    private final ToggleButton startButton = new ToggleButton("Сбор трендов: старт");
    private final TrendChart chart = new TrendChart();
    private Timeline collectTimer;

    public TrendsWindow(GridModel ctrl) {
        this.ctrl = ctrl;
        setTitle("Тренды");

        list.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        list.getSelectionModel().getSelectedItems().addListener(
                (javafx.collections.ListChangeListener<String>) c -> updateChart());
        TitledPane listPane = new TitledPane("Параметры модели", list);
        listPane.setCollapsible(false);
        listPane.setPrefHeight(260);

        intervalSpinner.valueProperty().addListener((o, was, v) -> {
            if (startButton.isSelected()) {
                startCollect();
            }
        });
        periodSpinner.valueProperty().addListener((o, was, v) -> updateChart());

        startButton.setOnAction(e -> {
            if (startButton.isSelected()) {
                refreshList();
                startCollect();
                startButton.setText("Сбор трендов: стоп");
            } else {
                stopCollect();
                startButton.setText("Сбор трендов: старт");
            }
        });
        Button refresh = button("Обновить список параметров", e -> refreshList());
        Button clear = button("Очистить тренды", e -> {
            store.clear();
            updateChart();
        });
        Button saveFile = button("Сохранить в файл...", e -> saveToFile());
        Button loadFile = button("Загрузить из файла...", e -> loadFromFile());
        Button saveDb = button("Сохранить в БД...", e -> saveToDb());
        Button loadDb = button("Загрузить из БД...", e -> loadFromDb());

        VBox left = new VBox(4, listPane, refresh,
                new Label("Интервал опроса модели, мс:"), intervalSpinner,
                new Label("Период показа, с (модельное время):"), periodSpinner,
                new Region(), startButton, clear,
                new Region(), saveFile, loadFile, saveDb, loadDb);
        left.setPadding(new Insets(8));
        left.setPrefWidth(300);
        for (var n : left.getChildren()) {
            if (n instanceof Button || n instanceof ToggleButton) {
                ((javafx.scene.layout.Region) n).setMaxWidth(Double.MAX_VALUE);
            }
        }

        BorderPane root = new BorderPane();
        root.setLeft(left);
        root.setCenter(chart);
        refreshList();
        setScene(new Scene(root));

        setOnHidden(e -> stopCollect());
    }

    private Button button(String text, javafx.event.EventHandler<javafx.event.ActionEvent> h) {
        Button b = new Button(text);
        b.setOnAction(h);
        return b;
    }

    private void startCollect() {
        stopCollect();
        collectTimer = new Timeline(new KeyFrame(Duration.millis(intervalSpinner.getValue()), e -> collect()));
        collectTimer.setCycleCount(Animation.INDEFINITE);
        collectTimer.play();
    }

    private void stopCollect() {
        if (collectTimer != null) {
            collectTimer.stop();
            collectTimer = null;
        }
    }

    private List<String> selected() {
        return new ArrayList<>(list.getSelectionModel().getSelectedItems());
    }

    // Один опрос модели: значения выбранных параметров добавляются в тренды
    private void collect() {
        GridSnapshot s = ctrl.getSnapshot();
        Map<String, Double> values = s.toTrendValues();
        for (String name : selected()) {
            Double v = values.get(name);
            if (v != null) {
                store.add(name, s.simTime(), v);
            }
        }
        updateChart();
    }

    // Список параметров = параметры текущей модели + параметры уже собранных трендов
    private void refreshList() {
        List<String> selected = selected();
        Set<String> names = new LinkedHashSet<>(ctrl.getSnapshot().toTrendValues().keySet());
        names.addAll(store.names());
        listModel.setAll(names);
        selectNames(selected);
    }

    private void selectNames(List<String> names) {
        list.getSelectionModel().clearSelection();
        for (int i = 0; i < listModel.size(); i++) {
            if (names.contains(listModel.get(i))) {
                list.getSelectionModel().select(i);
            }
        }
    }

    private void updateChart() {
        Map<String, List<TrendPoint>> visible = new LinkedHashMap<>();
        for (String name : selected()) {
            if (!store.get(name).isEmpty()) {
                visible.put(name, store.get(name));
            }
        }
        chart.setData(visible, periodSpinner.getValue());
    }

    // Сохраняются выбранные параметры (если ничего не выбрано - все собранные)
    private List<String> namesToSave() {
        List<String> sel = selected();
        return sel.isEmpty() ? null : sel;
    }

    private void afterLoad(Map<String, List<TrendPoint>> loaded) {
        store.putAll(loaded);
        refreshList();
        List<String> all = selected();
        all.addAll(loaded.keySet());
        selectNames(all);
        updateChart();
    }

    private File choose(boolean save, String defaultName) {
        FileChooser fc = new FileChooser();
        fc.setInitialDirectory(new File("."));
        fc.setInitialFileName(defaultName);
        return save ? fc.showSaveDialog(this) : fc.showOpenDialog(this);
    }

    private void error(Exception ex) {
        Alert a = new Alert(Alert.AlertType.ERROR, ex.getMessage());
        a.initOwner(this);
        a.setTitle("Ошибка");
        a.showAndWait();
    }

    private void saveToFile() {
        File f = choose(true, "trends.bin");
        if (f == null) {
            return;
        }
        try {
            TrendFile.save(f, store.copy(namesToSave()));
        } catch (Exception ex) {
            error(ex);
        }
    }

    private void loadFromFile() {
        File f = choose(false, "trends.bin");
        if (f == null) {
            return;
        }
        try {
            afterLoad(TrendFile.load(f));
        } catch (Exception ex) {
            error(ex);
        }
    }

    private void saveToDb() {
        File f = choose(true, "trends.db");
        if (f == null) {
            return;
        }
        try {
            TrendDb.save(f.getPath(), store.copy(namesToSave()));
        } catch (Exception ex) {
            error(ex);
        }
    }

    private void loadFromDb() {
        File f = choose(false, "trends.db");
        if (f == null) {
            return;
        }
        try {
            afterLoad(TrendDb.load(f.getPath()));
        } catch (Exception ex) {
            error(ex);
        }
    }
}
