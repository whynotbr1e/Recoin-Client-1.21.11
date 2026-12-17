package wtf.wyvern.utility.player.rotation;

import java.security.SecureRandom;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.network.PlayerListEntry;
import wtf.wyvern.utility.entity.EntityMotionUtil;
import wtf.wyvern.utility.rotation.MathHelper1;
import wtf.wyvern.utility.wrapper.IMinecraft;

public class VecHelper1 implements IMinecraft {
   private final SecureRandom secureRandom = new SecureRandom();
   private float floatValue;
   private boolean flag;
   private float floatValue2;
   private float floatValue3;
   private float floatValue4 = 0.0F;
   private float floatValue5 = 0.0F;
   private long longValue = 0L;

   public void handleVecHelper2(VecHelper2 vecHelper2, boolean flag) {
      float f = MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue2);
      float f2 = vecHelper2.getFloatValue22() - this.floatValue3;
      float f3 = this.floatValue2 + f;
      float f4 = this.floatValue3 + f2;
      float f5 = VecHelper2.getFloatValue2();
      f3 -= (f3 - this.floatValue2) % f5;
      f4 -= (f4 - this.floatValue3) % f5;
      VecHelper2 vecHelper22 = new VecHelper2(f3, f4);
      MathHelper1.handleVecHelper2(vecHelper22, 360.0F, 360.0F, 360.0F, 360.0F, 0, 1, flag);
      this.floatValue2 = vecHelper22.getFloatValue();
      this.floatValue3 = vecHelper22.getFloatValue22();
   }

   public void handleLivingEntity(LivingEntity livingEntity, VecHelper2 vecHelper2, float f, float f2, boolean flag) {
      if (af.player.isGliding()) {
         if (af.player.isGliding() && livingEntity.isGliding()) {
            if (this.flag) {
               if (this.floatValue >= -0.02F) {
                  float f3 = Math.abs(MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue2)) > 80.0F
                     ? 0.1F
                     : this.secureRandom.nextFloat(0.001F, 0.005F);
                  f3 *= 0.95F + this.secureRandom.nextFloat() * 0.1F;
                  this.floatValue -= f3;
               }

               if (this.floatValue <= -0.02F) {
                  this.flag = false;
               }
            } else {
               float f4 = this.secureRandom.nextFloat(0.005F, 0.012F);
               f4 *= 0.92F + this.secureRandom.nextFloat() * 0.16F;
               this.floatValue += f4;
               if (this.floatValue >= 0.17F
                  || wtf.wyvern.utility.player.VecHelper3.checkVec3d(
                     af.player.getRotationVector(),
                     3.0,
                     livingEntity.getBoundingBox()
                        .offset(
                           af.player.isGliding() && livingEntity instanceof PlayerEntity && livingEntity.isGliding()
                              ? EntityMotionUtil.computeVec3d(livingEntity, livingEntity.getPos(), f2)
                              : Vec3d.ZERO
                        )
                  )) {
                  this.flag = true;
               }
            }
         } else if (this.flag) {
            if (this.floatValue >= -0.01F) {
               float f5 = Math.abs(MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue2)) > 80.0F
                  ? 0.1F
                  : this.secureRandom.nextFloat(0.001F, 0.005F);
               f5 *= 0.94F + this.secureRandom.nextFloat() * 0.12F;
               this.floatValue -= f5;
            }

            if (this.floatValue <= -0.01F) {
               this.flag = false;
            }
         } else {
            float f6 = this.secureRandom.nextFloat(0.001F, 0.007F);
            f6 *= 0.9F + this.secureRandom.nextFloat() * 0.2F;
            this.floatValue += f6;
            if (this.floatValue >= 0.22F
               || wtf.wyvern.utility.player.VecHelper3.checkVec3d(
                  af.player.getRotationVector(),
                  3.0,
                  livingEntity.getBoundingBox()
                     .offset(
                        af.player.isGliding() && livingEntity instanceof PlayerEntity && livingEntity.isGliding()
                           ? EntityMotionUtil.computeVec3d(livingEntity, livingEntity.getPos(), f2)
                           : Vec3d.ZERO
                     )
                     .expand(-0.5)
               )) {
               this.flag = true;
            }
         }

         float f7 = MathHelper.clamp(this.floatValue, 0.0F, 1.0F);
         if (af.player.hurtTime > 0 && (af.player.velocityDirty || af.player.getVelocity().lengthSquared() > 0.001)) {
            f7 *= 0.45F;
         }

         float f8 = MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue2);
         float f9 = vecHelper2.getFloatValue22() - this.floatValue3;
         float f10 = MathHelper.clamp(f7, 0.08F, 1.0F);
         f10 = MathHelper.clamp(f10 * 1.55F, 0.08F, 1.0F);
         float f11 = (this.secureRandom.nextFloat() - 0.5F) * 0.022F;
         float f12 = (this.secureRandom.nextFloat() - 0.5F) * 0.013F;
         float f13 = this.floatValue2 + f8 * f10 + f11;
         float f14 = 0.72F;
         float f15 = (float)Math.floor(Math.abs(f9) / f14);
         float f16 = f15 * f14 * Math.signum(f9) * f10;
         float f17 = this.floatValue3 + f16 + f12;
         float f18 = VecHelper2.getFloatValue2();
         f13 -= (f13 - this.floatValue2) % f18;
         f17 -= (f17 - this.floatValue3) % f18;
         VecHelper2 vecHelper22 = new VecHelper2(f13, f17);
         float f19 = MathHelper.wrapDegrees(af.gameRenderer.getCamera().getYaw() - this.floatValue2);
         float f20 = MathHelper.wrapDegrees(af.gameRenderer.getCamera().getPitch() - this.floatValue3);
         if (af.options.getPerspective() == Perspective.field_26666) {
            f19 = MathHelper.wrapDegrees(af.gameRenderer.getCamera().getYaw() - 180.0F - this.floatValue2);
            f20 = -af.gameRenderer.getCamera().getPitch() - this.floatValue3;
         }

         float f21 = Math.abs(f19) < 5.0F && Math.abs(f20) < 5.0F ? 360.0F : 120.0F;
         MathHelper1.handleVecHelper2(new VecHelper2(vecHelper22.getFloatValue(), vecHelper22.getFloatValue22()), f21, f21, f21, f21, 0, 1, flag);
         this.floatValue2 = vecHelper22.getFloatValue();
         this.floatValue3 = vecHelper22.getFloatValue22();
      } else {
         double d = af.player.distanceTo(livingEntity);
         float f22 = Math.abs(MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue2));
         float f23 = 1.0F;
         if ((d < 0.7 || f22 > 85.0F) && f22 > 40.0F) {
            f23 = 0.3F;
         }

         if (this.flag) {
            if (this.floatValue >= -0.01F) {
               float f24 = 0.007F * (0.93F + this.secureRandom.nextFloat() * 0.14F);
               this.floatValue -= f24;
            }

            if (this.floatValue <= -0.01F) {
               this.flag = false;
            }
         } else {
            float f25 = MathHelper.clamp(f22 / 25.0F, 0.5F, 1.0F);
            float f26 = 0.0035F * f25 * (0.9F + this.secureRandom.nextFloat() * 0.2F);
            this.floatValue += f26;
            if (this.floatValue >= 0.12F) {
               this.flag = true;
            }
         }

         float f27 = MathHelper.clamp(this.floatValue, 0.0F, 1.0F);
         if (af.player.hurtTime > 0 && (af.player.velocityDirty || af.player.getVelocity().lengthSquared() > 0.001)) {
            f27 *= 0.45F;
         }

         float f28 = MathHelper.clamp(f27, 0.08F, 1.0F);
         float f29 = (this.secureRandom.nextFloat() - 0.5F) * 0.018F;
         float f30 = (this.secureRandom.nextFloat() - 0.5F) * 0.009F;
         float f31 = this.floatValue2 + MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue2) * (f28 * f23) + f29;
         float f32 = vecHelper2.getFloatValue22() - this.floatValue3;
         float f33 = 0.72F;
         float f34 = (float)Math.floor(Math.abs(f32) / f33);
         float f35 = f34 * f33 * Math.signum(f32) * (f28 * f23);
         float f36 = this.floatValue3 + f35 + f30;
         float f37 = VecHelper2.getFloatValue2();
         f31 -= (f31 - this.floatValue2) % f37;
         f36 -= (f36 - this.floatValue3) % f37;
         VecHelper2 vecHelper23 = new VecHelper2(f31, f36);
         float f38 = f23 < 1.0F ? 45.0F : 110.0F;
         float f39 = MathHelper.wrapDegrees(af.gameRenderer.getCamera().getYaw() - this.floatValue2);
         float f40 = MathHelper.wrapDegrees(af.gameRenderer.getCamera().getPitch() - this.floatValue3);
         MathHelper1.handleVecHelper2(
            new VecHelper2(vecHelper23.getFloatValue(), vecHelper23.getFloatValue22()),
            f38,
            f38,
            !(Math.abs(f39) > 3.0F) && !(Math.abs(f40) > 3.0F) ? 360.0F : 0.0F,
            !(Math.abs(f39) > 3.0F) && !(Math.abs(f40) > 3.0F) ? 360.0F : 0.0F,
            0,
            1,
            flag
         );
         this.floatValue2 = vecHelper23.getFloatValue();
         this.floatValue3 = vecHelper23.getFloatValue22();
      }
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

   public float getFloatValue2() {
      return this.floatValue2;
   }

   public float getFloatValue3() {
      return this.floatValue3;
   }

   public void setFloatValue2(float f) {
      this.floatValue2 = f;
   }

   public void setFloatValue3(float f) {
      this.floatValue3 = f;
   }
}
