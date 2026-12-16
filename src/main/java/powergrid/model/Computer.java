package powergrid.model;

import java.util.LinkedHashMap;
import java.util.Map;

/*Компьютер с источником бесперебойного питания (ИБП).
 * При наличии напряжения компьютер работает от сети, а батарея заряжается;
 * при отсутствии - компьютер работает от батареи, пока она не разрядится.
 */
class Computer extends PowerConsumer {

    static final double BATTERY_CAPACITY = 50;
    static final double CHARGE_POWER = 30;     // мощность заряда батареи из сети

    private double charge = BATTERY_CAPACITY;
    private boolean onBattery = false;

    Computer(int id, String name, double power, SimEnvironment env) {
        super(id, name, power, env);
    }

    @Override
    protected void step(double dt) {
        boolean nowOnBattery = on && !voltage;
        if (nowOnBattery && !onBattery) {
            raise(GridEvent.Type.UPS_ON_BATTERY, getName() + ": питание пропало, работа от батареи");
        }
        if (!nowOnBattery && onBattery && on && voltage) {
            raise(GridEvent.Type.UPS_MAINS_RESTORED, getName() + ": питание восстановлено");
        }
        onBattery = nowOnBattery;

        if (voltage) {
            //электричество есть - аккумулятор заряжается
            charge = Math.min(BATTERY_CAPACITY, charge + CHARGE_POWER * dt / 3600.0);
        } else if (on) {
            //аккумулятор разряжается
            charge -= ratedPower * dt / 3600.0;
            if (charge <= 0) {
                charge = 0;
                on = false;
                onBattery = false;
                raise(GridEvent.Type.UPS_EMPTY, getName() + ": батарея разряжена, компьютер выключен");
            }
        }
    }

    @Override
    public double getGridPower() {
        if (!voltage) {
            return 0;
        }
        double p = on ? ratedPower : 0;
        // если аккумулятор заряжен не полностью, добавляется мощность зарядки-30Вт (потребление из сети)
        if (charge < BATTERY_CAPACITY) {
            p += CHARGE_POWER;
        }
        return p;
    }

    @Override
    protected Map<String, Double> getParams() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("заряд ИБП, %", 100.0 * charge / BATTERY_CAPACITY);
        return m;
    }
}
