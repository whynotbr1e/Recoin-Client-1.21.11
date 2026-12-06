// Deobfuscated: rrnP_2 -> RenderEvent | Render event [Core] (Celestial Beta 1.16.5)
package celestial.core;

import celestial.Ml_1;
import celestial.rjV_2;
import celestial.rrQX;
public class RenderEvent {
   public Object[] id_class;
   private static short[] id_byte;
   public static Object[] id_break;
   private static float[] id_protected;
   private static byte[] id_throws;
   private static boolean[] id_case;

   public float id_byte() {
      return (Float)this.id_class[id_byte[10]];
   }

   public RenderEvent() {
      this.id_implements();
   }

   private static void ntfClinit() {
      id_private();
      id_protected();
      id_case();
      id_throws();
      id_catch();
   }

   static {
      ntfClinit();
   }

   public Ml_1 id_class() {
      return (Ml_1)this.id_class[id_byte[8]];
   }

   public static void id_class(Ml_1 var0, rjV_2 var1, float var2) {
      RenderEvent var3 = id_break(var0, var1, var2);
      ((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_byte[7]]).id_finally().id_class(var3);
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -860559552;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -4877203622659303421L;
   }

   public rjV_2 id_break() {
      return (rjV_2)this.id_class[id_byte[9]];
   }

   public static RenderEvent id_break(Ml_1 var0, rjV_2 var1, float var2) {
      RenderEvent var10000 = (RenderEvent)id_break[id_byte[0]];
      Ml_1 var7 = var0;
      var10000.id_class[id_byte[1]] = var7;
      var10000 = (RenderEvent)id_break[id_byte[2]];
      rjV_2 var8 = var1;
      var10000.id_class[id_byte[3]] = var8;
      var10000 = (RenderEvent)id_break[id_byte[4]];
      Float var9 = var2;
      var10000.id_class[id_byte[5]] = var9;
      return (RenderEvent)id_break[id_byte[6]];
   }

   private static void id_throws() {
      id_throws = new byte[]{3, 2};
   }

   private static void id_catch() {
      Object[] var0 = new Object[]{new RenderEvent()};
      id_break = var0;
   }

   private static void id_case() {
      id_protected = new float[1];
   }

   private void id_implements() {
      if (this.id_class == null) {
         this.id_class = new Object[id_throws[0]];
         Object[] var1 = this.id_class;
         var1[id_throws[1]] = id_protected[0];
      }
   }

   private static void id_protected() {
      id_byte = new short[]{0, 0, 0, 1, 0, 2, 0, 0, 0, 1, 2};
   }

   private static void id_private() {
      id_case = new boolean[]{false, true};
   }
}
