package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;

public final class Velocity extends Module {
    public final Setting.Mode mode = add(new Setting.Mode("Режим", "Vanilla", "Vanilla", "Grim", "Funtime"));
    public final Setting.Bool cancelExplosion = add(new Setting.Bool("Отменять взрывы", true));

    public Velocity() {
        super("Velocity", "Редактирует ваше откидывание", Category.COMBAT);
    }

    @Override
    public String getSuffix() {
        return mode.get();
    }

    @EventTarget
    public void onPacket(Events.PacketEvent event) {
        if (nullCheck() || event.direction != Events.PacketEvent.Direction.RECEIVE) return;
        if (event.packet instanceof EntityVelocityUpdateS2CPacket) {
            EntityVelocityUpdateS2CPacket p = (EntityVelocityUpdateS2CPacket) event.packet;
            if (p.getId() == mc.player.getEntityId()) {
                event.cancel();
            }
        } else if (cancelExplosion.is() && event.packet instanceof ExplosionS2CPacket) {
            event.cancel();
        }
    }
}
