import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.world.BlockInteractionAim;

public final class AppleInteractionChecks {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        Box sapling = new Box(0.125, 0, 0.125, 0.875, 0.8, 0.875);
        for (BlockPos block : new BlockPos[]{new BlockPos(0, 64, 0), new BlockPos(-17, -20, 31)}) {
            Box placed = sapling.offset(block);
            for (Direction side : Direction.values()) {
                Vec3d face = BlockInteractionAim.faceCenter(sapling, block, side);
                Vec3d normal = Vec3d.of(side.getVector());
                Vec3d eye = face.add(normal.multiply(2.5));
                Vec3d end = face.subtract(normal.multiply(0.002));
                var hit = placed.raycast(eye, end);
                check(hit.isPresent(), "sapling face can be raycast from " + side);
                check(hit.orElseThrow().squaredDistanceTo(face) < 1.0E-12, "hit lies on actual outline face");
            }
            Vec3d top = BlockInteractionAim.faceCenter(sapling, block, Direction.UP);
            check(Math.abs(top.y - block.getY() - 0.8) < 1.0E-12, "sapling UP face is not block center");
            Vec3d ground = BlockInteractionAim.faceCenter(new Box(0, 0, 0, 1, 1, 1), block.down(), Direction.UP);
            check(Math.abs(ground.y - block.getY()) < 1.0E-12, "planting aims at actual ground top");
        }
        System.out.println("AppleFarm interaction geometry passed: " + checks);
    }
}
