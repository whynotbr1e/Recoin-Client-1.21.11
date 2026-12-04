package ru.recoin.api.mods.zakoopt.block;

import lombok.experimental.UtilityClass;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

@UtilityClass
public class LeafCulling {
	public boolean hidden(BlockState self, LevelSlice slice, BlockPos pos, Direction dir) {
		if (!(self.getBlock() instanceof LeavesBlock)) {
			return false;
		}
		int x = pos.getX() + dir.getOffsetX(), y = pos.getY() + dir.getOffsetY(), z = pos.getZ() + dir.getOffsetZ();
		if (!(slice.getBlockState(x, y, z).getBlock() instanceof LeavesBlock)) {
			return false;
		}
		BlockState beyond = slice.getBlockState(x + dir.getOffsetX(), y + dir.getOffsetY(), z + dir.getOffsetZ());
		return beyond.getBlock() instanceof LeavesBlock || beyond.isOpaqueFullCube();
	}
}
