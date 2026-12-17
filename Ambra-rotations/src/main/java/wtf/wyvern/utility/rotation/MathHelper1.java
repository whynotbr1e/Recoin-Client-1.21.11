package wtf.wyvern.utility.rotation;

import com.darkmagician6.eventapi.EventManager;
import com.darkmagician6.eventapi.EventTarget;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.MathHelper;
import wtf.wyvern.base.event.impl.GameEvent20;
import wtf.wyvern.base.event.impl.InputEvent1;
import wtf.wyvern.utility.player.VecHelper1;
import wtf.wyvern.utility.player.rotation.VecHelper2;
import wtf.wyvern.utility.wrapper.IWyvern;

public class MathHelper1 implements IWyvern {
   public static MathHelper1 mathHelper1 = new MathHelper1();
   private MathHelper1.a a1 = MathHelper1.a.IDLE;
   private float floatValue;
   private float floatValue2;
   private float floatValue3;
   private float floatValue4;
   private int intValue;
   private int intValue2;
   private int intValue3;
   private VecHelper2 vecHelper2 = new VecHelper2(0.0F, 0.0F);

   public MathHelper1() {
      EventManager.register(this);
      new LookHandler();
   }

   public static double computeDoubleValue(float f, float f2, float f3) {
      if (f2 < 0.0F) {
         f += 180.0F;
      }

      float f4 = 1.0F;
      if (f2 < 0.0F) {
         f4 = -0.5F;
      }

      if (f2 > 0.0F) {
         f4 = 0.5F;
      }

      if (f3 > 0.0F) {
         f -= 90.0F * f4;
      }

      if (f3 < 0.0F) {
         f += 90.0F * f4;
      }

      return Math.toRadians(f);
   }

   @EventTarget
   public void onInput(InputEvent1 inputEvent1) {
      if (this.check()) {
         VecHelper1.handleInputEvent1(inputEvent1, MathHelper.wrapDegrees(af.gameRenderer.getCamera().getYaw()));
      }
   }

   private void update() {
      VecHelper2 vecHelper2 = new VecHelper2(LookHandler.getFloatValue(), LookHandler.getFloatValue2());
      if (this.checkVecHelper2(vecHelper2, this.getFloatValue3(), this.getFloatValue4())) {
         this.update2();
      }
   }

   @EventTarget
   public void onEventTick(GameEvent20 gameEvent20) {
      if (this.getA1().equals(MathHelper1.a.AIM) && this.getIntValue3() > this.getIntValue2()) {
         this.computeMathHelper1(MathHelper1.a.RESET);
      }

      if (this.getA1().equals(MathHelper1.a.RESET)) {
         this.update();
      }

      this.intValue3++;
   }

   public static Vec2f computeVec2f(Vec2f vec2f, Vec2f vec2f2) {
      double d = (Double)af.options.getMouseSensitivity().getValue();
      double d2 = Math.pow(d * 0.6F + 0.2F, 3.0) * 8.0;
      double d3 = vec2f2.x;
      double d4 = vec2f2.y;
      double d5 = vec2f.x;
      double d6 = vec2f.y;
      double d7 = Math.round((d5 - d3) / (d2 * 0.15F)) * d2 * 0.15F;
      double d8 = Math.round((d6 - d4) / (d2 * 0.15F)) * d2 * 0.15F;
      return new Vec2f((float)(d3 + d7), (float)(d4 + d8));
   }

   public static void handleVecHelper2(VecHelper2 vecHelper2, float f, float f2, float f3, float f4, int i, int i2, boolean flag) {
      MathHelper1 mathHelper12 = mathHelper1;
      if (mathHelper12.getIntValue() <= i2) {
         if (mathHelper12.getA1().equals(MathHelper1.a.IDLE) && !flag) {
            LookHandler.handleBoolean(true);
         }

         mathHelper12.computeMathHelper12(f);
         mathHelper12.computeMathHelper1(f2);
         mathHelper12.computeMathHelper14(f3);
         mathHelper12.computeMathHelper13(f4);
         mathHelper12.computeMathHelper1(i);
         mathHelper12.computeMathHelper12(i2);
         mathHelper12.computeMathHelper1(MathHelper1.a.AIM);
         mathHelper12.computeMathHelper1(vecHelper2);
         mathHelper12.checkVecHelper2(vecHelper2, f, f2);
      }
   }

   public static void handleVecHelper2(VecHelper2 vecHelper2, float f, float f2, int i, int i2) {
      handleVecHelper2(vecHelper2, f, f, f2, f2, i, i2, false);
   }

   public static void handleVecHelper2(VecHelper2 vecHelper2, float f, float f2, float f3, int i, int i2) {
      handleVecHelper2(vecHelper2, f, f2, f3, f3, i, i2, false);
   }

   private boolean checkVecHelper2(VecHelper2 vecHelper2, float f, float f2) {
      if (af.player == null) {
         return false;
      }

      VecHelper2 vecHelper22 = new VecHelper2(af.player.getYaw(), af.player.getPitch());
      float f3 = MathHelper.wrapDegrees(vecHelper2.getFloatValue() - vecHelper22.getFloatValue());
      float f4 = vecHelper2.getFloatValue22() - vecHelper22.getFloatValue22();
      float f5 = Math.abs(f3) + Math.abs(f4);
      float f6 = f5 == 0.0F ? 0.0F : Math.abs(f3 / f5) * f;
      float f7 = f5 == 0.0F ? 0.0F : Math.abs(f4 / f5) * f2;
      Vec2f vec2f = computeVec2f(
         new Vec2f(
            af.player.getYaw() + MathHelper.clamp(f3, -f6, f6),
            MathHelper.clamp(af.player.getPitch() + MathHelper.clamp(f4, -f7, f7), -90.0F, 90.0F)
         ),
         new Vec2f(af.player.getYaw(), af.player.getPitch())
      );
      af.player.setYaw(vec2f.x);
      af.player.setPitch(vec2f.y);
      VecHelper2 vecHelper23 = new VecHelper2(af.player.getYaw(), af.player.getPitch());
      this.computeMathHelper13(0);
      return vecHelper23.computeFloatValue(vecHelper2)
         < (this.a1.equals(MathHelper1.a.RESET) ? Math.hypot(this.floatValue3, this.floatValue4) : Math.hypot(this.floatValue, this.floatValue2));
   }

   public void update2() {
      this.computeMathHelper1(MathHelper1.a.IDLE);
      this.computeMathHelper12(0);
      LookHandler.handleBoolean(false);
   }

   public boolean check() {
      return !this.a1.equals(MathHelper1.a.IDLE);
   }

   public MathHelper1.a getA1() {
      return this.a1;
   }

   public float getFloatValue() {
      return this.floatValue;
   }

   public float getFloatValue2() {
      return this.floatValue2;
   }

   public float getFloatValue3() {
      return this.floatValue3;
   }

   public float getFloatValue4() {
      return this.floatValue4;
   }

   public int getIntValue() {
      return this.intValue;
   }

   public int getIntValue2() {
      return this.intValue2;
   }

   public int getIntValue3() {
      return this.intValue3;
   }

   public VecHelper2 getVecHelper2() {
      return this.vecHelper2;
   }

   public MathHelper1 computeMathHelper1(MathHelper1.a a) {
      this.a1 = a;
      return this;
   }

   public MathHelper1 computeMathHelper12(float f) {
      this.floatValue = f;
      return this;
   }

   public MathHelper1 computeMathHelper1(float f) {
      this.floatValue2 = f;
      return this;
   }

   public MathHelper1 computeMathHelper14(float f) {
      this.floatValue3 = f;
      return this;
   }

   public MathHelper1 computeMathHelper13(float f) {
      this.floatValue4 = f;
      return this;
   }

   public MathHelper1 computeMathHelper12(int i) {
      this.intValue = i;
      return this;
   }

   public MathHelper1 computeMathHelper1(int i) {
      this.intValue2 = i;
      return this;
   }

   public MathHelper1 computeMathHelper13(int i) {
      this.intValue3 = i;
      return this;
   }

   public MathHelper1 computeMathHelper1(VecHelper2 vecHelper2) {
      this.vecHelper2 = vecHelper2;
      return this;
   }

   public enum a {
      AIM,
      RESET,
      IDLE;

      private static MathHelper1.a[] $values() {
         return new MathHelper1.a[]{AIM, RESET, IDLE};
      }
   }
}
