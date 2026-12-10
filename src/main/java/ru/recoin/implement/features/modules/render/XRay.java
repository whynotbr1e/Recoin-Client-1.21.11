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
    Map<BlockPos, BlockState> map = new HashMap<>();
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
        for (Map.Entry<BlockPos, BlockState> entry : map.entrySet()) {
            int color = getColorByBlock(entry.getValue());
            boolean visible = switch (color) {
                case 0xFFA67554 -> ancientDebris;
                case 0xFF197B81 -> diamond;
                case 0xFF41871B -> emerald;
                case 0xFF754C1F -> iron;
                case 0xFFC5B938 -> gold;
                default -> false;
            };
            if (visible) {
                Render3DUtil.drawBlockBox(entry.getKey(), color, 1);
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        map.clear();
    }

    @EventHandler
    public void onBlockUpdate(BlockUpdateEvent e) {
        BlockState state = e.state();
        BlockPos pos = e.pos();
        switch (e.type()) {
            case BlockUpdateEvent.Type.UPDATE -> {
                if (getColorByBlock(state) != -1 && !map.containsKey(pos)) map.put(pos, state);
                if (map.containsKey(pos) && !map.get(pos).equals(state)) map.remove(pos);
            }
            case BlockUpdateEvent.Type.UNLOAD -> map.remove(pos);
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
        map.keySet().removeIf(pos -> (pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ);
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
