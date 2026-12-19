package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.block.BlockUpdateEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.HashMap;
import java.util.Map;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class XRay extends Module {
    // Store draw data in the map's original order. Test each occupied chunk
    // once before testing the individual expanded bounds within that chunk.
    private static final class Group {
        net.minecraft.util.math.Box bounds;
        boolean visible;
    }
    private record Draw(BlockPos pos, int color, net.minecraft.util.math.Box bounds, Group group) {}
    java.util.ArrayList<Draw> ordered = new java.util.ArrayList<>();
    it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Group> groups = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();

    private void invalidateDraws() {
        if (!ordered.isEmpty()) ordered.clear();
        if (!groups.isEmpty()) groups.clear();
    }

    private void prepareDraws() {
        for (Map.Entry<BlockPos, BlockState> entry : map.entrySet()) {
            BlockPos pos = entry.getKey();
            long key = chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
            Group group = groups.get(key);
            if (group == null) {
                group = new Group();
                groups.put(key, group);
            }
            var bounds = new net.minecraft.util.math.Box(pos).expand(1.0);
            group.bounds = group.bounds == null ? bounds : group.bounds.union(bounds);
            ordered.add(new Draw(pos, getColorByBlock(entry.getValue()), bounds, group));
        }
    }

    Map<BlockPos, BlockState> map = new HashMap<>();
    Map<Long, java.util.Set<BlockPos>> chunks = new HashMap<>();

    private static long chunkKey(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private void forget(BlockPos pos) {
        if (map.remove(pos) == null) return;
        invalidateDraws();
        long key = chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
        var entries = chunks.get(key);
        if (entries != null && entries.remove(pos) && entries.isEmpty()) chunks.remove(key);
    }
    Reference2ObjectOpenHashMap<Block, String> names = new Reference2ObjectOpenHashMap<>();
    Reference2IntOpenHashMap<Block> colors = new Reference2IntOpenHashMap<>();

    SelectSetting modeSetting = new SelectSetting("Mode", "Operating mode for XRay").value("Block Update");
    MultiSelectSetting blockTypeSetting = new MultiSelectSetting("Blocks", "Blocks that will be displayed")
            .value("Ancient Debris", "Diamond", "Emerald", "Iron", "Gold");

    public XRay() {
        super("XRay", ModuleCategory.RENDER);
        setup(modeSetting, blockTypeSetting);
        colors.defaultReturnValue(Integer.MIN_VALUE);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        if (map.isEmpty()) return;
        boolean ancientDebris = blockTypeSetting.isSelected("Ancient Debris");
        boolean diamond = blockTypeSetting.isSelected("Diamond");
        boolean emerald = blockTypeSetting.isSelected("Emerald");
        boolean iron = blockTypeSetting.isSelected("Iron");
        boolean gold = blockTypeSetting.isSelected("Gold");
        if (!ancientDebris && !diamond && !emerald && !iron && !gold) return;
        if (ordered.isEmpty()) prepareDraws();
        var frustum = ru.recoin.common.util.bot.BotViewRenderer.isRendering() ? null : Render3DUtil.getWorldFrustum();
        if (frustum != null) {
            for (Group group : groups.values()) group.visible = frustum.isVisible(group.bounds);
        }
        for (int i = 0; i < ordered.size(); i++) {
            Draw entry = ordered.get(i);
            if (frustum != null && !entry.group.visible) continue;
            int color = entry.color;
            boolean visible = switch (color) {
                case 0xFFA67554 -> ancientDebris;
                case 0xFF197B81 -> diamond;
                case 0xFF41871B -> emerald;
                case 0xFF754C1F -> iron;
                case 0xFFC5B938 -> gold;
                default -> false;
            };
            if (visible && (frustum == null || frustum.isVisible(entry.bounds))) {
                Render3DUtil.drawBlockBox(entry.pos, color, 1);
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        map.clear();
        chunks.clear();
        invalidateDraws();
    }

    @EventHandler
    public void onBlockUpdate(BlockUpdateEvent e) {
        BlockState state = e.state();
        BlockPos pos = e.pos();
        switch (e.type()) {
            case BlockUpdateEvent.Type.UPDATE -> {
                BlockState previous = map.get(pos);
                if (previous == null) {
                    if (getColorByBlock(state) != -1) {
                        BlockPos stable = pos.toImmutable();
                        map.put(stable, state);
                        invalidateDraws();
                        chunks.computeIfAbsent(chunkKey(pos.getX() >> 4, pos.getZ() >> 4),
                                ignored -> new java.util.HashSet<>()).add(stable);
                    }
                } else if (!previous.equals(state)) {
                    forget(pos);
                }
            }
            case BlockUpdateEvent.Type.UNLOAD -> forget(pos);
        }
    }
    
    private int getColorByBlock(BlockState block) {
        Block type = block.getBlock();
        int cached = colors.getInt(type);
        if (cached != Integer.MIN_VALUE) return cached;
        String name = getBlockName(block).replace("deepslate ", "").replace("nether ", "");
        int color = switch (name) {
            case "ancient debris" -> 0xFFA67554;
            case "diamond" -> 0xFF197B81;
            case "emerald" -> 0xFF41871B;
            case "iron" -> 0xFF754C1F;
            case "gold" -> 0xFFC5B938;
            default -> -1;
        };
        colors.put(type, color);
        return color;
    }

    public void removeChunk(int chunkX, int chunkZ) {
        var entries = chunks.remove(chunkKey(chunkX, chunkZ));
        if (entries != null) {
            invalidateDraws();
            for (BlockPos pos : entries) map.remove(pos);
        }
    }

    private String getBlockName(BlockState state) {
        Block block = state.getBlock();
        String name = names.get(block);
        if (name == null) {
            name = block.asItem().toString().replace("minecraft:", "").replace("_ore", "").replace("_", " ");
            names.put(block, name);
        }
        return name;
    }
}
