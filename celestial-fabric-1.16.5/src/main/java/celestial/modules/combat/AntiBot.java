package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;

public final class AntiBot extends Module {
    public final Setting.Mode mode = add(new Setting.Mode("Режим", "Matrix", "Matrix", "Funtime", "UUID"));

    public AntiBot() {
        super("Anti Bot", "Детектит НПС/ботов от античита", Category.COMBAT);
    }

    public boolean isBot(PlayerEntity player) {
        if (player == null || mc.getNetworkHandler() == null) return false;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
        if (entry == null) return true;
        if (mode.is("Matrix")) {
            return player.getUuid().version() == 2 && entry.getLatency() == 0 && player.age < 40;
        }
        if (mode.is("UUID")) {
            return !player.getUuid().equals(PlayerEntity.getOfflinePlayerUuid(player.getEntityName())) && entry.getLatency() <= 0;
        }
        return false;
    }
}
