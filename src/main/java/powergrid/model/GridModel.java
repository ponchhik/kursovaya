package powergrid.model;

//Модель системы целиком: команды управления, подписка на данные и события, запуск и остановка.
//Её реализуют локальный контроллер (PowerGridController) и клиент удалённого сервера (RemoteGridClient).
public interface GridModel extends GridCommands {

    void start();

    void stop();

    void addListener(GridListener l);

    void removeListener(GridListener l);
}
