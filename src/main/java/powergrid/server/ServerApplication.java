package powergrid.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import powergrid.model.PowerGridController;

// Сервер модели системы потребителей электроэнергии
// Контроллер модели работает на сервере, клиенты управляют им через REST API.
@SpringBootApplication
public class ServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServerApplication.class, args);
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    public PowerGridController powerGrid() {
        return new PowerGridController();
    }

    @Bean
    public EventLog eventLog(PowerGridController grid) {
        EventLog log = new EventLog();
        grid.addListener(log);
        return log;
    }
}
