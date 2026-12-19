package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.AimAssist;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.CrystalAura;
import ru.recoin.implement.features.modules.render.esp.BloomTargetESP;
import ru.recoin.implement.features.modules.render.esp.CrystalTargetESP;
import ru.recoin.implement.features.modules.render.esp.CustomTargetESP;
import ru.recoin.implement.features.modules.render.esp.GlowGhostTargetESP;
import ru.recoin.implement.features.modules.render.esp.OrbitGhostTargetESP;
import ru.recoin.implement.features.modules.render.esp.GarlandTargetESP;
import ru.recoin.implement.features.modules.render.esp.SakuraTargetESP;
import ru.recoin.implement.features.modules.render.esp.ButterflyTargetESP;
import ru.recoin.implement.features.modules.render.esp.CardsTargetESP;
import ru.recoin.implement.features.modules.render.esp.ChainsTargetESP;
import ru.recoin.implement.features.modules.render.esp.DragonTargetESP;
import ru.recoin.implement.features.modules.render.esp.FireflyTargetESP;
import ru.recoin.implement.features.modules.render.esp.HourglassTargetESP;
import ru.recoin.implement.features.modules.render.esp.SnowflakeTargetESP;
import ru.recoin.implement.features.modules.render.esp.SoulFlameTargetESP;
import ru.recoin.implement.features.modules.render.esp.TargetFx;
import ru.recoin.implement.features.modules.render.esp.ThreadsTargetESP;
import ru.recoin.implement.features.modules.render.esp.WaterTargetESP;

import java.util.LinkedHashMap;
import java.util.Map;
import ru.recoin.implement.features.modules.render.esp.LightningTargetESP;
import ru.recoin.implement.features.modules.render.esp.SwordTargetESP;

public class TargetESP extends Module {
    private static final String CUSTOM_MODE = "Кастом";

    public static TargetESP getInstance() {
        return Instance.get(TargetESP.class);
    }

    private final SelectSetting mode = new SelectSetting("Mode", "Selects the target esp style")
            .value("Ghosts", "Cube", "Crystals", "Circle", "Black Flash", "Bloom", "Swords", "Молнии", "Skull", "Гирлянда", "Сакура", "Розы", "Бабочки", "Светлячки", "Снежинки", "Пламя", "Вода", "Карты", "Цепи", "Нити", "Дракон", "Скан", "Песочные часы", CUSTOM_MODE)
            .selected("Ghosts");

    private final SelectSetting ghostType = new SelectSetting("Ghost Type", "Selects the ghost style")
            .value("Вид 1", "Вид 2", "Вид 3", "Вид 4", "Вид 5", "Вид 6", "Вид 7")
            .selected("Вид 1")
            .visible(() -> mode.isSelected("Ghosts"));

    private final BooleanSetting hitEffect = new BooleanSetting("Эффект при ударе", "Краснеет или реагирует при получении целью урона")
            .setValue(true);

    private final BooleanSetting redGhosts = new BooleanSetting("Red Ghosts", "Makes ghosts red")
            .setValue(false)
            .visible(() -> mode.isSelected("Ghosts"));

    private final ValueSetting ghostSpeed = new ValueSetting("Ghost Speed", "Speed of ghost flying around the target")
            .setValue(1.0F)
            .range(0.5F, 2.0F)
            .visible(() -> mode.isSelected("Ghosts"));

    private final ValueSetting bloomParticleCount = new ValueSetting("Bloom Particle Count", "Количество частиц вокруг цели")
            .range(1, BloomTargetESP.MAX_PARTICLES)
            .setValue(36)
            .visible(() -> mode.isSelected("Bloom") || mode.isSelected("Блум"));

    private final ValueSetting ghostRadius = new ValueSetting("Ghost Radius", "Множитель радиуса орбиты призраков")
            .setValue(1.0F).range(0.5F, 4.0F).step(0.05F).visible(this::isOrbitGhost);
    private final ValueSetting ghostSize = new ValueSetting("Ghost Size", "Множитель размера светящихся шаров")
            .setValue(1.0F).range(0.5F, 3.0F).step(0.05F).visible(this::isOrbitGhost);
    private final ValueSetting ghostSwingSpeed = new ValueSetting("Скорость качания", "Скорость движения душ вверх и вниз")
            .setValue(1.0F).range(0.1F, 5.0F).step(0.1F)
            .visible(() -> isOrbitGhost() && (ghostType.isSelected("Вид 5") || ghostType.isSelected("Вид 6")));
    private final BooleanSetting ghostWorldTrails = new BooleanSetting("Плавающий хвост", "Хвост остаётся в мире при движении цели")
            .setValue(true).visible(() -> isOrbitGhost() && !ghostType.isSelected("Вид 7"));

    private final CustomTargetESP customTargetESP;
    private final TextSetting customImage = new TextSetting("Путь к фотографии", "Локальный файл PNG или JPEG")
            .setText("").setMax(4096).visible(this::isCustom);
    private final SelectSetting customAxis = new SelectSetting("Ось вращения", "Вращение фотографии вокруг её центра")
            .value("Выкл", "X", "Y", "Z").selected("Z").visible(this::isCustom);
    private final ValueSetting customSpeed = new ValueSetting("Скорость вращения", "Обороты в секунду")
            .setValue(0.5F).range(0.1F, 4.0F).step(0.1F)
            .visible(() -> isCustom() && !customAxis.isSelected("Выкл"));
    private final BooleanSetting customRemoveBackground = new BooleanSetting("Удалять фон", "Удаляет однотонный фон по цвету углов изображения")
            .setValue(false).visible(this::isCustom);
    private final ValueSetting customGlow = new ValueSetting("Свечение", "Интенсивность свечения вокруг силуэта")
            .setValue(0.5F).range(0.0F, 1.0F).step(0.05F).visible(this::isCustom);

    private final Animation animation = new DecelerateAnimation().setMs(400).setValue(1);
    private final LightningTargetESP lightningTargetESP = new LightningTargetESP();
    private final BloomTargetESP bloomTargetESP = new BloomTargetESP();
    private final SwordTargetESP swordTargetESP = new SwordTargetESP();
    private final CrystalTargetESP crystalTargetESP = new CrystalTargetESP();
    private final GlowGhostTargetESP glowGhostTargetESP = new GlowGhostTargetESP();
    private final OrbitGhostTargetESP orbitGhostTargetESP = new OrbitGhostTargetESP();
    private final GarlandTargetESP garlandTargetESP = new GarlandTargetESP();
    private final SakuraTargetESP sakuraTargetESP = SakuraTargetESP.sakura();
    private final SakuraTargetESP roseTargetESP = SakuraTargetESP.roses();
    private final TargetFx[] registeredEffects;
    private final Map<String, TargetFx> effects = new LinkedHashMap<>();

    {
        effects.put("Бабочки", new ButterflyTargetESP());
        effects.put("Светлячки", new FireflyTargetESP());
        effects.put("Снежинки", new SnowflakeTargetESP());
        effects.put("Пламя", new SoulFlameTargetESP());
        effects.put("Вода", new WaterTargetESP());
        effects.put("Карты", new CardsTargetESP());
        effects.put("Цепи", new ChainsTargetESP());
        effects.put("Нити", new ThreadsTargetESP());
        effects.put("Дракон", new DragonTargetESP());
        effects.put("Песочные часы", new HourglassTargetESP());
    }
    private LivingEntity lastTarget;
    private float hitAnim;
    private long lastRenderTime = System.currentTimeMillis();
    private final MatrixStack pendingMatrices = new MatrixStack();
    private WorldRenderEvent pendingRender;
    private ClientWorld pendingWorld;
    private GpuBufferSlice pendingProjection;
    private ProjectionType pendingProjectionType;
    private final Matrix4f pendingModelView = new Matrix4f();

    public TargetESP() {
        this(new CustomTargetESP());
    }

    private TargetESP(CustomTargetESP customTargetESP) {
        super("TargetESP", "Target ESP", ModuleCategory.RENDER);
        this.customTargetESP = customTargetESP;
        effects.put(CUSTOM_MODE, customTargetESP);
        registeredEffects = effects.values().toArray(TargetFx[]::new);
        ButtonSetting chooseCustomImage = new ButtonSetting("Фотография", "Выбрать файл PNG или JPEG")
                .setButtonName("Выбрать").setRunnable(() -> customTargetESP.chooseImage(customImage::setText))
                .visible(this::isCustom);
        setup(mode, ghostType, hitEffect, redGhosts, ghostSpeed, ghostRadius, ghostSize, ghostSwingSpeed, ghostWorldTrails, bloomParticleCount,
                chooseCustomImage, customImage, customAxis, customSpeed, customRemoveBackground, customGlow);
    }

    public boolean isHitEffectEnabled() {
        return hitEffect.isValue();
    }

    private boolean isCustom() {
        return mode.isSelected(CUSTOM_MODE);
    }

    private boolean isOrbitGhost() {
        return mode.isSelected("Ghosts") && (ghostType.isSelected("Вид 4") || ghostType.isSelected("Вид 5")
                || ghostType.isSelected("Вид 6") || ghostType.isSelected("Вид 7"));
    }

    @Override
    public void deactivate() {
        customTargetESP.unloadImage();
        super.deactivate();
    }

    @Override
    public void clearWorldState() {
        Render3DUtil.closeTargetScan();
        pendingProjection = null;
        pendingRender = null;
        pendingWorld = null;
        hitAnim = 0.0F;
        lastTarget = null;
        lightningTargetESP.reset();
        glowGhostTargetESP.reset();
        orbitGhostTargetESP.reset();
        sakuraTargetESP.reset();
        roseTargetESP.reset();
        effects.values().forEach(TargetFx::reset);
        customTargetESP.reset();
        garlandTargetESP.reset();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        pendingMatrices.peek().copy(event.getStack().peek());
        pendingRender = new WorldRenderEvent(pendingMatrices, event.getPartialTicks());
        pendingWorld = mc.world;
        pendingProjection = RenderSystem.getProjectionMatrixBuffer();
        pendingProjectionType = RenderSystem.getProjectionType();
        pendingModelView.set(RenderSystem.getModelViewMatrix());
    }

    public static void renderAfterWorldEffects() {
        TargetESP module = getInstance();
        if (module == null) return;
        WorldRenderEvent event = module.pendingRender;
        ClientWorld world = module.pendingWorld;
        module.pendingRender = null;
        module.pendingWorld = null;
        if (event == null || !module.isState() || world == null || world != mc.world) return;
        if (module.pendingProjection == null) return;
        var previousProjection = RenderSystem.getProjectionMatrixBuffer();
        var previousType = RenderSystem.getProjectionType();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        try {
            modelView.set(module.pendingModelView);
            RenderSystem.setProjectionMatrix(module.pendingProjection, module.pendingProjectionType);
            module.renderTarget(event, module.currentTarget());
            Render3DUtil.onWorldRender(event);
        } finally {
            RenderSystem.setProjectionMatrix(previousProjection, previousType);
            modelView.popMatrix();
            module.pendingProjection = null;
        }
    }

    private void renderTarget(WorldRenderEvent event, LivingEntity target) {
        if (isCustom()) {
            customTargetESP.configure(customImage.getText(), customRemoveBackground.isValue(), customAxis.getSelected(),
                    customSpeed.getValue(), customGlow.getValue());
        } else {
            customTargetESP.reset();
            customTargetESP.unloadImage();
        }
        if (!isOrbitGhost()) orbitGhostTargetESP.reset();
        if (!mode.isSelected("Ghosts") || !ghostType.isSelected("Вид 3")) {
            glowGhostTargetESP.reset();
        }
        float tickDelta = event.getPartialTicks();
        if (mode.isSelected("Гирлянда")) {
            float hurt = (!hitEffect.isValue() || target == null) ? 0.0F : MathHelper.clamp((target.hurtTime - tickDelta) / 10.0F, 0.0F, 1.0F);
            garlandTargetESP.update(event.getStack(), tickDelta, target, hurt);
            lastTarget = target;
            return;
        }
        if (mode.isSelected("Сакура")) {
            sakuraTargetESP.update(event.getStack(), tickDelta, target);
            lastTarget = target;
            return;
        }
        if (mode.isSelected("Розы")) {
            roseTargetESP.update(event.getStack(), tickDelta, target);
            lastTarget = target;
            return;
        }
        TargetFx effect = effects.get(mode.getSelected());
        for (TargetFx other : registeredEffects) {
            if (other != effect && !other.isIdle()) other.reset();
        }
        if (effect != null) {
            effect.update(event.getStack(), tickDelta, target);
            lastTarget = target;
            return;
        }
        if (!sakuraTargetESP.isIdle()) sakuraTargetESP.reset();
        if (!roseTargetESP.isIdle()) roseTargetESP.reset();
        if (!garlandTargetESP.isIdle()) garlandTargetESP.reset();
        if (target != null) {
            if (lastTarget != target) {
                hitAnim = 0.0F;
            }
            lastTarget = target;
        }

        animation.setDirection(target != null ? Direction.FORWARDS : Direction.BACKWARDS);
        if (animation.isFinished(Direction.BACKWARDS)) {
            lastTarget = null;
            hitAnim = 0.0F;
            glowGhostTargetESP.reset();
            orbitGhostTargetESP.reset();
            Render3DUtil.resetCircleSmoothing();
            lightningTargetESP.reset();
            return;
        }
        if (lastTarget == null) {
            return;
        }

        Render3DUtil.updateTargetEsp();
        float anim = animation.getOutput().floatValue();
        float red = hitEffect.isValue() ? MathHelper.clamp((lastTarget.hurtTime - tickDelta) / 10.0F, 0.0F, 1.0F) : 0.0F;

        long now = System.currentTimeMillis();
        float delta = MathHelper.clamp((now - lastRenderTime) / 1000.0F, 0.001F, 0.1F);
        lastRenderTime = now;

        float speed = 20.0F;
        hitAnim += (red - hitAnim) * (1.0F - (float) Math.exp(-speed * delta));
        if (Math.abs(hitAnim - red) < 0.001F) {
            hitAnim = red;
        }
        hitAnim = MathHelper.clamp(hitAnim, 0.0F, 1.0F);
        float effectHit = hitEffect.isValue() ? hitAnim : 0.0F;

        float cubeScale = cubeScale(anim, effectHit);
        int glowPasses = 2;
        String selectedMode = mode.getSelected();
        switch (selectedMode) {
            case "Cube" -> Render3DUtil.drawCube(event.getStack(), lastTarget, anim, red, cubeScale, glowPasses);
            case "Black Flash" -> Render3DUtil.drawBlackFlash(event.getStack(), lastTarget, anim, red);
            case "Skull" -> Render3DUtil.drawSkull(event.getStack(), lastTarget, anim, ColorUtil.getClientColor(), red);
            case "Crystals" -> crystalTargetESP.render(event.getStack(), lastTarget, anim, red);
            case "Circle" -> {
                int color = ColorUtil.multRed(ColorUtil.getClientColor(), 1.0F + red * 10.0F);
                Render3DUtil.drawCrystalCircle(event.getStack(), lastTarget, anim, color);
            }
            case "Молнии" -> lightningTargetESP.render(event.getStack(), tickDelta, lastTarget, anim, 1.0F, hitEffect.isValue());
            case "Bloom", "Блум" -> bloomTargetESP.render(event.getStack(), tickDelta, lastTarget, anim, effectHit, bloomParticleCount.getInt());
            case "Swords" -> swordTargetESP.render(event.getStack(), tickDelta, lastTarget, anim, effectHit);
            case "Скан" -> Render3DUtil.drawTargetScan(event.getStack(), lastTarget, anim, effectHit);
            default -> {
                if (isOrbitGhost()) {
                    int style = switch (ghostType.getSelected()) {
                        case "Вид 5" -> 1;
                        case "Вид 6" -> 2;
                        case "Вид 7" -> 3;
                        default -> 0;
                    };
                    orbitGhostTargetESP.render(event.getStack(), lastTarget, anim, red, ghostSpeed.getValue(), redGhosts.isValue(), style,
                            ghostRadius.getValue(), ghostSize.getValue(), ghostSwingSpeed.getValue(), ghostWorldTrails.isValue());
                } else if (ghostType.isSelected("Вид 3")) {
                    glowGhostTargetESP.render(event.getStack(), lastTarget, anim, red, ghostSpeed.getValue(), redGhosts.isValue());
                } else if (ghostType.isSelected("Вид 2")) {
                    Render3DUtil.drawGhosts2(event.getStack(), lastTarget, anim, red, ghostSpeed.getValue(), redGhosts.isValue());
                } else {
                    Render3DUtil.drawGhosts(event.getStack(), lastTarget, anim, red, ghostSpeed.getValue(), redGhosts.isValue());
                }
            }
        }
    }

    public static final class Preview implements AutoCloseable {
        private final TargetESP visual = new TargetESP(new CustomTargetESP("target/menu_photo"));

        public void render(TargetESP source, MatrixStack matrices, LivingEntity player, float tickDelta) {
            visual.mode.setSelected(source.mode.getSelected());
            visual.ghostType.setSelected(source.ghostType.getSelected());
            visual.redGhosts.setValue(source.redGhosts.isValue());
            visual.ghostSpeed.setValue(source.ghostSpeed.getValue());
            visual.ghostRadius.setValue(source.ghostRadius.getValue());
            visual.ghostSize.setValue(source.ghostSize.getValue());
            visual.ghostSwingSpeed.setValue(source.ghostSwingSpeed.getValue());
            visual.ghostWorldTrails.setValue(source.ghostWorldTrails.isValue());
            visual.bloomParticleCount.setValue(source.bloomParticleCount.getValue());
            visual.customImage.setText(source.customImage.getText());
            visual.customAxis.setSelected(source.customAxis.getSelected());
            visual.customSpeed.setValue(source.customSpeed.getValue());
            visual.customRemoveBackground.setValue(source.customRemoveBackground.isValue());
            visual.customGlow.setValue(source.customGlow.getValue());

            WorldRenderEvent frame = new WorldRenderEvent(matrices, tickDelta);
            visual.renderTarget(frame, player);
            Render3DUtil.onWorldRender(frame);
        }

        @Override
        public void close() {
            visual.deactivate();
        }
    }

    public boolean isScanActive() {
        return isState() && mode.isSelected("Скан") && (lastTarget != null || currentTarget() != null);
    }

    private LivingEntity currentTarget() {
        Aura aura = Aura.getInstance();
        if (aura != null && aura.isState()) {
            LivingEntity target = aura.getTarget();
            if (isValid(target)) return target;
        }

        CrystalAura crystalAura = CrystalAura.getInstance();
        if (crystalAura != null) {
            LivingEntity target = crystalAura.getActiveTarget();
            if (isValid(target)) return target;
        }

        AimAssist aimAssist = AimAssist.getInstance();
        if (aimAssist != null && aimAssist.isState()) {
            LivingEntity target = aimAssist.getTarget();
            if (isValid(target)) return target;
        }

        return null;
    }

    private boolean isValid(LivingEntity entity) {
        return entity != null && entity.isAlive() && !entity.isRemoved();
    }

    private float cubeScale(float anim, float hitProgress) {
        float reverse = 1.0F - MathHelper.clamp(anim, 0.0F, 1.0F);
        float spawnScale = 1.0F + reverse * reverse * 0.35F;
        float hitScale = 1.0F - (1.0F - 1.0F / 1.5F) * hitProgress;
        return spawnScale * hitScale;
    }
}
