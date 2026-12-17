package wtf.wyvern.utility.neuro;

import ai.djl.Device;
import ai.djl.Model;
import ai.djl.ndarray.NDArray;
import ai.djl.ndarray.NDList;
import ai.djl.ndarray.NDManager;
import ai.djl.ndarray.types.Shape;
import ai.djl.training.ParameterStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.stream.Stream;

public final class NeuroPredictorImpl implements NeuroPredictor {
   private static final int INT_CONST = 16;
   private static final int INT_CONST2 = 52;
   private Model model;
   private GruBlock gruBlock;
   private NDManager nDManager;
   private NeuroNormalizer neuroNormalizer = NeuroNormalizer.getInstance();
   private final ArrayDeque<float[]> arrayDeque = new ArrayDeque<>(16);
   private volatile boolean flag;

   public boolean checkPath2(Path path, String text) {
      DjlConfig.update();
      this.close();

      try {
         if (Files.isDirectory(path) && checkPath(path, text)) {
            GruBlock gruBlock = new GruBlock();
            Model model = Model.newInstance(text, Device.cpu());
            model.setBlock(gruBlock);
            model.load(path, text);
            this.gruBlock = gruBlock;
            this.model = model;
            this.nDManager = model.getNDManager();
            Path path2 = path.resolve(text + ".norm");
            if (Files.exists(path2)) {
               this.neuroNormalizer = NeuroNormalizer.createFromPath(path2);
            } else {
               this.neuroNormalizer = NeuroNormalizer.getInstance();
            }

            this.arrayDeque.clear();
            this.flag = true;
            return true;
         } else {
            return false;
         }
      } catch (Throwable ex) {
         this.close();
         System.out.println("[NeuroV2] model load failed: " + ex.getMessage());
         return false;
      }
   }

   private static boolean checkPath(Path path, String text) throws Exception {
      try (Stream stream = Files.list(path)) {
         return stream.anyMatch(lambdaArg -> lambdaArg.getFileName().toString().startsWith(text + "."));
      }
   }

   @Override
   public boolean isFlag() {
      return this.flag;
   }

   @Override
   public void update() {
      this.arrayDeque.clear();
   }

   @Override
   public NeuroPredictor.a computeA(float[] fs) {
      if (this.flag && this.gruBlock != null && this.nDManager != null) {
         float[] fs2 = (float[])fs.clone();
         NeuroInputFeatures.handleFloatArray(fs2);
         float[] fs3 = this.neuroNormalizer.computeFloatArray(fs2);
         this.arrayDeque.addLast(fs3);

         while (this.arrayDeque.size() > 16) {
            this.arrayDeque.removeFirst();
         }

         while (this.arrayDeque.size() < 16) {
            this.arrayDeque.addFirst(fs3);
         }

         float[] fs4 = new float[832];
         byte b = 0;

         for (float[] fs5 : this.arrayDeque) {
            System.arraycopy(fs5, 0, fs4, b, 52);
            b += 52;
         }

         try {
            NDManager nDManager = this.nDManager.newSubManager();

            NeuroPredictor.a a;
            try {
               ParameterStore parameterStore = new ParameterStore(nDManager, false);
               NDArray nDArray = nDManager.create(fs4, new Shape(new long[]{1L, 16L, 52L}));
               NDList nDList = this.gruBlock.forward(parameterStore, new NDList(new NDArray[]{nDArray}), false);
               float[] fs6 = nDList.singletonOrThrow().toFloatArray();
               byte b2 = 75;
               float f = computeFloatValue(fs6[b2]);
               float f2 = computeFloatValue(fs6[b2 + 1]);
               float f3 = computeFloatValue2(computeFloatValue(fs6[b2 + 2]));
               float f4 = computeFloatValue(computeFloatValue(fs6[b2 + 3]), -1.0F, 1.0F);
               float f5 = computeFloatValue(computeFloatValue(fs6[b2 + 4]), -1.0F, 1.0F);
               a = new NeuroPredictor.a(f, f2, f3, f4, f5);
            } catch (Throwable ex) {
               if (nDManager != null) {
                  try {
                     nDManager.close();
                  } catch (Throwable ex2) {
                     ex.addSuppressed(ex2);
                  }
               }

               throw ex;
            }

            if (nDManager != null) {
               nDManager.close();
            }

            return a;
         } catch (Throwable ex3) {
            this.flag = false;
            System.out.println("[NeuroV2] predict failed: " + ex3.getMessage());
            return NeuroPredictor.a.INSTANCE;
         }
      } else {
         return NeuroPredictor.a.INSTANCE;
      }
   }

   @Override
   public void close() {
      this.flag = false;
      this.arrayDeque.clear();
      if (this.model != null) {
         this.model.close();
         this.model = null;
      }

      this.gruBlock = null;
      this.nDManager = null;
   }

   private static float computeFloatValue2(float f) {
      return (float)(1.0 / (1.0 + Math.exp(-f)));
   }

   private static float computeFloatValue(float f) {
      return Float.isFinite(f) ? f : 0.0F;
   }

   private static float computeFloatValue(float f, float f2, float f3) {
      return Math.max(f2, Math.min(f3, f));
   }
}
