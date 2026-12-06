package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.function.BiConsumer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.text.Text;
import net.minecraft.world.World;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.ChestType;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

public final class Class_d214f2c6 {
   public static void 方徶(World var0, Iterable<? extends BlockEntity> var1, Vec3d var2, BiConsumer<LootableContainerBlockEntity, String> var3) {
      ArrayList<SignBlockEntity> var4 = new ArrayList<>();

      for (BlockEntity var6 : var1) {
         if (var6 instanceof SignBlockEntity var7) {
            var4.add(var7);
         }
      }

      var4.sort(Comparator.comparingDouble(var1x -> -var2.distanceTo(Vec3d.ofCenter(var1x.getPos()))));

      for (SignBlockEntity var9 : var4) {
         方徵(var0, var9, var3);
      }
   }

   public static int 方徲(LootableContainerBlockEntity var0) {
      BlockState var1 = var0.getCachedState();
      return var1.contains(ChestBlock.CHEST_TYPE) && var1.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE ? 54 : var0.size();
   }

   public static Box 方徱(World var0, LootableContainerBlockEntity var1) {
      BlockPos var2 = var1.getPos();
      BlockState var3 = var1.getCachedState();
      Box var4 = 方徴(var0, var2, var3);
      if (var3.contains(ChestBlock.CHEST_TYPE) && var3.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
         BlockPos var5 = var2.offset(ChestBlock.getFacing(var3));
         BlockState var6 = var0.getBlockState(var5);
         return var6.getBlock() == var3.getBlock() && var0.getBlockEntity(var5) instanceof ChestBlockEntity ? var4.union(方徴(var0, var5, var6)) : var4;
      } else {
         return var4;
      }
   }

   public static BlockPos 方徳(World var0, LootableContainerBlockEntity var1, Vec3d var2) {
      BlockPos var3 = var1.getPos();
      BlockState var4 = var1.getCachedState();
      if (var4.contains(ChestBlock.CHEST_TYPE) && var4.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
         BlockPos var5 = var3.offset(ChestBlock.getFacing(var4));
         BlockState var6 = var0.getBlockState(var5);
         if (var6.getBlock() == var4.getBlock() && var0.getBlockEntity(var5) instanceof ChestBlockEntity) {
            double var7 = Class_29e291c2.方徫(方徴(var0, var3, var4), var2).squaredDistanceTo(var2);
            double var9 = Class_29e291c2.方徫(方徴(var0, var5, var6), var2).squaredDistanceTo(var2);
            return !(var9 < var7) ? var3 : var5;
         } else {
            return var3;
         }
      } else {
         return var3;
      }
   }

   public static Box 方徴(World var0, BlockPos var1, BlockState var2) {
      VoxelShape var3 = var2.getOutlineShape(var0, var1);
      return !var3.isEmpty() ? var3.getBoundingBox().offset(var1) : new Box(var1);
   }

   public static void 方徵(World var0, SignBlockEntity var1, BiConsumer<LootableContainerBlockEntity, String> var2) {
      BlockState var3 = var1.getCachedState();
      Direction var4 = !var3.contains(WallSignBlock.FACING) ? Direction.DOWN : ((Direction)var3.get(WallSignBlock.FACING)).getOpposite();
      BlockPos var5 = var1.getPos().offset(var4);
      if (var0.getBlockEntity(var5) instanceof ChestBlockEntity var6) {
         for (Text var8 : var1.getFrontText().getMessages(false)) {
            var2.accept(var6, var8.getString().toLowerCase(Locale.ROOT));
         }
      }
   }
}
