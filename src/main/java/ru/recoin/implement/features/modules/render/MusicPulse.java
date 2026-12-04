package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.audio.SystemAudioCapture;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.DrawEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MusicPulse extends Module {
    static final float ATTACK_SPEED = 40.0F;
    static final float MAX_TINT = 0.55F;
    static final float MAX_AURORA_BOOST = 1.5F;
    static final float FRAME_ALPHA = 0.5F;
    static final float FRAME_SIZE = 0.09F;
    static final int FRAME_STRIPS = 10;
    static final long TINT_TIMEOUT_NANOS = 250_000_000L;
    @NonFinal static volatile float tintAmount;
    @NonFinal static volatile long tintUpdatedAt;

    public static MusicPulse getInstance() {
        return Instance.get(MusicPulse.class);
    }

    MultiSelectSetting effects = new MultiSelectSetting("Эффекты", "Что качается под бас")
            .value("Цвет темы", "Камера", "Сияние", "Рамка").selected("Цвет темы", "Камера", "Сияние", "Рамка");
    ValueSetting strength = new ValueSetting("Сила", "Общая сила пульсации")
            .setValue(1.0F).range(0.2F, 2.0F).step(0.05F);
    ValueSetting decay = new ValueSetting("Затухание", "Как быстро гаснет каждый удар")
            .setValue(6.0F).range(2.0F, 14.0F).step(0.5F);
    ValueSetting fovKick = new ValueSetting("Толчок камеры", "На сколько градусов расширяется обзор на ударе")
            .setValue(2.0F).range(0.5F, 8.0F).step(0.1F).visible(() -> effects.isSelected("Камера"));
    SystemAudioCapture capture = new SystemAudioCapture(this::isState);
    @NonFinal float pulse;
    @NonFinal long lastUpdate;

    public MusicPulse() {
        super("MusicPulse", "Music Pulse", ModuleCategory.RENDER);
        setup(effects, strength, decay, fovKick);
    }

    @Override
    public void activate() {
        capture.start();
        pulse = 0.0F;
        lastUpdate = 0L;
    }

    @Override
    public void deactivate() {
        pulse = 0.0F;
        tintAmount = 0.0F;
    }

    @EventHandler
    public void onTick(TickEvent e) {
        capture.start();
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        float value = update();
        tintAmount = effects.isSelected("Цвет темы") ? Math.min(1.0F, value) * MAX_TINT : 0.0F;
        tintUpdatedAt = System.nanoTime();
        if (effects.isSelected("Рамка") && value > 0.01F) drawFrame(e.getDrawContext(), value);
    }

    private float update() {
        long now = System.nanoTime();
        float dt = lastUpdate == 0L ? 0.0F : Math.min(0.1F, (now - lastUpdate) / 1.0E9F);
        lastUpdate = now;
        float level = capture.level() * strength.getValue();
        if (level > pulse) {
            pulse += (level - pulse) * (1.0F - (float) Math.exp(-ATTACK_SPEED * dt));
        } else {
            pulse *= (float) Math.exp(-decay.getValue() * dt);
        }
        return pulse;
    }

    private void drawFrame(DrawContext context, float value) {
        int width = mc.getWindow().getScaledWidth();
        int height = mc.getWindow().getScaledHeight();
        int color = ColorUtil.getClientColor();
        int strip = Math.max(1, Math.round(Math.min(width, height) * FRAME_SIZE / FRAME_STRIPS));
        for (int i = 0; i < FRAME_STRIPS; i++) {
            float falloff = 1.0F - (float) i / FRAME_STRIPS;
            int shade = ColorUtil.multAlpha(color, Math.min(1.0F, value) * FRAME_ALPHA * falloff * falloff);
            int inner = i * strip;
            int outer = inner + strip;
            context.fill(0, inner, width, outer, shade);
            context.fill(0, height - outer, width, height - inner, shade);
            context.fill(inner, outer, outer, height - outer, shade);
            context.fill(width - outer, outer, width - inner, height - outer, shade);
        }
    }

    public static float fovOffset() {
        MusicPulse module = getInstance();
        if (module == null || !module.isState() || !module.effects.isSelected("Камера")) return 0.0F;
        return Math.min(1.5F, module.update()) * module.fovKick.getValue();
    }

    public static float auroraBoost() {
        MusicPulse module = getInstance();
        if (module == null || !module.isState() || !module.effects.isSelected("Сияние")) return 1.0F;
        return 1.0F + Math.min(1.5F, module.update()) * MAX_AURORA_BOOST;
    }

    public static int tint(int color) {
        float amount = tintAmount;
        if (amount <= 0.0F || System.nanoTime() - tintUpdatedAt > TINT_TIMEOUT_NANOS) return color;
        int alpha = color & 0xFF000000;
        int red = (color >> 16) & 255;
        int green = (color >> 8) & 255;
        int blue = color & 255;
        red += Math.round((255 - red) * amount);
        green += Math.round((255 - green) * amount);
        blue += Math.round((255 - blue) * amount);
        return alpha | (red << 16) | (green << 8) | blue;
    }
}
