package wtf.wyvern.client.modules.helper;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.network.PlayerListEntry;

public class VecHelper1 extends Helper3 {
   private static final float FLOAT_CONST = 560.0F;
   private static final float FLOAT_CONST2 = 380.0F;
   private static final float FLOAT_CONST3 = 2600.0F;
   private static final float FLOAT_CONST4 = 1900.0F;
   private final boolean flag1;
   private final float floatValue1;
   private boolean flag2;
   private LivingEntity livingEntity;
   private int intValue = -1;
   private long longValue;
   private float floatValue3;
   private float floatValue4;
   private float floatValue5;
   private float floatValue6;
   private float floatValue7 = 150.0F;
   private float floatValue8 = 100.0F;
   private float floatValue9;
   private float floatValue10;
   private float floatValue11;
   private float floatValue12;
   private long longValue2;
   private long longValue3;

   public VecHelper1() {
      this(false);
   }

   public VecHelper1(boolean flag) {
      this.flag1 = flag;
      this.floatValue1 = flag ? 1.22F : 1.0F;
   }

   @Override
   public void handleVecHelper2(wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      this.handleVecHelper2(vecHelper2, null, flag);
   }

   public void handleLivingEntity(LivingEntity livingEntity, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      this.handleVecHelper2(vecHelper2, livingEntity, flag);
   }

   public void update() {
      this.flag2 = false;
      this.livingEntity = null;
      this.intValue = -1;
      this.longValue = 0L;
      this.floatValue3 = 0.0F;
      this.floatValue4 = 0.0F;
      this.floatValue5 = 0.0F;
      this.floatValue6 = 0.0F;
      this.floatValue7 = 150.0F;
      this.floatValue8 = 100.0F;
      this.floatValue9 = 0.0F;
      this.floatValue10 = 0.0F;
      this.floatValue11 = 0.0F;
      this.floatValue12 = 0.0F;
      this.longValue2 = 0L;
      this.longValue3 = 0L;
   }

   private void handleVecHelper2(wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, LivingEntity livingEntity, boolean flag) {
      if (af.player != null && vecHelper2 != null && !vecHelper2.check()) {
         long l = System.nanoTime();
         float f = (float)(l - this.longValue) / 1.0E9F;
         this.longValue = l;
         if (!this.flag2) {
            this.flag2 = true;
            this.floatValue = af.player.getYaw();
            this.floatValue2 = af.player.getPitch();
            this.floatValue3 = vecHelper2.getFloatValue();
            this.floatValue4 = vecHelper2.getFloatValue22();
            this.livingEntity = livingEntity;
            this.intValue = af.player.age;
            this.longValue3 = System.currentTimeMillis() + (this.flag1 ? 35L : 55L);
         } else if (!(f < 0.001F)) {
            f = Math.min(f, 0.05F);
            long l2 = System.currentTimeMillis();
            boolean flag2 = livingEntity != this.livingEntity;
            if (livingEntity != null && this.intValue >= 0 && af.player.age - this.intValue > 12) {
               flag2 = true;
            }

            if (flag2) {
               this.livingEntity = livingEntity;
               this.floatValue3 = vecHelper2.getFloatValue();
               this.floatValue4 = vecHelper2.getFloatValue22();
               this.floatValue5 = 0.0F;
               this.floatValue6 = 0.0F;
               this.longValue3 = l2 + (this.flag1 ? 40L : 70L) + this.secureRandom.nextInt(45);
               this.longValue2 = 0L;
            }

            this.intValue = af.player.age;
            float f2 = MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue3);
            float f3 = vecHelper2.getFloatValue22() - this.floatValue4;
            if (f > 0.004F) {
               float f4 = 1.0F - (float)Math.exp(-f / 0.08F);
               if (l2 < this.longValue3) {
                  f4 *= 0.45F;
               }

               this.floatValue5 = MathHelper.lerp(f4, this.floatValue5, f2 / f);
               this.floatValue6 = MathHelper.lerp(f4, this.floatValue6, f3 / f);
               this.floatValue5 = MathHelper.clamp(this.floatValue5, -1800.0F, 1800.0F);
               this.floatValue6 = MathHelper.clamp(this.floatValue6, -1100.0F, 1100.0F);
            }

            this.floatValue3 = vecHelper2.getFloatValue();
            this.floatValue4 = vecHelper2.getFloatValue22();
            float f5 = 0.025F + Math.min(this.getIntValue() / 1000.0F * 0.22F, 0.055F);
            if (livingEntity != null && livingEntity.isGliding()) {
               f5 += 0.045F;
            }

            float f6 = this.checkLivingEntity(livingEntity, vecHelper2) ? 0.18F : 1.0F;
            float f7 = MathHelper.clamp(this.floatValue5 * f5 * f6, -12.0F, 12.0F);
            float f8 = MathHelper.clamp(this.floatValue6 * f5 * f6, -7.0F, 7.0F);
            if (livingEntity != null) {
               double d = af.player.getEyePos().distanceTo(livingEntity.getBoundingBox().getCenter());
               float f9 = (float)Math.toDegrees(Math.atan2(livingEntity.getWidth() * 0.5, Math.max(d, 0.5)));
               float f10 = MathHelper.clamp(f9 * 0.8F, 1.2F, 14.0F);
               f7 = MathHelper.clamp(f7, -f10, f10);
               f8 = MathHelper.clamp(f8, -f10 * 0.5F, f10 * 0.5F);
            }

            if (l2 >= this.longValue2) {
               this.longValue2 = l2 + 300L + this.secureRandom.nextInt(550);
               float f11 = this.flag1 ? 0.045F : 0.065F;
               this.floatValue11 = (this.secureRandom.nextFloat() - 0.5F) * f11;
               this.floatValue12 = (this.secureRandom.nextFloat() - 0.5F) * f11;
            }

            float f12 = 1.0F - (float)Math.exp(-f / 0.13F);
            this.floatValue9 = MathHelper.lerp(f12, this.floatValue9, this.floatValue11);
            this.floatValue10 = MathHelper.lerp(f12, this.floatValue10, this.floatValue12);
            float f13 = MathHelper.wrapDegrees(vecHelper2.getFloatValue() + f7 + this.floatValue9);
            float f14 = MathHelper.clamp(vecHelper2.getFloatValue22() + f8 + this.floatValue10, -89.0F, 89.0F);
            float f15 = MathHelper.wrapDegrees(f13 - this.floatValue);
            float f16 = f14 - this.floatValue2;
            float f17 = (float)Math.hypot(f15, f16);
            boolean flag3 = livingEntity != null && livingEntity.isGliding() && af.player.isGliding();
            float f18 = flag3 ? 1.15F : 1.0F;
            float f19 = (f17 > 70.0F ? 560.0F : (f17 > 28.0F ? 481.6F : 347.2F)) * this.floatValue1;
            float f20 = (f17 > 45.0F ? 380.0F : (f17 > 18.0F ? 311.6F : 220.4F)) * this.floatValue1;
            f19 *= f18;
            f20 *= f18;
            if (l2 < this.longValue3) {
               f19 *= 0.6F;
               f20 *= 0.6F;
            }

            float f21 = Math.min(f19, Math.max(45.0F, Math.abs(f15) * 10.0F));
            float f22 = Math.min(f20, Math.max(32.0F, Math.abs(f16) * 9.0F));
            float f23 = (float)Math.sqrt(8400.0 * Math.max(Math.abs(f15) - 0.3, 0.0));
            float f24 = (float)Math.sqrt(6400.0 * Math.max(Math.abs(f16) - 0.22, 0.0));
            f21 = Math.min(f21, f23 + 22.0F);
            f22 = Math.min(f22, f24 + 16.0F);
            if (Math.abs(f15) < 2.5F) {
               f21 = Math.min(f21, 65.0F + Math.abs(f15) * 11.0F);
            }

            if (Math.abs(f16) < 1.8F) {
               f22 = Math.min(f22, 42.0F + Math.abs(f16) * 9.0F);
            }

            float f25 = f21 >= this.floatValue7 ? 2600.0F : 4300.0F;
            float f26 = f22 >= this.floatValue8 ? 1900.0F : 3300.0F;
            this.floatValue7 = this.computeFloatValue(this.floatValue7, f21, f25 * f);
            this.floatValue8 = this.computeFloatValue(this.floatValue8, f22, f26 * f);
            float f27 = MathHelper.clamp(f15, -this.floatValue7 * f, this.floatValue7 * f);
            float f28 = MathHelper.clamp(f16, -this.floatValue8 * f, this.floatValue8 * f);
            if (Math.abs(f15) < 0.02F) {
               f27 = f15;
            }

            if (Math.abs(f16) < 0.02F) {
               f28 = f16;
            }

            float f29 = wtf.wyvern.utility.player.rotation.VecHelper2.getFloatValue2();
            float f30 = this.floatValue + f27;
            float f31 = MathHelper.clamp(this.floatValue2 + f28, -89.5F, 89.5F);
            if (f29 > 1.0E-4F) {
               f30 -= (f30 - this.floatValue) % f29;
               f31 -= (f31 - this.floatValue2) % f29;
            }

            wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper22 = new wtf.wyvern.utility.player.rotation.VecHelper2(
               f30, MathHelper.clamp(f31, -89.5F, 89.5F)
            );
            wtf.wyvern.utility.rotation.MathHelper1.handleVecHelper2(vecHelper22, 360.0F, 360.0F, 360.0F, 360.0F, 0, 1, flag);
            this.floatValue = af.player.getYaw();
            this.floatValue2 = af.player.getPitch();
         }
      }
   }

   private boolean checkLivingEntity(LivingEntity livingEntity, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2) {
      if (livingEntity == null) {
         return false;
      }

      Vec3d vec3d = livingEntity.getBoundingBox().getCenter();
      wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper22 = wtf.wyvern.utility.player.rotation.VecHelper4.computeVecHelper22(
         vec3d.subtract(af.player.getEyePos())
      );
      float f = Math.abs(MathHelper.wrapDegrees(vecHelper2.getFloatValue() - vecHelper22.getFloatValue()));
      float f2 = Math.abs(vecHelper2.getFloatValue22() - vecHelper22.getFloatValue22());
      return f + f2 > 3.0F;
   }

   private float computeFloatValue(float f, float f2, float f3) {
      return f + MathHelper.clamp(f2 - f, -f3, f3);
   }

   private int getIntValue() {
      if (af.getNetworkHandler() != null && af.player != null) {
         PlayerListEntry playerListEntry = af.getNetworkHandler().getPlayerListEntry(af.player.getUuid());
         if (playerListEntry != null) {
            return playerListEntry.getLatency();
         }
      }

      return 50;
   }
}
