package ru.recoin.implement.features.modules.movement;

import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.SimulatedPlayer;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;

public class NoFall extends Module {
    private final SelectSetting mode = new SelectSetting("Обход", "Убирает урон от падения")
            .value("Grim 72", "Grim 73").selected("Grim 72");
    private transient int correctionTicks73;
    private transient int correctionTicks72;
    private transient boolean falling;
    private transient boolean awaitingCorrection;
    private transient long attemptTime = System.currentTimeMillis();
    private transient long glideTime = System.currentTimeMillis();
    private transient float timerRate = 1.0F;

    public NoFall() {
        super("NoFall", ModuleCategory.MOVEMENT);
        setup(mode);
    }

    public static float getTimerRate() {
        NoFall module = Instance.get(NoFall.class);
        return module != null && module.isState() && mc.player != null && mc.world != null
                && module.mode.isSelected("Grim 73") ? module.timerRate : 1.0F;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isReceive()) {
            if (event.getPacket() instanceof GameJoinS2CPacket
                    || event.getPacket() instanceof DisconnectS2CPacket
                    || event.getPacket() instanceof PlayerRespawnS2CPacket) {
                correctionTicks73 = 0;
                falling = false;
                awaitingCorrection = false;
                timerRate = 1.0F;
            }
            if (event.getPacket() instanceof PlayerPositionLookS2CPacket && awaitingCorrection) {
                if (mode.isSelected("Grim 72")) correctionTicks72 = 2;
                else if (mode.isSelected("Grim 73")) correctionTicks73 = 2;
                awaitingCorrection = false;
            }
        } else if (mc.player != null && mc.getNetworkHandler() != null
                && mode.isSelected("Grim 73") && event.getPacket() instanceof PlayerMoveC2SPacket packet
                && falling && packet.isOnGround() && correctionTicks73 == 0) {
            PlayerIntersectionUtil.sendPacketWithOutEvent(new PlayerMoveC2SPacket.OnGroundOnly(true, false));
            attemptTime = System.currentTimeMillis();
            awaitingCorrection = true;
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) {
            reset();
            return;
        }
        long now = System.currentTimeMillis();
        falling = mc.player.fallDistance > 3.0;
        if (mode.isSelected("Grim 72")) {
            if (correctionTicks72 > 0) correctionTicks72--;
            if (falling && !mc.player.isOnGround() && predictsLanding()
                    && now - glideTime >= 200L && mc.getNetworkHandler() != null) {
                PlayerIntersectionUtil.sendPacketWithOutEvent(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
                PlayerIntersectionUtil.sendPacketWithOutEvent(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
                glideTime = now;
                awaitingCorrection = true;
                attemptTime = now;
            }
            if (now - attemptTime >= 300L) {
                awaitingCorrection = false;
                correctionTicks72 = 0;
            }
        } else if (mode.isSelected("Grim 73")) {
            if (correctionTicks73 == 2) timerRate = 0.5F;
            if (correctionTicks73 <= 1) timerRate = 1.0F;
            if (correctionTicks73 > 0) correctionTicks73--;
            if (now - attemptTime >= 300L) {
                awaitingCorrection = false;
                correctionTicks73 = 0;
            }
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        int ticks = mode.isSelected("Grim 72") ? correctionTicks72 : correctionTicks73;
        if (awaitingCorrection || ticks == 2) event.setJumping(false);
        if (ticks == 1) event.setJumping(true);
    }

    private void reset() {
        correctionTicks73 = 0;
        correctionTicks72 = 0;
        falling = false;
        awaitingCorrection = false;
        timerRate = 1.0F;
    }

    private boolean predictsLanding() {
        SimulatedPlayer simulation = SimulatedPlayer.fromClientPlayer(
                SimulatedPlayer.SimulatedPlayerInput.fromClientPlayer(mc.player.getLastPlayerInput()));
        simulation.tick();
        return simulation.onGround;
    }

    @Override
    public void deactivate() {
        reset();
        super.deactivate();
    }
}
