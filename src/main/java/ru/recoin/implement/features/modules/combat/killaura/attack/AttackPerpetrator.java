package ru.recoin.implement.features.modules.combat.killaura.attack;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.MaceItem;
import net.minecraft.util.math.Box;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.Module;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.item.UsingItemEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

import java.util.List;

@Getter
public class AttackPerpetrator implements QuickImports {
    AttackHandler attackHandler = new AttackHandler();

    public void tick() {
        attackHandler.tick();
    }

    public void onPacket(PacketEvent e) {
        attackHandler.onPacket(e);
    }

    public void onUsingItem(UsingItemEvent e) {
        attackHandler.onUsingItem(e);
    }

    public void onPostMotion() {
        attackHandler.onPostMotion();
    }

    public void performAttack(AttackPerpetratorConfigurable configurable) {
        attackHandler.handleAttack(configurable);
    }

    public boolean performRecordedAttack(AttackPerpetratorConfigurable configurable) {
        return attackHandler.handleRecordedAttack(configurable);
    }

    @Getter
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    public static class AttackPerpetratorConfigurable {
        LivingEntity target;
        Angle angle;
        float maximumRange;
        boolean onlyCritical, critsOnlySpace, shouldBreakShield, shouldUnPressShield, randomizeHits,
                eatAndAttack, noAttackInContainers, maceAttack, sprintReset, ignoreWalls, partialBlocksOnly, adaptiveTiming;
        Box box;
        SelectSetting aimMode, sprintResetMode;
        Module attackOwner;

        public AttackPerpetratorConfigurable(LivingEntity target, Angle angle, float maximumRange, List<String> options,
                                             SelectSetting aimMode, Box box, SelectSetting sprintResetMode,
                                             boolean randomizeHits, boolean adaptiveTiming, Module attackOwner) {
            this.target = target;
            this.angle = angle;
            this.maximumRange = maximumRange;
            this.onlyCritical = options.contains("Only Critical");
            this.critsOnlySpace = options.contains("Crits Only Space");
            this.shouldBreakShield = options.contains("Break Shield");
            this.shouldUnPressShield = options.contains("UnPress Shield");
            this.randomizeHits = randomizeHits;
            this.eatAndAttack = options.contains("No Attack When Eat");
            this.noAttackInContainers = options.contains("No Attack In Containers");
            this.maceAttack = mc.player != null && mc.player.getMainHandStack().getItem() instanceof MaceItem;
            this.ignoreWalls = options.contains("Ignore The Walls");
            this.partialBlocksOnly = options.contains("Only Through Partial Blocks");
            this.box = box;
            this.aimMode = aimMode;
            this.sprintResetMode = sprintResetMode;
            this.sprintReset = sprintResetMode != null && !sprintResetMode.isSelected("Off");
            this.adaptiveTiming = adaptiveTiming;
            this.attackOwner = attackOwner;
        }



        public boolean isLegitSprintReset() {
            return sprintReset && sprintResetMode.isSelected("Legit");
        }

        public boolean isFunTimeSprintReset() {
            return sprintReset && sprintResetMode.isSelected("FunTime");
        }

        public boolean isPacketSprintReset() {
            return sprintReset && sprintResetMode.isSelected("Packet");
        }

        public boolean isNewSprintReset() {
            return sprintReset && sprintResetMode.isSelected("Новый");
        }

        public boolean isUltraSprintReset() {
            return sprintReset && sprintResetMode.isSelected("Ультра");
        }

        public boolean isRandomizeHits() {
            return randomizeHits;
        }

        public boolean isUseDynamicCooldown() {
            return false;
        }
    }
}
