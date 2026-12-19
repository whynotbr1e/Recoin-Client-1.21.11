package ru.recoin.implement.features.modules.render;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.*;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public final class BlockESP extends Module {
    private static final int REGION_SECTIONS_PER_TICK = 32;
    private static final int REGION_MATCHING_SECTIONS_PER_TICK = 8;
    private static final String[] BLOCK_LABELS = {"Сундук", "Эндер сундук", "Шалкер", "Спавнер", "Бочка"};

    public final MultiSelectSetting blockTypes = new MultiSelectSetting("Блоки", "Блоки для подсветки")
            .value("Сундук", "Эндер сундук", "Шалкер", "Спавнер", "Бочка", "Приваты");
    public final ValueSetting regionRadius = new ValueSetting("Радиус", "Приваты")
            .setValue(32).range(10, 32).step(1).visible(() -> blockTypes.isSelected("Приваты"));
    // Sections are already contiguous in scan order. Cull a group without reordering translucent draws.
    private static final int GROUP_SIZE = 32;
    private final List<Box> regionBounds = new ArrayList<>();
    private final List<Box> markedBounds = new ArrayList<>();
    private final List<Marked> markedBlocks = new ArrayList<>();
    private List<Box> regionBlocks = new ArrayList<>();
    private List<Box> pendingRegionBlocks = new ArrayList<>();
    private ClientWorld world;
    private long lastEntityScan;
    private long lastRegionScan;
    private RegionScan regionScan;
    private int lastRegionRadius;
    private int lastBlockMask;
    private final Int2IntOpenHashMap regionColorCache = new Int2IntOpenHashMap();

    public BlockESP() {
        super("BlockESP", "Block ESP", ModuleCategory.RENDER);
        setup(blockTypes, regionRadius);
        regionColorCache.defaultReturnValue(0);
    }

    @Override
    public void clearWorldState() {
        markedBounds.clear();
        regionBounds.clear();
        markedBlocks.clear();
        regionBlocks.clear();
        pendingRegionBlocks.clear();
        regionScan = null;
        lastEntityScan = lastRegionScan = 0L;
        lastRegionRadius = lastBlockMask = 0;
        world = null;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) { clearWorldState(); return; }
        if (world != mc.world) {
            clearWorldState();
            world = mc.world;
        }
        long now = System.currentTimeMillis();
        int mask = selectedBlockMask();
        if (mask != lastBlockMask || mask != 0 && now - lastEntityScan >= 300) {
            lastBlockMask = mask;
            lastEntityScan = now;
            if (mask == 0) {
                markedBlocks.clear();
                markedBounds.clear();
            } else if (scanBlockEntities(mask)) {
                rebuildBounds(markedBounds, markedBlocks.size(), false);
            }
        }

        if (!blockTypes.isSelected("Приваты")) {
            regionScan = null;
            pendingRegionBlocks.clear();
            regionBlocks.clear();
            lastRegionRadius = 0;
            return;
        }
        int radius = regionRadius.getInt();
        if (radius != lastRegionRadius || regionScan == null && now - lastRegionScan >= 500) {
            lastRegionRadius = radius;
            lastRegionScan = now;
            pendingRegionBlocks.clear();
            regionScan = new RegionScan(mc.player.getBlockPos(), radius, world);
        }
        if (regionScan != null && regionScan.advance(world, pendingRegionBlocks, regionBlocks)) {
            List<Box> previous = regionBlocks;
            regionBlocks = pendingRegionBlocks;
            rebuildBounds(regionBounds, regionBlocks.size(), true);
            pendingRegionBlocks = previous;
            pendingRegionBlocks.clear();
            regionScan = null;
        }
    }

    private void rebuildBounds(List<Box> groups, int count, boolean region) {
        if (count < GROUP_SIZE) { groups.clear(); return; }
        int group = 0;
        for (int first = 0; first < count; first += GROUP_SIZE, group++) {
            Box start = region ? regionBlocks.get(first) : markedBlocks.get(first).box();
            double x0 = start.minX, y0 = start.minY, z0 = start.minZ;
            double x1 = start.maxX, y1 = start.maxY, z1 = start.maxZ;
            for (int i = first + 1, end = Math.min(count, first + GROUP_SIZE); i < end; i++) {
                Box b = region ? regionBlocks.get(i) : markedBlocks.get(i).box();
                x0 = Math.min(x0, b.minX); y0 = Math.min(y0, b.minY); z0 = Math.min(z0, b.minZ);
                x1 = Math.max(x1, b.maxX); y1 = Math.max(y1, b.maxY); z1 = Math.max(z1, b.maxZ);
            }
            if (group == groups.size()) groups.add(new Box(x0, y0, z0, x1, y1, z1));
            else {
                Box b = groups.get(group);
                if (b.minX != x0 || b.minY != y0 || b.minZ != z0 || b.maxX != x1 || b.maxY != y1 || b.maxZ != z1)
                    groups.set(group, new Box(x0, y0, z0, x1, y1, z1));
            }
        }
        while (groups.size() > group) groups.removeLast();
    }

    private boolean scanBlockEntities(int mask) {
        boolean changed = false;
        int count = 0;
        int cx = mc.player.getBlockX() >> 4;
        int cz = mc.player.getBlockZ() >> 4;
        for (int x = cx - 8; x <= cx + 8; x++) {
            for (int z = cz - 8; z <= cz + 8; z++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(x, z);
                if (chunk == null) continue;
                if (chunk.getBlockEntities().isEmpty()) continue;
                var entries = ChunkRenderIndex.of(chunk).marked;
                for (int i = 0; i < entries.size(); i++) {
                    Marked entry = entries.get(i);
                    if ((mask & 1 << entry.type()) == 0) continue;
                    if (count == markedBlocks.size()) {
                        markedBlocks.add(entry);
                        changed = true;
                    } else if (markedBlocks.get(count) != entry) {
                        markedBlocks.set(count, entry);
                        changed = true;
                    }
                    count++;
                }
            }
        }
        if (count < markedBlocks.size()) {
            markedBlocks.subList(count, markedBlocks.size()).clear();
            changed = true;
        }
        return changed;
    }

    private static boolean sameBlock(Box box, int x, int y, int z) {
        return box.minX == x && box.minY == y && box.minZ == z;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null || world != mc.world) return;
        boolean regions = !regionBlocks.isEmpty() && blockTypes.isSelected("Приваты");
        if (markedBlocks.isEmpty() && !regions) return;
        Frustum frustum = Render3DUtil.getWorldFrustum();
        int mask = selectedBlockMask();
        for (int i = 0; i < markedBlocks.size(); i++) {
            if (i % GROUP_SIZE == 0 && frustum != null && !markedBounds.isEmpty()
                    && !frustum.isVisible(markedBounds.get(i / GROUP_SIZE))) {
                i += GROUP_SIZE - 1;
                continue;
            }
            Marked marked = markedBlocks.get(i);
            if ((mask & 1 << marked.type()) != 0 && (frustum == null || frustum.isVisible(marked.box()))) {
                Render3DUtil.drawBox(marked.box(), color(marked.type()), 1.5F, true, false, false);
            }
        }
        if (regions) {
            long now = System.currentTimeMillis();
            int playerY = mc.player.getBlockY();
            regionColorCache.clear();
            for (int i = 0; i < regionBlocks.size(); i++) {
                if (i % GROUP_SIZE == 0 && frustum != null && !regionBounds.isEmpty()
                        && !frustum.isVisible(regionBounds.get(i / GROUP_SIZE))) {
                    i += GROUP_SIZE - 1;
                    continue;
                }
                Box box = regionBlocks.get(i);
                if (frustum == null || frustum.isVisible(box)) {
                    int y = (int) box.minY;
                    int color = regionColorCache.get(y);
                    if (color == 0) {
                        color = regionColor(y, playerY, now);
                        regionColorCache.put(y, color);
                    }
                    Render3DUtil.drawBox(box, color, 1.5F, true, false, false);
                }
            }
        }
    }

    private int selectedBlockMask() {
        int mask = 0;
        for (int type = 0; type < BLOCK_LABELS.length; type++) {
            if (blockTypes.isSelected(BLOCK_LABELS[type])) mask |= 1 << type;
        }
        return mask;
    }

    static int type(BlockEntity entity) {
        if (entity instanceof ChestBlockEntity) return 0;
        if (entity instanceof EnderChestBlockEntity) return 1;
        if (entity instanceof ShulkerBoxBlockEntity) return 2;
        if (entity instanceof MobSpawnerBlockEntity) return 3;
        return entity instanceof BarrelBlockEntity ? 4 : -1;
    }

    private static int color(int type) {
        return switch (type) {
            case 0 -> 0xFFFF7979;
            case 1 -> 0xFF9435EC;
            case 2 -> 0xFF6C3FF1;
            case 3 -> 0xFFFFFFFF;
            default -> 0xFF6C3535;
        };
    }

    public static int regionColor(int y, int referenceY) {
        return regionColor(y, referenceY, System.currentTimeMillis());
    }

    private static int regionColor(int y, int referenceY, long now) {
        float hue = Math.floorMod(now + (referenceY - y) * 9L, 3000) / 3000.0F;
        if (hue > 0.5F) hue = 0.5F - (hue - 0.5F);
        return 0xFF000000 | Color.HSBtoRGB(hue + 0.5F, 0.5F, 1.0F) & 0xFFFFFF;
    }

    private static boolean isRegionBlock(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.DIAMOND_ORE || block == Blocks.EMERALD_ORE || block == Blocks.DIAMOND_BLOCK
                || block == Blocks.EMERALD_BLOCK || block == Blocks.GOLD_BLOCK || block == Blocks.IRON_BLOCK
                || block == Blocks.CHAIN_COMMAND_BLOCK;
    }

    record Marked(Box box, int type) { }

    private static final class RegionScan {
        private final int minX, minY, minZ, maxX, maxY, maxZ;
        private int sectionX, sectionY, sectionZ;

        private RegionScan(BlockPos center, int radius, ClientWorld world) {
            minX = center.getX() - radius;
            minY = Math.max(world.getBottomY(), center.getY() - radius);
            minZ = center.getZ() - radius;
            maxX = center.getX() + radius;
            maxY = Math.min(world.getTopYInclusive(), center.getY() + radius);
            maxZ = center.getZ() + radius;
            sectionX = minX >> 4;
            sectionY = minY >> 4;
            sectionZ = minZ >> 4;
        }

        private boolean advance(ClientWorld world, List<Box> results, List<Box> previous) {
            if (maxY < minY) return true;
            int scanned = 0;
            for (int visited = 0; visited < REGION_SECTIONS_PER_TICK && scanned < REGION_MATCHING_SECTIONS_PER_TICK; visited++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(sectionX, sectionZ);
                if (chunk != null) {
                    ChunkSection section = chunk.getSectionArray()[sectionY - (world.getBottomY() >> 4)];
                    if (!section.isEmpty() && section.hasAny(BlockESP::isRegionBlock)) {
                        scanSection(section, results, previous);
                        scanned++;
                    }
                }
                if (!nextSection()) return true;
            }
            return false;
        }

        private void scanSection(ChunkSection section, List<Box> results, List<Box> previous) {
            int x0 = sectionX << 4, y0 = sectionY << 4, z0 = sectionZ << 4;
            int firstX = Math.max(x0, minX), lastX = Math.min(x0 + 15, maxX);
            int firstY = Math.max(y0, minY), lastY = Math.min(y0 + 15, maxY);
            int lastZ = Math.min(z0 + 15, maxZ);
            for (int z = Math.max(z0, minZ); z <= lastZ; z++) {
                for (int y = firstY; y <= lastY; y++) {
                    for (int x = firstX; x <= lastX; x++) {
                        if (isRegionBlock(section.getBlockState(x - x0, y - y0, z - z0))) {
                            // Reuse immutable boxes only when both position and scan order match.
                            int index = results.size();
                            Box old = index < previous.size() ? previous.get(index) : null;
                            results.add(old != null && sameBlock(old, x, y, z)
                                    ? old : new Box(x, y, z, x + 1, y + 1, z + 1));
                        }
                    }
                }
            }
        }

        private boolean nextSection() {
            if (++sectionX <= maxX >> 4) return true;
            sectionX = minX >> 4;
            if (++sectionY <= maxY >> 4) return true;
            sectionY = minY >> 4;
            return ++sectionZ <= maxZ >> 4;
        }
    }
}
