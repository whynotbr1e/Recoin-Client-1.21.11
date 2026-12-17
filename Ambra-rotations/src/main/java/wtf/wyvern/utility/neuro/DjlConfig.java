package wtf.wyvern.utility.neuro;

public final class DjlConfig {
   private static boolean flag;

   private DjlConfig() {
   }

   public static synchronized void update() {
      if (!flag) {
         flag = true;
         if (System.getProperty("DJL_CACHE_DIR") == null) {
            System.setProperty("DJL_CACHE_DIR", NeuroPaths.getPath4().toAbsolutePath().toString());
         }

         if (System.getProperty("ai.djl.pytorch.num_threads") == null) {
            System.setProperty("ai.djl.pytorch.num_threads", "2");
         }

         if (System.getProperty("ai.djl.pytorch.num_interop_threads") == null) {
            System.setProperty("ai.djl.pytorch.num_interop_threads", "1");
         }
      }
   }
}
