package ru.recoin.implement.features.modules.combat.killaura.rotation.model;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.util.Random;

public final class HolyFakeNetwork {
   public static final String CONST1 = "/assets/recoin/holyfake/brain.bin";
   public static final int CONST2 = 15;
   public static final float CONST3 = 10.0F;
   public static final float CONST4 = 5.0F;
   public static final int CONST5 = 1314411330;
   public static final int CONST6 = 1;
   public static final float CONST7 = -6.0F;
   public static final float CONST8 = 3.0F;
   public int intVal1;
   public int intVal2;
   public int intVal3;
   public float[] field1;
   public float[] field2;
   public float[] field3;
   public float[] field4;
   public float[] field5;
   public float[] field6;
   public float[] field7;
   public float[] field8;
   public static HolyFakeNetwork field9;
   public static boolean flag1;

   public HolyFakeNetwork(int var1, int var2, int var3) {
      this.method_2262(var1, var2, var3);
   }

   public int outputs() {
      byte var1 = 1;
      int var3 = 5;
      int var5 = this.intVal3;
      var3 *= var5;
      return var1 + var3;
   }

   public static synchronized HolyFakeNetwork bundled() {
      if (field9 == null) {
         try (InputStream input = HolyFakeNetwork.class.getResourceAsStream(CONST1)) {
            if (input == null) throw new IOException(CONST1);
            field9 = read(input);
         } catch (IOException e) {
            throw new IllegalStateException("РќРµ СѓРґР°Р»РѕСЃСЊ Р·Р°РіСЂСѓР·РёС‚СЊ РІРµСЃР° HolyFake", e);
         }
      }
      return field9;
   }

   public static HolyFakeNetwork read(InputStream input) throws IOException {
      DataInputStream in = new DataInputStream(new BufferedInputStream(input));
      if (in.readInt()!=1314411330 || in.readInt()!=1 || in.readInt()!=15) throw new IOException("Invalid HolyFake header");
      int inputs=in.readInt(), hidden=in.readInt(), mixtures=in.readInt();
      if (inputs<1 || inputs>1024 || hidden<1 || hidden>1024 || mixtures<1 || mixtures>32) throw new IOException("Invalid HolyFake dimensions");
      var net = new HolyFakeNetwork(inputs, hidden, mixtures);
      for (float[] weights : new float[][] {net.field1,net.field2,net.field3,net.field4,net.field5,net.field6,net.field7,net.field8}) {
         for (int i=0;i<weights.length;i++) {
            weights[i]=in.readFloat();
            if (!Float.isFinite(weights[i])) throw new IOException("Invalid HolyFake weight");
         }
      }
      if (in.read()!=-1) throw new IOException("Trailing HolyFake data");
      return net;
   }

   public HolyFakeState newState() {
      HolyFakeState var1 = new HolyFakeState(this);
      return var1;
   }

   public void step(HolyFakeState var1, float[] var2) {
      byte var11 = 0;
      int var3 = var11;

      while (true) {
         int var13 = this.intVal1;
         if (var3 >= var13) {
            var11 = 0;
            var3 = var11;

            label59:
            while (true) {
               int var76 = 3;
               int var108 = this.intVal2;
               var76 *= var108;
               if (var3 >= var76) {
                  var11 = 0;
                  var3 = var11;

                  while (true) {
                     var76 = this.intVal2;
                     if (var3 >= var76) {
                        float[] var65 = var1.field5;
                        int var97 = 0;
                        float[] var126 = var1.field1;
                        int var137 = 0;
                        int var141 = this.intVal2;
                        System.arraycopy(var65, var97, var126, var137, var141);
                        var11 = 0;
                        var3 = var11;

                        while (true) {
                           var97 = this.outputs();
                           if (var3 >= var97) {
                              return;
                           }

                           float[] var67 = this.field8;
                           float var68 = var67[var3];
                           float var27 = var68;
                           var11 = 0;
                           int var30 = var11;

                           while (true) {
                              var97 = this.intVal2;
                              if (var30 >= var97) {
                                 float[] var71 = var1.field6;
                                 var71[var3] = var27;
                                 var3++;
                                 break;
                              }

                              float[] var100 = this.field7;
                              var137 = this.intVal2;
                              var108 = var3 * var137;
                              var108 += var30;
                              float var101 = var100[var108];
                              float[] var129 = var1.field1;
                              float var130 = var129[var30];
                              float var102 = var101 * var130;
                              float var70 = var27 + var102;
                              var27 = var70;
                              var30++;
                           }
                        }
                     }

                     float[] var50 = var1.field3;
                     float var51 = var50[var3];
                     float[] var87 = var1.field4;
                     float var88 = var87[var3];
                     float var52 = var51 + var88;
                     float var53 = vmHelper_2(var52);
                     float[] var54 = var1.field3;
                     var76 = this.intVal2;
                     var76 += var3;
                     float var55 = var54[var76];
                     float[] var91 = var1.field4;
                     var108 = this.intVal2;
                     var108 += var3;
                     float var92 = var91[var108];
                     float var56 = var55 + var92;
                     float var57 = vmHelper_2(var56);
                     float[] var58 = var1.field3;
                     int var93 = 2;
                     var108 = this.intVal2;
                     var93 *= var108;
                     var93 += var3;
                     float var59 = var58[var93];
                     float[] var120 = var1.field4;
                     int var133 = 2;
                     int var19 = this.intVal2;
                     var133 *= var19;
                     var133 += var3;
                     float var121 = var120[var133];
                     float var96 = var53 * var121;
                     float var60 = var59 + var96;
                     double var61 = var60;
                     double var62 = Math.tanh(var61);
                     float var63 = (float)var62;
                     float[] var64 = var1.field5;
                     float var122 = 1.0F;
                     float var123 = var122 - var57;
                     float var124 = var123 * var63;
                     float[] var139 = var1.field1;
                     float var140 = var139[var3];
                     float var136 = var57 * var140;
                     float var125 = var124 + var136;
                     var64[var3] = var125;
                     var3++;
                  }
               }

               float[] var39 = this.field5;
               float var40 = var39[var3];
               float var25 = var40;
               float[] var41 = this.field6;
               float var42 = var41[var3];
               float var28 = var42;
               var11 = 0;
               int var9 = var11;

               while (true) {
                  var76 = this.intVal1;
                  if (var9 >= var76) {
                     var11 = 0;
                     var9 = var11;

                     while (true) {
                        var76 = this.intVal2;
                        if (var9 >= var76) {
                           float[] var47 = var1.field3;
                           var47[var3] = var25;
                           float[] var48 = var1.field4;
                           var48[var3] = var28;
                           var3++;
                           continue label59;
                        }

                        float[] var83 = this.field4;
                        int var132 = this.intVal2;
                        var108 = var3 * var132;
                        var108 += var9;
                        float var84 = var83[var108];
                        float[] var115 = var1.field1;
                        float var116 = var115[var9];
                        float var85 = var84 * var116;
                        float var46 = var28 + var85;
                        var28 = var46;
                        var9++;
                     }
                  }

                  float[] var79 = this.field3;
                  int var131 = this.intVal1;
                  var108 = var3 * var131;
                  var108 += var9;
                  float var80 = var79[var108];
                  float[] var111 = var1.field2;
                  float var112 = var111[var9];
                  float var81 = var80 * var112;
                  float var44 = var25 + var81;
                  var25 = var44;
                  var9++;
               }
            }
         }

         float[] var33 = this.field2;
         float var34 = var33[var3];
         float var5 = var34;
         var11 = 0;
         int var7 = var11;

         while (true) {
            byte var72 = 15;
            if (var7 >= var72) {
               float[] var37 = var1.field2;
               double var105 = var5;
               var105 = Math.tanh(var105);
               float var107 = (float)var105;
               var37[var3] = var107;
               var3++;
               break;
            }

            float[] var73 = this.field1;
            byte var17 = 15;
            int var15 = var3 * var17;
            var15 += var7;
            float var74 = var73[var15];
            float var104 = var2[var7];
            float var75 = var74 * var104;
            float var36 = var5 + var75;
            var5 = var36;
            var7++;
         }
      }
   }

   public void sample(HolyFakeState var1, Random var2, float var3, float[] var4) {
      float[] var21 = var1.field6;
      float[] var5 = var21;
      float var37 = var2.nextFloat();
      int var25 = 0;
      float var23 = var21[var25];
      var23 = vmHelper_2(var23);
      float var129;
      int var38 = (var129 = var37 - var23) == 0.0F ? 0 : (var129 < 0.0F ? -1 : 1);
      if (var38 < 0) {
         byte var94 = 0;
         byte var122 = 1;
         float var128 = 0.0F;
         var4[var122] = var128;
         var4[var94] = var128;
      } else {
         float var39 = Float.NEGATIVE_INFINITY;
         float var7 = var39;
         byte var40 = 0;
         int var9 = var40;

         while (true) {
            int var67 = this.intVal3;
            if (var9 >= var67) {
               float var42 = 0.0F;
               float var34 = var42;
               byte var43 = 0;
               int var11 = var43;

               while (true) {
                  int var70 = this.intVal3;
                  if (var11 >= var70) {
                     float var45 = var2.nextFloat();
                     float var46 = var45 * var34;
                     float var35 = var46;
                     int var47 = this.intVal3;
                     byte var77 = 1;
                     int var48 = var47 - var77;
                     int var13 = var48;
                     byte var49 = 0;
                     int var15 = var49;

                     while (true) {
                        int var78 = this.intVal3;
                        if (var15 >= var78) {
                           break;
                        }

                        var25 = (byte)1;
                        int var114 = 5;
                        var114 *= var15;
                        var25 += var114;
                        var23 = var5[var25];
                        var23 /= var3;
                        var23 -= var7;
                        double var82 = var23;
                        double var83 = Math.exp(var82);
                        var23 = (float)var83;
                        float var50 = var35 - var23;
                        var35 = var50;
                        var23 = 0.0F;
                        float var130;
                        int var51 = (var130 = var50 - var23) == 0.0F ? 0 : (var130 < 0.0F ? -1 : 1);
                        if (var51 <= 0) {
                           var13 = var15;
                           break;
                        }

                        var15++;
                     }

                     byte var52 = 1;
                     byte var86 = 5;
                     int var87 = var86 * var13;
                     int var53 = var52 + var87;
                     byte var101 = 3;
                     int var88 = var53 + var101;
                     float var54 = var5[var88];
                     var23 = -6.0F;
                     float var102 = 3.0F;
                     float var55 = vmHelper_1(var54, var23, var102);
                     double var56 = var55;
                     double var57 = Math.exp(var56);
                     float var58 = (float)var57;
                     float var59 = var58 * var3;
                     var101 = 4;
                     int var90 = var53 + var101;
                     float var60 = var5[var90];
                     var23 = -6.0F;
                     float var104 = 3.0F;
                     float var61 = vmHelper_1(var60, var23, var104);
                     double var62 = var61;
                     double var63 = Math.exp(var62);
                     float var64 = (float)var63;
                     float var65 = var64 * var3;
                     byte var92 = 0;
                     byte var29 = 1;
                     int var116 = var53 + var29;
                     float var105 = var5[var116];
                     double var123 = var2.nextGaussian();
                     float var124 = (float)var123;
                     float var117 = var59 * var124;
                     float var106 = var105 + var117;
                     float var118 = 10.0F;
                     float var107 = var106 * var118;
                     var4[var92] = var107;
                     byte var93 = 1;
                     var29 = 2;
                     var116 = var53 + var29;
                     float var108 = var5[var116];
                     double var126 = var2.nextGaussian();
                     float var127 = (float)var126;
                     float var120 = var65 * var127;
                     float var109 = var108 + var120;
                     float var121 = 5.0F;
                     float var110 = var109 * var121;
                     var4[var93] = var110;
                     return;
                  }

                  int var97 = 1;
                  int var112 = 5;
                  var112 *= var11;
                  var97 += var112;
                  var23 = var5[var97];
                  var23 /= var3;
                  var23 -= var7;
                  double var74 = var23;
                  double var75 = Math.exp(var74);
                  var23 = (float)var75;
                  float var44 = var34 + var23;
                  var34 = var44;
                  var11++;
               }
            }

            int var95 = 1;
            int var27 = 5;
            var27 *= var9;
            var95 += var27;
            var23 = var5[var95];
            var23 /= var3;
            float var41 = Math.max(var7, var23);
            var7 = var41;
            var9++;
         }
      }
   }

   public void method_2262(int var1, int var2, int var3) {
      this.intVal1 = var1;
      this.intVal2 = var2;
      this.intVal3 = var3;
      byte var8 = 15;
      int var6 = var1 * var8;
      float[] var9 = new float[var6];
      this.field1 = var9;
      float[] var10 = new float[var1];
      this.field2 = var10;
      int var11 = 3;
      var11 *= var2;
      var11 *= var1;
      float[] var14 = new float[var11];
      this.field3 = var14;
      int var15 = 3;
      var15 *= var2;
      var15 *= var2;
      float[] var18 = new float[var15];
      this.field4 = var18;
      int var19 = 3;
      var19 *= var2;
      float[] var21 = new float[var19];
      this.field5 = var21;
      int var22 = 3;
      var22 *= var2;
      float[] var24 = new float[var22];
      this.field6 = var24;
      var22 = this.outputs();
      var22 *= var2;
      float[] var27 = new float[var22];
      this.field7 = var27;
      var22 = this.outputs();
      float[] var29 = new float[var22];
      this.field8 = var29;
   }

   public static float vmHelper_1(float var0, float var1, float var2) {
      float var7;
      int var3 = (var7 = var0 - var1) == 0.0F ? 0 : (var7 < 0.0F ? -1 : 1);
      float var6;
      if (var3 < 0) {
         var6 = var1;
      } else {
         var6 = Math.min(var0, var2);
      }

      return var6;
   }

   public static float vmHelper_2(float var0) {
      float var1 = 1.0F;
      float var3 = 1.0F;
      float var5 = -var0;
      double var8 = var5;
      double var9 = Math.exp(var8);
      var5 = (float)var9;
      var3 += var5;
      return var1 / var3;
   }
}
