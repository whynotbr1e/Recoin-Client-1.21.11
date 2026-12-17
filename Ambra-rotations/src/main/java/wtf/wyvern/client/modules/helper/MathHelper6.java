package wtf.wyvern.client.modules.helper;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;

public class MathHelper6 extends Helper3 {
   private float floatValue1 = 0.0F;
   private float floatValue3 = 0.0F;
   private float floatValue4 = 0.0F;
   private int intValue = 0;
   private int intValue2 = 0;

   public void handleLivingEntity(LivingEntity livingEntity, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      float f = MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.floatValue);
      float f2 = vecHelper2.getFloatValue22() - this.floatValue2;
      boolean flag2 = wtf.wyvern.utility.player.VecHelper3.checkVec3d(af.player.getRotationVector(), 999.0, livingEntity.getBoundingBox());
      boolean flag3 = af.player.isGliding();
      float f3 = (float)Math.sqrt(f * f + f2 * f2);
      if (!flag2) {
         int i = 4 + Math.min(this.intValue / 3, 8) + (int)(Math.random() * 3.0);
         if (this.intValue2 < i) {
            this.intValue2++;
            if (Math.random() < 0.2) {
               f += (float)(Math.random() - 0.5) * 1.5F;
               f2 += (float)(Math.random() - 0.5) * 0.7F;
            }
         } else {
            float f4 = f3 > 12.0F ? 0.75F : 0.3F;
            this.floatValue1 = MathHelper.lerp(0.03F, this.floatValue1, f4);
            this.floatValue3 = MathHelper.lerp(0.03F, this.floatValue3, f4);
         }

         this.intValue = 0;
      } else {
         this.intValue2 = 0;
         this.floatValue1 = MathHelper.lerp(0.55F, this.floatValue1, 0.0F);
         this.floatValue3 = MathHelper.lerp(0.55F, this.floatValue3, 0.0F);
         this.intValue++;
      }

      this.floatValue4 = MathHelper.clamp(this.floatValue4 + 1.2E-4F, 0.0F, 0.35F);
      float f5 = (float)(Math.random() * 6.0 + 10.0) / (flag3 ? 2.5F : 1.0F);
      float f6 = (float)(Math.random() * 3.0 + 5.0) / (flag3 ? 2.5F : 1.0F);
      float f7 = this.floatValue1 * this.floatValue1 * (3.0F - 2.0F * this.floatValue1);
      float f8 = this.floatValue3 * this.floatValue3 * (3.0F - 2.0F * this.floatValue3);
      float f9 = f5 * f7 * (1.0F - this.floatValue4);
      float f10 = f6 * f8 * (1.0F - this.floatValue4);
      if (!af.player.isOnGround()) {
         f2 *= 0.08F;
      }

      if (flag2 && this.intValue > 2 && Math.random() < 0.18) {
         f += (float)(Math.random() - 0.5) * 2.2F;
         f2 += (float)(Math.random() - 0.5) * 1.1F;
      }

      float f11 = MathHelper.clamp(f, -f9, f9);
      float f12 = MathHelper.clamp(f2, -f10, f10);
      if (flag2 && Math.abs(f11) < 0.5F) {
         f11 = 0.0F;
      }

      if (flag2 && Math.abs(f12) < 0.3F) {
         f12 = 0.0F;
      }

      float f13 = this.floatValue + f11;
      float f14 = this.floatValue2 + f12;
      wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper22 = new wtf.wyvern.utility.player.rotation.VecHelper2(f13, f14);
      wtf.wyvern.utility.rotation.MathHelper1.handleVecHelper2(vecHelper22, 360.0F, 360.0F, 360.0F, 360.0F, 0, 1, flag);
      this.floatValue = af.player.getYaw();
      this.floatValue2 = af.player.getPitch();
   }

   @Override
   public void handleVecHelper2(wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
   }
}
