package powergrid.tests;

import powergrid.model.ConsumerInfo;
import powergrid.model.ConsumerType;
import powergrid.model.GridEvent;
import powergrid.model.GridListener;
import powergrid.model.GridSnapshot;
import powergrid.model.PowerGridController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertTrue;

/*Тесты модели системы потребителей электроэнергии.
 * Каждый тест в реальном времени подаёт управляющие команды, записывает данные модели,
 * сравнивает поведение с ожидаемым (аналитическим), сохраняет CSV и график PNG.
 */
public class ModelTests {

    static final File OUT = new File("test-output");
    private final List<String> failures = new ArrayList<>();

    // Подписчик, записывающий периодические данные и события
    static class Recorder implements GridListener {
        final List<GridSnapshot> snapshots = new ArrayList<>();
        final List<GridEvent> events = new ArrayList<>();

        @Override
        public synchronized void onUpdate(GridSnapshot s) {
            snapshots.add(s);
        }

        @Override
        public synchronized void onEvent(GridEvent e) {
            events.add(e);
        }

        synchronized GridEvent findEvent(GridEvent.Type type) {
            for (GridEvent e : events) {
                if (e.type() == type) {
                    return e;
                }
            }
            return null;
        }

        synchronized List<double[]> series(ToDoubleFunction<GridSnapshot> f) {
            List<double[]> r = new ArrayList<>();
            for (GridSnapshot s : snapshots) {
                r.add(new double[]{s.simTime(), f.applyAsDouble(s)});
            }
            return r;
        }
    }

    @BeforeAll
    static void prepare() {
        System.setProperty("java.awt.headless", "true");
        OUT.mkdirs();
    }

    // все проверки теста выполняются и выводятся, после чего тест считается проваленным при любой неудаче
    @AfterEach
    void verify() {
        assertTrue(failures.isEmpty(), "Не пройдены проверки: " + failures);
    }


    @Test
    @DisplayName("Тест 1. Чайник: нагрев до кипения и автоотключение")
    void test1KettleBoils() throws Exception {
        String name = "Тест 1. Чайник: нагрев до кипения и автоотключение";
        PowerGridController g = new PowerGridController();
        g.setTimeScale(100);
        Recorder r = new Recorder();
        g.addListener(r);
        g.start();
        int id = g.addConsumer(ConsumerType.KETTLE, "Чайник", 2000);
        double t0 = g.now();
        g.setConsumerOn(id, true);
        boolean boiled = waitFor(() -> r.findEvent(GridEvent.Type.KETTLE_BOILED) != null, 20000);

        // ожидаемое время закипания с учётом теплоотдачи
        double tau = 1.0 * 4200 / 2.0;
        double expected = -tau * Math.log(1 - 80.0 * 2.0 / 2000);
        double actual = boiled ? r.findEvent(GridEvent.Type.KETTLE_BOILED).simTime() - t0 : -1;
        sleep(500);
        ConsumerInfo k = g.getSnapshot().findConsumer(id);
        double maxT = r.series(s -> tempOf(s, id)).stream().mapToDouble(p -> p[1]).max().orElse(0);

        System.out.println(name);
        check("событие «чайник закипел» получено", boiled);
        check(String.format("время закипания %.1f с близко к расчётному %.1f с (допуск 6%%)", actual, expected),
                boiled && Math.abs(actual - expected) <= 0.06 * expected);
        check("после закипания чайник выключен и не потребляет мощность",
                k != null && !k.on() && k.gridPower() == 0);
        check(String.format("температура не превышает 100 °C (максимум %.2f)", maxT), maxT <= 100.0001);
        save("test1_kettle_heating", "Нагрев чайника 2000 Вт", "Температура, °C",
                r.series(s -> tempOf(s, id)), 100, "точка кипения 100 °C", r);
        g.stop();
    }

    @Test
    @DisplayName("Тест 2. Чайник: остывание после выключения")
    void test2KettleCools() throws Exception {
        String name = "Тест 2. Чайник: остывание после выключения";
        PowerGridController g = new PowerGridController();
        g.setTimeScale(100);
        Recorder r = new Recorder();
        g.addListener(r);
        g.start();
        int id = g.addConsumer(ConsumerType.KETTLE, "Чайник", 2000);
        g.setConsumerOn(id, true);
        waitFor(() -> r.findEvent(GridEvent.Type.KETTLE_BOILED) != null, 20000);
        double tBoil = g.now();
        sleep(6000); // ~600 с модельного времени
        double elapsed = g.now() - tBoil;
        double temp = tempOf(g.getSnapshot(), id);
        // T(t) = Ta + (Tb - Ta) * exp(-t/tau)
        double expected = 20 + 80 * Math.exp(-elapsed / 2100.0);

        System.out.println(name);
        check(String.format("через %.0f с температура %.1f °C, расчётная %.1f °C (допуск 2 °C)", elapsed, temp, expected),
                Math.abs(temp - expected) <= 2.0);
        // монотонное убывание после закипания
        List<double[]> s = r.series(x -> tempOf(x, id));
        boolean mono = true;
        double prev = 100;
        for (double[] p : s) {
            if (p[0] > tBoil) {
                if (p[1] > prev + 1e-6) {
                    mono = false;
                }
                prev = p[1];
            }
        }
        check("температура после выключения монотонно убывает", mono);
        save("test2_kettle_cooling", "Нагрев и остывание чайника", "Температура, °C",
                s, expected, "расчётное значение в конце", r);
        g.stop();
    }

    @Test
    @DisplayName("Тест 3. Перегрузка сети и отключение")
    void test3Overload() throws Exception {
        String name = "Тест 3. Перегрузка сети и отключение";
        PowerGridController g = new PowerGridController();
        g.setTimeScale(10);
        g.setPowerLimit(3500);
        Recorder r = new Recorder();
        g.addListener(r);
        g.start();
        int k1 = g.addConsumer(ConsumerType.KETTLE, "Чайник 1", 2000);
        int pc = g.addConsumer(ConsumerType.COMPUTER, "Компьютер", 300);
        int k2 = g.addConsumer(ConsumerType.KETTLE, "Чайник 2", 2000);
        g.setConsumerOn(k1, true);
        g.setConsumerOn(pc, true);
        sleep(1000);
        double before = g.getSnapshot().totalPower();

        System.out.println(name);
        check(String.format("суммарная мощность до перегрузки %.0f Вт = 2000 + 300", before),
                Math.abs(before - 2300) < 1);
        check("сеть включена, перегрузки нет", g.getSnapshot().gridOn() && r.findEvent(GridEvent.Type.OVERLOAD) == null);

        g.setConsumerOn(k2, true); // 4300 Вт > 3500 Вт
        boolean overloaded = waitFor(() -> r.findEvent(GridEvent.Type.OVERLOAD) != null, 3000);
        sleep(300);
        GridSnapshot s = g.getSnapshot();
        boolean allDead = true;
        for (ConsumerInfo c : s.consumers()) {
            allDead &= !c.voltage() && c.gridPower() == 0;
        }
        check("при превышении предела сгенерировано событие перегрузки", overloaded);
        check("сеть отключена, у всех потребителей нет напряжения, потребление 0",
                !s.gridOn() && s.totalPower() == 0 && allDead);

        g.setConsumerOn(k2, false);
        g.setGridOn(true);
        sleep(1000);
        s = g.getSnapshot();
        // после отключения сети ИБП частично разрядился, поэтому при возврате питания он заряжается (+30 Вт)
        check(String.format("после выключения чайника 2 и возврата питания сеть работает: %.0f Вт = 2000 + 300 + 30 (заряд ИБП)",
                s.totalPower()), s.gridOn() && Math.abs(s.totalPower() - 2330) < 1);
        save("test3_overload", "Суммарная мощность при перегрузке", "Мощность, Вт",
                r.series(GridSnapshot::totalPower), 3500, "предел 3500 Вт", r);
        g.stop();
    }

    @Test
    @DisplayName("Тест 4. ИБП: работа компьютера от батареи при отключении сети")
    void test4UpsDischarge() throws Exception {
        String name = "Тест 4. ИБП: работа компьютера от батареи при отключении сети";
        PowerGridController g = new PowerGridController();
        g.setTimeScale(100);
        Recorder r = new Recorder();
        g.addListener(r);
        g.start();
        int pc = g.addConsumer(ConsumerType.COMPUTER, "Компьютер", 300);
        g.setConsumerOn(pc, true);
        sleep(1000);
        g.setGridOn(false);
        double t0 = g.now();
        boolean empty = waitFor(() -> r.findEvent(GridEvent.Type.UPS_EMPTY) != null, 20000);
        // батарея 50 Вт·ч, нагрузка 300 Вт: 50*3600/300 = 600 с
        double expected = 600;
        double actual = empty ? r.findEvent(GridEvent.Type.UPS_EMPTY).simTime() - t0 : -1;
        sleep(300);
        ConsumerInfo c = g.getSnapshot().findConsumer(pc);

        System.out.println(name);
        check("получено событие «работа от батареи»", r.findEvent(GridEvent.Type.UPS_ON_BATTERY) != null);
        check(String.format("батарея разрядилась за %.1f с, расчётное время %.0f с (допуск 5%%)", actual, expected),
                empty && Math.abs(actual - expected) <= 0.05 * expected);
        check("после разряда компьютер выключен", c != null && !c.on());
        check("пока сеть отключена, из сети ничего не потребляется",
                r.series(GridSnapshot::totalPower).stream().filter(p -> p[0] > t0 + 5).allMatch(p -> p[1] == 0));
        save("test4_ups_discharge", "Разряд батареи ИБП (нагрузка 300 Вт)", "Заряд, %",
                r.series(s -> paramOf(s, pc, "заряд")), Double.NaN, "", r);
        g.stop();
    }

    @Test
    @DisplayName("Тест 5. ИБП: заряд батареи после восстановления питания")
    void test5UpsCharge() throws Exception {
        String name = "Тест 5. ИБП: заряд батареи после восстановления питания";
        PowerGridController g = new PowerGridController();
        g.setTimeScale(300);
        Recorder r = new Recorder();
        g.addListener(r);
        g.start();
        int pc = g.addConsumer(ConsumerType.COMPUTER, "Компьютер", 300);
        g.setConsumerOn(pc, true);
        sleep(500);
        g.setGridOn(false);
        sleep(1000); // ~300 с работы от батареи
        g.setGridOn(true);
        sleep(2000); // ~600 с заряда
        GridSnapshot last = g.getSnapshot();
        double low = Double.MAX_VALUE, tLow = 0;
        synchronized (r) {
            for (GridSnapshot x : r.snapshots) {
                double c = paramOf(x, pc, "заряд");
                if (c < low) {
                    low = c;
                    tLow = x.simTime();
                }
            }
        }
        double high = paramOf(last, pc, "заряд");
        double elapsed = last.simTime() - tLow;
        GridSnapshot s = last;
        // заряд 30 Вт: прирост за elapsed секунд в процентах от 50 Вт·ч
        double expectedGain = 30.0 * elapsed / 3600.0 / 50.0 * 100.0;

        System.out.println(name);
        check("получено событие «питание восстановлено»", r.findEvent(GridEvent.Type.UPS_MAINS_RESTORED) != null);
        check(String.format("за %.0f с заряд вырос на %.1f п.п., расчётный прирост %.1f п.п. (допуск 2 п.п.)",
                elapsed, high - low, expectedGain), Math.abs((high - low) - expectedGain) <= 2.0);
        check(String.format("при заряде компьютер потребляет 300 + 30 Вт (фактически %.0f Вт)", s.totalPower()),
                Math.abs(s.totalPower() - 330) < 1);
        save("test5_ups_charge", "Разряд и заряд батареи ИБП", "Заряд, %",
                r.series(x -> paramOf(x, pc, "заряд")), Double.NaN, "", r);
        g.stop();
    }


    @Test
    @DisplayName("Тест 6. Подключение/отключение произвольного числа потребителей")
    void test6ConnectDisconnect() throws Exception {
        String name = "Тест 6. Подключение/отключение произвольного числа потребителей";
        PowerGridController g = new PowerGridController();
        Recorder r = new Recorder();
        g.addListener(r);
        g.start();
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            int id = g.addConsumer(ConsumerType.LAMP, "", 60);
            g.setConsumerOn(id, true);
            ids.add(id);
            sleep(60);
        }
        sleep(500);
        double total20 = g.getSnapshot().totalPower();
        for (int i = 0; i < 10; i++) {
            g.removeConsumer(ids.get(i));
            sleep(60);
        }
        sleep(500);
        double total10 = g.getSnapshot().totalPower();
        g.setConsumerPower(ids.get(10), 100);
        sleep(500);
        double changed = g.getSnapshot().totalPower();
        g.setConsumerOn(ids.get(11), false);
        sleep(500);
        double off = g.getSnapshot().totalPower();

        System.out.println(name);
        check(String.format("20 лампочек по 60 Вт: суммарная мощность %.0f Вт = 1200 Вт", total20),
                Math.abs(total20 - 1200) < 1);
        check(String.format("после отключения 10 лампочек: %.0f Вт = 600 Вт", total10), Math.abs(total10 - 600) < 1);
        check(String.format("после изменения мощности одной лампочки до 100 Вт: %.0f Вт = 640 Вт", changed),
                Math.abs(changed - 640) < 1);
        check(String.format("после выключения одной лампочки (60 Вт): %.0f Вт = 580 Вт", off), Math.abs(off - 580) < 1);
        check("число потребителей в снимке равно 10", g.getSnapshot().consumers().size() == 10);
        save("test6_connect_disconnect", "Суммарная мощность при подключении/отключении", "Мощность, Вт",
                r.series(GridSnapshot::totalPower), Double.NaN, "", r);
        g.stop();
    }


    static double tempOf(GridSnapshot s, int id) {
        return paramOf(s, id, "температура");
    }

    static double paramOf(GridSnapshot s, int id, String part) {
        ConsumerInfo c = s.findConsumer(id);
        if (c == null) {
            return Double.NaN;
        }
        for (var e : c.params().entrySet()) {
            if (e.getKey().contains(part)) {
                return e.getValue();
            }
        }
        return Double.NaN;
    }

    void check(String what, boolean ok) {
        if (!ok) {
            failures.add(what);
        }
        System.out.println("  [" + (ok ? "OK  " : "FAIL") + "] " + what);
    }

    static boolean waitFor(BooleanSupplier cond, long timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            if (cond.getAsBoolean()) {
                return true;
            }
            sleep(50);
        }
        return cond.getAsBoolean();
    }

    static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }


    static void save(String file, String title, String yLabel, List<double[]> pts,
                     double ref, String refLabel, Recorder r) throws IOException {
        List<double[]> clean = new ArrayList<>();
        for (double[] p : pts) {
            if (!Double.isNaN(p[1])) {
                clean.add(p);
            }
        }
        try (PrintWriter w = new PrintWriter(new File(OUT, file + ".csv"), "UTF-8")) {
            w.println("t_s;" + yLabel);
            for (double[] p : clean) {
                w.printf("%.2f;%.4f%n", p[0], p[1]);
            }
        }
        ChartPng.save(new File(OUT, file + ".png"), title, yLabel, clean, ref, refLabel);
    }
}
