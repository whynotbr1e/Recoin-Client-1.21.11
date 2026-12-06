package celestial.modules.render;

import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;

public final class TimeChanger extends Module {
    public final Setting.Mode mode = add(new Setting.Mode("Режим", "Закат", "День", "Закат", "Ночь", "Полночь", "Своё"));
    public final Setting.Number customTime = add(new Setting.Number("Время", 13000, 0, 24000, 250));

    public TimeChanger() {
        super("Time Changer", "Изменяет время суток", Category.RENDER);
    }

    @Override
    public String getSuffix() {
        return mode.get();
    }

    public long getTimeOverride() {
        if (!isEnabled()) return -1L;
        switch (mode.get()) {
            case "День": return 6000L;
            case "Закат": return 12500L;
            case "Ночь": return 15500L;
            case "Полночь": return 18000L;
            default: return customTime.getInt();
        }
    }
}
