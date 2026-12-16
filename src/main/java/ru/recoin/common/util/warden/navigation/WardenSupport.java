package ru.recoin.common.util.warden.navigation;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.player.InputEvent;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class WardenSupport {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private WardenSupport() {}

    public static class WardenBoolean extends BooleanSetting {
        public WardenBoolean(String name, String description, boolean value) {
            super(name, description);
            setValue(value);
        }
        public boolean isChecked() { return isValue(); }
        public WardenBoolean withVisibility(java.util.function.Supplier<Boolean> visibility) { visible(visibility); return this; }
    }

    public static class WardenNumber extends ValueSetting {
        public WardenNumber(String name, String description, double value, double min, double max, double step) {
            super(name, description);
            range((float) min, (float) max);
            step((float) step);
            setValue((float) value);
        }
        public int intValue() { return getInt(); }
        public WardenNumber withVisibility(java.util.function.Supplier<Boolean> visibility) { visible(visibility); return this; }
    }

    public static class WardenMode extends SelectSetting {
        public WardenMode(String name, String description, String selected, String... values) {
            super(name, description);
            value(values);
            selected(selected);
        }
        public WardenMode withVisibility(java.util.function.Supplier<Boolean> visibility) { visible(visibility); return this; }
    }

    public static class WardenText extends TextSetting {
        public WardenText(String name, String description) { super(name, description); setText(""); }
        public String getValue() { return getText(); }
        public WardenText withLengthRange(int min, int max) { setMin(min); setMax(max); return this; }
        public WardenText withVisibility(java.util.function.Supplier<Boolean> visibility) { visible(visibility); return this; }
    }

    public static class WardenButton extends ButtonSetting {
        public WardenButton(String name, String description) { super(name, description); }
        public WardenButton withButtonLabel(String label) { setButtonName(label); return this; }
        public WardenButton onClick(Runnable action) { setRunnable(action); return this; }
    }

    public static final class WardenTimer {
        private long startedAtMillis = System.currentTimeMillis();
        public void reset() { startedAtMillis = System.currentTimeMillis(); }
        public boolean hasElapsed(double duration) { return elapsedMillis() >= duration; }
        public boolean hasExceededMillis(long duration) { return elapsedMillis() > duration; }
        public long elapsedMillis() { return System.currentTimeMillis() - startedAtMillis; }
        public long getStartedAtMillis() { return startedAtMillis; }
        public void delayStart(long delay) { startedAtMillis = System.currentTimeMillis() + delay; }
    }

    public record LookAngle(float yaw, float pitch) {
        public float getMagnitude() { return yaw; }
        public float getMagnitudeAA() { return pitch; }
    }

    public record TurnSpeed(float yaw, float pitch, float returnYaw, float returnPitch) {}
    public enum ReturnMode { EMPTY }

    public static final class WardenAngles {
        public static LookAngle getRotationForVec3d(Vec3d direction) {
            return new LookAngle((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90.0F,
                    (float) -Math.toDegrees(Math.atan2(direction.y, Math.hypot(direction.x, direction.z))));
        }
    }

    public static final class WardenRotation {
        private static final Map<ClientPlayNetworkHandler, WardenRotation> CONTEXTS = new WeakHashMap<>();
        private float yawVelocity;
        private float pitchVelocity;
        public static WardenRotation getInstance() {
            return CONTEXTS.computeIfAbsent(mc.getNetworkHandler(), key -> new WardenRotation());
        }
        public void updateStateForRotation(LookAngle angle, TurnSpeed speed, long duration) {
            if (mc.player == null) return;
            float yaw = MathHelper.wrapDegrees(angle.yaw - mc.player.getYaw());
            float pitch = angle.pitch - mc.player.getPitch();
            yawVelocity = ru.recoin.common.navigation.control.SmoothTurn.step(yaw, yawVelocity, Math.min(12.0F, speed.yaw), 2.4F);
            pitchVelocity = ru.recoin.common.navigation.control.SmoothTurn.step(pitch, pitchVelocity, Math.min(6.0F, speed.pitch), 1.2F);
            mc.player.setYaw(mc.player.getYaw() + yawVelocity);
            mc.player.setPitch(MathHelper.clamp(mc.player.getPitch() + pitchVelocity, -90, 90));
        }
        public void updateStateForRotationC(LookAngle angle, TurnSpeed speed, long duration, ReturnMode mode) {
            updateStateForRotation(angle, speed, duration);
        }
        public void updateStateA() {
            yawVelocity = pitchVelocity = 0.0F;
            if (mc.player != null) NavigationManager.getInstance().getRotationController().reset();
        }
    }

    public static final class WardenRandom {
        public static float randomFloat(float min, float max) { return min + ThreadLocalRandom.current().nextFloat() * (max - min); }
    }

    public static final class WardenMessages {
        public static void updateStateForTextE(String message) {
            if (mc.player != null) mc.player.sendMessage(net.minecraft.text.Text.literal("§bAutoWarden §7» §r" + message.replace('&', '§')), false);
        }
        public static void updateStateForText(String command) { WardenNavigation.command(command); }
    }

    public static final class WardenInventoryQueue {
        private static final WardenInventoryQueue INSTANCE = new WardenInventoryQueue();
        public static WardenInventoryQueue getInstance() { return INSTANCE; }
        public boolean checkState() { return mc.player != null && !mc.player.currentScreenHandler.getCursorStack().isEmpty(); }
        public void updateStateForCountB(int from, int to, int delay) {
            if (mc.player == null || mc.interactionManager == null || from < 0 || to < 0 || from == to || checkState()) return;
            int slot = WardenInventory.getCountForCount(from);
            if (to < 9) {
                WardenInventory.updateStateForCountF(slot, to, SlotActionType.SWAP, false);
            } else {
                int target = WardenInventory.getCountForCount(to);
                if (slot < 0 || target < 0) return;
                WardenInventory.updateStateForCountF(slot, 0, SlotActionType.PICKUP, false);
                WardenInventory.updateStateForCountF(target, 0, SlotActionType.PICKUP, false);
                WardenInventory.updateStateForCountF(slot, 0, SlotActionType.PICKUP, false);
            }
        }
    }

    public static final class WardenMovement {
        private static final Map<ClientPlayNetworkHandler, WardenMovement> CONTEXTS = new WeakHashMap<>();
        private int pausedTicks;
        public static WardenMovement getInstance() {
            return CONTEXTS.computeIfAbsent(mc.getNetworkHandler(), key -> new WardenMovement());
        }
        public void pauseForTicks(int ticks) { pausedTicks = Math.max(0, ticks); }
        public void tick() { if (pausedTicks > 0) pausedTicks--; }
        public void apply(InputEvent event) { if (pausedTicks > 0) event.inputNonePreservingSneak(); }
    }

    public static final class WardenNavigation {
        public static void command(String command) {
            WardenBaritone.command(command);
        }
        public static void wardenProfile(boolean enabled, String[] options) {
            WardenBaritone.profile(enabled, options);
        }
        public static void enforceNoBreak() {
            WardenBaritone.enforceNoBreak();
        }
        public static boolean active(BotSession session) { return WardenBaritone.active(); }
        public static boolean goalIs(BotSession session, BlockPos goal) { return WardenBaritone.goalIs(goal); }
        public static boolean hasPath(BotSession session) { return WardenBaritone.hasPath(); }
        public static boolean calculating(BotSession session) { return WardenBaritone.calculating(); }
        public static boolean failedSince(BotSession session, long time) { return WardenBaritone.failedSince(time); }
    }

    public static final class WardenDrawing {
        public static void line(Matrix4f matrix, Vec3d from, Vec3d to, int color) { Render3DUtil.drawLine(from, to, color, 1.0F, false); }
        public static void boxOutline(Matrix4f matrix, Box box, int color) { Render3DUtil.drawBox(box, color, 1.0F, true, false, false); }
    }

    public static final class WardenReconnect {
        private record Pending(Module module, String name, String address, boolean active, Consumer<Module> resumed) {}
        private static final Map<String, Pending> PENDING = new java.util.concurrent.ConcurrentHashMap<>();
        private static final ThreadLocal<Boolean> LEAVING = ThreadLocal.withInitial(() -> false);
        private static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(action -> {
            Thread thread = new Thread(action, "Recoin Warden reconnect");
            thread.setDaemon(true);
            return thread;
        });
        public static boolean leave(Module module, long delay, Consumer<Module> resumed) {
            BotSession session = BotSessions.contextSession();
            if (session == null) session = BotSessions.active();
            if (session == null || session.getAddress().isBlank()) return false;
            BotSession previous = session;
            String name = session.getName(), address = session.getAddress();
            boolean active = session.isActive();
            Pending pending = new Pending(module, name, address, active, resumed);
            if (PENDING.putIfAbsent(name.toLowerCase(java.util.Locale.ROOT), pending) != null) return false;
            ru.recoin.common.util.bot.BotPreferences.saveModule(name, module);
            ru.recoin.common.util.bot.BotPreferences.delayReconnect(name, Math.max(1000, delay) + 5000);
            EXECUTOR.execute(() -> mc.execute(() -> {
                if (!isPending(pending)) return;
                LEAVING.set(true);
                try {
                    if (previous.isActive()) module.setState(false);
                    BotSessions.disconnect(previous);
                    if (previous.isActive()) {
                        mc.disconnect(net.minecraft.text.Text.literal("AutoWarden: выход с лутом"));
                        mc.setScreen(new ru.recoin.implement.screens.menu.WardenReconnectScreen(name, System.currentTimeMillis() + Math.max(1000, delay)));
                    }
                }
                finally { LEAVING.remove(); }
            }));
            EXECUTOR.schedule(() -> mc.execute(() -> {
                if (!isPending(pending)) return;
                String error = BotSessions.connect(name, address);
                if (error != null) { cancel(name); return; }
                awaitReady(pending, System.currentTimeMillis() + 45000);
            }), Math.max(1000, delay), TimeUnit.MILLISECONDS);
            return true;
        }
        private static boolean isPending(Pending pending) { return PENDING.get(pending.name.toLowerCase(java.util.Locale.ROOT)) == pending; }
        public static void cancel(String name) { PENDING.remove(name.toLowerCase(java.util.Locale.ROOT)); }
        public static void cancelAll() { PENDING.clear(); }
        public static boolean hasPending(String name) { return PENDING.containsKey(name.toLowerCase(java.util.Locale.ROOT)); }
        public static void cancel(Module module) {
            if (!LEAVING.get()) PENDING.values().removeIf(pending -> pending.module == module);
        }
        private static void awaitReady(Pending pending, long deadline) {
            if (!isPending(pending)) return;
            BotSession session = BotSessions.find(pending.name);
            if (session == null || System.currentTimeMillis() > deadline || session.getState() == BotSession.State.DISCONNECTED) { cancel(pending.name); return; }
            if (session.getState() == BotSession.State.PLAYING) {
                cancel(pending.name);
                if (pending.active) BotSessions.switchTo(session);
                BotSessions.setModule(session, "AutoWarden", true);
                Module restored = BotSessions.module(session, "AutoWarden", false);
                if (restored != null) BotSessions.runIn(session, () -> pending.resumed.accept(restored));
                return;
            }
            EXECUTOR.schedule(() -> mc.execute(() -> awaitReady(pending, deadline)), 500, TimeUnit.MILLISECONDS);
        }
    }
}
