package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.Item;
import net.minecraft.network.packet.s2c.play.CooldownUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.Identifier;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.events.packet.PacketEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CoolDowns extends AbstractDraggable {
    private static final float MIN_WIDTH = 83.5F;
    private static final float ROW_STEP = 11.0F;
    private final List<CoolDown> displayed = new ArrayList<>();

    public static CoolDowns getInstance() {
        return Instance.getDraggable(CoolDowns.class);
    }

    public final List<CoolDown> list = new java.util.concurrent.CopyOnWriteArrayList<>();

    public CoolDowns() {
        super("Cooldowns", 120, 10, 84, 49, true);
    }

    @Override
    public boolean visible() {
        for (CoolDown coolDown : list) {
            if (!coolDown.anim.isFinished(Direction.BACKWARDS)) return true;
        }
        return PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        list.removeIf(c -> c.anim.isFinished(Direction.BACKWARDS));

        if (mc.player == null) {
            return;
        }

        for (CoolDown coolDown : list) {
            if (!mc.player.getItemCooldownManager().isCoolingDown(coolDown.stack)
                    || findCooldownStack(coolDown.group).isEmpty()) {
                coolDown.anim.setDirection(Direction.BACKWARDS);
            }
        }
    }

    @Override
    public void packet(PacketEvent e) {
        if (!e.isReceive() || !(e.getPacket() instanceof CooldownUpdateS2CPacket
                || e.getPacket() instanceof PlayerRespawnS2CPacket)) return;
        if (!mc.isOnThread()) {
            mc.execute(() -> packet(e));
            return;
        }
        if (PlayerIntersectionUtil.nullCheck()) {
            return;
        }

        switch (e.getPacket()) {

            case CooldownUpdateS2CPacket c -> {
                Identifier group = c.cooldownGroup();
                long cooldownMillis = Math.max(0L, c.cooldown()) * 50L;
                ItemStack stack = cooldownMillis > 0L ? findCooldownStack(group) : ItemStack.EMPTY;
                boolean active = !stack.isEmpty() && !isCrusherItem(stack);
                for (int i = 0; i < list.size(); i++) {
                    CoolDown coolDown = list.get(i);
                    if (!coolDown.group.equals(group)) continue;
                    if (active) {
                        coolDown.time.setMs(-cooldownMillis);
                        coolDown.anim.setDirection(Direction.FORWARDS);
                        list.set(i, new CoolDown(group, stack.copy(), coolDown.time, coolDown.anim, cooldownMillis));
                    } else {
                        coolDown.anim.setDirection(Direction.BACKWARDS);
                    }
                    return;
                }

                if (active) {
                    list.add(new CoolDown(group, stack.copy(), new StopWatch().setMs(-cooldownMillis),
                            NursultanHud.rowAnimation(), cooldownMillis));
                }
            }

            case PlayerRespawnS2CPacket p -> list.clear();

            default -> {
            }
        }
    }

    private ItemStack findCooldownStack(Identifier group) {
        ItemStack active = mc.player.getActiveItem();
        if (matchesCooldownGroup(active, group)) return active;
        ItemStack mainHand = mc.player.getMainHandStack();
        if (matchesCooldownGroup(mainHand, group)) return mainHand;
        ItemStack offHand = mc.player.getOffHandStack();
        if (matchesCooldownGroup(offHand, group)) return offHand;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (matchesCooldownGroup(stack, group)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private boolean matchesCooldownGroup(ItemStack stack, Identifier group) {
        return !stack.isEmpty() && mc.player.getItemCooldownManager().getGroup(stack).equals(group);
    }

    private static boolean isCrusherItem(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        return name.contains("крушител") || name.contains("crusher");
    }

    @Override
    public void drawDraggable(DrawContext context) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        displayed.clear();
        displayed.addAll(list.isEmpty() && !NursultanHud.active() ? preview() : list);
        if (NursultanHud.active()) drawCompactRows(context, matrix);
        else drawList(context, matrix);
    }

    private final NursultanHud.Rows compactLayout = new NursultanHud.Rows();

    private void drawCompactRows(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(8);
        float width = 40.0F;
        boolean russian = ru.recoin.implement.features.modules.render.Hud.getInstance().isRussianLanguage();
        for (CoolDown coolDown : displayed) {
            width = Math.max(width, NursultanHud.rowWidth(font, name(font, coolDown), compactTime(coolDown, russian), true));
        }
        setWidth((int) Math.ceil(width));
        compactLayout.update(displayed.size(), index -> displayed.get(index).anim.getOutput().floatValue());
        setHeight((int) Math.ceil(compactLayout.height()));
        float x = getX();
        float y = getY();
        NursultanHud.rowsHeader(context, matrix, x, y, getWidth(), HudKit.CLOCK, "Cooldowns",
                displayed.size(), compactLayout::alpha);
        for (int i = 0; i < displayed.size(); i++) {
            CoolDown coolDown = displayed.get(i);
            float alpha = compactLayout.alpha(i);
            float top = y + compactLayout.top(i) - (1.0F - alpha) * NursultanHud.ROW_HEIGHT * 0.5F;
            HudStyle.withAlpha(alpha, () -> {
                NursultanHud.row(matrix, font, x, top, getWidth(), name(font, coolDown), compactTime(coolDown, russian), true);
                HudKit.item(context, coolDown.stack, x + getWidth() - 6.0F,
                        top + (NursultanHud.ROW_HEIGHT - NursultanHud.ROW_ICON) * 0.5F, NursultanHud.ROW_ICON);
            });
        }
    }

    private static String compactTime(CoolDown coolDown, boolean russian) {
        long seconds = (remainingMillis(coolDown) + 999L) / 1000L;
        String suffix = russian ? "с" : "s";
        if (seconds < 60L) return seconds + suffix;
        return seconds / 60L + (russian ? "м " : "m ") + seconds % 60L + suffix;
    }

    private void drawList(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(11);
        FontRenderer valueFont = HudKit.font(10);
        float width = MIN_WIDTH;
        float count = 0.0F;
        for (CoolDown coolDown : displayed) {
            width = Math.max(width, 14.5F + HudKit.width(font, name(font, coolDown)) + 2.5F
                    + chipWidth(valueFont, remaining(coolDown)) + 6.0F);
            count += HudStyle.clamp01(coolDown.anim.getOutput().floatValue());
        }
        setWidth((int) Math.ceil(width));
        setHeight((int) Math.ceil(16.0F + Math.max(1.0F, count) * ROW_STEP));

        float x = getX();
        float y = getY();
        float right = x + getWidth() - 6.0F;
        HudKit.panel(matrix, x, y, getWidth(), getHeight(), 0);
        HudStyle.text(matrix, HudKit.font(12), "Cooldowns", x + 6.0F, y + 4.0F, 8.0F, HudKit.TEXT);
        HudKit.iconRight(context, HudKit.CLOCK, right, y + 4.0F + 8.0F * 0.5F, HudKit.HEADER_ICON, HudKit.accent());

        float top = y + 14.0F;
        for (CoolDown coolDown : displayed) {
            float alpha = HudStyle.clamp01(coolDown.anim.getOutput().floatValue());
            float rowTop = top;
            String value = remaining(coolDown);
            float warning = warning(coolDown);
            HudStyle.withAlpha(alpha, () -> {
                HudKit.item(context, coolDown.stack, x + 6.0F, rowTop + 1.5F, 6.0F);
                float chip = chipWidth(valueFont, value);
                float nameWidth = right - chip - 2.5F - (x + 14.5F);
                String name = name(font, coolDown);
                if (HudKit.width(font, name) > nameWidth) {
                    name = font.trimToWidth(name, (int) (nameWidth - HudKit.width(font, "…"))) + "…";
                }
                HudStyle.text(matrix, font, name, x + 14.5F, rowTop, 9.0F, HudKit.TEXT);
                HudKit.chip(matrix, right - chip, rowTop, chip, 9.0F, 2.5F, HudKit.CHIP, HudKit.CHIP_OUTLINE, 0.35F);
                HudStyle.text(matrix, valueFont, value, right - chip * 0.5F - HudKit.width(valueFont, value) * 0.5F,
                        rowTop, 9.0F, ColorUtil.multAlpha(HudKit.accent(), warning));
            });
            top += alpha * ROW_STEP;
        }
    }

    private static String name(FontRenderer font, CoolDown coolDown) {
        StringBuilder label = new StringBuilder();
        font.findStyle(label, coolDown.stack.getFormattedName());
        return label.toString();
    }

    private static long remainingMillis(CoolDown coolDown) {
        return Math.max(0L, -coolDown.time.elapsedTime());
    }

    private static String remaining(CoolDown coolDown) {
        long millis = remainingMillis(coolDown);
        if (millis % 100L == 50L || millis >= 4_000_000L) {
            return String.format(Locale.ROOT, "%.1fs", millis / 1000.0F);
        }
        long tenths = (millis + 50L) / 100L;
        return (tenths / 10L) + "." + (tenths % 10L) + "s";
    }

    private static float warning(CoolDown coolDown) {
        return remainingMillis(coolDown) <= 5000L ? MathUtil.blinking(1000, 8) : 1.0F;
    }

    private static float chipWidth(FontRenderer font, String value) {
        return Math.max(18.0F, HudKit.width(font, value) + 6.0F);
    }

    private final List<CoolDown> preview = new ArrayList<>();

    protected List<CoolDown> preview() {
        if (preview.isEmpty() || preview.getFirst().time().elapsedTime() >= 0L) {
            preview.clear();
            preview.add(previewOf(Items.ENDER_PEARL, 8_200L, 15_000L));
            preview.add(previewOf(Items.GOLDEN_APPLE, 12_000L, 30_000L));
            preview.add(previewOf(Items.CHORUS_FRUIT, 2_400L, 20_000L));
            preview.add(previewOf(Items.END_CRYSTAL, 800L, 5_000L));
        }
        return preview;
    }

    private static CoolDown previewOf(Item item, long remaining, long total) {
        return new CoolDown(null, HudKit.defaultStack(item), new StopWatch().setMs(-remaining),
                new DecelerateAnimation().setMs(1).setValue(1.0F).complete(), total);
    }

    public record CoolDown(
            Identifier group,
            ItemStack stack,
            StopWatch time,
            ru.recoin.api.system.animation.Animation anim,
            long totalMillis
    ) {
    }
}
