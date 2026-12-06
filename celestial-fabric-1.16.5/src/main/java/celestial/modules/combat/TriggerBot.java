package celestial.modules.combat;

import celestial.CelestialClient;
import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

public final class TriggerBot extends Module {
    public final Setting.Mode sprintBypass = add(new Setting.Mode("Обход спринта", "Funtime", "Funtime", "Matrix", "None"));
    public final Setting.Bool onlyCrits = add(new Setting.Bool("Только криты", true));
    public final Setting.Bool playersOnly = add(new Setting.Bool("Только игроки", false));

    public TriggerBot() {
        super("Trigger Bot", "Автоматически бьет существо если оно на прицеле", Category.COMBAT);
    }

    @EventTarget
    public void onTick(Events.Tick event) {
        if (nullCheck() || mc.interactionManager == null || mc.currentScreen != null) return;
        if (!(mc.crosshairTarget instanceof EntityHitResult)) return;
        Entity target = ((EntityHitResult) mc.crosshairTarget).getEntity();
        if (!(target instanceof LivingEntity) || !target.isAlive()) return;
        if (playersOnly.is() && !(target instanceof PlayerEntity)) return;
        if (target instanceof PlayerEntity && CelestialClient.INSTANCE.friendManager.isFriend(target.getEntityName())) return;
        if (mc.player.getAttackCooldownProgress(0.5f) < 0.94f) return;
        if (onlyCrits.is() && (mc.player.isOnGround() || mc.player.fallDistance <= 0.05f)) return;

        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
    }
}
