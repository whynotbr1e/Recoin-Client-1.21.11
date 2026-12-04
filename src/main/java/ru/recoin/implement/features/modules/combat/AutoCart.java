package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.Block;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.task.TickSequence;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.StepAngleSmoothMode;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class AutoCart extends Module {
    public static AutoCart getInstance() {
        return Instance.get(AutoCart.class);
    }

    final BindSetting key = new BindSetting("Key", "Клавиша: рельса, ТНТ-вагонетка и выстрел огненным луком");
    final TickSequence sequence = new TickSequence();
    final RotationConfig rotationConfig = new RotationConfig(new StepAngleSmoothMode("AutoCart", 180.0F, 180.0F, 90.0F, 90.0F), true, true);

    Vec3d aimTarget;
    boolean holdingUseKey;
    @Getter
    boolean placing;

    public AutoCart() {
        super("AutoCart", "Auto Cart", ModuleCategory.COMBAT);
        setup(key);
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        reset();
        RotationController.INSTANCE.release(this);
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (e.screen() == null && e.action() == 1 && key.getKey() != -1 && e.isKeyDown(key.getKey())) startSequence();
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() != EventType.PRE || mc.player == null || aimTarget == null) return;
        Vec3d eye = mc.player.getEyePos();
        double dx = aimTarget.x - eye.x;
        double dy = aimTarget.y - eye.y;
        double dz = aimTarget.z - eye.z;
        double horizontal = Math.sqrt(dz * dz + dx * dx);
        float pitch = MathHelper.clamp((float) (-Math.toDegrees(MathHelper.atan2(dy, horizontal))), -89.0F, 89.0F);
        float yaw = (float) Math.toDegrees(MathHelper.atan2(dz, dx)) - 90.0F;
        Angle angle = new Angle(yaw, pitch);
        RotationController.INSTANCE.rotateTo(rotationConfig.createRotationPlan(angle, angle.toVector(), null, 1), 3,
                TaskPriority.HIGH_IMPORTANCE_3, this);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) {
            reset();
            return;
        }
        sequence.tick();
    }

    private void startSequence() {
        if (mc.player == null || mc.world == null || !sequence.isFinished()) return;
        BlockHitResult placement = findPlacementHit();
        if (placement == null) {
            message("§cНекуда поставить рельсу");
            return;
        }
        int railSlot = findRailSlot();
        int cartSlot = findHotbarSlot(Items.TNT_MINECART);
        int bowSlot = findFlameBowSlot();
        if (railSlot == -1 || cartSlot == -1 || bowSlot == -1) {
            message("§cВ хотбаре нужны рельсы, ТНТ-вагонетка и лук с «Огнём»");
            return;
        }
        if (mc.player.getProjectileType(mc.player.getInventory().getStack(bowSlot)).isEmpty()) {
            message("§cНет стрел");
            return;
        }

        BlockPos railPos = placement.getBlockPos().offset(placement.getSide());
        BlockHitResult cartHit = new BlockHitResult(Vec3d.ofCenter(railPos, -0.4375D), Direction.UP, railPos, false);
        Vec3d cartAim = Vec3d.ofCenter(railPos, -0.15D);
        int previousSlot = mc.player.getInventory().getSelectedSlot();
        aimTarget = placement.getPos();
        sequence.clear()
                .then(1, () -> {
                    mc.player.getInventory().setSelectedSlot(railSlot);
                    interactBlock(placement);
                })
                .then(0, () -> aimTarget = cartAim)
                .then(1, () -> {
                    mc.player.getInventory().setSelectedSlot(cartSlot);
                    interactBlock(cartHit);
                })
                .then(0, () -> mc.player.getInventory().setSelectedSlot(bowSlot))
                .then(0, () -> {
                    mc.options.useKey.setPressed(true);
                    holdingUseKey = true;
                })
                .then(20, this::releaseUseKey)
                .then(2, () -> {
                    mc.player.getInventory().setSelectedSlot(previousSlot);
                    aimTarget = null;
                });
    }

    private BlockHitResult findPlacementHit() {
        if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && canPlaceRailAt(hit.getBlockPos().offset(hit.getSide()))) {
            return hit;
        }
        BlockPos feet = mc.player.getBlockPos();
        if (canPlaceRailAt(feet)) return new BlockHitResult(Vec3d.ofCenter(feet, -0.5D), Direction.UP, feet.down(), false);
        return null;
    }

    private boolean canPlaceRailAt(BlockPos pos) {
        return mc.world.getBlockState(pos).isReplaceable() && Block.hasTopRim(mc.world, pos.down());
    }

    private void interactBlock(BlockHitResult hit) {
        placing = true;
        try {
            if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        } finally {
            placing = false;
        }
    }

    private void releaseUseKey() {
        if (holdingUseKey) {
            mc.options.useKey.setPressed(false);
            holdingUseKey = false;
        }
    }

    private void reset() {
        releaseUseKey();
        aimTarget = null;
        sequence.clear();
    }

    private int findRailSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isIn(ItemTags.RAILS)) return i;
        }
        return -1;
    }

    private int findHotbarSlot(net.minecraft.item.Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) return i;
        }
        return -1;
    }

    private int findFlameBowSlot() {
        for (int i = 0; i < 9; i++) {
            if (isFlameBow(mc.player.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private boolean isFlameBow(ItemStack stack) {
        if (!stack.isOf(Items.BOW) || !stack.hasEnchantments()) return false;
        var registry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        return EnchantmentHelper.getLevel(registry.getOrThrow(Enchantments.FLAME), stack) > 0;
    }

    private void message(String text) {
        if (mc.player != null) mc.player.sendMessage(QuickLogger.clientMessage(Text.literal("§5[AutoCart] §f" + text)), false);
    }
}
