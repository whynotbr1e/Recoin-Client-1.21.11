package wtf.wyvern.client.modules.helper;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import wtf.wyvern.utility.neuro.NeuroModel;

public class MathHelper5 extends Helper3 {
   private boolean flag1;

   @Override
   public void handleVecHelper2(wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      this.handleLivingEntity(null, vecHelper2, flag);
   }

   public void handleLivingEntity(LivingEntity livingEntity, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      if (af.player != null) {
         if (!this.flag1) {
            this.flag1 = true;
            this.floatValue = af.player.getYaw();
            this.floatValue2 = af.player.getPitch();
         }

         wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper22 = new wtf.wyvern.utility.player.rotation.VecHelper2(
            af.player.getYaw(), af.player.getPitch()
         );
         wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper23 = livingEntity != null
            ? NeuroModel.getInstance().computeVecHelper2(livingEntity, vecHelper22, vecHelper2)
            : NeuroModel.getInstance().computeVecHelper2(vecHelper22, vecHelper2);
         float f = wtf.wyvern.utility.player.rotation.VecHelper2.getFloatValue2();
         float f2 = MathHelper.wrapDegrees(vecHelper23.getFloatValue() - vecHelper22.getFloatValue());
         float f3 = vecHelper23.getFloatValue22() - vecHelper22.getFloatValue22();
         f2 -= f2 % f;
         f3 -= f3 % f;
         wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper24 = new wtf.wyvern.utility.player.rotation.VecHelper2(
            vecHelper22.getFloatValue() + f2, MathHelper.clamp(vecHelper22.getFloatValue22() + f3, -90.0F, 90.0F)
         );
         wtf.wyvern.utility.rotation.MathHelper1.handleVecHelper2(vecHelper24, 360.0F, 360.0F, 360.0F, 360.0F, 0, 1, flag);
         this.floatValue = vecHelper24.getFloatValue();
         this.floatValue2 = vecHelper24.getFloatValue22();
      }
   }
}
