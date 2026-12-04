import ru.recoin.common.navigation.control.SmoothTurn;
import ru.recoin.common.util.warden.WardenArea;
import ru.recoin.common.util.warden.WardenText;

public final class WardenChecks {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        check(WardenText.duration("§bОткроется через §f01:23") == 83000L, "colored clock");
        check(WardenText.duration("1:02:03") == 3723000L, "hours");
        check(WardenText.duration("02.15") == 135000L, "dot clock");
        check(WardenText.duration("§b01 ： §f23") == 83000L, "spaced full-width clock");
        check(WardenText.duration("2 мин 15 сек") == 135000L, "Russian units");
        check(WardenText.duration("1 hour 2 minutes 3 seconds") == 3723000L, "English units");
        check(WardenText.duration("§aГотов") == -1L, "no cooldown");
        check(WardenText.duration("15 слотов") == -1L, "item count is not a timer");
        check(WardenText.duration("00:00") == 0L, "expired cooldown");
        check(WardenText.duration("00:75") == -1L, "invalid clock");
        check(WardenText.duration("99999999999999999999 сек") == -1L, "overflow");
        check(WardenText.combatActive("§cКТ: 15 сек"), "Russian combat tag");
        check(WardenText.combatActive("PVP: 00:14"), "PvP clock");
        check(WardenText.combatActive("Режим боя: 12 секунд"), "combat mode");
        check(!WardenText.combatActive("Телепортация через 5 сек"), "teleport is not combat");
        check(!WardenText.combatActive("До появления Вардена 01:20"), "event is not combat");
        check(!WardenText.combatActive("PVP: 00:00"), "zero combat timer");
        check(!WardenText.combatActive("Вы не в бою"), "inactive combat");
        check(!WardenText.combatActive("КТ закончился"), "ended combat");
        check(!WardenText.combatActive("Эффекты: 00:15"), "word containing tag letters");

        check(WardenArea.containsChest(-2070, -60, -2076), "minimum Delta boundary");
        check(WardenArea.containsChest(-1921, -35, -1929), "maximum Delta boundary");
        check(!WardenArea.containsChest(-2071, -50, -2000), "outside city");
        check(!WardenArea.containsChest(-2000, 64, -2000), "surface chest");
        check(WardenArea.containsPatrol(WardenArea.CENTER_X, WardenArea.CENTER_Z), "patrol includes center");
        check(WardenArea.containsPatrol(WardenArea.CENTER_X + 32, WardenArea.CENTER_Z - 32), "patrol includes surroundings");
        check(!WardenArea.containsPatrol(WardenArea.MIN_X, WardenArea.MIN_Z), "no patrol to northwest city wall");
        check(!WardenArea.containsPatrol(WardenArea.MAX_X, WardenArea.MAX_Z), "no patrol to southeast city wall");
        for (int x = WardenArea.MIN_X; x <= WardenArea.MAX_X; x++) {
            for (int z = WardenArea.MIN_Z; z <= WardenArea.MAX_Z; z++) {
                int patrolX = WardenArea.clampPatrolX(x);
                int patrolZ = WardenArea.clampPatrolZ(z);
                check(WardenArea.containsPatrol(patrolX, patrolZ), "waiting orbit stays in central zone");
                check(patrolX > WardenArea.MIN_X + 20 && patrolX < WardenArea.MAX_X - 20
                        && patrolZ > WardenArea.MIN_Z + 20 && patrolZ < WardenArea.MAX_Z - 20, "waiting orbit avoids city walls");
            }
        }

        for (float target : new float[]{180F, -180F, 90F, -45F, 0.25F}) {
            float position = 0F;
            float velocity = 0F;
            for (int i = 0; i < 240; i++) {
                float step = SmoothTurn.step(target - position, velocity, 12F, 2.4F);
                check(Float.isFinite(step) && Math.abs(step) <= 12.001F, "bounded turn speed");
                check(Math.abs(step - velocity) <= 2.401F, "bounded turn acceleration");
                position += step;
                velocity = step;
            }
            check(Math.abs(target - position) < 0.01F, "turn converges");
        }
        float velocity = 12F;
        for (int i = 0; i < 20; i++) {
            float step = SmoothTurn.step(-90F, velocity, 12F, 2.4F);
            check(Math.abs(step - velocity) <= 2.401F, "smooth target reversal");
            velocity = step;
        }
        check(velocity < 0F, "turn reverses");
        System.out.println("Warden checks passed: " + checks);
    }
}
