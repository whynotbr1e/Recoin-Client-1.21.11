package wtf.wyvern.client.modules.helper;

import net.minecraft.entity.LivingEntity;

public class Helper2 extends Helper3 {
   @Override
   public void handleVecHelper2(wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      this.handleLivingEntity(null, vecHelper2, flag);
   }

   public void handleLivingEntity(LivingEntity livingEntity, wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2, boolean flag) {
      wtf.wyvern.utility.rotation.MathHelper1.handleVecHelper2(vecHelper2, 360.0F, 360.0F, 360.0F, 360.0F, 0, 1, flag);
      this.floatValue = vecHelper2.getFloatValue();
      this.floatValue2 = vecHelper2.getFloatValue22();
   }
}
