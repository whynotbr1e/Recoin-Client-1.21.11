package ru.recoin.common.util.crystal;

import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public final class ExplosionDamageCalculator {

   private static double calculateExposure(Vec3d vector, LivingEntity entity, Box box, BlockPos position, Set<BlockPos> positions) {
      double distance = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
      double distance2 = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
      double distance3 = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
      double distance4 = (1.0 - Math.floor(1.0 / distance) * distance) / 2.0;
      double distance5 = (1.0 - Math.floor(1.0 / distance3) * distance3) / 2.0;
      int count = 0;
      int count2 = 0;

      for (double distance6 = 0.0; distance6 <= 1.0; distance6 += distance) {
         for (double distance7 = 0.0; distance7 <= 1.0; distance7 += distance2) {
            for (double distance8 = 0.0; distance8 <= 1.0; distance8 += distance3) {
               Vec3d vector2 = new Vec3d(
                  MathHelper.lerp(distance6, box.minX, box.maxX) + distance4,
                  MathHelper.lerp(distance7, box.minY, box.maxY),
                  MathHelper.lerp(distance8, box.minZ, box.maxZ) + distance5
               );
               if (hasClearRay(vector2, vector, entity, position, positions)) {
                  count++;
               }

               count2++;
            }
         }
      }

      return count2 == 0 ? 0.0 : (double)count / count2;
   }

   private static boolean hasClearRay(Vec3d vector, Vec3d vector2, LivingEntity entity, BlockPos position, Set<BlockPos> positions) {
      if (position == null && positions.isEmpty()) {
         BlockHitResult hit = entity.getEntityWorld().raycast(new RaycastContext(vector, vector2, ShapeType.COLLIDER, FluidHandling.NONE, entity));
         return hit.getType() == Type.MISS;
      } else {
         return (Boolean)BlockView.raycast(vector, vector2, entity.getEntityWorld(), (target, value) -> {
            boolean flag = value.equals(position);
            if (!flag && positions.contains(value)) {
               return null;
            } else {
               BlockState state = flag ? Blocks.OBSIDIAN.getDefaultState() : target.getBlockState(value);
               VoxelShape value2 = state.getCollisionShape(target, value, ShapeContext.of(entity));
               return target.raycastBlock(vector, vector2, value, value2, state) == null ? null : Boolean.FALSE;
            }
         }, context -> Boolean.TRUE);
      }
   }

   public static float calculate(Vec3d vector, LivingEntity entity, Box box, BlockPos position, BlockPos position2) {
      return calculate(vector, entity, box, position, position2 == null ? Set.of() : Set.of(position2));
   }

   private ExplosionDamageCalculator() {
   }

   public static float calculate(Vec3d vector, LivingEntity entity, Box box, BlockPos position, Set<BlockPos> positions) {
      Set<BlockPos> positions2 = positions == null ? Set.of() : positions;
      Vec3d vector2 = new Vec3d((box.minX + box.maxX) * 0.5, box.minY, (box.minZ + box.maxZ) * 0.5);
      double distance = vector2.distanceTo(vector) / 12.0;
      if (distance > 1.0) {
         return 0.0F;
      } else {
         double distance2 = (1.0 - distance) * calculateExposure(vector, entity, box, position, positions2);
         float amount = (float)((distance2 * distance2 + distance2) * 42.0 + 1.0);
         if (entity instanceof PlayerEntity) {
            Difficulty value = entity.getEntityWorld().getDifficulty();

            amount = switch (value) {
               case PEACEFUL -> 0.0F;
               case EASY -> Math.min(amount * 0.5F + 1.0F, amount);
               case HARD -> amount * 1.5F;
               case NORMAL -> amount;
               default -> throw new MatchException(null, null);
            };
         }

         float amount2 = entity.getArmor();
         float amount3 = (float)entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
         float amount4 = MathHelper.clamp(amount2 - amount / (2.0F + amount3 / 4.0F), amount2 * 0.2F, 20.0F);
         float amount5 = amount * (1.0F - amount4 / 25.0F);
         int count = 0;

         for (EquipmentSlot value2 : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = entity.getEquippedStack(value2);
            count += enchantmentLevel(entity, stack, Enchantments.PROTECTION);
            count += enchantmentLevel(entity, stack, Enchantments.BLAST_PROTECTION) * 2;
         }

         count = MathHelper.clamp(count, 0, 20);
         amount5 *= 1.0F - count / 25.0F;
         StatusEffectInstance effect = entity.getStatusEffect(StatusEffects.RESISTANCE);
         if (effect != null) {
            float amount6 = MathHelper.clamp((effect.getAmplifier() + 1) * 0.2F, 0.0F, 1.0F);
            amount5 *= 1.0F - amount6;
         }

         return Math.max(0.0F, amount5);
      }
   }

   public static float calculate(Vec3d vector, LivingEntity entity, Box box, BlockPos position) {
      return calculate(vector, entity, box, null, position == null ? Set.of() : Set.of(position));
   }

   public static float calculate(Vec3d vector, LivingEntity entity, Box box) {
      return calculate(vector, entity, box, null, Set.of());
   }

   private static int enchantmentLevel(LivingEntity entity, ItemStack stack, RegistryKey<Enchantment> value) {
      if (stack.isEmpty()) {
         return 0;
      } else {
         try {
            return entity.getRegistryManager()
               .getOrThrow(RegistryKeys.ENCHANTMENT)
               .getOptional(value)
               .map(target -> EnchantmentHelper.getLevel(target, stack))
               .orElse(0);
         } catch (RuntimeException exception) {
            return 0;
         }
      }
   }

   public static float calculate(Vec3d vector, LivingEntity entity) {
      return calculate(vector, entity, entity.getBoundingBox(), null, Set.of());
   }
}
