package ru.recoin.implement.features.modules.render;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import ru.recoin.common.util.mining.MineBounds;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class MineHelper extends Module {
    private static final int BLOCKS_PER_TICK = 4096;
    private static final BlockPos MINE_MIN = new BlockPos(MineBounds.MIN_X, MineBounds.MIN_Y, MineBounds.MIN_Z);
    private static final BlockPos MINE_MAX = new BlockPos(MineBounds.MAX_X, MineBounds.MAX_Y, MineBounds.MAX_Z);

    private final MultiSelectSetting ores = new MultiSelectSetting("Ores", "Ores shown by the scanner")
            .value("Diamond", "Gold", "Iron", "Redstone", "Lapis",
                    "Coal", "Ancient Debris")
            .selected("Diamond", "Gold", "Iron", "Ancient Debris");
    private final Map<BlockPos, Integer> found = new HashMap<>();
    private int cursor;

    public MineHelper() {
        super("MineHelper", "Mine Helper", ModuleCategory.MISC);
        setup(ores);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!isMineWorld()) {
            cursor = 0;
            found.clear();
            return;
        }

        int sizeX = MINE_MAX.getX() - MINE_MIN.getX() + 1;
        int sizeY = MINE_MAX.getY() - MINE_MIN.getY() + 1;
        int sizeZ = MINE_MAX.getZ() - MINE_MIN.getZ() + 1;
        int total = sizeX * sizeY * sizeZ;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int n = 0; n < BLOCKS_PER_TICK && cursor < total; n++, cursor++) {
            int x = cursor % sizeX;
            int zy = cursor / sizeX;
            int z = zy % sizeZ;
            int y = zy / sizeZ;
            mutable.set(MINE_MIN.getX() + x, MINE_MIN.getY() + y, MINE_MIN.getZ() + z);
            if (!mc.world.isChunkLoaded(mutable)) continue;
            int color = color(mc.world.getBlockState(mutable));
            if (color != 0) found.put(mutable.toImmutable(), color);
        }
        if (cursor >= total) {
            cursor = 0;
            Iterator<BlockPos> iterator = found.keySet().iterator();
            while (iterator.hasNext()) {
                BlockPos pos = iterator.next();
                if (color(mc.world.getBlockState(pos)) == 0) iterator.remove();
            }
        }
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        for (Map.Entry<BlockPos, Integer> entry : found.entrySet()) {
            Render3DUtil.drawBlockBox(entry.getKey(), entry.getValue(), 1.5F, true, true, false);
        }
    }

    private int color(BlockState state) {
        Block b = state.getBlock();
        if ((b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE) && ores.isSelected("Diamond")) return 0x8846E3E6;
        if ((b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE) && ores.isSelected("Gold")) return 0x88FFD34E;
        if ((b == Blocks.IRON_ORE || b == Blocks.DEEPSLATE_IRON_ORE) && ores.isSelected("Iron")) return 0x88D8B59A;
        if ((b == Blocks.REDSTONE_ORE || b == Blocks.DEEPSLATE_REDSTONE_ORE) && ores.isSelected("Redstone")) return 0x88FF3333;
        if ((b == Blocks.LAPIS_ORE || b == Blocks.DEEPSLATE_LAPIS_ORE) && ores.isSelected("Lapis")) return 0x883A63E8;
        if ((b == Blocks.COAL_ORE || b == Blocks.DEEPSLATE_COAL_ORE) && ores.isSelected("Coal")) return 0x88777777;
        if (b == Blocks.ANCIENT_DEBRIS && ores.isSelected("Ancient Debris")) return 0x88A66B52;
        return 0;
    }

    private boolean isMineWorld() {
        net.minecraft.util.Identifier dimension = mc.world.getRegistryKey().getValue();
        String path = dimension.getPath();
        if (!"minecraft".equals(dimension.getNamespace())
                || (!"lobby".equals(path) && !"spawn".equals(path))) return false;
        if (ru.recoin.common.util.mining.MiningServerContext.isHub()) return false;
        String server = ServerUtil.server;
        if ("FunTime".equals(server) || "SpookyTime".equals(server)) return true;
        String address = mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null
                ? mc.getNetworkHandler().getServerInfo().address.toLowerCase()
                : "";
        return address.contains("funtime") || address.contains("spookytime");
    }

    @Override public void activate() { cursor = 0; found.clear(); }
    @Override public void deactivate() { cursor = 0; found.clear(); }
}
