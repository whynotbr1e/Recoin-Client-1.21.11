package ru.recoin.implement.features.modules.render;

import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.events.render.DrawEvent;

public final class LowHP extends Module {
    private static final int RED = 0xFFC52039;

    private final ValueSetting threshold = new ValueSetting("Порог здоровья (%)", "При каком здоровье появляется виньетка")
            .range(10, 70).step(5).setValue(35);
    private final ValueSetting intensity = new ValueSetting("Интенсивность виньетки (%)", "Яркость красной виньетки")
            .range(20, 100).step(5).setValue(70);
    private final BooleanSetting heartbeat = new BooleanSetting("Пульсация", "Виньетка пульсирует при низком здоровье").setValue(true);
    private final BooleanSetting hurtFlash = new BooleanSetting("Вспышка при уроне", "Короткая подсветка краёв экрана при потере здоровья").setValue(true);

    private long lastFrame;
    private int playerId;
    private float previousHealth;
    private float warning;
    private float flash;
    private float phase;

    public LowHP() {
        super("LowHP", "Low HP", ModuleCategory.RENDER);
        setup(threshold, intensity, heartbeat, hurtFlash);
    }

    @Override
    public void activate() {
        lastFrame = 0L;
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        var player = mc.player;
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator() || mc.options.hudHidden) {
            lastFrame = 0L;
            return;
        }

        long now = System.nanoTime();
        float health = player.getHealth();
        if (lastFrame == 0L || playerId != player.getId() || now - lastFrame > 500_000_000L) {
            playerId = player.getId();
            previousHealth = health;
            warning = 0.0F;
            flash = 0.0F;
            phase = 0.0F;
            lastFrame = now;
        }
        float elapsed = Math.min(0.05F, (now - lastFrame) * 1e-9F);
        lastFrame = now;
        float limit = Math.max(1.0F, player.getMaxHealth()) * threshold.getValue() / 100.0F;
        float deficit = Math.clamp(1.0F - (health + player.getAbsorptionAmount()) / limit, 0.0F, 1.0F);
        warning += (deficit - warning) * (1.0F - (float) Math.exp(-elapsed * (deficit > warning ? 7.0F : 3.0F)));
        flash = Math.max(0.0F, flash - elapsed * 3.2F);
        if (hurtFlash.isValue() && health < previousHealth - 0.01F) flash = 1.0F;
        previousHealth = health;

        phase = (phase + elapsed / (1.15F - warning * 0.60F)) % 1.0F;
        float pulse = heartbeat.isValue() ? 0.64F + 0.36F * Math.max(beat(phase), 0.65F * beat(phase - 0.19F)) : 1.0F;
        float alpha = (warning * pulse + (hurtFlash.isValue() ? flash * 0.5F : 0.0F)) * intensity.getValue() / 100.0F;
        if (alpha <= 0.008F) return;

        var context = event.getDrawContext();
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        float width = context.getScaledWindowWidth();
        float height = context.getScaledWindowHeight();
        float inset = Math.min(width, height) * (0.18F + 0.10F * warning);
        int edge = ColorUtil.replAlpha(RED, Math.min(0.85F, alpha));
        int clear = RED & 0x00FFFFFF;
        gradient(matrix, 0, 0, width, inset, edge, clear, edge, clear);
        gradient(matrix, 0, height - inset, width, inset, clear, edge, clear, edge);
        gradient(matrix, 0, 0, inset, height, edge, edge, clear, clear);
        gradient(matrix, width - inset, 0, inset, height, clear, clear, edge, edge);
    }

    private static float beat(float phase) {
        return Math.max(0.0F, 1.0F - Math.abs(phase - 0.06F) / 0.09F);
    }

    private static void gradient(MatrixStack matrix, float x, float y, float width, float height, int tl, int bl, int tr, int br) {
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height).color(tl, bl, tr, br).build());
    }
}
