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
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Potions extends AbstractDraggable {
    protected final List<Potion> list = new ArrayList<>();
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
        drawRows(context, matrix, list.isEmpty() ? PREVIEW : list);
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
