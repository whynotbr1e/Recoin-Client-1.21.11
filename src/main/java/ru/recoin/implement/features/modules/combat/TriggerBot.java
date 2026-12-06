package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.MaceItem;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.other.Instance;
import ru.recoin.core.Main;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackPerpetrator;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RaytracingUtil;

import java.util.ArrayList;
import java.util.List;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TriggerBot extends Module {
    public static TriggerBot getInstance() {
        return Instance.get(TriggerBot.class);
    }

    private LivingEntity target = null;
    private long groundedSince = -1L;

    private final MultiSelectSetting attackSetting = new MultiSelectSetting("Attack setting", "Allows you to customize the attack")
            .value("Only Critical", "Crits Only Space", "Break Shield", "UnPress Shield", "No Attack When Eat",
                    "No Attack In Containers", "Only Weapon", "Ignore The Walls")
            .selected("Only Critical", "Break Shield", "No Attack When Eat", "No Attack In Containers");

    private final BooleanSetting onlyThroughPartialBlocks = new BooleanSetting("Only Through Partial Blocks",
            "Allows attacks only through non-full blocks while Ignore The Walls is enabled")
            .setValue(false).visible(() -> attackSetting.isSelected("Ignore The Walls"));

    private final BooleanSetting randomizeHits = new BooleanSetting("Рандомизировать удары", "Рандомизация высоты падения для критов")
            .setValue(false);

    private final SelectSetting sprintResetMode = new SelectSetting("Sprint Reset", "Selects sprint reset behavior before attack")
            .value("Off", "Legit", "FunTime", "Packet", "Ультра").selected("Legit");

    private final SelectSetting swingMode = new SelectSetting("Swing", "Sword swing animation on attack")
            .value("Default", "Smooth").selected("Smooth");

    public TriggerBot() {
        super("TriggerBot", "Trigger Bot", ModuleCategory.COMBAT);
        setup(attackSetting, onlyThroughPartialBlocks, randomizeHits, sprintResetMode, swingMode);
    }
    @Override
    public void deactivate() {
        target = null;
        groundedSince = -1L;
        Main.getInstance().getAttackPerpetrator().getAttackHandler().clearPacketSprintReset();
        Main.getInstance().getAttackPerpetrator().getAttackHandler().clearFunTimeSprintReset();
        Main.getInstance().getAttackPerpetrator().getAttackHandler().clearLegitSprintReset(this);
        super.deactivate();
    }
    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || !canAttackWithHeldItem()) {
            target = null;
            Main.getInstance().getAttackPerpetrator().getAttackHandler().clearPacketSprintReset();
            Main.getInstance().getAttackPerpetrator().getAttackHandler().clearLegitSprintReset(this);
            return;
        }

        boolean mace = mc.player.getMainHandStack().getItem() instanceof MaceItem;
        float range = 3.0F + (mace ? MaceHelper.getInstance().getTargetDistanceBonus() : 0.0F);
        boolean ignoreWalls = attackSetting.isSelected("Ignore The Walls");
        EntityHitResult result;
        if (ignoreWalls) {
            result = RaytracingUtil.raytraceEntity(range, AngleUtil.cameraAngle(),
                    entity -> !(entity instanceof net.minecraft.entity.player.PlayerEntity player)
                            || !FriendUtils.isFriend(player.getName().getString()));
        } else {
            HitResult hit = RaytracingUtil.raycastCrosshair(mc.player, range, range, 1.0F, AngleUtil.cameraAngle());
            result = hit instanceof EntityHitResult entityHit ? entityHit : null;
        }
        if (result instanceof EntityHitResult r && r.getEntity() instanceof LivingEntity hit
                && (hit instanceof net.minecraft.entity.player.PlayerEntity player
                && (FriendUtils.isFriend(player.getName().getString()) || AntiBot.isBot(player)))) {
            result = null;
        }
        if (result instanceof EntityHitResult r && r.getEntity() instanceof LivingEntity entity) {
            if (ignoreWalls && onlyThroughPartialBlocks.isValue()
                    && !RaytracingUtil.canSeeThroughPartialBlocks(mc.player.getEyePos(), r.getPos())) {
                target = null;
                Main.getInstance().getAttackPerpetrator().getAttackHandler().clearPacketSprintReset();
                Main.getInstance().getAttackPerpetrator().getAttackHandler().clearLegitSprintReset(this);
                return;
            }
            List<String> options = new ArrayList<>(attackSetting.getSelected());
            if (onlyThroughPartialBlocks.isValue() && ignoreWalls) options.add("Only Through Partial Blocks");
            if (options.contains("Only Critical") && isInWater()) {
                options.remove("Only Critical");
            }
            if (options.contains("Only Critical")
                    && options.contains("Crits Only Space")
                    && hasWaitedOnGroundForSplash()) {
                options.remove("Only Critical");
            }
            AttackPerpetrator.AttackPerpetratorConfigurable config = new AttackPerpetrator.AttackPerpetratorConfigurable(target = entity, AngleUtil.cameraAngle(),
                    mace ? 3.0F : 3.3F, options, new SelectSetting("Mode", "").value("Default"),
                    target.getBoundingBox(), sprintResetMode, randomizeHits.isValue(), false, this);
            if (config.isLegitSprintReset()) {
                Main.getInstance().getAttackPerpetrator().getAttackHandler().updateLegitSprintReset(config);
            } else {
                Main.getInstance().getAttackPerpetrator().getAttackHandler().clearLegitSprintReset(this);
            }
            Main.getInstance().getAttackPerpetrator().performAttack(config);
        } else {
            target = null;
            Main.getInstance().getAttackPerpetrator().getAttackHandler().clearPacketSprintReset();
            Main.getInstance().getAttackPerpetrator().getAttackHandler().updateLegitSprintReset(null);
        }
    }

    private boolean hasWaitedOnGroundForSplash() {
        if (mc.player == null || !mc.player.isOnGround()) {
            groundedSince = -1L;
            return false;
        }
        if (groundedSince < 0L) {
            groundedSince = System.currentTimeMillis();
        }
        return System.currentTimeMillis() - groundedSince >= 200L;
    }

    private boolean canAttackWithHeldItem() {
        if (!attackSetting.isSelected("Only Weapon")) {
            return true;
        }
        return mc.player.getMainHandStack().isIn(ItemTags.SWORDS)
                || mc.player.getMainHandStack().getItem() instanceof AxeItem
                || mc.player.getMainHandStack().getItem() instanceof MaceItem;
    }

    private boolean isInWater() {
        return mc.player != null
                && (mc.player.isTouchingWater()
                || mc.player.isSubmergedInWater()
                || mc.player.isSwimming());
    }
}
