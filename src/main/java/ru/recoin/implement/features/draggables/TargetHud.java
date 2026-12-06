package ru.recoin.implement.features.draggables;


import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.hit.EntityHitResult;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.item.FunTimeDurabilityUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.TriggerBot;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.features.modules.misc.HealthBypass;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;

public class TargetHud extends AbstractDraggable {
    public static final Identifier BLOOM_TEXTURE =Identifier.of("textures/particles/bloom/bloom_small.png");
    public static final RenderPipeline BLOOM_PIPELINE =RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/target_hud_bloom"))
                    .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE))
                    .build());
    private static final EquipmentSlot[] LIST_EQUIPMENT = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };
    private static final float LIST_ITEM = 8.0F;
    private static final float ITEM_GAP = 1.5F;
    private static final float RING = 1.3F;
    private static final float CIRCLE = 19.0F;
    private static final float CIRCLE_LINE = 1.0F;
    private static final float COOLDOWN_CHIP_HEIGHT = 10.0F;
    private static final float COOLDOWN_GAP = 2.0F;
    private static final Map<EnemyCooldowns.Kind, Long> COOLDOWN_PREVIEW = new EnumMap<>(Map.of(
            EnemyCooldowns.Kind.HEALING, 20_000L,
            EnemyCooldowns.Kind.ENCHANTED_APPLE, 8_400L,
            EnemyCooldowns.Kind.CLEAR_DUST, 3_100L));
    private boolean healthKnown;
    private final List<HitParticle> particles = new ArrayList<>();
    private LivingEntity pendingParticleTarget;
    private int pendingParticleBursts;
    private LivingEntity particleHurtTarget;
    private int previousParticleHurtTime;
    private long lastParticleRequestAt;

    protected LivingEntity lastTarget;
    private boolean targetVisible;
    private float textHealth = -1.0F;
    private float textAbsorption = -1.0F;
    private LivingEntity healthTarget;
    private long lastHealthFrame;
    private LivingEntity cachedNameTarget;
    private int cachedNameAge = -1;
    private String cachedName = "";
    private LivingEntity cachedFaceTarget;
    private int cachedFaceAge = -1;
    private Identifier cachedFaceTexture;

    private final EnemyCooldowns enemyCooldowns = new EnemyCooldowns();
    private final TargetHudFeedback feedback = new TargetHudFeedback();
    private ClientWorld feedbackWorld;
    private float resultAlpha;
    private float winBlend = 0.5F;
    private long lastFeedbackFrame;
    private LivingEntity eatingTarget;
    private ItemStack eatingItem = ItemStack.EMPTY;
    private boolean eating;
    private int eatingTicks;
    private int eatingDuration;
    private int previousEatingUseTime;
    private float eatingAlpha;
    private float eatingProgress;
    private float eatingRemainingTicks;
    private long lastEatingFrame;

    public TargetHud() {
        super("Target Hud", 10, 40, 86, 28, true, 0.70F);
    }

    @Override
    public void packet(PacketEvent event) {
        enemyCooldowns.packet(event);
    }

    @Override
    public boolean visible() {
        return targetVisible;
    }

    @Override
    public void attack(AttackEvent event) {
        if (!event.isPre() && !event.isCancelled() && event.getEntity() instanceof LivingEntity living) {
            requestParticleBurst(living);
            if (Hud.getInstance().targetWinLose.isValue() && living instanceof PlayerEntity
                    && living != mc.player && living.isAlive() && mc.player != null && mc.world != null) {
                if (feedbackWorld != mc.world) resetFeedback();
                feedback.attack(living.getUuid(), System.currentTimeMillis());
            }
        }
    }

    @Override
    public void tick() {
        if (feedbackWorld != mc.world) resetFeedback();
        if (mc.player == null || mc.world == null) {
            targetVisible = false;
            lastTarget = null;
            return;
        }
        if (!Hud.getInstance().targetWinLose.isValue()) feedback.clear();
        if (shouldDrawEnemyCooldowns()) enemyCooldowns.tick();
        LivingEntity auraTarget = Aura.getInstance().getTarget();
        LivingEntity triggerBotTarget = TriggerBot.getInstance().getTarget();
        LivingEntity hoveredTarget = Hud.getInstance().targetShowOnHover.isValue()
                && mc.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living ? living : null;

        LivingEntity nextTarget = auraTarget != null ? auraTarget
                : triggerBotTarget != null ? triggerBotTarget
                : hoveredTarget != null ? hoveredTarget
                : PlayerIntersectionUtil.isChat(mc.currentScreen) ? mc.player
                : null;

        if (nextTarget != null) {
            if (lastTarget != nextTarget) resultAlpha = 0.0F;
            lastTarget = nextTarget;
            targetVisible = true;
            if (particleHurtTarget != nextTarget) {
                particleHurtTarget = nextTarget;
                previousParticleHurtTime = 0;
            }
            if (nextTarget.hurtTime > previousParticleHurtTime
                    && System.currentTimeMillis() - lastParticleRequestAt > 250L) {
                requestParticleBurst(nextTarget);
            }
            previousParticleHurtTime = nextTarget.hurtTime;
        } else {
            targetVisible = false;
            particleHurtTarget = null;
            previousParticleHurtTime = 0;
        }
        updateEating(nextTarget);

        if (!targetVisible && scaleAnimation.isFinished(Direction.BACKWARDS)) {
            lastTarget = null;
            particles.clear();
            pendingParticleTarget = null;
            pendingParticleBursts = 0;
            particleHurtTarget = null;
            previousParticleHurtTime = 0;
            textHealth = -1.0F;
            textAbsorption = -1.0F;
            healthTarget = null;
            lastHealthFrame = 0L;
            cachedNameTarget = null;
            cachedFaceTarget = null;
            cachedFaceTexture = null;
        }
    }

    @Override
    public void drawDraggable(DrawContext context) {
        if (lastTarget == null) return;
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        checkHitParticles();
        updateHealth();
        animateFeedback();
        animateEating();
        drawList(context, matrix);
        drawEquipment(context);
        drawResult(context, matrix);
        drawEnemyCooldowns(context, matrix);
        drawHitParticles(context);
    }

    private boolean shouldDrawEnemyCooldowns() {
        return shouldDrawTargetItems() && Hud.getInstance().targetEnemyCooldowns.isValue();
    }

    private void resetFeedback() {
        feedbackWorld = mc.world;
        feedback.clear();
        resultAlpha = 0.0F;
        winBlend = 0.5F;
        lastFeedbackFrame = 0L;
        resetEating();
    }

    private void animateFeedback() {
        long now = System.nanoTime();
        float delta = lastFeedbackFrame == 0L ? 1.0F / 60.0F
                : MathHelper.clamp((now - lastFeedbackFrame) / 1.0E9F, 0.0F, 0.1F);
        lastFeedbackFrame = now;
        int advantage = 0;
        if (Hud.getInstance().targetWinLose.isValue() && mc.player != null
                && lastTarget instanceof PlayerEntity && lastTarget != mc.player) {
            float ownHealth = PlayerIntersectionUtil.getHealth(mc.player);
            if (ownHealth < 0.0F) ownHealth = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            advantage = feedback.advantage(lastTarget.getUuid(), ownHealth,
                    PlayerIntersectionUtil.getHealth(lastTarget), System.currentTimeMillis());
        }
        float blend = 1.0F - (float) Math.exp(-delta * 18.0F);
        resultAlpha += ((advantage == 0 ? 0.0F : 1.0F) - resultAlpha) * blend;
        if (advantage != 0) winBlend += ((advantage > 0 ? 1.0F : 0.0F) - winBlend) * blend;
        if (!Hud.getInstance().targetWinLose.isValue()) resultAlpha = 0.0F;
    }

    private void drawResult(DrawContext context, MatrixStack matrix) {
        if (resultAlpha <= 0.01F) return;
        FontRenderer font = HudKit.font(10);
        float width = Math.max(HudKit.width(font, "WIN"), HudKit.width(font, "LOSE")) + 6.0F;
        float height = HudKit.lineHeight(10) + 4.0F;
        float x = getX() + (getWidth() - width) * 0.5F;
        float equipmentHeight = shouldDrawTargetItems() ? LIST_ITEM + 3.0F : 0.0F;
        float y = getY() - equipmentHeight - height - 3.0F + (1.0F - resultAlpha) * 2.5F;
        int tint = ColorUtil.overCol(0xFFFF7F87, 0xFF71F0A2, winBlend);
        HudStyle.withAlpha(resultAlpha, () -> {
            ShapeShaderRenderer.captureHudShimmer(matrix, x, y, width, height, 2.5F, Render2DUtil.getRenderAlpha());
            HudKit.rect(matrix, x, y, width, height, 2.5F, 0xC8000000);
            HudStyle.withAlpha(1.0F - winBlend,
                    () -> HudStyle.text(matrix, font, "LOSE", x + (width - HudKit.width(font, "LOSE")) * 0.5F, y, height, tint));
            HudStyle.withAlpha(winBlend,
                    () -> HudStyle.text(matrix, font, "WIN", x + (width - HudKit.width(font, "WIN")) * 0.5F, y, height, tint));
        });
    }

    private void resetEating() {
        eatingTarget = null;
        eatingItem = ItemStack.EMPTY;
        eating = false;
        eatingTicks = 0;
        eatingDuration = 0;
        previousEatingUseTime = 0;
        eatingAlpha = 0.0F;
        eatingProgress = 0.0F;
        eatingRemainingTicks = 0.0F;
        lastEatingFrame = 0L;
    }

    private void updateEating(LivingEntity target) {
        if (!Hud.getInstance().targetEating.isValue()) {
            resetEating();
            return;
        }
        if (eatingTarget != target) {
            resetEating();
            eatingTarget = target;
        }
        if (target == null) return;
        ItemStack active = target.getActiveItem();
        boolean consuming = target.isUsingItem() && !active.isEmpty()
                && (active.getUseAction() == UseAction.EAT || active.getUseAction() == UseAction.DRINK);
        if (!consuming) {
            eating = false;
            previousEatingUseTime = 0;
            return;
        }
        int nativeTime = target.getItemUseTime();
        boolean restarted = previousEatingUseTime > 0 && nativeTime < previousEatingUseTime;
        if (!eating || restarted || eatingItem.getCount() != active.getCount()
                || !ItemStack.areItemsAndComponentsEqual(eatingItem, active)) {
            eatingItem = active.copy();
            eatingDuration = Math.max(1, active.getMaxUseTime(target));
            eatingTicks = Math.max(0, nativeTime);
            eatingProgress = MathHelper.clamp(1.0F - eatingTicks / (float) eatingDuration, 0.0F, 1.0F);
        } else {
            eatingTicks = nativeTime > 0 ? nativeTime : eatingTicks + 1;
        }
        eatingTicks = Math.min(eatingDuration, eatingTicks);
        previousEatingUseTime = nativeTime;
        eating = true;
    }

    private void animateEating() {
        long now = System.nanoTime();
        float delta = lastEatingFrame == 0L ? 1.0F / 60.0F
                : MathHelper.clamp((now - lastEatingFrame) / 1.0E9F, 0.0F, 0.1F);
        lastEatingFrame = now;
        float blend = 1.0F - (float) Math.exp(-delta * 18.0F);
        eatingAlpha += ((eating ? 1.0F : 0.0F) - eatingAlpha) * blend;
        eatingRemainingTicks = eating
                ? Math.max(0.0F, eatingDuration - eatingTicks - tickCounter.getTickProgress(false)) : 0.0F;
        float progress = eatingDuration > 0 ? eatingRemainingTicks / eatingDuration : 0.0F;
        eatingProgress = MathHelper.clamp(eatingProgress + (progress - eatingProgress) * blend, 0.0F, 1.0F);
        if (!eating && eatingAlpha < 0.01F) eatingItem = ItemStack.EMPTY;
    }

    private void drawEnemyCooldowns(DrawContext context, MatrixStack matrix) {
        if (!shouldDrawEnemyCooldowns()) return;
        boolean preview = lastTarget == mc.player;
        Map<EnemyCooldowns.Kind, Long> timers = preview ? COOLDOWN_PREVIEW : enemyCooldowns.timers(lastTarget.getUuid());
        long now = System.currentTimeMillis();
        FontRenderer font = HudKit.font(10);
        float left = getX();
        float right = left + getWidth();
        float cursor = left;
        float top = getY() + 29.5F;
        boolean drawn = false;
        for (Map.Entry<EnemyCooldowns.Kind, Long> timer : timers.entrySet()) {
            long remaining = preview ? timer.getValue() : timer.getValue() - now;
            if (remaining <= 0L) continue;
            String text = cooldownText(remaining);
            float chip = 11.0F + HudKit.width(font, text) + 3.0F;
            if (cursor > left && cursor + chip > right) {
                cursor = left;
                top += COOLDOWN_CHIP_HEIGHT + COOLDOWN_GAP;
            }
            HudKit.panel(matrix, cursor, top, chip, COOLDOWN_CHIP_HEIGHT, 0);
            HudKit.item(context, timer.getKey().icon(), cursor + 2.0F, top + 1.5F, 7.0F);
            HudStyle.text(matrix, font, text, cursor + 11.0F, top, COOLDOWN_CHIP_HEIGHT, HudKit.TEXT);
            cursor += chip + COOLDOWN_GAP;
            drawn = true;
        }
        if (drawn) setHeight((int) Math.ceil(top + COOLDOWN_CHIP_HEIGHT - getY()));
    }

    private static String cooldownText(long millis) {
        if (millis >= 10_000L) return ((millis + 999L) / 1000L) + "s";
        long tenths = (millis + 99L) / 100L;
        return (tenths / 10L) + "." + (tenths % 10L) + "s";
    }

    private void updateHealth() {
        float hp = PlayerIntersectionUtil.getHealth(lastTarget);
        if (lastTarget == mc.player) {
            hp = MathHelper.clamp(lastTarget.getHealth(), 0.0F, lastTarget.getMaxHealth())
                    + lastTarget.getAbsorptionAmount();
        }
        healthKnown = Float.isFinite(hp) && hp >= 0.0F;
        if (!healthKnown) {
            textHealth = -1.0F;
            textAbsorption = 0.0F;
            healthTarget = null;
            lastHealthFrame = 0L;
            return;
        }

        HealthBypass healthBypass = HealthBypass.getInstance();
        float absorption = healthBypass.enabled() && healthBypass.isScoreboardMode()
                ? healthBypass.scoreboardAbsorption(lastTarget, hp) : lastTarget.getAbsorptionAmount();
        float targetAbsorption = Float.isFinite(absorption) ? MathHelper.clamp(absorption, 0.0F, hp) : 0.0F;
        float targetHealth = Math.max(0.0F, hp - targetAbsorption);
        long now = System.nanoTime();
        if (healthTarget != lastTarget || textHealth < 0.0F) {
            textHealth = targetHealth;
            textAbsorption = targetAbsorption;
            healthTarget = lastTarget;
        } else {
            float delta = MathHelper.clamp((now - lastHealthFrame) / 1.0E9F, 0.0F, 0.1F);
            float blend = 1.0F - (float) Math.exp(-delta * 12.0F);
            textHealth = MathHelper.lerp(blend, textHealth, targetHealth);
            textAbsorption = MathHelper.lerp(blend, textAbsorption, targetAbsorption);
            if (Math.abs(textHealth - targetHealth) < 0.01F) textHealth = targetHealth;
            if (Math.abs(textAbsorption - targetAbsorption) < 0.01F) textAbsorption = targetAbsorption;
        }
        lastHealthFrame = now;
    }

    private float shownHealth() {
        return textHealth >= 0.0F ? textHealth : 0.0F;
    }

    private void drawList(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(11);
        FontRenderer nameFont = HudKit.font(12);
        float nameHeight = HudKit.lineHeight(12);
        float rowHeight = HudKit.lineHeight(11);
        float infoX = 28.5F;
        if (cachedNameTarget != lastTarget || cachedNameAge != lastTarget.age) {
            cachedNameTarget = lastTarget;
            cachedNameAge = lastTarget.age;
            cachedName = lastTarget.getName().getString();
        }
        String name = cachedName;
        if (NursultanHud.active()) {
            drawNursultan(context, matrix, name);
            return;
        }
        String value = healthKnown ? String.valueOf((int) Math.ceil(shownHealth())) : "Неизвестно";
        String bonusText = healthKnown && textAbsorption > 0.05F ? "+" + (int) Math.ceil(textAbsorption) : null;
        float hpWidth = HudKit.width(font, value) + (healthKnown ? HudKit.width(font, "hp") : 0.0F)
                + (bonusText != null ? 2.0F + HudKit.width(font, bonusText) : 0.0F);
        Hud hud = Hud.getInstance();
        boolean thickBar = hud.targetHealthStyle.isSelected("Thick Bar");
        boolean bar = thickBar || hud.targetHealthStyle.isSelected("Bar");
        boolean circle = hud.targetHealthStyle.isSelected("Circle");
        float circleSpace = circle ? CIRCLE + 4.0F : 0.0F;
        float contentWidth = Math.max(HudKit.width(nameFont, name), hpWidth);
        float width = Math.max(thickBar ? 96.0F : 86.0F, infoX + contentWidth + 4.0F + circleSpace);
        setWidth((int) Math.ceil(width));
        setHeight(28);
        float x = getX();
        float y = getY();
        HudKit.panel(matrix, x, y, width, 27.5F, 0);
        float faceSize = bar || circle ? 22.0F : 18.0F;
        float faceInset = (27.5F - faceSize) * 0.5F;
        drawFace(context, matrix, x + faceInset, y + faceInset, faceSize, 3.0F);
        HudKit.flush(context);
        float baseHp = healthKnown ? Math.max(0.0F, textHealth) : 0.0F;
        float bonus = healthKnown ? Math.max(0.0F, textAbsorption) : 0.0F;
        float total = Math.max(Math.max(1.0F, lastTarget.getMaxHealth()), baseHp + bonus);
        float hp = HudStyle.clamp01(baseHp / total);
        float abs = HudStyle.clamp01(bonus / total);
        float left = x + infoX;
        float nameTop = y + 4.75F;
        float rowTop = thickBar ? nameTop + nameHeight + 0.25F
                : bar ? nameTop + nameHeight + (y + 20.75F - nameTop - nameHeight - rowHeight) * 0.5F : y + 22.75F - rowHeight;

        if (bar) {
            float barWidth = x + width - 6.0F - left;
            float barY = y + (thickBar ? 20.0F : 20.75F);
            float barHeight = thickBar ? 5.0F : 2.0F;
            float barRadius = barHeight * 0.5F;
            HudKit.rect(matrix, left, barY, barWidth, barHeight, barRadius, HudKit.TRACK);
            if (abs > 0.0F) HudKit.rect(matrix, left, barY, barWidth * Math.min(1.0F, hp + abs), barHeight, barRadius, HudKit.GOLD);
            if (hp > 0.0F) HudKit.rect(matrix, left, barY, barWidth * hp, barHeight, barRadius, HudKit.accent());
        } else if (circle) {
            float circleX = x + width - 4.0F - CIRCLE;
            float circleY = y + (27.5F - CIRCLE) * 0.5F;
            drawHealthCircle(matrix, circleX, circleY, hp, abs, healthKnown ? value : "", bonusText);
        } else {
            float ringX = x + 2.75F;
            float ringY = y + 2.75F;
            HudKit.squarePath(matrix, ringX, ringY, 22.0F, 5.0F, RING, 0.0F, 1.0F, HudKit.TRACK_DIM);
            HudKit.squarePath(matrix, ringX, ringY, 22.0F, 5.0F, RING, 0.0F, hp, HudKit.accent());
            HudKit.squarePath(matrix, ringX, ringY, 22.0F, 5.0F, RING, hp, Math.min(1.0F, hp + abs), HudKit.GOLD);
        }

        HudStyle.text(matrix, nameFont, name, left, nameTop, nameHeight, HudKit.TEXT);
        if (!circle || !healthKnown) {
            float cursor = left + HudStyle.text(matrix, font, value, left, rowTop, rowHeight, healthKnown ? HudKit.TEXT : HudKit.MUTED);
            if (healthKnown) cursor += HudStyle.text(matrix, font, "hp", cursor, rowTop, rowHeight, HudKit.accent());
            if (bonusText != null) {
                HudStyle.text(matrix, font, bonusText, cursor + 2.0F, rowTop, rowHeight, HudKit.GOLD);
            }
        }
    }

    private void drawEquipment(DrawContext context) {
        if (!shouldDrawTargetItems()) return;
        float itemsWidth = LIST_EQUIPMENT.length * LIST_ITEM + (LIST_EQUIPMENT.length - 1) * ITEM_GAP;
        float itemX = getX() + getWidth() - 1.0F - itemsWidth;
        float itemTop = getY() - LIST_ITEM - 3.0F;
        for (EquipmentSlot slot : LIST_EQUIPMENT) {
            ItemStack stack = safeEquipment(slot);
            if (!stack.isEmpty()) {
                Render2DUtil.defaultDrawStack(context, renderedStack(stack), itemX - 1.0F, itemTop - 1.0F, false, true, LIST_ITEM / 16.0F);
            }
            itemX += LIST_ITEM + ITEM_GAP;
        }
    }

    private void drawHealthCircle(MatrixStack matrix, float x, float y, float hp, float abs, String value, String bonusText) {
        arc.render(ShapeProperties.create(matrix, x, y, CIRCLE, CIRCLE)
                .start(0.0F).end(360.0F).thickness(CIRCLE_LINE).color(HudKit.TRACK).build());
        if (hp > 0.0F) {
            arc.render(ShapeProperties.create(matrix, x, y, CIRCLE, CIRCLE)
                    .start(-90.0F).end(-90.0F + 360.0F * hp).thickness(CIRCLE_LINE).color(HudKit.accent()).build());
        }
        if (abs > 0.0F) {
            float from = -90.0F + 360.0F * hp;
            arc.render(ShapeProperties.create(matrix, x, y, CIRCLE, CIRCLE)
                    .start(from).end(from + 360.0F * Math.min(abs, 1.0F - hp)).thickness(CIRCLE_LINE).color(HudKit.GOLD).build());
        }
        FontRenderer valueFont = HudKit.font(10);
        float centerX = x + CIRCLE * 0.5F;
        int valueColor = healthKnown ? HudKit.TEXT : HudKit.MUTED;
        if (bonusText == null) {
            HudStyle.text(matrix, valueFont, value, centerX - HudKit.width(valueFont, value) * 0.5F, y, CIRCLE, valueColor);
            return;
        }
        FontRenderer bonusFont = HudKit.font(7);
        float block = 6.0F + 0.5F + 4.0F;
        float top = y + (CIRCLE - block) * 0.5F;
        HudStyle.text(matrix, valueFont, value, centerX - HudKit.width(valueFont, value) * 0.5F, top, 6.0F, valueColor);
        HudStyle.text(matrix, bonusFont, bonusText, centerX - HudKit.width(bonusFont, bonusText) * 0.5F, top + 6.5F, 4.0F, HudKit.GOLD);
    }

    private ItemStack renderedStack(ItemStack stack) {
        return Hud.getInstance().targetFunTimeDurability.isValue() ? FunTimeDurabilityUtil.forVanillaBar(stack) : stack;
    }

    private ItemStack safeEquipment(EquipmentSlot slot) {
        ItemStack stack = lastTarget.getEquippedStack(slot);
        return stack == null ? ItemStack.EMPTY : stack;
    }

    private void drawNursultan(DrawContext context, MatrixStack matrix, String name) {
        FontRenderer title = HudKit.font(12);
        FontRenderer value = HudKit.font(10);
        float baseHp = shownHealth();
        float bonusHp = Math.max(0.0F, textAbsorption);
        boolean hasAbsorption = healthKnown && bonusHp > 0.05F;
        String health = healthKnown ? String.format(Locale.ROOT, "HP: %.1f", baseHp) : "Неизвестно";
        if (hasAbsorption) health += String.format(Locale.ROOT, " (%.1f)", bonusHp);
        int width = Math.max(78, (int) Math.ceil(30 + Math.max(HudKit.width(title, name), HudKit.width(value, health))));
        setWidth(width);
        setHeight(26);
        float x = getX();
        float y = getY();
        NursultanHud.panel(matrix, x, y, width, 26.0F, 5.0F);
        HudKit.rect(matrix, x + 1.0F, y + 1.0F, 24.0F, 24.0F, 4.0F, 0xAA14141B);
        drawFace(context, matrix, x + 2.0F, y + 2.0F, 22.0F, 3.0F);
        HudKit.flush(context);
        float left = x + 26.0F;
        HudStyle.text(matrix, title, name, left, y + 2.5F, 8.0F, NursultanHud.TEXT);
        HudStyle.text(matrix, value, health, left, y + 10.0F, 7.0F, HudKit.TEXT);
        float barWidth = width - 29.0F;
        float barY = y + 18.5F;
        float visibleAbsorption = hasAbsorption ? bonusHp : 0.0F;
        float combinedHp = baseHp + visibleAbsorption;
        float total = Math.max(Math.max(1.0F, lastTarget.getMaxHealth()), combinedHp);
        HudKit.rect(matrix, left, barY, barWidth, 5.0F, 2.5F, HudKit.TRACK);
        if (baseHp > 0.0F) {
            int themeColor = NursultanHud.themeAccent();
            int shadow = ColorUtil.overCol(themeColor, 0xFF24202B, 0.35F);
            int highlight = ColorUtil.overCol(themeColor, 0xFFFFFFFF, 0.22F);
            HudStyle.gradientBar(matrix, left, barY, barWidth * combinedHp / total,
                    5.0F, 2.5F, shadow, highlight);
        }
        if (hasAbsorption) {
            HudStyle.gradientBar(matrix, left, barY, barWidth * visibleAbsorption / total,
                    5.0F, 2.5F, HudKit.GOLD, HudKit.GOLD);
        }
    }

    private boolean shouldDrawTargetItems() {
        Hud hud = Hud.getInstance();
        return hud.isState() && hud.interfaceSettings.isSelected(getName());
    }

    private void drawFace(DrawContext context, MatrixStack matrix, float x, float y, float size, float radius) {
        EntityRenderer<? super LivingEntity, ?> baseRenderer = mc.getEntityRenderDispatcher().getRenderer(lastTarget);
        if (!(baseRenderer instanceof LivingEntityRenderer<?, ?, ?>)) {
            return;
        }

        @SuppressWarnings("unchecked")
        LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?> renderer = (LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>) baseRenderer;
        if (cachedFaceTarget != lastTarget || cachedFaceAge != lastTarget.age || cachedFaceTexture == null) {
            LivingEntityRenderState state = renderer.getAndUpdateRenderState(lastTarget, tickCounter.getTickProgress(false));
            cachedFaceTexture = renderer.getTexture(state);
            cachedFaceTarget = lastTarget;
            cachedFaceAge = lastTarget.age;
        }
        Identifier textureLocation = cachedFaceTexture;
        int healthTint = ColorUtil.multRed(-1, 1 + lastTarget.hurtTime / 4.0F);
        int faceColor = Hud.getInstance().targetRedOnHit.isValue() && lastTarget.hurtTime > 0 ? healthTint : 0xFFFFFFFF;
        int color = Render2DUtil.applyRenderAlpha(faceColor);
        float round = radius;
        ShapeProperties face = ShapeProperties.create(matrix, x, y, size, size).round(round).color(color).build();
        ShapeShaderRenderer.renderRoundTexture(face, textureLocation, color,
                8.0F / 64.0F, 8.0F / 64.0F, 16.0F / 64.0F, 16.0F / 64.0F, eatingAlpha);
        if (lastTarget instanceof PlayerEntity) {
            ShapeShaderRenderer.renderRoundTexture(face, textureLocation, color,
                    40.0F / 64.0F, 8.0F / 64.0F, 48.0F / 64.0F, 16.0F / 64.0F, eatingAlpha);
        }
        if (eatingAlpha <= 0.01F || eatingItem.isEmpty()) return;
        int tenths = Math.max(0, (int) Math.ceil(eatingRemainingTicks / 2.0F));
        String seconds = (tenths / 10) + "." + (tenths % 10) + "s";
        FontRenderer timeFont = HudKit.font(7);
        float overlayAlpha = MathHelper.clamp((eatingAlpha - 0.15F) / 0.85F, 0.0F, 1.0F);
        HudStyle.withAlpha(overlayAlpha, () -> {
            HudKit.rect(matrix, x, y, size, size, round, 0xA00A0E17);
            float timerSize = size - 1.5F;
            ShapeProperties timer = ShapeProperties.create(matrix, x + 0.75F, y + 0.75F, timerSize, timerSize)
                    .start(0.0F).end(360.0F).thickness(0.55F).color(0x38757D8A).build();
            arc.render(timer);
            if (eatingProgress > 0.001F) {
                arc.render(ShapeProperties.create(matrix, x + 0.75F, y + 0.75F, timerSize, timerSize)
                        .start(-90.0F).end(-90.0F + 360.0F * eatingProgress)
                        .thickness(0.55F).color(HudKit.accent()).build());
            }
            float itemSize = Math.min(9.5F, size * 0.42F);
            HudKit.item(context, eatingItem, x + (size - itemSize) * 0.5F, y + (size - itemSize) * 0.5F, itemSize);
            HudStyle.text(matrix, timeFont, seconds, x + (size - HudKit.width(timeFont, seconds)) * 0.5F,
                    y + size - 4.5F, 4.0F, HudKit.TEXT);
        });
    }

    protected void checkHitParticles() {
        if (!Hud.getInstance().targetHitParticles.isValue()) {
            pendingParticleTarget = null;
            pendingParticleBursts = 0;
            particles.clear();
            return;
        }
        if (lastTarget == null) {
            return;
        }
        if (pendingParticleTarget != null && pendingParticleTarget != lastTarget) {
            pendingParticleTarget = null;
            pendingParticleBursts = 0;
            return;
        }
        if (pendingParticleBursts == 0) {
            return;
        }

        while (pendingParticleBursts > 0) {
            spawnHitParticles();
            pendingParticleBursts--;
        }
        pendingParticleTarget = null;
    }

    private void requestParticleBurst(LivingEntity target) {
        pendingParticleTarget = target;
        pendingParticleBursts++;
        ru.recoin.common.util.render.HudLayer.noteAdditive();
        lastParticleRequestAt = System.currentTimeMillis();
    }

    private void spawnHitParticles() {
        float headRelX = particleOriginX();
        float headRelY = particleOriginY();
        int count = 25 + ThreadLocalRandom.current().nextInt(6);
        for (int i = 0; i < count; i++) {
            double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
            float speed = 0.5F + ThreadLocalRandom.current().nextFloat() * 1.2F;
            float vx = (float) Math.cos(angle) * speed;
            float vy = (float) Math.sin(angle) * speed;
            float size = 8.0F + ThreadLocalRandom.current().nextFloat() * 6.0F;
            int maxAge = 35 + ThreadLocalRandom.current().nextInt(22);
            int color = ColorUtil.getClientColor();
            particles.add(new HitParticle(headRelX, headRelY, vx, vy, size, maxAge, color));
        }
    }

    protected float particleOriginX() {
        return 13.75F;
    }

    protected float particleOriginY() {
        return 13.75F;
    }

    protected void drawHitParticles(DrawContext context) {
        if (particles.isEmpty()) return;
        ru.recoin.common.util.render.HudLayer.noteAdditive();
        float baseX = getX();
        float baseY = getY();

        var iterator = particles.iterator();
        while (iterator.hasNext()) {
            HitParticle p = iterator.next();
            if (!p.update()) {
                iterator.remove();
                continue;
            }
            float progress = (float) p.age / p.maxAge;
            float alpha = 1.0F - progress;
            float currentSize = p.size * (1.0F - 0.25F * progress);
            int renderCol = Render2DUtil.applyRenderAlpha(ColorUtil.multAlpha(p.color, alpha * 0.85F));
            if (ColorUtil.alpha(renderCol) <= 0) continue;

            float px = baseX + p.relX;
            float py = baseY + p.relY;
            int drawSize = Math.max(1, Math.round(currentSize));
            int drawX = Math.round(px - drawSize / 2.0F);
            int drawY = Math.round(py - drawSize / 2.0F);
            context.drawTexture(BLOOM_PIPELINE, BLOOM_TEXTURE,
                    drawX, drawY, 0.0F, 0.0F,
                    drawSize, drawSize, drawSize, drawSize, drawSize, drawSize, renderCol);
        }
    }

    private static final class HitParticle {
        float relX, relY;
        float vx, vy;
        float size;
        int maxAge;
        int age;
        int color;

        HitParticle(float relX, float relY, float vx, float vy, float size, int maxAge, int color) {
            this.relX = relX;
            this.relY = relY;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.maxAge = maxAge;
            this.color = color;
        }

        boolean update() {
            relX += vx;
            relY += vy;
            vx *= 0.92F;
            vy *= 0.92F;
            return ++age < maxAge;
        }
    }

    private void withRenderAlpha(float alpha, Runnable runnable) {
        float previous = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previous * MathHelper.clamp(alpha, 0.0F, 1.0F));
        try {
            runnable.run();
        } finally {
            Render2DUtil.setRenderAlpha(previous);
        }
    }
}
