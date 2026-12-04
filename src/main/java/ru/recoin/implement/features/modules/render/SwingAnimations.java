package ru.recoin.implement.features.modules.render;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.item.HandAnimationEvent;
import ru.recoin.implement.events.item.SwingDurationEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.render.swing.SwingPresets;

import java.util.List;
import java.util.Set;

public class SwingAnimations extends Module {
    private static final Set<String> NUR_MODES = Set.of("Мод 1", "Мод 2", "Мод 3", "Мод 4", "Мод 5");
    private static final List<String> MODES = java.util.stream.IntStream.rangeClosed(0, 36)
            .mapToObj(index -> index == 0 ? "Обычный" : "Мод " + index).toList();

    private final SelectSetting mode = new SelectSetting("Свинги", "Анимация удара")
            .value(MODES.toArray(String[]::new))
            .selected("Обычный");
    private final ValueSetting presetStrength = new ValueSetting("Сила взмаха", "Множитель углов анимации")
            .setValue(1.0F).range(0.5F, 3.0F).step(0.05F).visible(() -> isImported() && !isSecondSet());
    private final ValueSetting presetDuration = new ValueSetting("Длительность взмаха", "Длительность взмаха в тиках")
            .setValue(5.0F).range(1.0F, 10.0F).step(1.0F).visible(() -> isImported() && !isSecondSet());
    private final ValueSetting secondStrength = new ValueSetting("Сила анимации", "Сила взмаха второго набора")
            .setValue(5.0F).range(1.0F, 10.0F).step(0.05F).visible(this::isSecondSet);
    private final ValueSetting secondSpeed = new ValueSetting("Скорость анимации", "Скорость взмаха второго набора")
            .setValue(8.0F).range(3.0F, 10.0F).step(1.0F).visible(this::isSecondSet);
    private final ValueSetting secondSize = new ValueSetting("Размер анимации", "Масштаб предмета внутри анимации")
            .setValue(1.0F).range(0.5F, 1.5F).step(0.05F).visible(this::isSecondSet);
    private final ValueSetting nurSwingSpeed = new ValueSetting("Скорость удара", "Скорость удара")
            .setValue(6.0F).range(3.0F, 10.0F).step(1.0F).visible(this::isNur);
    private final BooleanSetting nurOnlyWithAura = new BooleanSetting("Только с аурой", "Только с аурой")
            .setValue(false).visible(this::isNur);
    private final ValueSetting tilt = new ValueSetting("Сила наклона", "Сила наклона")
            .setValue(6.0F).range(1.0F, 10.0F).step(1.0F).visible(() -> !isDefault() && !isImported());
    private final ValueSetting smoothness = new ValueSetting("Плавность взмаха", "Плавность взмаха")
            .setValue(1.0F).range(1.0F, 4.0F).step(1.0F).visible(this::isCustom);
    private final BooleanSetting changeSpeed = new BooleanSetting("Менять скорость свинга", "Менять скорость свинга")
            .setValue(false).visible(() -> !isNur() && !isImported());
    private final SelectSetting speedMode = new SelectSetting("Режим скорости", "Режим скорости")
            .value("Динамический", "Статичный").selected("Динамический")
            .visible(() -> changeSpeed.isValue() && !isNur() && !isImported());
    private final ValueSetting speed = new ValueSetting("Скорость", "Скорость свинга")
            .setValue(10.0F).range(1.0F, 20.0F).step(1.0F).visible(() -> changeSpeed.isValue() && !isNur() && !isImported());
    private final SelectSetting work = new SelectSetting("Работать", "Когда работает анимация")
            .value("С аурой", "При взмахе", "Всегда").selected("Всегда").visible(() -> isCustom() || isImported());
    private final BooleanSetting customize = new BooleanSetting("Кастомизация", "Кастомизация")
            .setValue(false).visible(this::isCustom);
    private final ValueSetting rotateX = new ValueSetting("Разворот по X", "Разворот по X")
            .setValue(0.0F).range(-180.0F, 180.0F).step(1.0F).visible(() -> customize.isValue() && isCustom());
    private final ValueSetting rotateY = new ValueSetting("Разворот по Y", "Разворот по Y")
            .setValue(0.0F).range(-180.0F, 180.0F).step(1.0F).visible(() -> customize.isValue() && isCustom());
    private final ValueSetting rotateZ = new ValueSetting("Разворот по Z", "Разворот по Z")
            .setValue(0.0F).range(-180.0F, 180.0F).step(1.0F).visible(() -> customize.isValue() && isCustom());

    private boolean idle = true;

    public SwingAnimations() {
        super("SwingAnimations", "Swing Animations", ModuleCategory.RENDER);
        setup(mode, nurSwingSpeed, nurOnlyWithAura, tilt, smoothness,
                changeSpeed, speedMode, speed, work, customize, rotateX, rotateY, rotateZ,
                presetStrength, presetDuration, secondStrength, secondSpeed, secondSize);
    }

    public static SwingAnimations getInstance() {
        return Instance.get(SwingAnimations.class);
    }

    private boolean isNur() {
        return NUR_MODES.contains(mode.getSelected());
    }

    private boolean isDefault() {
        return mode.isSelected("Обычный");
    }

    private boolean isCustom() {
        return !isDefault() && !isNur() && !isImported();
    }

    private int importedPreset() {
        return MODES.indexOf(mode.getSelected()) - 12;
    }

    private boolean isImported() {
        return importedPreset() >= 0;
    }

    private boolean isSecondSet() {
        return importedPreset() >= 13;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        idle = computeIdle();
    }

    private boolean computeIdle() {
        if (isDefault()) return false;
        if (isNur()) return !isState() || nurOnlyWithAura.isValue() && auraTarget() == null;
        if (work.isSelected("Всегда")) return false;
        if (!isState()) return true;
        if (!work.isSelected("При взмахе")) return work.isSelected("С аурой") && auraTarget() == null;
        return mc.player == null || !mc.player.handSwinging;
    }

    private Object auraTarget() {
        Aura aura = Aura.getInstance();
        return aura == null || !aura.isState() ? null : aura.getTarget();
    }

    @EventHandler
    public void onSwingDuration(SwingDurationEvent event) {
        if (HoldMyItems.enabled()) return;
        ClientPlayerEntity player = mc.player;
        if (player == null) return;
        if (isImported()) {
            if (idle) return;
            event.setTicks(isSecondSet() ? 25 - secondSpeed.getInt() * 2 : presetDuration.getInt());
            event.cancel();
            return;
        }
        if (isNur()) {
            event.setTicks(nurDuration(player));
            event.cancel();
            return;
        }
        if (idle) return;
        int base = weaponDuration(player);
        if (!changeSpeed.isValue()) {
            event.setTicks(base);
        } else {
            int fixed = Math.max(1, Math.round(21.0F - speed.getInt()));
            event.setTicks(speedMode.isSelected("Статичный") ? fixed : Math.min(fixed, base));
        }
        event.cancel();
    }

    private int nurDuration(ClientPlayerEntity player) {
        int ticks = nurSwingSpeed.getInt();
        if (StatusEffectUtil.hasHaste(player)) return ticks - (1 + StatusEffectUtil.getHasteAmplifier(player));
        StatusEffectInstance fatigue = player.getStatusEffect(StatusEffects.MINING_FATIGUE);
        return fatigue == null ? ticks : ticks + (1 + fatigue.getAmplifier()) * 2;
    }

    private static int weaponDuration(ClientPlayerEntity player) {
        float delay = player.getAttackCooldownProgressPerTick();
        if (!Float.isFinite(delay) || delay <= 0.0F) return 20;
        int whole = (int) delay;
        return Math.max(1, delay < whole ? whole - 1 : whole);
    }

    @EventHandler
    public void onHandAnimation(HandAnimationEvent event) {
        if (!isState() || mc.player == null || idle) return;
        MatrixStack matrices = event.getMatrices();
        float progress = event.getSwingProgress();
        int armSign = event.getArmSign();
        Arm arm = armSign > 0 ? Arm.RIGHT : Arm.LEFT;
        event.cancel();
        if (isDefault()) {
            vanillaSwing(matrices, progress, armSign, arm);
            return;
        }
        if (isImported() && event.getHand() == Hand.MAIN_HAND) {
            matrices.translate(-0.56F * armSign, 0.52F + event.getEquipProgress() * 0.6F, 0.72F);
            SwingPresets.apply(matrices, importedPreset(), MathHelper.clamp(progress, 0.0F, 1.0F),
                    event.getEquipProgress(), arm, isSecondSet() ? secondStrength.getValue() : presetStrength.getValue(),
                    secondSize.getValue());
            return;
        }
        matrices.translate(0.0F, event.getEquipProgress() * 0.6F, 0.0F);
        if (event.getHand() != Hand.MAIN_HAND) {
            applySwingOffset(matrices, arm, progress);
            return;
        }
        if (arm == Arm.LEFT) matrices.scale(-1.0F, 1.0F, 1.0F);
        transform(matrices, MathHelper.clamp(progress, 0.0F, 1.0F));
        if (arm == Arm.LEFT) matrices.scale(-1.0F, 1.0F, 1.0F);
    }

    private static void vanillaSwing(MatrixStack matrices, float progress, int armSign, Arm arm) {
        float x = -0.4F * MathHelper.sin(MathHelper.sqrt(progress) * (float) Math.PI);
        float y = 0.2F * MathHelper.sin(MathHelper.sqrt(progress) * (float) (Math.PI * 2));
        float z = -0.2F * MathHelper.sin(progress * (float) Math.PI);
        matrices.translate(armSign * x, y, z);
        applySwingOffset(matrices, arm, progress);
    }

    private static void applySwingOffset(MatrixStack matrices, Arm arm, float progress) {
        int i = arm == Arm.RIGHT ? 1 : -1;
        float f = MathHelper.sin(progress * progress * (float) Math.PI);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (45.0F + f * -20.0F)));
        float g = MathHelper.sin(MathHelper.sqrt(progress) * (float) Math.PI);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * g * -20.0F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(g * -80.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * -45.0F));
    }

    private void transform(MatrixStack m, float progress) {
        if (isNur()) {
            nurTransform(m, progress);
            return;
        }
        float p = smooth(progress);
        float sinP = (float) Math.sin(p * Math.PI);
        float sinSqrt = (float) Math.sin(MathHelper.sqrt(p) * Math.PI);
        float sinSq = (float) Math.sin(p * p * Math.PI);
        float half = sinP * 0.5F;
        float power = tilt.getInt() / 6.0F;
        if (customize.isValue()) {
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rotateX.getInt()));
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotateY.getInt()));
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotateZ.getInt()));
        }
        switch (mode.getSelected()) {
            case "Мод 6" -> {
                m.translate(0.0F, sinSqrt * -0.52F * power, 0.0F);
            }
            case "Мод 7" -> {
                m.translate(0.0F, 0.1F, -0.1F);
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-50.0F));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(75.0F + sinP * 10.0F * tilt.getInt()));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(50.0F + sinP * 10.0F * tilt.getInt()));
            }
            case "Мод 8" -> {
                baseTilt(m, sinSqrt, sinSq, power);
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sinSqrt * sinSq * -120.0F * power));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F));
            }
            case "Мод 9" -> {
                m.translate(0.0F, 0.2F, 0.0F);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(76.0F));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sinSqrt * -5.0F * power));
                m.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(sinSqrt * -100.0F * power));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sinSqrt * -155.0F * power));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-100.0F));
            }
            case "Мод 10" -> {
                m.translate(0.0F, 0.2F, 0.0F);
                m.translate(-half * half * sinSq * power, 0.0F, 0.0F);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(61.0F));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sinSqrt * power));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sinSqrt * sinSq * -5.0F * power));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sinSqrt * sinSq * -30.0F * power));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(half * -60.0F * power));
            }
            case "Мод 11" -> {
                m.translate(0.0F, 0.2F, 0.0F);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30.0F));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sinSqrt * 75.0F * power));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sinSqrt * -45.0F * power));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30.0F));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(35.0F));
            }
            default -> {
            }
        }
    }

    private static void baseTilt(MatrixStack m, float sinSqrt, float sinSq, float power) {
        m.translate(0.0F, 0.2F, 0.0F);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(60.0F));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60.0F));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sinSqrt * sinSq * -5.0F * power));
    }

    private float smooth(float progress) {
        int level = MathHelper.clamp(2 + smoothness.getInt(), 3, 6);
        if (level == 3) return progress;
        float amount = (level - 3.0F) / 3.0F;
        float eased = 0.5F - MathHelper.cos(progress * (float) Math.PI) * 0.5F;
        return MathHelper.clamp(MathHelper.lerp(amount, progress, eased), 0.0F, 1.0F);
    }

    private void nurTransform(MatrixStack m, float progress) {
        m.translate(-0.56F, 0.52F, 0.72F);
        float strength = tilt.getInt() * 10.0F;
        float wave = MathHelper.sin(progress * (float) Math.PI);
        switch (mode.getSelected()) {
            case "Мод 1" -> {
                m.translate(0.1, 0.0, -0.2);
                m.translate(0.5, -0.4, -0.82);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60.0F));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F - strength * wave));
            }
            case "Мод 2" -> {
                m.translate(0.56F, -0.52F, -0.72F);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45.0F + MathHelper.sin(progress * progress * (float) Math.PI) / 4.0F * -20.0F));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(MathHelper.sqrt(progress) * (float) Math.PI) * -20.0F));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(wave * -strength));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-45.0F));
            }
            case "Мод 3" -> {
                nurBase(m);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-wave * strength + 30.0F));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90.0F));
            }
            case "Мод 4" -> {
                nurBase(m);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-wave * strength));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90.0F));
            }
            case "Мод 5" -> {
                float swing = strength / 10.0F / 10.0F * 40.0F;
                m.translate(0.3, 0.0, -0.3);
                m.translate(0.6, -0.6, -0.9);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45.0F));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(wave * -(swing / 2.0F)));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(wave * -(swing / 2.0F)));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(wave * -swing));
                m.translate(-0.5, 0.2F, 0.0);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30.0F));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F));
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(60.0F));
            }
            default -> {
            }
        }
    }

    private static void nurBase(MatrixStack m) {
        m.translate(0.1, 0.0, -0.2);
        m.translate(0.5, -0.4, -0.82);
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-120.0F));
    }
}
