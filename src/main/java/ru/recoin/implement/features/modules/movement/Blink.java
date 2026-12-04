package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.math.Box;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class Blink extends Module {
    private final List<Packet<?>> packets = new CopyOnWriteArrayList<>();
    private final ru.recoin.api.feature.module.setting.implement.BooleanSetting onHit =
            new ru.recoin.api.feature.module.setting.implement.BooleanSetting("При ударе", "Сбрасывать очередь пакетов при ударе")
                    .setValue(true);
    private final ru.recoin.api.feature.module.setting.implement.ValueSetting delay =
            new ru.recoin.api.feature.module.setting.implement.ValueSetting("Задержка", "Задержка перед сбросом пакетов в секундах")
                    .setValue(0.1F).range(0.01F, 10.0F).step(0.01F)
                    .visible(() -> !onHit.isValue());
    private final ru.recoin.common.util.other.StopWatch timer = new ru.recoin.common.util.other.StopWatch();
    private Box box;

    public Blink() {
        super("Blink", ModuleCategory.MOVEMENT);
        setup(onHit, delay);
    }

    @Override
    public void activate() {
        box = mc.player != null ? mc.player.getBoundingBox() : null;
        timer.reset();
    }

    @Override
    public void deactivate() {
        packets.forEach(PlayerIntersectionUtil::sendPacketWithOutEvent);
        packets.clear();
    }

    @EventHandler
    public void onTick(ru.recoin.implement.events.player.TickEvent event) {
        if (!onHit.isValue() && delay.getValue() > 0.0F && timer.finished((long) (delay.getValue() * 1000L))) {
            flush();
            timer.reset();
        }
    }

    @EventHandler
    public void onAttack(ru.recoin.implement.events.player.AttackEvent event) {
        if (event.isPre() && onHit.isValue()) {
            flush();
            timer.reset();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (PlayerIntersectionUtil.nullCheck()) return;
        switch (e.getPacket()) {
            case PlayerRespawnS2CPacket respawn -> setState(false);
            case GameJoinS2CPacket join -> setState(false);
            case ClientStatusC2SPacket status when status.getMode().equals(ClientStatusC2SPacket.Mode.PERFORM_RESPAWN) ->
                    setState(false);
            case net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket status when onHit.isValue() && status.getStatus() == 2 && status.getEntity(mc.world) == mc.player -> {
                flush();
                timer.reset();
            }
            default -> {
                if (e.isSend()) {
                    packets.add(e.getPacket());
                    e.cancel();
                }
            }
        }
    }

    private void flush() {
        if (mc.player == null) return;
        packets.forEach(PlayerIntersectionUtil::sendPacketWithOutEvent);
        packets.clear();
        box = mc.player.getBoundingBox();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        if (box != null) {
            Render3DUtil.drawBox(box, ColorUtil.getClientColor(), 1);
        }
    }
}

