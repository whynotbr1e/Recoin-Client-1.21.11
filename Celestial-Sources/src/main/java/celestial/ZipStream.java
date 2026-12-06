// Deobfuscated: rrzg_3 -> ZipStream | Zip output stream [Core] (Celestial Beta 1.16.5)
package celestial;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Objects;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import celestial.rrzY_2;
import celestial.rrza_3;
import celestial.rrzf_3;

public class ZipStream extends DeflaterOutputStream {
   private static short[] id_break;
   private static boolean[] id_byte;
   private static String[] id_protected;
   private static byte[] id_throws;
   public Object[] id_class;

   private static void id_byte() {
      id_protected = new String[]{new String("Zip entry is null")};
   }

   public ZipStream(rrzf_3 var1, rrzY_2 var2, OutputStream var3) {
      super(var3, var1.id_while());
      this.id_protected();
      rrzf_3 var8 = var1;
      this.id_class[id_break[0]] = var8;
      rrzY_2 var9 = Objects.requireNonNull(var2, id_protected[0]);
      this.id_class[id_break[1]] = var9;
      CRC32 var10 = new CRC32();
      this.id_class[id_break[2]] = var10;
   }

   private static void ntfClinit() {
      id_throws();
      id_byte();
      id_class();
      id_break();
   }

   static {
      ntfClinit();
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -492458078;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -7896766315689489386L;
   }

   private static void id_class() {
      id_break = new short[]{3, 1, 0, 0, 2, 2, 1, 12, 1, 11, 1, 0, 10, 2, 1, 0, 3, 1, 3};
   }

   @Override
   public synchronized void write(byte[] var1, int var2, int var3) throws IOException {
      super.write(var1, var2, var3);
      ((CRC32)this.id_class[id_break[3]]).update(var1, var2, var3);
   }

   @Override
   public synchronized void close() throws IOException {
      if (!(Boolean)this.id_class[id_break[4]]) {
         Boolean var7 = id_byte[0];
         this.id_class[id_break[5]] = var7;
         this.finish();
         rrzY_2 var10000 = (rrzY_2)this.id_class[id_break[6]];
         Long var8 = this.def.getBytesRead();
         var10000.id_class[id_break[7]] = var8;
         var10000 = (rrzY_2)this.id_class[id_break[8]];
         Long var9 = this.def.getBytesWritten();
         var10000.id_class[id_break[9]] = var9;
         var10000 = (rrzY_2)this.id_class[id_break[10]];
         Long var10 = ((CRC32)this.id_class[id_break[11]]).getValue();
         var10000.id_class[id_break[12]] = var10;
         if (this.out instanceof rrza_3 var1 && (OutputStream)var1.id_class[id_break[13]] == null) {
            var10000 = (rrzY_2)this.id_class[id_break[14]];
            byte[] var11 = var1.id_byte();
            var10000.id_class[id_break[15]] = var11;
         }

         super.close();
         ((rrzf_3)this.id_class[id_break[16]]).id_class((rrzY_2)this.id_class[id_break[17]]);
         ((rrzf_3)this.id_class[id_break[18]]).id_class(this.def);
      }
   }

   private static void id_break() {
      id_throws = new byte[]{4, 2};
   }

   private static void id_throws() {
      id_byte = new boolean[]{true, false};
   }

   private void id_protected() {
      if (this.id_class == null) {
         this.id_class = new Object[id_throws[0]];
         Object[] var1 = this.id_class;
         var1[id_throws[1]] = id_byte[1];
      }
   }
}
