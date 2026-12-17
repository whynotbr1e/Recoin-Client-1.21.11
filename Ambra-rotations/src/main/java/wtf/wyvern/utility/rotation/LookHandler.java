package wtf.wyvern.utility.rotation;

import com.darkmagician6.eventapi.EventManager;
import com.darkmagician6.eventapi.EventTarget;
import net.minecraft.util.math.MathHelper;
import wtf.wyvern.base.event.impl.GameEvent14;
import wtf.wyvern.base.event.impl.GameEvent17;
import wtf.wyvern.utility.wrapper.IWyvern;

public class LookHandler implements IWyvern {
   private static boolean flag;
   private static float floatValue;
   private static float floatValue2;

   public LookHandler() {
      EventManager.register(this);
   }

   @EventTarget
   public void onLook(GameEvent14 gameEvent14) {
      if (flag) {
         this.handleDouble(gameEvent14.getDoubleValue(), gameEvent14.getDoubleValue2());
         gameEvent14.update();
      }
   }

   @EventTarget
   public void onRotation(GameEvent17 gameEvent17) {
      if (flag) {
         gameEvent17.setFloatValue(floatValue);
         gameEvent17.setFloatValue2(floatValue2);
      } else {
         floatValue = gameEvent17.getFloatValue();
         floatValue2 = gameEvent17.getFloatValue2();
      }
   }

   private void handleDouble(double d, double d2) {
      floatValue2 = MathHelper.clamp((float)(floatValue2 + d2 * 0.15), -90.0F, 90.0F);
      floatValue = (float)(floatValue + d * 0.15);
   }

   public static void handleBoolean(boolean flag2) {
      flag = flag2;
   }

   public static float getFloatValue() {
      return floatValue;
   }

   public static float getFloatValue2() {
      return floatValue2;
   }

   public static void handleFloat2(float f) {
      floatValue = f;
   }

   public static void handleFloat(float f) {
      floatValue2 = f;
   }
}
