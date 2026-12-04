package ru.recoin.implement.features.modules.render;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.packet.PacketEvent;

import java.util.ArrayList;
import java.util.List;

public final class CooldownHotbar extends Module {
    private static final long HEAL_COOLDOWN_MS = 20_000L;
    private static final int COOLDOWN_COLOR = 0xFFFF3C3C;

    private long healCooldownEndMs;
    private int previousHealingPotionCount = -1;
    private long pendingHealingUseMs;
    private final List<QueuedSlot> queuedVanillaSlots = new ArrayList<>();

    public CooldownHotbar() {
        super("CooldownHotbar", "Cooldown Hotbar", ModuleCategory.RENDER);
    }

    public static CooldownHotbar getInstance() {
        return Instance.get(CooldownHotbar.class);
    }

    @Override
    public void activate() {
        previousHealingPotionCount = -1;
        healCooldownEndMs = 0L;
        pendingHealingUseMs = 0L;
    }

    @Override
    public void deactivate() {
        previousHealingPotionCount = -1;
        healCooldownEndMs = 0L;
        pendingHealingUseMs = 0L;
        queuedVanillaSlots.clear();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() || mc.player == null
                || !(event.getPacket() instanceof PlayerInteractItemC2SPacket packet)) return;
        ItemStack stack = packet.getHand() == net.minecraft.util.Hand.MAIN_HAND
                ? mc.player.getMainHandStack()
                : mc.player.getOffHandStack();
        if (isHealingPotion(stack)) pendingHealingUseMs = System.currentTimeMillis();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null) {
            previousHealingPotionCount = -1;
            healCooldownEndMs = 0L;
            return;
        }

        int currentCount = 0;
        for (ItemStack stack : mc.player.getInventory().getMainStacks()) {
            if (isHealingPotion(stack)) {
                currentCount += stack.getCount();
            }
        }

        ItemStack offhand = mc.player.getOffHandStack();
        if (isHealingPotion(offhand)) {
            currentCount += offhand.getCount();
        }

        long now = System.currentTimeMillis();
        if (previousHealingPotionCount >= 0 && currentCount < previousHealingPotionCount
                && now - pendingHealingUseMs <= 750L) {
            healCooldownEndMs = System.currentTimeMillis() + HEAL_COOLDOWN_MS;
            pendingHealingUseMs = 0L;
        }
        previousHealingPotionCount = currentCount;
    }

    public String getCooldownText(ItemStack stack) {
        if (!isState() || mc.player == null || stack == null || stack.isEmpty()) {
            return null;
        }

        long now = System.currentTimeMillis();
        if (isHealingPotion(stack) && healCooldownEndMs > now) {
            return String.valueOf(Math.max(1L, (long) Math.ceil((healCooldownEndMs - now) / 1000.0D)));
        }

        ItemCooldownManager manager = mc.player.getItemCooldownManager();
        if (!manager.isCoolingDown(stack)) {
            return null;
        }

        ItemCooldownManager.Entry entry = manager.entries.get(manager.getGroup(stack));
        if (entry != null) {
            int remainingTicks = Math.max(1, entry.endTick() - manager.tick);
            return String.valueOf(Math.max(1, (int) Math.ceil(remainingTicks / 20.0D)));
        }

        float progress = manager.getCooldownProgress(stack, 0.0F);
        return progress > 0.0F ? "1" : null;
    }

    public float getCooldownProgress(ItemStack stack) {
        if (!isState() || mc.player == null || stack == null || stack.isEmpty()) {
            return 0.0F;
        }

        long now = System.currentTimeMillis();
        if (isHealingPotion(stack) && healCooldownEndMs > now) {
            return MathHelper.clamp((healCooldownEndMs - now) / (float) HEAL_COOLDOWN_MS, 0.0F, 1.0F);
        }

        ItemCooldownManager manager = mc.player.getItemCooldownManager();
        return manager.isCoolingDown(stack)
                ? MathHelper.clamp(manager.getCooldownProgress(stack, 0.0F), 0.0F, 1.0F)
                : 0.0F;
    }

    public void renderCooldownText(DrawContext context, ItemStack stack, float slotX, float slotY) {
        String cooldownText = getCooldownText(stack);
        if (cooldownText == null) {
            return;
        }

        float scale = cooldownText.length() > 1 ? 1.15F : 1.3F;
        int textWidth = mc.textRenderer.getWidth(cooldownText);
        float baseX = slotX + (20.0F - textWidth * scale) / 2.0F;
        float baseY = slotY - 11.0F;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(baseX, baseY);
        context.getMatrices().scale(scale, scale);
        int shadow = 0xDC000000;
        context.drawText(mc.textRenderer, cooldownText, -1, 0, shadow, false);
        context.drawText(mc.textRenderer, cooldownText, 1, 0, shadow, false);
        context.drawText(mc.textRenderer, cooldownText, 0, -1, shadow, false);
        context.drawText(mc.textRenderer, cooldownText, 0, 1, shadow, false);
        context.drawTextWithShadow(mc.textRenderer, cooldownText, 0, 0, COOLDOWN_COLOR);
        context.getMatrices().popMatrix();
    }

    public void queueVanillaSlot(ItemStack stack, float slotX, float slotY) {
        if (!isState() || stack == null || stack.isEmpty()) {
            return;
        }
        queuedVanillaSlots.add(new QueuedSlot(stack, slotX, slotY));
    }

    public void renderQueuedVanillaSlots(DrawContext context) {
        try {
            for (int i = 0, size = queuedVanillaSlots.size(); i < size; i++) {
                QueuedSlot slot = queuedVanillaSlots.get(i);
                renderCooldownText(context, slot.stack(), slot.x(), slot.y());
            }
        } finally {
            queuedVanillaSlots.clear();
        }
    }

    public void clearQueuedVanillaSlots() {
        queuedVanillaSlots.clear();
    }

    private boolean isHealingPotion(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        PotionContentsComponent potion = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (potion == null) return false;
        for (StatusEffectInstance effect : potion.getEffects()) {
            if (effect.getEffectType().equals(StatusEffects.INSTANT_HEALTH)) return true;
        }
        return false;
    }

    private record QueuedSlot(ItemStack stack, float x, float y) {
    }
}
