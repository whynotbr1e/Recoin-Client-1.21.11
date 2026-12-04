package ru.recoin.implement.features.modules.player;

import net.minecraft.block.*;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;

import java.util.Set;

public final class OpenWalls extends Module {
    private static final Set<Class<?>> CONTAINER_BLOCKS = Set.of(
            ChestBlock.class,
            TrappedChestBlock.class,
            EnderChestBlock.class,
            BarrelBlock.class,
            ShulkerBoxBlock.class,
            FurnaceBlock.class,
            BlastFurnaceBlock.class,
            SmokerBlock.class,
            HopperBlock.class,
            DispenserBlock.class,
            DropperBlock.class,
            BrewingStandBlock.class,
            BeaconBlock.class,
            AnvilBlock.class,
            EnchantingTableBlock.class,
            CrafterBlock.class,
            CraftingTableBlock.class
    );

    public OpenWalls() {
        super("OpenWalls", "Open Walls", ModuleCategory.PLAYER);
    }

    public static OpenWalls getInstance() {
        return Instance.get(OpenWalls.class);
    }

    public BlockHitResult raycast(ClientPlayerEntity player) {
        Vec3d start = player.getCameraPosVec(1.0F);
        Vec3d end = start.add(player.getRotationVec(1.0F).multiply(player.getBlockInteractionRange()));
        return mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player) {
            @Override
            public VoxelShape getBlockShape(BlockState state, BlockView world, BlockPos pos) {
                for (Class<?> clazz : CONTAINER_BLOCKS) {
                    if (clazz.isInstance(state.getBlock())) {
                        return super.getBlockShape(state, world, pos);
                    }
                }
                return VoxelShapes.empty();
            }
        });
    }

    public boolean tryOpen() {
        if (!isState() || mc.player == null || mc.world == null || mc.interactionManager == null) return false;
        BlockHitResult hit = raycast(mc.player);
        if (hit.getType() == HitResult.Type.BLOCK) {
            ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            if (result.isAccepted()) {
                mc.player.swingHand(Hand.MAIN_HAND);
                return true;
            }
        }
        return false;
    }
}
