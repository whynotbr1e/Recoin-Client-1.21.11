package wtf.wyvern.utility.neuro;

import java.util.Locale;
import net.minecraft.util.PlayerInput;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.network.ClientPlayerEntity;
import wtf.wyvern.utility.player.rotation.VecHelper2;
import wtf.wyvern.utility.player.rotation.VecHelper4;
import wtf.wyvern.utility.wrapper.IMinecraft;

public final class NeuroAttackLogic implements IMinecraft {
   private static final int INT_CONST = 32;
   private static final long LONG_CONST = -1000L;
   private long longValue;
   private int intValue = -1;
   private long longValue2;
   private int intValue2;
   private int intValue3;
   private float floatValue;
   private float floatValue2;
   private long longValue3 = -1000L;
   private final long[] longArray = new long[32];
   private int intValue4;
   private int intValue5;
   private float floatValue3;
   private float floatValue4;
   private float floatValue5;
   private boolean flag;

   public void update3() {
      this.longValue++;
      if (af.player != null) {
         this.intValue3 = af.player.isOnGround() ? 0 : this.intValue3 + 1;
      }
   }

   public long getLongValue() {
      return this.longValue;
   }

   public int getIntValue() {
      return this.intValue;
   }

   public void handleLivingEntity(LivingEntity livingEntity) {
      this.longValue3 = this.longValue;
      this.longArray[this.intValue4] = this.longValue;
      this.intValue4 = (this.intValue4 + 1) % this.longArray.length;
      if (this.intValue5 < this.longArray.length) {
         this.intValue5++;
      }
   }

   public void handleBoolean(boolean flag) {
      this.floatValue3 = flag ? 1.0F : 0.0F;
   }

   public void update2() {
      this.longValue = 0L;
      this.intValue = -1;
      this.longValue2 = 0L;
      this.intValue2 = 0;
      this.intValue3 = 0;
      this.floatValue = 0.0F;
      this.floatValue2 = 0.0F;
      this.longValue3 = -1000L;
      this.intValue4 = 0;
      this.intValue5 = 0;
      this.floatValue3 = 0.0F;
      this.floatValue4 = 0.0F;
      this.floatValue5 = 0.0F;
      this.flag = false;
   }

   public void update() {
      this.flag = false;
   }

   public NeuroInputFeatures computeNeuroInputFeatures(LivingEntity livingEntity) {
      ClientPlayerEntity clientPlayerEntity = af.player;
      if (clientPlayerEntity == null) {
         throw new IllegalStateException("encode() called without a local player");
      }

      float f = MathHelper.wrapDegrees(clientPlayerEntity.getYaw());
      float f2 = MathHelper.clamp(clientPlayerEntity.getPitch(), -90.0F, 90.0F);
      float f3 = this.flag ? this.floatValue4 : f;
      float f4 = this.flag ? this.floatValue5 : f2;
      NeuroInputFeatures neuroInputFeatures = this.computeNeuroInputFeatures(livingEntity, f, f2, f3, f4);
      this.floatValue4 = f;
      this.floatValue5 = f2;
      this.flag = true;
      return neuroInputFeatures;
   }

   public NeuroInputFeatures computeNeuroInputFeatures(LivingEntity livingEntity, float f, float f2, float f3, float f4) {
      ClientPlayerEntity clientPlayerEntity = af.player;
      if (clientPlayerEntity == null) {
         throw new IllegalStateException("encode() called without a local player");
      }

      boolean flag = livingEntity.getId() != this.intValue;
      if (flag) {
         this.intValue = livingEntity.getId();
         this.longValue2 = this.longValue;
         this.intValue2 = livingEntity.isOnGround() ? 0 : 1;
         this.floatValue = 0.0F;
         this.floatValue2 = 0.0F;
      } else {
         this.intValue2 = livingEntity.isOnGround() ? 0 : this.intValue2 + 1;
      }

      float f5 = MathHelper.wrapDegrees(f);
      float f6 = MathHelper.clamp(f2, -90.0F, 90.0F);
      float f7 = MathHelper.wrapDegrees(f3);
      float f8 = MathHelper.clamp(f4, -90.0F, 90.0F);
      float f9 = MathHelper.wrapDegrees(f5 - f7);
      float f10 = f6 - f8;
      float f11 = (float)Math.toRadians(f5);
      Vec3d vec3d = new Vec3d(-Math.sin(f11), 0.0, Math.cos(f11));
      Vec3d vec3d2 = new Vec3d(-Math.cos(f11), 0.0, -Math.sin(f11));
      Vec3d vec3d3 = clientPlayerEntity.getVelocity();
      float f12 = (float)vec3d3.dotProduct(vec3d2);
      float f13 = (float)vec3d3.dotProduct(vec3d);
      float f14 = 0.0F;
      float f15 = 0.0F;
      PlayerInput playerInput = clientPlayerEntity.input.playerInput;
      if (playerInput != null) {
         f14 = (playerInput.comp_3159() ? 1.0F : 0.0F) - (playerInput.comp_3160() ? 1.0F : 0.0F);
         f15 = (playerInput.comp_3161() ? 1.0F : 0.0F) - (playerInput.comp_3162() ? 1.0F : 0.0F);
      }

      float f16 = clientPlayerEntity.isSneaking() ? 1.0F : (!clientPlayerEntity.isSwimming() && !clientPlayerEntity.isGliding() ? 0.0F : 2.0F);
      ItemStack itemStack = clientPlayerEntity.getMainHandStack();
      boolean flag2 = false;
      boolean flag3 = false;
      boolean flag4 = false;
      boolean flag5 = false;
      if (!itemStack.isEmpty()) {
         String text = itemStack.getItem().getTranslationKey().toLowerCase(Locale.ROOT);
         flag2 = text.contains("mace");
         flag3 = text.contains("trident");
         flag4 = itemStack.getItem() instanceof SwordItem;
         flag5 = itemStack.getItem() instanceof AxeItem;
      }

      float f17 = clientPlayerEntity.fallDistance;
      boolean flag6 = flag2 && !clientPlayerEntity.isOnGround() && f17 > 1.5F && !clientPlayerEntity.hasStatusEffect(StatusEffects.field_5906);
      NeuroInputFeatures.b b = new NeuroInputFeatures.b(
         f5,
         f6,
         f9,
         f10,
         clientPlayerEntity.isOnGround() ? 1.0F : 0.0F,
         clientPlayerEntity.isSprinting() ? 1.0F : 0.0F,
         f14,
         f15,
         f12,
         f13,
         (float)vec3d3.y,
         clientPlayerEntity.hurtTime,
         this.intValue3,
         f16,
         flag4 ? 1.0F : 0.0F,
         flag5 ? 1.0F : 0.0F,
         flag2 ? 1.0F : 0.0F,
         flag3 ? 1.0F : 0.0F,
         f17,
         flag6 ? 1.0F : 0.0F,
         clientPlayerEntity.isBlocking() ? 1.0F : 0.0F,
         clientPlayerEntity.isUsingItem() ? 1.0F : 0.0F
      );
      Box box = livingEntity.getBoundingBox();
      Vec3d vec3d4 = clientPlayerEntity.getEyePos();
      Vec3d vec3d5 = new Vec3d(
         (box.minX + box.maxX) * 0.5, (box.minY + box.maxY) * 0.5, (box.minZ + box.maxZ) * 0.5
      );
      Vec3d vec3d6 = vec3d5.subtract(vec3d4);
      float f18 = (float)vec3d6.dotProduct(vec3d2);
      float f19 = (float)vec3d6.dotProduct(vec3d);
      Vec3d vec3d7 = new Vec3d(
         MathHelper.clamp(vec3d4.x, box.minX, box.maxX),
         MathHelper.clamp(vec3d4.y, box.minY, box.maxY),
         MathHelper.clamp(vec3d4.z, box.minZ, box.maxZ)
      );
      float f20 = (float)vec3d4.distanceTo(vec3d7);
      Vec3d vec3d8 = livingEntity.getVelocity();
      float f21 = (float)Math.max(box.maxX - box.minX, box.maxZ - box.minZ);
      float f22 = (float)(box.maxY - box.minY);
      boolean flag7 = livingEntity instanceof PlayerEntity playerEntity && playerEntity.isBlocking();
      NeuroInputFeatures.c c = new NeuroInputFeatures.c(
         f20,
         f18,
         (float)vec3d6.y,
         f19,
         (float)vec3d8.dotProduct(vec3d2),
         (float)vec3d8.y,
         (float)vec3d8.dotProduct(vec3d),
         f22,
         f21,
         livingEntity.isOnGround() ? 1.0F : 0.0F,
         this.intValue2,
         livingEntity.hurtTime,
         flag7 ? 1.0F : 0.0F,
         clientPlayerEntity.canSee(livingEntity) ? 1.0F : 0.0F
      );
      VecHelper2 vecHelper2 = new VecHelper2(f5, f6);
      VecHelper2 vecHelper22 = VecHelper4.computeVecHelper22(vec3d5.subtract(vec3d4));
      float f23 = MathHelper.wrapDegrees(vecHelper22.getFloatValue() - f5);
      float f24 = vecHelper22.getFloatValue22() - f6;
      VecHelper1.a a = VecHelper1.computeA(livingEntity, vec3d4, vecHelper2);
      double d = Math.hypot(f18, f19);
      double d2 = Math.toDegrees(Math.atan2(f21 * 0.5, Math.max(0.05, d)));
      double d3 = Math.toDegrees(Math.atan2(f22 * 0.5, Math.max(0.05, f20 + 0.5)));
      float f25 = (float)(d2 - Math.abs(f23));
      float f26 = (float)(d3 - Math.abs(f24));
      float f27 = flag ? 0.0F : MathHelper.wrapDegrees(vecHelper22.getFloatValue() - this.floatValue);
      float f28 = flag ? 0.0F : vecHelper22.getFloatValue22() - this.floatValue2;
      this.floatValue = vecHelper22.getFloatValue();
      this.floatValue2 = vecHelper22.getFloatValue22();
      NeuroInputFeatures.a a2 = new NeuroInputFeatures.a(
         f23, f24, f25, f26, a.getFloatValue(), a.getFloatValue2(), a.isFlag() ? 1.0F : 0.0F, f27, f28, a.getFloatValue3()
      );
      float f29 = Math.max(0.0F, Math.min(100.0F, (float)(this.longValue - this.longValue3)));
      NeuroInputFeatures.d d4 = new NeuroInputFeatures.d(
         f29,
         clientPlayerEntity.getAttackCooldownProgress(0.5F),
         Math.max(0.0F, Math.min(1000.0F, (float)(this.longValue - this.longValue2))),
         this.computeIntValue(10),
         !clientPlayerEntity.isOnGround() && clientPlayerEntity.fallDistance > 0.0F ? 1.0F : 0.0F,
         this.floatValue3
      );
      return new NeuroInputFeatures(b, c, a2, d4);
   }

   private int computeIntValue(int i) {
      int i2 = 0;

      for (int i3 = 0; i3 < this.intValue5; i3++) {
         int i4 = (this.intValue4 - 1 - i3 + this.longArray.length) % this.longArray.length;
         if (this.longValue - this.longArray[i4] <= i) {
            i2++;
         }
      }

      return i2;
   }
}
