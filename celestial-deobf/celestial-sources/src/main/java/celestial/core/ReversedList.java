// Deobfuscated: rrvp_1 -> ReversedList | Reversed list util [Core] (Celestial Beta 1.16.5)
package celestial.core;

import java.util.ArrayList;
import java.util.Collection;
import celestial.T;

public class ReversedList<T> extends ArrayList<T> {
   private static boolean[] id_class;

   private static void ntfClinit() {
      id_class();
   }

   static {
      ntfClinit();
   }

   @Override
   public void add(int var1, T var2) {
      super.add(this.size() - var1, var2);
   }

   @Override
   public boolean add(T var1) {
      super.add((id_class[0] ? 1 : 0), var1);
      return id_class[1];
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 1203308983;
   }

   private static void id_class() {
      id_class = new boolean[]{false, true, false};
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 8748290244893845024L;
   }

   @Override
   public boolean addAll(int var1, Collection<? extends T> var2) {
      return super.addAll(this.size() - var1, new ReversedList<>());
   }

   @Override
   public boolean addAll(Collection<? extends T> var1) {
      return super.addAll((id_class[2] ? 1 : 0), new ReversedList<>());
   }
}
