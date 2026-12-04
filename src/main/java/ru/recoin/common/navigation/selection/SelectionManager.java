package ru.recoin.common.navigation.selection;

import net.minecraft.util.math.BlockPos;

public class SelectionManager {
   private static final SelectionManager INSTANCE = new SelectionManager();
   private BlockPos pos1;
   private BlockPos pos2;

   public static SelectionManager getInstance() {
      return INSTANCE;
   }

   public BlockPos getPos1() {
      return this.pos1;
   }

   public void setPos1(BlockPos pos1) {
      this.pos1 = pos1;
   }

   public BlockPos getPos2() {
      return this.pos2;
   }

   public void setPos2(BlockPos pos2) {
      this.pos2 = pos2;
   }

   public boolean hasPos1() {
      return this.pos1 != null;
   }

   public boolean hasPos2() {
      return this.pos2 != null;
   }

   public boolean hasSelection() {
      return this.pos1 != null && this.pos2 != null;
   }

   public void clear() {
      this.pos1 = null;
      this.pos2 = null;
   }

   public BlockPos getMinPos() {
      return this.pos1 != null && this.pos2 != null
         ? new BlockPos(
            Math.min(this.pos1.getX(), this.pos2.getX()), Math.min(this.pos1.getY(), this.pos2.getY()), Math.min(this.pos1.getZ(), this.pos2.getZ())
         )
         : null;
   }

   public BlockPos getMaxPos() {
      return this.pos1 != null && this.pos2 != null
         ? new BlockPos(
            Math.max(this.pos1.getX(), this.pos2.getX()), Math.max(this.pos1.getY(), this.pos2.getY()), Math.max(this.pos1.getZ(), this.pos2.getZ())
         )
         : null;
   }

   public int getBlockCount() {
      if (this.pos1 != null && this.pos2 != null) {
         int dx = Math.abs(this.pos1.getX() - this.pos2.getX()) + 1;
         int dy = Math.abs(this.pos1.getY() - this.pos2.getY()) + 1;
         int dz = Math.abs(this.pos1.getZ() - this.pos2.getZ()) + 1;
         return dx * dy * dz;
      } else {
         return 0;
      }
   }
}
