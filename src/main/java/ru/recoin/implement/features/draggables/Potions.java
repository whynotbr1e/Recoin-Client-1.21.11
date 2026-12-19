package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.RemoveEntityStatusEffectS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Potions extends AbstractDraggable {
    private static final float MIN_WIDTH = 83.5F;
    private static final float ROW_STEP = 9.5F;
    private static final float SECTION_GAP = 9.0F;
    protected final List<Potion> list = new ArrayList<>();
    private final List<Potion> positive = new ArrayList<>();
    private final List<Potion> negative = new ArrayList<>();
    private boolean sideWasEnabled;
    private int normalX = 210;
    private int normalY = 10;

    public Potions() {
        super("Potions", 210, 10, 84, 66, true);
    }

    @Override
    public boolean canDragX() {
        return !Hud.getInstance().potionsSide.isValue();
    }

    @Override
    public boolean canDragY() {
        return !Hud.getInstance().potionsSide.isValue();
    }

    @Override
    public boolean visible() {
        return !list.isEmpty() || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null || list.isEmpty()) return;
        for (int i = list.size() - 1; i >= 0; i--) {
            Potion potion = list.get(i);
            if (potion.anim.isFinished(Direction.BACKWARDS)) {
                list.remove(i);
            } else if (!potion.effect.isInfinite()) {
                if (potion.remaining <= 1) potion.anim.setDirection(Direction.BACKWARDS);
                if (potion.remaining > 0) potion.remaining--;
            }
        }
    }

    @Override
    public void packet(PacketEvent e) {
        if (!e.isReceive() || !(e.getPacket() instanceof EntityStatusEffectS2CPacket
                || e.getPacket() instanceof RemoveEntityStatusEffectS2CPacket
                || e.getPacket() instanceof PlayerRespawnS2CPacket || e.getPacket() instanceof GameJoinS2CPacket)) return;
        if (!mc.isOnThread()) {
            mc.execute(() -> packet(e));
            return;
        }
        switch (e.getPacket()) {
            case EntityStatusEffectS2CPacket effect -> {
                if (!PlayerIntersectionUtil.nullCheck()
                        && effect.getEntityId() == Objects.requireNonNull(mc.player).getId()) {

                    RegistryEntry<StatusEffect> effectId = effect.getEffectId();

                    StatusEffectInstance instance = new StatusEffectInstance(effectId, effect.getDuration(),
                            effect.getAmplifier(), effect.isAmbient(), effect.shouldShowParticles(), effect.shouldShowIcon());
                    for (int i = 0; i < list.size(); i++) {
                        Potion potion = list.get(i);
                        if (!potion.effect.getEffectType().equals(effectId)) continue;
                        potion.anim.setDirection(Direction.FORWARDS);
                        list.set(i, new Potion(instance, potion.anim, effect.getDuration()));
                        return;
                    }

                    list.add(new Potion(instance, DimasikHud.rowAnimation(), effect.getDuration()));
                }
            }

            case RemoveEntityStatusEffectS2CPacket effect -> {
                if (mc.player == null || effect.entityId() != mc.player.getId()) return;
                for (Potion potion : list) {
                    if (potion.effect.getEffectType().getIdAsString().equals(effect.effect().getIdAsString()))
                        potion.anim.setDirection(Direction.BACKWARDS);
                }
            }

            case PlayerRespawnS2CPacket p -> list.clear();
            case GameJoinS2CPacket p -> list.clear();
            default -> {}
        }
    }

    @Override
    public void drawDraggable(DrawContext context) {
        if (Hud.getInstance().potionsSide.isValue()) {
            if (!sideWasEnabled) {
                normalX = getX();
                normalY = getY();
                sideWasEnabled = true;
            }
            setX(6);
            setY(Math.max(4, (context.getScaledWindowHeight() - getHeight()) / 2));
        } else if (sideWasEnabled) {
            setX(normalX);
            setY(normalY);
            sideWasEnabled = false;
        }

        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        List<Potion> displayed = list.isEmpty() ? PREVIEW : list;
        if (HudKit.isHud2()) drawRows(context, matrix, displayed);
        else drawList(context, matrix, displayed);
    }

    private void drawList(DrawContext context, MatrixStack matrix, List<Potion> displayed) {
        FontRenderer font = HudKit.font(11);
        positive.clear();
        negative.clear();
        float width = MIN_WIDTH;
        for (Potion potion : displayed) {
            potion.refresh();
            (beneficial(potion) ? positive : negative).add(potion);
            potion.chip = chipWidth(font, potion.duration);
            width = Math.max(width, 14.0F + HudKit.width(font, potion.label) + 4.0F
                    + potion.chip + 6.0F);
        }
        setWidth((int) Math.ceil(width));
        float x = getX();
        float y = getY();
        float bottom = y + 13.5F;
        if (!positive.isEmpty()) bottom = sectionEnd(positive, bottom) + SECTION_GAP;
        if (!negative.isEmpty()) bottom = sectionEnd(negative, bottom) + SECTION_GAP;
        setHeight((int) Math.ceil(bottom - SECTION_GAP + 11.0F - y));

        HudKit.panel(matrix, x, y, getWidth(), getHeight());
        HudKit.text(matrix, HudKit.font(12), 12, "Potions", x + 6.0F, y + 3.5F, HudKit.TEXT);
        HudKit.iconRight(context, HudKit.POTION, x + getWidth() - 6.0F, HudKit.headerCenter(y), HudKit.HEADER_ICON, HudKit.accent());

        float top = y + 13.5F;
        if (!positive.isEmpty()) top = drawSection(context, matrix, font, "POSITIVE", positive, x, top) + SECTION_GAP;
        if (!negative.isEmpty()) drawSection(context, matrix, font, "NEGATIVE", negative, x, top);
    }

    private float sectionEnd(List<Potion> potions, float top) {
        float rowTop = top + 7.0F;
        float count = 0.0F;
        for (Potion potion : potions) count += HudStyle.clamp01((float) potion.anim.getOutputValue());
        return rowTop + Math.max(0.0F, count - 1.0F) * ROW_STEP;
    }

    private float drawSection(DrawContext context, MatrixStack matrix, FontRenderer font, String title,
                              List<Potion> potions, float x, float top) {
        FontRenderer section = HudKit.font(7);
        float right = x + getWidth() - 6.0F;
        HudKit.text(matrix, section, 7, title, x + 6.0F, top, HudKit.SECTION);
        HudKit.textRight(matrix, section, 7, HudKit.number(potions.size()), right, top, HudKit.SECTION);
        float rowTop = top + 7.0F;
        float last = rowTop;
        for (Potion potion : potions) {
            float alpha = HudStyle.clamp01((float) potion.anim.getOutputValue());
            StatusEffectInstance effect = potion.effect;
            float currentTop = rowTop;
            float warning = expirationBlink(potion);
            HudStyle.withAlpha(alpha, () -> {
                HudKit.effect(context, effect.getEffectType(), x + 6.0F, currentTop + 1.0F, 4.5F);
                int nameColor = beneficial(potion) ? HudKit.TEXT : HudKit.DANGER;
                float nameX = x + 14.0F;
                nameX += HudKit.text(matrix, font, 11, potion.effectName, nameX, currentTop, nameColor);
                if (effect.getAmplifier() > 0) {
                    HudKit.text(matrix, font, 11, HudKit.number(effect.getAmplifier() + 1),
                            nameX + font.getStringWidth(" "), currentTop, HudKit.accent());
                }
                float chip = potion.chip;
                HudKit.chip(matrix, right - chip, currentTop - 0.5F, chip, 7.5F, 2.5F, HudKit.CHIP, HudKit.CHIP, 0.25F);
                HudKit.text(matrix, font, 11, potion.duration, right - chip + 2.5F, currentTop,
                        ColorUtil.multAlpha(HudKit.accent(), warning));
            });
            last = rowTop;
            rowTop += alpha * ROW_STEP;
        }
        return last;
    }

    private static boolean beneficial(Potion potion) {
        return potion.effect.getEffectType().value().isBeneficial();
    }

    private static float chipWidth(FontRenderer font, String duration) {
        return Math.max(16.0F, HudKit.width(font, duration) + 5.0F);
    }

    private static float expirationBlink(Potion potion) {
        if (potion.effect.isInfinite() || potion.remaining < 0 || potion.remaining > 120) return 1.0F;
        return MathUtil.blinking(1000, 8);
    }

    private final DimasikHud.Rows layout = new DimasikHud.Rows();

    private void drawRows(DrawContext context, MatrixStack matrix, List<Potion> displayed) {
        FontRenderer font = HudKit.font(13);
        float width = 63.0F;
        for (Potion potion : displayed) {
            potion.refresh();
            width = Math.max(width, DimasikHud.rowWidth(font, potion.label, potion.duration, true));
        }
        setWidth((int) Math.ceil(width));
        layout.update(displayed.size(), index -> displayed.get(index).anim.getOutputValue());
        setHeight((int) Math.ceil(layout.height()));
        float x = getX();
        float y = getY();
        DimasikHud.header(matrix, x, y, getWidth(), getHeight(), "E", "Potions");
        for (int i = 0; i < displayed.size(); i++) {
            Potion potion = displayed.get(i);
            StatusEffectInstance effect = potion.effect;
            float alpha = layout.alpha(i);
            float top = y + layout.top(i) - (1.0F - alpha) * DimasikHud.ROW_HEIGHT * 0.5F;
            HudStyle.withAlpha(alpha, () -> {
                DimasikHud.row(matrix, font, x, top, getWidth(), potion.label, potion.duration, true);
                HudKit.effect(context, effect.getEffectType(), x + 5.0F,
                        top + (DimasikHud.ROW_HEIGHT - DimasikHud.ROW_ICON) * 0.5F, DimasikHud.ROW_ICON);
            });
        }
    }

    private static String durationLabel(int ticks) {
        int mins = ticks / 1200;
        if (ticks < 0 || mins > 60) return "**:**";
        int seconds = ticks % 1200 / 20;
        return mins + ":" + (seconds < 10 ? "0" : "") + seconds;
    }

    private static Potion preview(RegistryEntry<StatusEffect> effect, int amplifier, int seconds) {
        Animation animation = new DecelerateAnimation().setMs(1).setValue(1.0F).complete();
        return new Potion(new StatusEffectInstance(effect, seconds * 20, amplifier), animation, seconds * 20);
    }

    protected static final List<Potion> PREVIEW = List.of(
            preview(StatusEffects.STRENGTH, 1, 90),
            preview(StatusEffects.FIRE_RESISTANCE, 0, 90),
            preview(StatusEffects.POISON, 0, 90),
            preview(StatusEffects.NAUSEA, 0, 90));

    protected static final class Potion {
        final StatusEffectInstance effect;
        final Animation anim;
        int remaining;
        int displayedSecond = Integer.MIN_VALUE;
        float chip;
        String effectName, label, duration;

        Potion(StatusEffectInstance effect, Animation anim, int ticks) {
            this.effect = effect;
            this.anim = anim;
            remaining = ticks;
        }

        void refresh() {
            String name = HudKit.effectName(effect.getEffectType().value());
            if (!name.equals(effectName)) {
                effectName = name;
                label = effect.getAmplifier() > 0 ? name + " " + (effect.getAmplifier() + 1) : name;
            }
            if (remaining / 20 != displayedSecond) {
                displayedSecond = remaining / 20;
                duration = durationLabel(remaining);
            }
        }
    }
}
