plugins {
    application
}

repositories {
    mavenCentral()
}

val javafxVersion = "21.0.5"
val javafxPlatform: String = run {
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    when {
        os.contains("win") -> "win"
        os.contains("mac") -> if (arch.contains("aarch64") || arch.contains("arm")) "mac-aarch64" else "mac"
        else -> if (arch.contains("aarch64")) "linux-aarch64" else "linux"
    }
}

dependencies {
    // версии библиотек Spring Boot 3.x (включая Jackson и JUnit 5) берутся из BOM
    implementation(platform("org.springframework.boot:spring-boot-dependencies:3.5.0"))

    // GUI: JavaFX (OpenJFX 21+)
    for (module in listOf("base", "graphics", "controls", "swing")) {
        implementation("org.openjfx:javafx-$module:$javafxVersion:$javafxPlatform")
    }

    // сервер: Spring Boot 3.x (REST, сериализация в JSON через Jackson)
    implementation("org.springframework.boot:spring-boot-starter-web")

    // JDBC-драйвер SQLite (компонента 8)
    implementation("org.xerial:sqlite-jdbc:3.46.1.3")

    // тестирование: JUnit 5
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

application {
    mainClass = "powergrid.gui.Main"
}

// Сервер модели (Spring Boot): gradle runServer
tasks.register<JavaExec>("runServer") {
    group = "application"
    description = "Сервер модели системы потребителей (Spring Boot, порт 8080)"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "powergrid.server.ServerApplication"
}

// Клиент, подключающийся к серверу по HTTP: gradle runClient
tasks.register<JavaExec>("runClient") {
    group = "application"
    description = "GUI-клиент, работающий с моделью на сервере http://localhost:8080"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "powergrid.gui.Main"
    args("--server=http://localhost:8080")
}

// Тесты модели (компонента 3): gradle test
tasks.test {
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
    testLogging {
        events("passed", "failed")
        showStandardStreams = true
    }
}
