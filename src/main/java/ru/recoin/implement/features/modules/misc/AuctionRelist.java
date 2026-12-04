package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.render.AuctionHelper;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuctionRelist extends Module {

    private enum Phase {
        COOLDOWN,
        OPEN_AUCTION,
        OPEN_STORAGE,
        WAIT_RESULT
    }

    private static final long DEFAULT_COOLDOWN_MS = 60_000L;
    private static final long CYCLE_TIMEOUT_MS = 15_000L;

    Phase phase = Phase.COOLDOWN;
    long cooldownUntil;
    long nextActionAt;
    long startedAt;
    long resultDeadline;
    long pendingCooldownMs = -1L;

    public AuctionRelist() {
        super("AuctionRelist", "Auction Relist", ModuleCategory.MISC);
    }

    @Override
    public void activate() {
        phase = Phase.COOLDOWN;
        cooldownUntil = System.currentTimeMillis();
        pendingCooldownMs = -1L;
    }

    @Override
    public void deactivate() {
        phase = Phase.COOLDOWN;
        pendingCooldownMs = -1L;
    }

    public boolean isBusy() {
        return phase != Phase.COOLDOWN;
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.player.networkHandler == null) {
            return;
        }

        long now = System.currentTimeMillis();

        if (phase != Phase.COOLDOWN && pendingCooldownMs >= 0L) {
            closeScreen();
            scheduleCooldown(now, pendingCooldownMs);
            return;
        }

        if (phase != Phase.COOLDOWN && now - startedAt > CYCLE_TIMEOUT_MS) {
            closeScreen();
            scheduleCooldown(now, 5_000L);
            return;
        }

        switch (phase) {
            case COOLDOWN -> {
                if (now >= cooldownUntil) {
                    AutoSell autoSell = AutoSell.getInstance();
                    AuctionHelper helper = AuctionHelper.getInstance();
                    if (autoSell != null && autoSell.isRelistingAuction()
                            || helper != null && helper.isAutoSellActive()) return;
                    mc.player.networkHandler.sendChatCommand("ah");
                    phase = Phase.OPEN_AUCTION;
                    startedAt = now;
                    nextActionAt = now + 500L;
                }
            }
            case OPEN_AUCTION -> {
                if (now < nextActionAt || !(mc.currentScreen instanceof HandledScreen<?> screen)) {
                    return;
                }
                Slot storage = findSlotByName(screen, "\u0445\u0440\u0430\u043d\u0438\u043b\u0438\u0449", "storage");
                if (storage != null) {
                    clickSlot(screen, storage.id);
                    phase = Phase.OPEN_STORAGE;
                    nextActionAt = now + 500L;
                }
            }
            case OPEN_STORAGE -> {
                if (now < nextActionAt || !(mc.currentScreen instanceof HandledScreen<?> screen)) {
                    return;
                }
                Slot relist = findSlotByName(screen, "\u043f\u0435\u0440\u0435\u0432\u044b\u0441\u0442\u0430\u0432", "relist");
                if (relist != null) {
                    clickSlot(screen, relist.id);
                    phase = Phase.WAIT_RESULT;
                    pendingCooldownMs = -1L;
                    resultDeadline = now + 3_000L;
                }
            }
            case WAIT_RESULT -> {
                if (pendingCooldownMs >= 0L) {
                    closeScreen();
                    scheduleCooldown(now, pendingCooldownMs);
                } else if (now > resultDeadline) {
                    closeScreen();
                    scheduleCooldown(now, DEFAULT_COOLDOWN_MS);
                }
            }
            default -> {
            }
        }
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (phase == Phase.COOLDOWN || !(e.getPacket() instanceof GameMessageS2CPacket packet)) {
            return;
        }

        String message = packet.content().getString().toLowerCase();

        if (message.contains("\u043f\u043e\u0434\u043e\u0436\u0434\u0438\u0442\u0435")
                && (message.contains("\u0430\u0443\u043a\u0446\u0438\u043e\u043d") || message.contains("/ah"))) {
            int seconds = parseSeconds(message);
            if (seconds > 0) {
                pendingCooldownMs = seconds * 1000L + 250L;
            }
            return;
        }

        if (phase != Phase.WAIT_RESULT) {
            return;
        }

        if (message.contains("\u043f\u0435\u0440\u0435\u0432\u044b\u0441\u0442\u0430\u0432\u043b\u0435\u043d")) {
            pendingCooldownMs = DEFAULT_COOLDOWN_MS;
            return;
        }
    }

    private int parseSeconds(String message) {
        int idx = message.indexOf("\u043f\u043e\u0434\u043e\u0436\u0434\u0438\u0442\u0435");
        if (idx < 0) {
            return -1;
        }
        StringBuilder digits = new StringBuilder();
        for (int i = idx; i < message.length(); i++) {
            char c = message.charAt(i);
            if (Character.isDigit(c)) {
                digits.append(c);
            } else if (digits.length() > 0) {
                break;
            }
        }
        if (digits.length() == 0) {
            return -1;
        }
        try {
            return Integer.parseInt(digits.toString());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private void scheduleCooldown(long now, long ms) {
        phase = Phase.COOLDOWN;
        cooldownUntil = now + Math.max(1_000L, ms);
        pendingCooldownMs = -1L;
    }

    private void closeScreen() {
        if (mc.player != null) {
            mc.player.closeHandledScreen();
        }
    }

    private void clickSlot(HandledScreen<?> screen, int slotId) {
        if (mc.interactionManager == null) {
            return;
        }
        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
    }

    private Slot findSlotByName(HandledScreen<?> screen, String... keywords) {
        int containerSize = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack()) {
                continue;
            }
            String name = slot.getStack().getName().getString().toLowerCase();
            for (String keyword : keywords) {
                if (name.contains(keyword)) {
                    return slot;
                }
            }
        }
        return null;
    }
}
