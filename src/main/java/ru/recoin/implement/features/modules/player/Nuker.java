package ru.recoin.implement.features.modules.player;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Nuker extends Module {
    private static final BlockPos MINE_MIN = new BlockPos(-68, 69, 24);
    private static final BlockPos MINE_MAX = new BlockPos(-48, 78, 44);
    public BlockPos pos;
    private VoxelShape shape;

    private final BooleanSetting rotateSetting = new BooleanSetting("Rotate", "Break blocks lower than the player").setValue(true);
    private final SelectSetting mode = new SelectSetting("Mode", "Nuker target area")
            .value("Normal", "FunTime Mine").selected("Normal");
    private final BooleanSetting downSetting = new BooleanSetting("Down", "Break blocks lower than the player").setValue(true);
    private final ValueSetting radiusSetting = new ValueSetting("Radius", "Breaks blocks in a radius around you").setValue(3).range(1, 6);

    public Nuker() {
        super("Nuker", ModuleCategory.PLAYER);
        setup(mode, rotateSetting, downSetting, radiusSetting);
    }

    
    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        if (pos != null && shape != null && !shape.isEmpty())
            Render3DUtil.drawShape(pos, shape, ColorUtil.getClientColor(), 2);
    }

    
    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() == EventType.PRE) {
            BlockPos center = mc.player.getBlockPos();
            int radius = radiusSetting.getInt();
            int minimumY = downSetting.isValue() ? center.getY() - radius : center.getY();
            boolean mineOnly = mode.isSelected("FunTime Mine");
            Vec3d playerPos = mc.player.getEntityPos();
            BlockPos.Mutable candidate = new BlockPos.Mutable();
            BlockPos best = null;
            double bestPriority = Double.POSITIVE_INFINITY;
            for (int x = center.getX() - radius; x <= center.getX() + radius; x++) {
                for (int z = center.getZ() - radius; z <= center.getZ() + radius; z++) {
                    for (int y = minimumY; y <= center.getY() + radius; y++) {
                        if (!insideMine(x, y, z, mineOnly)) continue;
                        candidate.set(x, y, z);
                        BlockState state = mc.world.getBlockState(candidate);
                        if (!validBlock(state)) continue;
                        double priority = blockPriority(candidate, state, playerPos);
                        if (priority < bestPriority) {
                            bestPriority = priority;
                            best = candidate.toImmutable();
                        }
                    }
                }
            }
            pos = best;

            if (pos != null) {
                if (rotateSetting.isValue()) RotationController.INSTANCE.rotateTo(AngleUtil.calculateAngle(pos.toCenterPos()), RotationConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_1, this);
                shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
                mc.interactionManager.updateBlockBreakingProgress(pos, Direction.UP);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        }
    }

    
    private double blockPriority(BlockPos pos, BlockState state, Vec3d playerPos) {
        return switch (state.getBlock().getTranslationKey().replace("block.minecraft.", "")) {
            case "ancient_debris" -> 0;
            case "diamond_ore" -> 1;
            case "emerald_ore" -> 2;
            case "gold_ore" -> 3;
            case "iron_ore" -> 4;
            case "lapis_ore" -> 5;
            case "redstone_ore" -> 6;
            default -> {
                double dx = pos.getX() + 0.5D - playerPos.x;
                double dy = pos.getY() + 0.5D - playerPos.y;
                double dz = pos.getZ() + 0.5D - playerPos.z;
                yield dx * dx + dy * dy + dz * dz;
            }
        };
    }

    
    private boolean validBlock(BlockState state) {
        return !PlayerIntersectionUtil.isAir(state) && state.getBlock() != Blocks.WATER && state.getBlock() != Blocks.LAVA && state.getBlock() != Blocks.BEDROCK && state.getBlock() != Blocks.BARRIER;
    }

    private boolean insideMine(int x, int y, int z, boolean mineOnly) {
        return !mineOnly || (x >= MINE_MIN.getX() && x <= MINE_MAX.getX()
                && y >= MINE_MIN.getY() && y <= MINE_MAX.getY()
                && z >= MINE_MIN.getZ() && z <= MINE_MAX.getZ());
    }
}

