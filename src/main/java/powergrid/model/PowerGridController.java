package powergrid.model;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

//Контроллер системы потребителей электроэнергии - выполняет собственный поток;
//предоставляет команды управления; предоставляет окружение потребителям.
public class PowerGridController implements Runnable, GridModel, SimEnvironment {

    private static final int UPDATE_MS = 100;
    private static final double VOLTAGE = 220;

    private final List<PowerConsumer> consumers = new CopyOnWriteArrayList<>();
    private final List<ConsumerType> types = new CopyOnWriteArrayList<>();
    private final List<GridListener> listeners = new CopyOnWriteArrayList<>();
    private final Thread thread = new Thread(this, "power-grid");

    private final Object timeLock = new Object();
    private double simBase = 0;
    private long nanoBase = System.nanoTime();
    private double timeScale = 10;

    private volatile boolean running = true;
    private volatile GridSnapshot snapshot;

    private boolean gridOn = true;
    private double powerLimit = 3500;
    private double energyWh = 0;
    private int nextId = 1;

    public PowerGridController() {
        snapshot = buildSnapshot(0, 0);
        thread.setDaemon(true);
    }

    @Override
    public void start() {
        thread.start();
    }

    // Останавливает контроллер и потоки всех потребителей
    @Override
    public void stop() {
        running = false;
        thread.interrupt();
        for (PowerConsumer c : consumers) {
            c.stop();
        }
    }

    @Override
    public void addListener(GridListener l) {
        listeners.add(l);
    }

    @Override
    public void removeListener(GridListener l) {
        listeners.remove(l);
    }

    //время
    @Override
    public double now() {
        synchronized (timeLock) {
            return simBase + (System.nanoTime() - nanoBase) / 1e9 * timeScale;
        }
    }

    @Override
    public void setTimeScale(double scale) {
        synchronized (timeLock) {
            simBase = simBase + (System.nanoTime() - nanoBase) / 1e9 * timeScale;
            nanoBase = System.nanoTime();
            timeScale = Math.max(0.1, scale);
        }
    }


    @Override
    public void publish(GridEvent.Type type, String message) {
        GridEvent e = new GridEvent(now(), type, message);
        for (GridListener l : listeners) {
            l.onEvent(e);
        }
    }


    @Override
    public synchronized int addConsumer(ConsumerType type, String name, double ratedPower) {
        int id = nextId++;
        String n = (name == null || name.isBlank()) ? type.label() + " " + id : name.trim();
        for (PowerConsumer c : consumers) {
            if (c.getName().equals(n)) {
                n = n + " (" + id + ")"; // имена должны быть уникальны
                break;
            }
        }
        PowerConsumer c = type.create(id, n, ratedPower, this);
        c.setVoltage(gridOn);
        consumers.add(c);
        types.add(type);
        c.start();
        publish(GridEvent.Type.CONSUMER_ADDED, n + " подключён, " + (int) ratedPower + " Вт");
        return id;
    }

    @Override
    public synchronized boolean removeConsumer(int id) {
        for (int i = 0; i < consumers.size(); i++) {
            PowerConsumer c = consumers.get(i);
            if (c.getId() == id) {
                c.stop();
                consumers.remove(i);
                types.remove(i);
                publish(GridEvent.Type.CONSUMER_REMOVED, c.getName() + " отключён");
                return true;
            }
        }
        return false;
    }

    @Override
    public void setConsumerOn(int id, boolean on) {
        PowerConsumer c = find(id);
        if (c != null) {
            c.setOn(on);
        }
    }

    @Override
    public void setConsumerPower(int id, double watts) {
        PowerConsumer c = find(id);
        if (c != null) {
            c.setRatedPower(watts);
        }
    }

    @Override
    public synchronized void setGridOn(boolean on) {
        if (gridOn == on) {
            return;
        }
        gridOn = on;
        applyVoltage();
        publish(on ? GridEvent.Type.GRID_ON : GridEvent.Type.GRID_OFF,
                on ? "напряжение подано" : "напряжение отключено");
    }

    @Override
    public synchronized void setPowerLimit(double watts) {
        powerLimit = Math.max(0, watts);
    }

    @Override
    public GridSnapshot getSnapshot() {
        return snapshot;
    }



    @Override
    public void run() {
        double prev = now();
        while (running) {
            try {
                Thread.sleep(UPDATE_MS);
            } catch (InterruptedException e) {
                return;
            }
            double t = now();
            GridSnapshot s;
            boolean overload = false;
            synchronized (this) {
                double total = 0;  //мощность всех устройств
                for (PowerConsumer c : consumers) {
                    total += c.getGridPower();
                }
                if (gridOn && total > powerLimit) {  //проверка перегрузки
                    gridOn = false;
                    applyVoltage();
                    total = 0;
                    overload = true;
                }
                energyWh += total * (t - prev) / 3600.0;  //потребленная энергия
                s = buildSnapshot(t, total);
                snapshot = s;
            }
            prev = t;
            if (overload) {
                publish(GridEvent.Type.OVERLOAD, "суммарная мощность превысила предел "
                        + (int) powerLimit + " Вт, сеть отключена");
            }
            for (GridListener l : listeners) {
                l.onUpdate(s);
            }
        }
    }


    private void applyVoltage() {
        for (PowerConsumer c : consumers) {
            c.setVoltage(gridOn);
        }
    }

    private PowerConsumer find(int id) {
        for (PowerConsumer c : consumers) {
            if (c.getId() == id) {
                return c;
            }
        }
        return null;
    }

    private GridSnapshot buildSnapshot(double t, double total) {
        List<ConsumerInfo> infos = new ArrayList<>();
        for (int i = 0; i < consumers.size(); i++) {
            infos.add(consumers.get(i).getInfo(types.get(i)));
        }
        return new GridSnapshot(t, gridOn, powerLimit, total, energyWh, infos);
    }

    public static double getVoltage() {
        return VOLTAGE;
    }
}
