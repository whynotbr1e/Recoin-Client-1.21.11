package ru.recoin.implement.features.modules.combat.killaura.rotation.model;

import java.util.Arrays;
import java.util.Objects;

public final class HolyFakeState {
   public float[] field1;
   public float[] field2;
   public float[] field3;
   public float[] field4;
   public float[] field5;
   public float[] field6;
   public HolyFakeNetwork this$0;

   public HolyFakeState(HolyFakeNetwork var1) {
      Objects.requireNonNull(var1);
      this.this$0 = var1;

      this.method_4909(var1);
   }

   public void clear() {
      float[] var1 = this.field1;
      float var3 = 0.0F;
      Arrays.fill(var1, var3);
   }

   public void method_4909(HolyFakeNetwork var1) {
      HolyFakeNetwork var4 = this.this$0;
      int var7 = var4.intVal2;
      float[] var8 = new float[var7];
      this.field1 = var8;
      var4 = this.this$0;
      int var10 = var4.intVal1;
      float[] var11 = new float[var10];
      this.field2 = var11;
      byte var12 = 3;
      HolyFakeNetwork var6 = this.this$0;
      int var24 = var6.intVal2;
      int var13 = var12 * var24;
      float[] var14 = new float[var13];
      this.field3 = var14;
      byte var15 = 3;
      var6 = this.this$0;
      int var26 = var6.intVal2;
      int var16 = var15 * var26;
      float[] var17 = new float[var16];
      this.field4 = var17;
      var4 = this.this$0;
      int var19 = var4.intVal2;
      float[] var20 = new float[var19];
      this.field5 = var20;
      var4 = this.this$0;
      int var22 = var4.outputs();
      float[] var23 = new float[var22];
      this.field6 = var23;
   }
}
