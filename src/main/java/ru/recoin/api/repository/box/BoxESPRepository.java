package ru.recoin.api.repository.box;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.block.BlockUpdateEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.HashMap;
import java.util.Map;

public class BoxESPRepository implements QuickLogger {
    private final Map<BlockPos, BoxEntry> boxes = new HashMap<>();
    public final Map<EntityType<?>, Integer> entities = new HashMap<>();
    public final Map<Block, Integer> blocks = new HashMap<>();
    public boolean drawFill = true;
    private static final long[] RESCAN_DELAYS = {1_000L, 3_000L, 6_000L, 12_000L};
    private long worldLoadedAt;
    private int rescanIndex = RESCAN_DELAYS.length;

    public BoxESPRepository(EventManager eventManager) {
        eventManager.register(this);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            boxes.clear();
            return;
        }

        if (rescanIndex < RESCAN_DELAYS.length && client.player != null
                && System.currentTimeMillis() - worldLoadedAt >= RESCAN_DELAYS[rescanIndex]) {
            rescanIndex++;
            blocks.keySet().forEach(this::refreshBlock);
        }

        boxes.entrySet().removeIf(entry ->
                !client.world.getBlockState(entry.getKey()).isOf(entry.getValue().block())
        );

        boxes.forEach((pos, entry) -> {
            entry.shape().getBoundingBoxes().forEach(shapeBox ->
                    Render3DUtil.drawBox(
                            shapeBox.offset(pos),
                            entry.color(),
                            1,
                            true,
                            drawFill,
                            false
                    )
            );
        });
        PlayerIntersectionUtil.streamEntities().filter(ent -> entities.containsKey(ent.getType()) && ent != client.player).forEach(ent -> {
            int entityColor = entities.get(ent.getType());
            int color = entityColor == 0 ? ColorUtil.getClientColor() : entityColor;
            Box box = ent.getBoundingBox().offset(MathUtil.interpolate(ent).subtract(ent.getEntityPos()));
            Render3DUtil.drawBox(box, color, 1);
        });
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        boxes.clear();
        worldLoadedAt = System.currentTimeMillis();
        rescanIndex = 0;
    }

    @EventHandler
    public void onBlockUpdate(BlockUpdateEvent e) {
        BlockPos pos = e.pos();
        BlockState state = e.state();
        Block block = state.getBlock();
        switch (e.type()) {
            case LOAD -> {
                if (blocks.containsKey(block)) putBox(pos, state, block);
            }
            case UPDATE -> {
                if (blocks.containsKey(block)) putBox(pos, state, block);
                else boxes.remove(pos);
            }
            case UNLOAD -> boxes.remove(pos);
        }
    }

    public void addBlock(Block block, int color) {
        blocks.put(block, color);
        refreshBlock(block);
    }

    public void removeBlock(Block block) {
        blocks.remove(block);
        boxes.entrySet().removeIf(entry -> entry.getValue().block() == block);
    }

    public void clearBlocks() {
        blocks.clear();
        boxes.clear();
    }

    public void removeChunk(int chunkX, int chunkZ) {
        boxes.keySet().removeIf(pos -> (pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ);
    }

    public void refreshBlock(Block block) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || !blocks.containsKey(block)) {
            return;
        }

        int centerX = client.player.getChunkPos().x;
        int centerZ = client.player.getChunkPos().z;
        int viewDistance = client.options.getViewDistance().getValue();

        for (int chunkX = centerX - viewDistance; chunkX <= centerX + viewDistance; chunkX++) {
            for (int chunkZ = centerZ - viewDistance; chunkZ <= centerZ + viewDistance; chunkZ++) {
                WorldChunk chunk = client.world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
                if (chunk == null || chunk.isEmpty()) {
                    continue;
                }
                chunk.forEachBlockMatchingPredicate(
                        state -> state.isOf(block),
                        (pos, state) -> putBox(pos.toImmutable(), state, block)
                );
            }
        }
    }

    private void putBox(BlockPos pos, BlockState state, Block block) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            return;
        }
        VoxelShape shape = state.getOutlineShape(client.world, pos);
        int blockColor = blocks.get(block);
        int color = blockColor == 0 ? ColorUtil.replAlpha(state.getMapColor(client.world, pos).color, 1F) : blockColor;
        boxes.put(pos.toImmutable(), new BoxEntry(block, shape, color));
    }

    private record BoxEntry(Block block, VoxelShape shape, int color) {
    }
}
