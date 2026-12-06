// Deobfuscated: rrnc_3 -> PacketEvent | Packet event [Core] (Celestial Beta 1.16.5)
package celestial.core;

import celestial.C_break;
import celestial.rfH_2;
import celestial.rrQX;
import celestial.xc_3;
public class PacketEvent {
   public Object[] id_class;
   public static Object[] id_break;
   private static byte[] id_byte;
   private static boolean[] id_protected;
   private static short[] id_throws;

   public rfH_2 id_byte() {
      return (rfH_2)this.id_class[id_throws[9]];
   }

   public PacketEvent() {
      this.id_protected();
   }

   private static void ntfClinit() {
      id_catch();
      id_case();
      id_private();
      id_throws();
   }

   static {
      ntfClinit();
   }

   public static PacketEvent id_class(rfH_2 var0, xc_3 var1, boolean var2) {
      PacketEvent var10000 = (PacketEvent)id_break[id_throws[0]];
      rfH_2 var7 = var0;
      var10000.id_class[id_throws[1]] = var7;
      var10000 = (PacketEvent)id_break[id_throws[2]];
      xc_3 var8 = var1;
      var10000.id_class[id_throws[3]] = var8;
      var10000 = (PacketEvent)id_break[id_throws[4]];
      Boolean var9 = var2;
      var10000.id_class[id_throws[5]] = var9;
      return (PacketEvent)id_break[id_throws[6]];
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -4215491972428475281L;
   }

   public xc_3 id_class() {
      return (xc_3)this.id_class[id_throws[10]];
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 618046214;
   }

   public boolean id_break() {
      return (Boolean)this.id_class[id_throws[11]];
   }

   public static PacketEvent id_break(rfH_2 var0, xc_3 var1, boolean var2) {
      PacketEvent var3 = id_class(var0, var1, var2);
      ((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_throws[7]]).id_finally().id_class(var3);
      ((C_break)C_break.staticFieldsf9703d96375232b196815afd59d1eb48[id_throws[8]]).id_class(var3);
      return var3;
   }

   private static void id_throws() {
      Object[] var0 = new Object[]{new PacketEvent()};
      id_break = var0;
   }

   private static void id_catch() {
      id_protected = new boolean[]{false, false, true};
   }

   private static void id_case() {
      id_throws = new short[]{0, 0, 0, 1, 0, 2, 0, 0, 0, 0, 1, 2};
   }

   private void id_protected() {
      if (this.id_class == null) {
         this.id_class = new Object[id_byte[0]];
         Object[] var1 = this.id_class;
         var1[id_byte[1]] = id_protected[1];
      }
   }

   private static void id_private() {
      id_byte = new byte[]{3, 2};
   }
}
