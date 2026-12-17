package wtf.wyvern.client.modules.helper;

import java.security.SecureRandom;
import wtf.wyvern.utility.wrapper.IMinecraft;

public abstract class Helper3 implements IMinecraft {
   protected final SecureRandom secureRandom = new SecureRandom();
   protected float floatValue;
   protected float floatValue2;
   protected boolean flag;

   public abstract void handleVecHelper2(wtf.wyvern.utility.player.rotation.VecHelper2 var1, boolean var2);

   public float getFloatValue() {
      return this.floatValue;
   }

   public float getFloatValue2() {
      return this.floatValue2;
   }

   public void setFloatValue(float f) {
      this.floatValue = f;
   }

   public void setFloatValue2(float f) {
      this.floatValue2 = f;
   }

   public void setFlag(boolean flag) {
      this.flag = flag;
   }
}
