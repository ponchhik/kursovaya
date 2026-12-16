package powergrid.gui;

import javafx.application.Application;
import javafx.stage.Stage;
import powergrid.model.GridModel;
import powergrid.model.PowerGridController;
import powergrid.net.RemoteGridClient;

public class PowerGridApp extends Application {

    private static final String SERVER_ARG = "--server=";

    @Override
    public void start(Stage primaryStage) {
        GridModel model = null;
        for (String a : getParameters().getRaw()) {
            if (a.startsWith(SERVER_ARG)) {
                //работа с удаленным сервером
                model = new RemoteGridClient(a.substring(SERVER_ARG.length()));
            }
        }
        if (model == null) {
            //локальная модель, которая работает в этом же процессе
            model = new PowerGridController();
        }
        model.start();
        new MainWindow(model).show();
    }
}
