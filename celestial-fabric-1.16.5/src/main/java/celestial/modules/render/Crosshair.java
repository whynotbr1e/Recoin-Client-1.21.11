package celestial.modules.render;

import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.render.Render2D;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.EntityHitResult;

public final class Crosshair extends Module {
    public final Setting.Color color = add(new Setting.Color("Цвет прицела", 0xFFFFFFFF));
    public final Setting.Bool entityHighlight = add(new Setting.Bool("Подсветка энтити", true));
    public final Setting.Color highlightColor = add(new Setting.Color("Цвет подсветки", 0xFFFF5F6D));
    public final Setting.Number length = add(new Setting.Number("Длина", 5.0, 2.0, 12.0, 0.5));
    public final Setting.Number gap = add(new Setting.Number("Отступ", 3.0, 1.0, 8.0, 0.5));

    public Crosshair() {
        super("Crosshair", "Позволяет кастомизировать ваш прицел", Category.RENDER);
    }

    public boolean renderCustomCrosshair(MatrixStack matrices) {
        if (!isEnabled() || mc.player == null) return false;
        int cx = mc.getWindow().getScaledWidth() / 2;
        int cy = mc.getWindow().getScaledHeight() / 2;
        boolean onEntity = entityHighlight.is() && mc.crosshairTarget instanceof EntityHitResult;
        int col = onEntity ? highlightColor.get() : color.get();
        float g = gap.getFloat() + (1f - mc.player.getAttackCooldownProgress(0.5f)) * 4f;
        float len = length.getFloat();

        Render2D.rect(matrices, cx - 0.5f, cy - 0.5f, 1, 1, col);
        Render2D.rect(matrices, cx - g - len, cy - 0.5f, len, 1, col);
        Render2D.rect(matrices, cx + g, cy - 0.5f, len, 1, col);
        Render2D.rect(matrices, cx - 0.5f, cy - g - len, 1, len, col);
        Render2D.rect(matrices, cx - 0.5f, cy + g, 1, len, col);
        return true;
    }
}
