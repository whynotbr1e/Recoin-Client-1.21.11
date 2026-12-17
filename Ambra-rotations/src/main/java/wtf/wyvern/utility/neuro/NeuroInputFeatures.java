package wtf.wyvern.utility.neuro;

public final class NeuroInputFeatures {
   private final NeuroInputFeatures.b b1;
   private final NeuroInputFeatures.c c1;
   private final NeuroInputFeatures.a a1;
   private final NeuroInputFeatures.d d1;
   public static final int INT_CONST = 52;
   public static final int INT_CONST2 = 0;
   public static final int INT_CONST3 = 1;
   public static final int INT_CONST4 = 2;
   public static final int INT_CONST5 = 3;
   public static final int INT_CONST6 = 14;
   public static final int INT_CONST7 = 15;
   public static final int INT_CONST8 = 16;
   public static final int INT_CONST9 = 17;
   public static final int INT_CONST10 = 29;
   public static final int INT_CONST11 = 30;
   public static final String[] STRING_ARRAY = new String[]{
      "player_yaw",
      "player_pitch",
      "player_dyaw",
      "player_dpitch",
      "player_on_ground",
      "player_sprinting",
      "player_move_forward",
      "player_move_strafe",
      "player_vel_right",
      "player_vel_forward",
      "player_vel_y",
      "player_hurt_time",
      "player_air_ticks",
      "player_pose",
      "player_held_sword",
      "player_held_axe",
      "player_held_mace",
      "player_held_trident",
      "player_fall_distance",
      "player_mace_smash_ready",
      "player_blocking",
      "player_using_item",
      "target_dist_hitbox",
      "target_rel_right",
      "target_rel_up",
      "target_rel_forward",
      "target_vel_right",
      "target_vel_up",
      "target_vel_forward",
      "target_bbox_height",
      "target_bbox_width",
      "target_on_ground",
      "target_air_ticks",
      "target_hurt_time",
      "target_shielded",
      "target_los",
      "aim_err_yaw_center",
      "aim_err_pitch_center",
      "aim_err_yaw_edge",
      "aim_err_pitch_edge",
      "aim_uv_x",
      "aim_uv_y",
      "aim_ray_hit",
      "target_ang_vel_yaw",
      "target_ang_vel_pitch",
      "aim_ray_miss_dist",
      "timing_ticks_since_attack",
      "timing_attack_cooldown",
      "timing_ticks_since_target",
      "timing_recent_clicks",
      "timing_crit_ready",
      "timing_last_swing_hit"
   };

   public NeuroInputFeatures(NeuroInputFeatures.b b, NeuroInputFeatures.c c, NeuroInputFeatures.a a, NeuroInputFeatures.d d) {
      this.b1 = b;
      this.c1 = c;
      this.a1 = a;
      this.d1 = d;
   }

   public float[] getFloatArray() {
      float[] fs = new float[52];
      int i = 0;
      i = this.b1.computeIntValue(fs, i);
      i = this.c1.computeIntValue(fs, i);
      i = this.a1.computeIntValue(fs, i);
      this.d1.computeIntValue(fs, i);
      return fs;
   }

   public static void handleFloatArray(float[] fs) {
      fs[0] = 0.0F;
      fs[1] = 0.0F;
   }

   public float[] getFloatArray2() {
      float[] fs = this.getFloatArray();
      handleFloatArray(fs);
      return fs;
   }

   public NeuroInputFeatures.b getB1() {
      return this.b1;
   }

   public NeuroInputFeatures.c getC1() {
      return this.c1;
   }

   public NeuroInputFeatures.a getA1() {
      return this.a1;
   }

   public NeuroInputFeatures.d getD1() {
      return this.d1;
   }

   static {
      if (STRING_ARRAY.length != 52) {
         throw new IllegalStateException("NeuroV2 feature name count mismatch: " + STRING_ARRAY.length);
      }
   }

   public static final class a {
      private final float floatValue;
      private final float floatValue2;
      private final float floatValue3;
      private final float floatValue4;
      private final float floatValue5;
      private final float floatValue6;
      private final float floatValue7;
      private final float floatValue8;
      private final float floatValue9;
      private final float floatValue10;
      public static final int INT_CONST = 10;

      public a(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, float f10) {
         this.floatValue = f;
         this.floatValue2 = f2;
         this.floatValue3 = f3;
         this.floatValue4 = f4;
         this.floatValue5 = f5;
         this.floatValue6 = f6;
         this.floatValue7 = f7;
         this.floatValue8 = f8;
         this.floatValue9 = f9;
         this.floatValue10 = f10;
      }

      public int computeIntValue(float[] fs, int i) {
         fs[i++] = this.floatValue;
         fs[i++] = this.floatValue2;
         fs[i++] = this.floatValue3;
         fs[i++] = this.floatValue4;
         fs[i++] = this.floatValue5;
         fs[i++] = this.floatValue6;
         fs[i++] = this.floatValue7;
         fs[i++] = this.floatValue8;
         fs[i++] = this.floatValue9;
         fs[i++] = this.floatValue10;
         return i;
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

      public float getFloatValue5() {
         return this.floatValue5;
      }

      public float getFloatValue6() {
         return this.floatValue6;
      }

      public float getFloatValue7() {
         return this.floatValue7;
      }

      public float getFloatValue8() {
         return this.floatValue8;
      }

      public float getFloatValue9() {
         return this.floatValue9;
      }

      public float getFloatValue10() {
         return this.floatValue10;
      }
   }

   public static final class b {
      private final float floatValue;
      private final float floatValue2;
      private final float floatValue3;
      private final float floatValue4;
      private final float floatValue5;
      private final float floatValue6;
      private final float floatValue7;
      private final float floatValue8;
      private final float floatValue9;
      private final float floatValue10;
      private final float floatValue11;
      private final float floatValue12;
      private final float floatValue13;
      private final float floatValue14;
      private final float floatValue15;
      private final float floatValue16;
      private final float floatValue17;
      private final float floatValue18;
      private final float floatValue19;
      private final float floatValue20;
      private final float floatValue21;
      private final float floatValue22;
      public static final int INT_CONST = 22;

      public b(
         float f,
         float f2,
         float f3,
         float f4,
         float f5,
         float f6,
         float f7,
         float f8,
         float f9,
         float f10,
         float f11,
         float f12,
         float f13,
         float f14,
         float f15,
         float f16,
         float f17,
         float f18,
         float f19,
         float f20,
         float f21,
         float f22
      ) {
         this.floatValue = f;
         this.floatValue2 = f2;
         this.floatValue3 = f3;
         this.floatValue4 = f4;
         this.floatValue5 = f5;
         this.floatValue6 = f6;
         this.floatValue7 = f7;
         this.floatValue8 = f8;
         this.floatValue9 = f9;
         this.floatValue10 = f10;
         this.floatValue11 = f11;
         this.floatValue12 = f12;
         this.floatValue13 = f13;
         this.floatValue14 = f14;
         this.floatValue15 = f15;
         this.floatValue16 = f16;
         this.floatValue17 = f17;
         this.floatValue18 = f18;
         this.floatValue19 = f19;
         this.floatValue20 = f20;
         this.floatValue21 = f21;
         this.floatValue22 = f22;
      }

      public int computeIntValue(float[] fs, int i) {
         fs[i++] = this.floatValue;
         fs[i++] = this.floatValue2;
         fs[i++] = this.floatValue3;
         fs[i++] = this.floatValue4;
         fs[i++] = this.floatValue5;
         fs[i++] = this.floatValue6;
         fs[i++] = this.floatValue7;
         fs[i++] = this.floatValue8;
         fs[i++] = this.floatValue9;
         fs[i++] = this.floatValue10;
         fs[i++] = this.floatValue11;
         fs[i++] = this.floatValue12;
         fs[i++] = this.floatValue13;
         fs[i++] = this.floatValue14;
         fs[i++] = this.floatValue15;
         fs[i++] = this.floatValue16;
         fs[i++] = this.floatValue17;
         fs[i++] = this.floatValue18;
         fs[i++] = this.floatValue19;
         fs[i++] = this.floatValue20;
         fs[i++] = this.floatValue21;
         fs[i++] = this.floatValue22;
         return i;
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

      public float getFloatValue5() {
         return this.floatValue5;
      }

      public float getFloatValue6() {
         return this.floatValue6;
      }

      public float getFloatValue7() {
         return this.floatValue7;
      }

      public float getFloatValue8() {
         return this.floatValue8;
      }

      public float getFloatValue9() {
         return this.floatValue9;
      }

      public float getFloatValue10() {
         return this.floatValue10;
      }

      public float getFloatValue11() {
         return this.floatValue11;
      }

      public float getFloatValue12() {
         return this.floatValue12;
      }

      public float getFloatValue13() {
         return this.floatValue13;
      }

      public float getFloatValue14() {
         return this.floatValue14;
      }

      public float getFloatValue15() {
         return this.floatValue15;
      }

      public float getFloatValue16() {
         return this.floatValue16;
      }

      public float getFloatValue17() {
         return this.floatValue17;
      }

      public float getFloatValue18() {
         return this.floatValue18;
      }

      public float getFloatValue19() {
         return this.floatValue19;
      }

      public float getFloatValue20() {
         return this.floatValue20;
      }

      public float getFloatValue21() {
         return this.floatValue21;
      }

      public float getFloatValue22() {
         return this.floatValue22;
      }
   }

   public static final class c {
      private final float floatValue;
      private final float floatValue2;
      private final float floatValue3;
      private final float floatValue4;
      private final float floatValue5;
      private final float floatValue6;
      private final float floatValue7;
      private final float floatValue8;
      private final float floatValue9;
      private final float floatValue10;
      private final float floatValue11;
      private final float floatValue12;
      private final float floatValue13;
      private final float floatValue14;
      public static final int INT_CONST = 14;

      public c(
         float f,
         float f2,
         float f3,
         float f4,
         float f5,
         float f6,
         float f7,
         float f8,
         float f9,
         float f10,
         float f11,
         float f12,
         float f13,
         float f14
      ) {
         this.floatValue = f;
         this.floatValue2 = f2;
         this.floatValue3 = f3;
         this.floatValue4 = f4;
         this.floatValue5 = f5;
         this.floatValue6 = f6;
         this.floatValue7 = f7;
         this.floatValue8 = f8;
         this.floatValue9 = f9;
         this.floatValue10 = f10;
         this.floatValue11 = f11;
         this.floatValue12 = f12;
         this.floatValue13 = f13;
         this.floatValue14 = f14;
      }

      public int computeIntValue(float[] fs, int i) {
         fs[i++] = this.floatValue;
         fs[i++] = this.floatValue2;
         fs[i++] = this.floatValue3;
         fs[i++] = this.floatValue4;
         fs[i++] = this.floatValue5;
         fs[i++] = this.floatValue6;
         fs[i++] = this.floatValue7;
         fs[i++] = this.floatValue8;
         fs[i++] = this.floatValue9;
         fs[i++] = this.floatValue10;
         fs[i++] = this.floatValue11;
         fs[i++] = this.floatValue12;
         fs[i++] = this.floatValue13;
         fs[i++] = this.floatValue14;
         return i;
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

      public float getFloatValue5() {
         return this.floatValue5;
      }

      public float getFloatValue6() {
         return this.floatValue6;
      }

      public float getFloatValue7() {
         return this.floatValue7;
      }

      public float getFloatValue8() {
         return this.floatValue8;
      }

      public float getFloatValue9() {
         return this.floatValue9;
      }

      public float getFloatValue10() {
         return this.floatValue10;
      }

      public float getFloatValue11() {
         return this.floatValue11;
      }

      public float getFloatValue12() {
         return this.floatValue12;
      }

      public float getFloatValue13() {
         return this.floatValue13;
      }

      public float getFloatValue14() {
         return this.floatValue14;
      }
   }

   public static final class d {
      private final float floatValue;
      private final float floatValue2;
      private final float floatValue3;
      private final float floatValue4;
      private final float floatValue5;
      private final float floatValue6;
      public static final int INT_CONST = 6;

      public d(float f, float f2, float f3, float f4, float f5, float f6) {
         this.floatValue = f;
         this.floatValue2 = f2;
         this.floatValue3 = f3;
         this.floatValue4 = f4;
         this.floatValue5 = f5;
         this.floatValue6 = f6;
      }

      public int computeIntValue(float[] fs, int i) {
         fs[i++] = this.floatValue;
         fs[i++] = this.floatValue2;
         fs[i++] = this.floatValue3;
         fs[i++] = this.floatValue4;
         fs[i++] = this.floatValue5;
         fs[i++] = this.floatValue6;
         return i;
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

      public float getFloatValue5() {
         return this.floatValue5;
      }

      public float getFloatValue6() {
         return this.floatValue6;
      }
   }
}
