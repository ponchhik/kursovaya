package powergrid.model;

//То, что контроллер сети предоставляет потребителям: модельное время и публикацию событий
interface SimEnvironment {

    // Текущее модельное время
    double now();

    void publish(GridEvent.Type type, String message);
}
