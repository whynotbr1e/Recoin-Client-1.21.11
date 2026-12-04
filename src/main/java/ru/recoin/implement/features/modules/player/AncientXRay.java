package ru.recoin.implement.features.modules.player;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.misc.AncientFarmer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AncientXRay extends Module {
    static int SEARCH_RADIUS = 28;
    static long CLICK_DELAY_MS = 50L;
    static int DEBRIS_COLOR = 0x8000FF00;
    static int[] DELAY_TICKS = {4, 10, 20, 40};

    Set<BlockPos> foundDebris = ConcurrentHashMap.newKeySet();
    Set<BlockPos> clickedDebris = ConcurrentHashMap.newKeySet();
    List<DelayBlock> delayedChecks = new ArrayList<>();
    java.util.Queue<Runnable> pendingUpdates = new java.util.concurrent.ConcurrentLinkedQueue<>();

    @NonFinal
    long lastClickTime;

    public AncientXRay() {
        super("AncientXRay", "Ancient XRay", ModuleCategory.MISC);
    }

    public static AncientXRay getInstance() {
        return Instance.get(AncientXRay.class);
    }

    public Set<BlockPos> getFoundDebris() {
        return Set.copyOf(foundDebris);
    }

    @Override
    public void activate() {
        clear();
        super.activate();
    }

    @Override
    public void deactivate() {
        clear();
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) {
            return;
        }

        Runnable update;
        while ((update = pendingUpdates.poll()) != null) update.run();

        Iterator<DelayBlock> iterator = delayedChecks.iterator();
        while (iterator.hasNext()) {
            DelayBlock delayBlock = iterator.next();
            delayBlock.ticks--;
            if (delayBlock.ticks <= 0) {
                checkBlocks(delayBlock.pos, SEARCH_RADIUS);
                iterator.remove();
            }
        }

        if (mc.getNetworkHandler() == null || System.currentTimeMillis() - lastClickTime <= CLICK_DELAY_MS) {
            return;
        }

        if (AncientFarmer.getInstance().isState()) {
            return;
        }

        for (BlockPos pos : foundDebris) {
            if (clickedDebris.contains(pos)) {
                continue;
            }

            clickedDebris.add(pos);
            startStopDestroy(pos);
            lastClickTime = System.currentTimeMillis();
            break;
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || foundDebris.isEmpty()) {
            return;
        }

        for (Iterator<BlockPos> iterator = foundDebris.iterator(); iterator.hasNext(); ) {
            BlockPos pos = iterator.next();
            if (!mc.world.getBlockState(pos).isOf(Blocks.ANCIENT_DEBRIS)) {
                iterator.remove();
                clickedDebris.remove(pos);
                continue;
            }

            Render3DUtil.drawBox(new Box(pos), DEBRIS_COLOR, 2.0F);
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.world == null || event.isSend()) {
            return;
        }

        Packet<?> packet = event.getPacket();
        if (packet instanceof ExplosionS2CPacket explosion) {
            BlockPos center = BlockPos.ofFloored(explosion.center());
            for (int ticks : DELAY_TICKS) {
                pendingUpdates.add(() -> delayedChecks.add(new DelayBlock(center.toImmutable(), ticks)));
            }
        } else if (packet instanceof BlockUpdateS2CPacket blockUpdate) {
            BlockPos pos = blockUpdate.getPos().toImmutable();
            Block block = blockUpdate.getState().getBlock();
            pendingUpdates.add(() -> handleBlockUpdate(pos, block));
        } else if (packet instanceof ChunkDeltaUpdateS2CPacket chunkDelta) {
            chunkDelta.visitUpdates((pos, state) -> {
                BlockPos immutable = pos.toImmutable();
                Block block = state.getBlock();
                pendingUpdates.add(() -> handleBlockUpdate(immutable, block));
            });
        }
    }

    private void startStopDestroy(BlockPos pos) {
        if (mc.getNetworkHandler() == null) {
            return;
        }

        mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, pos, Direction.UP));
        mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK, pos, Direction.UP));
    }

    private void handleBlockUpdate(BlockPos pos, Block block) {
        BlockPos immutable = pos.toImmutable();
        if (block == Blocks.ANCIENT_DEBRIS) {
            addDebrisIfValid(immutable, true);
        } else {
            foundDebris.remove(immutable);
            clickedDebris.remove(immutable);
        }
    }

    private void checkBlocks(BlockPos center, int radius) {
        if (mc.world == null) {
            return;
        }

        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    mutable.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    addDebrisIfValid(mutable.toImmutable(), false);
                }
            }
        }
    }

    private void addDebrisIfValid(BlockPos pos, boolean fromPacketUpdate) {
        if (!isValidDebris(pos) || !foundDebris.add(pos)) {
            return;
        }

        if (AncientFarmer.getInstance().isState()) {
            return;
        }

        Text message = Text.empty()
                .append(Text.literal("[AncientXRay] ").formatted(Formatting.GOLD))
                .append(Text.literal(fromPacketUpdate ? "Обломок найден " : "Обнаружен обломок: ").formatted(Formatting.WHITE))
                .append(Text.literal(pos.toShortString()).formatted(Formatting.YELLOW));
        mc.inGameHud.getChatHud().addMessage(ru.recoin.common.QuickLogger.clientMessage(message));
    }

    private boolean isValidDebris(BlockPos pos) {
        if (mc.world == null || !mc.world.getBlockState(pos).isOf(Blocks.ANCIENT_DEBRIS)) {
            return false;
        }

        return checkAirNearby(pos)
                && !checkQuartzOrGold(pos)
                && checkAirLavaNearbyBig(pos)
                && !checkDebrisNearby(pos);
    }

    private boolean checkDebrisNearby(BlockPos pos) {
        int count = 0;
        for (int x = -3; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 3; z++) {
                    if (mc.world.getBlockState(pos.add(x, y, z)).isOf(Blocks.ANCIENT_DEBRIS) && ++count > 6) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean checkAirNearby(BlockPos pos) {
        int count = 0;
        for (Direction direction : Direction.values()) {
            if (isOpenBlock(mc.world.getBlockState(pos.offset(direction)).getBlock()) && ++count >= 2) {
                return true;
            }
        }
        return false;
    }

    private boolean checkQuartzOrGold(BlockPos pos) {
        int count = 0;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    Block block = mc.world.getBlockState(pos.add(x, y, z)).getBlock();
                    if ((block == Blocks.NETHER_QUARTZ_ORE || block == Blocks.NETHER_GOLD_ORE) && ++count >= 4) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean checkAirLavaNearbyBig(BlockPos pos) {
        int count = 0;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (isOpenBlock(mc.world.getBlockState(pos.add(x, y, z)).getBlock()) && ++count >= 4) {
                        return true;
                    }
                }
            }
        }
        return count >= 4;
    }

    private boolean isOpenBlock(Block block) {
        return block == Blocks.AIR || block == Blocks.LAVA || block == Blocks.CAVE_AIR;
    }

    private void clear() {
        foundDebris.clear();
        clickedDebris.clear();
        delayedChecks.clear();
        pendingUpdates.clear();
        lastClickTime = 0L;
    }

    private static class DelayBlock {
        BlockPos pos;
        int ticks;

        DelayBlock(BlockPos pos, int ticks) {
            this.pos = pos;
            this.ticks = ticks;
        }
    }
}
