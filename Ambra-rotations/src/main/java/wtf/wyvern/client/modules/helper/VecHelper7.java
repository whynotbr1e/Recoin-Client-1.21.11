package wtf.wyvern.client.modules.helper;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.network.PlayerListEntry;

public class VecHelper7 extends Helper3 {
   private static final float FLOAT_CONST = 540.0F;
   private static final float FLOAT_CONST2 = 380.0F;
   private static final float FLOAT_CONST3 = 2800.0F;
   private static final float FLOAT_CONST4 = 2200.0F;
   private static final float FLOAT_CONST5 = 3800.0F;
   private static final float FLOAT_CONST6 = 3000.0F;
   private static final float FLOAT_CONST7 = 0.035F;
   private static final float FLOAT_CONST8 = 26.0F;
   private static final float FLOAT_CONST9 = 20.0F;
   private boolean flag1;
   private LivingEntity livingEntity;
   private int intValue = -1;
   private int intValue2 = -1;
   private long longValue;
   private float floatValue1 = 1.0F;
   private int intValue3 = 1;
   private float floatValue3 = 26.0F;
   private float floatValue4 = 20.0F;
   private float floatValue5 = 120.0F;
   private float floatValue6 = 80.0F;
   private float floatValue7;
   private float floatValue8;
   private float A;
   private float B;
   private float C;
   private float D;
   private float E;
   private float F;
   private long G;
   private long H;
   private Vec3d I = Vec3d.ZERO;
   private int J = -1;
   private float K;
   private float L;
   private float M;
   private float N;

   @Override
   public void handleVecHelper2(wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      this.handleVecHelper2(vecHelper2, null, flag);
   }

   public void handleLivingEntity(LivingEntity livingEntity, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      this.handleVecHelper2(vecHelper2, livingEntity, flag);
   }

   public void handleFloat(float f) {
      this.floatValue1 = MathHelper.clamp(f, 0.35F, 2.5F);
   }

   public float getFloatValue1() {
      return this.floatValue1;
   }

   public void handleInt(int i) {
      this.intValue3 = MathHelper.clamp(i, 1, 8);
   }

   public int getIntValue3() {
      return this.intValue3;
   }

   public void handleFloat(float f, float f2) {
      this.floatValue3 = MathHelper.clamp(f, 6.0F, 40.0F);
      this.floatValue4 = MathHelper.clamp(f2, 5.0F, 30.0F);
   }

   public void update() {
      this.flag1 = false;
      this.livingEntity = null;
      this.intValue = -1;
      this.intValue2 = -1;
      this.longValue = 0L;
      this.floatValue5 = 120.0F;
      this.floatValue6 = 80.0F;
      this.floatValue7 = 0.0F;
      this.floatValue8 = 0.0F;
      this.A = 0.0F;
      this.B = 0.0F;
      this.C = 0.0F;
      this.D = 0.0F;
      this.E = 0.0F;
      this.F = 0.0F;
      this.G = 0L;
      this.H = 0L;
      this.I = Vec3d.ZERO;
      this.J = -1;
      this.K = 0.0F;
      this.L = 0.0F;
      this.M = 0.0F;
      this.N = 0.0F;
   }

   private void handleVecHelper2(wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, LivingEntity livingEntity, boolean flag) {
      if (af.player != null && vecHelper2 != null && !vecHelper2.check()) {
         long l = System.nanoTime();
         float f = (float)(l - this.longValue) / 1.0E9F;
         this.longValue = l;
         if (!this.flag1) {
            this.flag1 = true;
            this.floatValue = af.player.getYaw();
            this.floatValue2 = af.player.getPitch();
            this.livingEntity = livingEntity;
            this.intValue = livingEntity != null ? livingEntity.getId() : -1;
            this.intValue2 = af.player.age;
            this.A = vecHelper2.getFloatValue();
            this.B = vecHelper2.getFloatValue22();
            this.H = System.currentTimeMillis() + 55L;
         } else if (!(f < 0.001F)) {
            f = Math.min(f, 0.05F);
            long l2 = System.currentTimeMillis();
            boolean flag2 = livingEntity != this.livingEntity || livingEntity != null && livingEntity.getId() != this.intValue;
            if (livingEntity != null && this.intValue2 >= 0 && af.player.age - this.intValue2 > 12) {
               flag2 = true;
            }

            if (flag2) {
               this.livingEntity = livingEntity;
               this.intValue = livingEntity != null ? livingEntity.getId() : -1;
               this.A = vecHelper2.getFloatValue();
               this.B = vecHelper2.getFloatValue22();
               this.floatValue7 = 0.0F;
               this.floatValue8 = 0.0F;
               this.floatValue5 = Math.min(this.floatValue5, 170.0F);
               this.floatValue6 = Math.min(this.floatValue6, 115.0F);
               this.I = livingEntity != null ? livingEntity.getVelocity() : Vec3d.ZERO;
               this.H = l2 + 45L + this.secureRandom.nextInt(55);
               this.G = 0L;
               this.M = 0.0F;
               this.N = 0.0F;
            }

            this.intValue2 = af.player.age;
            float f2 = MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.A);
            float f3 = vecHelper2.getFloatValue22() - this.B;
            if (f > 0.004F) {
               float f4 = 1.0F - (float)Math.exp(-f / 0.06F);
               if (l2 < this.H) {
                  f4 *= 0.35F;
               }

               this.floatValue7 = MathHelper.lerp(f4, this.floatValue7, f2 / f);
               this.floatValue8 = MathHelper.lerp(f4, this.floatValue8, f3 / f);
               this.floatValue7 = MathHelper.clamp(this.floatValue7, -1800.0F, 1800.0F);
               this.floatValue8 = MathHelper.clamp(this.floatValue8, -1200.0F, 1200.0F);
            }

            this.A = vecHelper2.getFloatValue();
            this.B = vecHelper2.getFloatValue22();
            Vec3d vec3d = af.player.getEyePos();
            float f5 = 0.0F;
            float f6 = 0.0F;
            float f7 = 0.0F;
            float f8 = 0.0F;
            float f9 = 1.5F;
            float f10 = 1.0F;
            double d = 3.0;
            if (livingEntity != null) {
               Vec3d vec3d2 = livingEntity.getVelocity();
               this.I = this.I.multiply(0.72).add(vec3d2.multiply(0.28));
               Vec3d vec3d3 = livingEntity.getBoundingBox().getCenter();
               d = Math.max(vec3d.distanceTo(vec3d3), 0.5);
               f9 = (float)Math.toDegrees(Math.atan2(livingEntity.getWidth() * 0.5, d));
               f10 = (float)Math.toDegrees(Math.atan2(livingEntity.getHeight() * 0.5, d));
               float f11 = 0.045F + Math.min(this.getIntValue() / 1000.0F * 0.45F, 0.09F);
               if (af.player.isGliding() && livingEntity.isGliding()) {
                  f11 += 0.04F;
               }

               Vec3d vec3d4 = this.I.multiply(f11 * 20.0);
               vec3d4 = new Vec3d(vec3d4.x, vec3d4.y * 0.55, vec3d4.z);
               wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper22 = wtf.wyvern.utility.player.rotation.VecHelper2.createFromVec3d(vec3d3, vec3d);
               wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper23 = wtf.wyvern.utility.player.rotation.VecHelper2.createFromVec3d(
                  vec3d3.add(vec3d4), vec3d
               );
               f5 = MathHelper.wrapDegrees(vecHelper23.getFloatValue() - vecHelper22.getFloatValue());
               f6 = vecHelper23.getFloatValue22() - vecHelper22.getFloatValue22();
               float f12 = this.checkLivingEntity(livingEntity, vecHelper22, vecHelper2) ? 0.35F : 1.0F;
               f5 = MathHelper.clamp(f5 * f12, -f9 * 0.9F, f9 * 0.9F);
               f6 = MathHelper.clamp(f6 * f12, -f10 * 0.8F, f10 * 0.8F);
               f7 = MathHelper.clamp(this.floatValue7 * 0.03F * f12, -f9 * 0.45F, f9 * 0.45F);
               f8 = MathHelper.clamp(this.floatValue8 * 0.025F * f12, -f10 * 0.4F, f10 * 0.4F);
            }

            if (l2 >= this.G) {
               this.G = l2 + 180L + this.secureRandom.nextInt(260);
               float f13 = Math.min(f9 * 0.08F, 0.55F);
               this.E = (this.secureRandom.nextFloat() * 2.0F - 1.0F) * f13;
               this.F = (this.secureRandom.nextFloat() * 2.0F - 1.0F) * f13 * 0.55F;
            }

            if (this.flag) {
               this.E = 0.0F;
               this.F = 0.0F;
            }

            float f14 = 1.0F - (float)Math.exp(-f / 0.14F);
            this.C = MathHelper.lerp(f14, this.C, this.E);
            this.D = MathHelper.lerp(f14, this.D, this.F);
            float f15 = MathHelper.clamp(f5 + f7 + this.C, -f9 * 0.9F, f9 * 0.9F);
            float f16 = MathHelper.clamp(f6 + f8 + this.D, -f10 * 0.85F, f10 * 0.85F);
            float f17 = MathHelper.wrapDegrees(vecHelper2.getFloatValue() + f15);
            float f18 = MathHelper.clamp(vecHelper2.getFloatValue22() + f16, -89.5F, 89.5F);
            float f19 = MathHelper.wrapDegrees(f17 - this.floatValue);
            float f20 = f18 - this.floatValue2;
            float f21 = (float)Math.hypot(f19, f20);
            float f22 = 540.0F;
            float f23 = 380.0F;
            if (f21 < 12.0F) {
               f22 = 340.0F;
               f23 = 250.0F;
            } else if (f21 > 70.0F) {
               f22 = 560.0F;
               f23 = 400.0F;
            }

            if (l2 < this.H) {
               f22 *= 0.5F;
               f23 *= 0.5F;
            }

            if (d < 1.6) {
               f22 *= 0.8F;
               f23 *= 0.8F;
            }

            if (af.player.hurtTime > 0) {
               f22 *= 0.85F;
            }

            float f24 = MathHelper.clamp(this.floatValue1, 0.35F, 2.5F);
            f22 *= f24;
            f23 *= f24;
            float f25 = Math.min(f22, Math.max(8.0F, Math.abs(f19) * 14.0F));
            float f26 = Math.min(f23, Math.max(6.0F, Math.abs(f20) * 12.0F));
            float f27 = (float)Math.sqrt(7600.0 * Math.max(Math.abs(f19) - 0.035F, 0.0));
            float f28 = (float)Math.sqrt(6000.0 * Math.max(Math.abs(f20) - 0.035F, 0.0));
            f25 = Math.min(f25, f27 + 8.0F);
            f26 = Math.min(f26, f28 + 6.0F);
            f25 = Math.min(f25, Math.max(Math.abs(f19) * 0.65F / f, 8.0F));
            f26 = Math.min(f26, Math.max(Math.abs(f20) * 0.65F / f, 6.0F));
            float f29 = (f25 >= this.floatValue5 ? 2800.0F : 6080.0F) * f24;
            float f30 = (f26 >= this.floatValue6 ? 2200.0F : 4800.0F) * f24;
            this.floatValue5 = this.computeFloatValue(this.floatValue5, f25, f29 * f);
            this.floatValue6 = this.computeFloatValue(this.floatValue6, f26, f30 * f);
            this.floatValue5 = Math.min(this.floatValue5, Math.max(Math.abs(f19) * 0.8F / f, 8.0F));
            this.floatValue6 = Math.min(this.floatValue6, Math.max(Math.abs(f20) * 0.8F / f, 6.0F));
            float f31 = MathHelper.clamp(f19, -this.floatValue5 * f, this.floatValue5 * f);
            float f32 = MathHelper.clamp(f20, -this.floatValue6 * f, this.floatValue6 * f);
            if (Math.abs(f19) < 0.035F) {
               f31 = f19;
            }

            if (Math.abs(f20) < 0.035F) {
               f32 = f20;
            }

            if (af.player.age != this.J) {
               this.J = af.player.age;
               this.K = 0.0F;
               this.L = 0.0F;
            }

            float f33 = this.floatValue3 - Math.abs(this.K);
            float f34 = this.floatValue4 - Math.abs(this.L);
            f31 = f33 <= 0.0F ? 0.0F : MathHelper.clamp(f31, -f33, f33);
            f32 = f34 <= 0.0F ? 0.0F : MathHelper.clamp(f32, -f34, f34);
            this.K += f31;
            this.L += f32;
            this.M += f31;
            this.N += f32;
            float f35 = wtf.wyvern.utility.player.rotation.VecHelper2.getFloatValue2();
            float f36 = this.M;
            float f37 = this.N;
            if (f35 > 1.0E-4F) {
               f36 = Math.round(this.M / f35) * f35;
               f37 = Math.round(this.N / f35) * f35;
               this.M -= f36;
               this.N -= f37;
            }

            float f38 = this.floatValue + f36;
            float f39 = MathHelper.clamp(this.floatValue2 + f37, -89.5F, 89.5F);
            wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper24 = new wtf.wyvern.utility.player.rotation.VecHelper2(
               f38, MathHelper.clamp(f39, -89.5F, 89.5F)
            );
            wtf.wyvern.utility.rotation.MathHelper1.handleVecHelper2(vecHelper24, 360.0F, 360.0F, 360.0F, 360.0F, 0, this.intValue3, flag);
            this.floatValue = af.player.getYaw();
            this.floatValue2 = af.player.getPitch();
         }
      }
   }

   private boolean checkLivingEntity(LivingEntity livingEntity, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper22) {
      if (livingEntity == null) {
         return false;
      }

      float f = Math.abs(MathHelper.wrapDegrees(vecHelper22.getFloatValue() - vecHelper2.getFloatValue()));
      float f2 = Math.abs(vecHelper22.getFloatValue22() - vecHelper2.getFloatValue22());
      return f + f2 > 2.5F;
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

      return 80;
   }
}
