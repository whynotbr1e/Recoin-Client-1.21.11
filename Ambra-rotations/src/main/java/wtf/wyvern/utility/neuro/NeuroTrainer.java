package wtf.wyvern.utility.neuro;

import ai.djl.Device;
import ai.djl.Model;
import ai.djl.ndarray.NDArray;
import ai.djl.ndarray.NDList;
import ai.djl.ndarray.NDManager;
import ai.djl.ndarray.types.LayoutType;
import ai.djl.ndarray.types.Shape;
import ai.djl.training.DefaultTrainingConfig;
import ai.djl.training.GradientCollector;
import ai.djl.training.Trainer;
import ai.djl.training.listener.TrainingListener.Defaults;
import ai.djl.training.optimizer.AdamW;
import ai.djl.training.optimizer.Adam.Builder;
import ai.djl.training.tracker.Tracker;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Map.Entry;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class NeuroTrainer {
   public static final String STRING = "neuro_v2";
   private static final int INT_CONST = 16;
   private static final int INT_CONST2 = 52;
   private static final int INT_CONST3 = 5;
   private static final int INT_CONST4 = 32;
   private static final int INT_CONST5 = 2;
   private static final int INT_CONST6 = 2000;
   private static final int INT_CONST7 = 62;
   private static final int INT_CONST8 = 52;
   private static final int INT_CONST9 = 58;
   private static final int INT_CONST10 = 59;
   private static final int INT_CONST11 = 61;
   private volatile boolean flag;
   private volatile String text = "idle";
   private volatile float floatValue = Float.NaN;

   public void handlePath3(Path path, Path path2, int i, Consumer<String> consumer) {
      if (this.flag) {
         consumer.accept("Neuro v2: тренировка уже идёт");
      } else {
         DjlConfig.update();
         this.flag = true;
         int i2 = Math.max(1, i);
         Thread thread = new Thread(() -> {
            try {
               this.handlePath2(path, path2, i2, consumer);
            } catch (Throwable ex) {
               ex.printStackTrace();
               this.handleConsumer(consumer, "Neuro v2: ошибка обучения: " + ex.getMessage());
            } finally {
               this.flag = false;
            }
         }, "NeuroV2-Trainer");
         thread.setDaemon(true);
         thread.start();
      }
   }

   public boolean isFlag() {
      return this.flag;
   }

   public String getText() {
      return this.text;
   }

   public float getFloatValue() {
      return this.floatValue;
   }

   private void handlePath2(Path path, Path path2, int i, Consumer<String> consumer) throws IOException {
      if (!Files.isDirectory(path)) {
         this.handleConsumer(consumer, "Neuro v2: нет папки сессий " + path);
      } else {
         List list;
         try (Stream stream = Files.list(path)) {
            list = stream.filter(lambdaArg -> lambdaArg.getFileName().toString().endsWith(".csv")).sorted().toList();
         }

         if (list.isEmpty()) {
            this.handleConsumer(consumer, "Neuro v2: нет CSV-сессий в " + path);
         } else {
            ArrayList arrayList = new ArrayList();
            LinkedHashMap linkedHashMap = new LinkedHashMap();

            for (Path path3 : list) {
               this.handlePath(path3, arrayList, linkedHashMap);
            }

            if (arrayList.isEmpty()) {
               this.handleConsumer(consumer, "Neuro v2: нет human-сэмплов (source=human)");
            } else {
               for (List list2 : linkedHashMap.values()) {
                  list2.sort(Comparator.comparingLong(NeuroTrainer.b::getLongValue));
                  handleList(list2);
               }

               for (NeuroTrainer.b b : arrayList) {
                  NeuroInputFeatures.handleFloatArray(b.getFloatArray());
               }

               this.handleList(arrayList, consumer);
               ArrayList arrayList2 = new ArrayList(arrayList.size());

               for (NeuroTrainer.b b2 : arrayList) {
                  arrayList2.add(b2.getFloatArray());
               }

               NeuroNormalizer neuroNormalizer = NeuroNormalizer.createFromList(arrayList2);
               ArrayList arrayList3 = new ArrayList();
               ArrayList arrayList4 = new ArrayList();

               for (List list3 : linkedHashMap.values()) {
                  list3.sort(Comparator.comparingLong(NeuroTrainer.b::getLongValue));
                  if (list3.size() >= 16) {
                     float[][] fs = new float[list3.size()][];
                     float[][] fs2 = new float[list3.size()][];

                     for (int i2 = 0; i2 < list3.size(); i2++) {
                        NeuroTrainer.b b3 = (NeuroTrainer.b)list3.get(i2);
                        fs[i2] = neuroNormalizer.computeFloatArray(b3.getFloatArray());
                        fs2[i2] = b3.getFloatArray2();
                     }

                     NeuroTrainer.a a = new NeuroTrainer.a(fs, fs2);
                     arrayList3.add(a);

                     for (byte b4 = 0; b4 + 16 <= fs.length; b4 += 2) {
                        arrayList4.add(new NeuroTrainer.d(a, b4));
                     }
                  }
               }

               if (arrayList4.isEmpty()) {
                  this.handleConsumer(consumer, "Neuro v2: слишком мало данных для окна 16 тиков");
               } else {
                  this.handleConsumer(
                     consumer,
                     String.format(
                        Locale.US, "Neuro v2: сессий=%d, строк=%d, сегментов=%d, окон=%d, эпох=%d", list.size(), arrayList.size(), arrayList3.size(), arrayList4.size(), i
                     )
                  );
                  Shape shape = new Shape(new long[]{32L, 16L, 52L}, new LayoutType[]{LayoutType.BATCH, LayoutType.TIME, LayoutType.CHANNEL});
                  NDManager nDManager = NDManager.newBaseManager(Device.cpu());

                  try {
                     Model model = Model.newInstance("neuro_v2", Device.cpu());

                     try {
                        GruBlock gruBlock = new GruBlock();
                        model.setBlock(gruBlock);
                        NeuroLoss neuroLoss = new NeuroLoss();
                        DefaultTrainingConfig defaultTrainingConfig = new DefaultTrainingConfig(neuroLoss)
                           .optOptimizer(
                              ((Builder)((Builder)AdamW.adam().optLearningRateTracker(Tracker.fixed(0.001F)).optClipGrad(1.0F)).optWeightDecays(1.0E-5F))
                                 .build()
                           )
                           .addTrainingListeners(Defaults.basic());
                        Trainer trainer = model.newTrainer(defaultTrainingConfig);

                        try {
                           trainer.initialize(new Shape[]{shape});
                           Random random = new Random(1337L);

                           for (int i3 = 0; i3 < i; i3++) {
                              Collections.shuffle(arrayList4, random);
                              double d = 0.0;
                              int i4 = 0;

                              for (byte b5 = 0; b5 < arrayList4.size(); b5 += 32) {
                                 int i5 = Math.min(32, arrayList4.size() - b5);
                                 float[] fs3 = new float[i5 * 16 * 52];
                                 float[] fs4 = new float[i5 * 16 * 5];
                                 handleList(arrayList4, b5, i5, fs3, fs4);
                                 NDArray nDArray = nDManager.create(fs3, new Shape(new long[]{i5, 16L, 52L}));
                                 NDArray nDArray2 = nDManager.create(fs4, new Shape(new long[]{i5 * 16L, 5L}));
                                 GradientCollector gradientCollector = trainer.newGradientCollector();

                                 NDList nDList;
                                 NDArray nDArray3;
                                 try {
                                    nDList = trainer.forward(new NDList(new NDArray[]{nDArray}));
                                    nDArray3 = neuroLoss.evaluate(new NDList(new NDArray[]{nDArray2}), nDList);
                                    gradientCollector.backward(nDArray3);
                                    d += nDArray3.toFloatArray()[0];
                                 } catch (Throwable ex) {
                                    if (gradientCollector != null) {
                                       try {
                                          gradientCollector.close();
                                       } catch (Throwable ex2) {
                                          ex.addSuppressed(ex2);
                                       }
                                    }

                                    throw ex;
                                 }

                                 if (gradientCollector != null) {
                                    gradientCollector.close();
                                 }

                                 trainer.step();
                                 nDList.close();
                                 nDArray3.close();
                                 nDArray.close();
                                 nDArray2.close();
                                 i4++;
                              }

                              this.floatValue = (float)(d / Math.max(1, i4));
                              this.text = "epoch " + (i3 + 1) + "/" + i + " loss=" + String.format(Locale.US, "%.6f", this.floatValue);
                              this.handleConsumer(consumer, "Neuro v2: " + this.text);
                           }
                        } catch (Throwable ex3) {
                           if (trainer != null) {
                              try {
                                 trainer.close();
                              } catch (Throwable ex4) {
                                 ex3.addSuppressed(ex4);
                              }
                           }

                           throw ex3;
                        }

                        if (trainer != null) {
                           trainer.close();
                        }

                        Files.createDirectories(path2);
                        model.save(path2, "neuro_v2");
                        neuroNormalizer.handlePath(path2.resolve("neuro_v2.norm"));
                        this.handleConsumer(consumer, "Neuro v2: модель сохранена в " + path2);
                     } catch (Throwable ex5) {
                        if (model != null) {
                           try {
                              model.close();
                           } catch (Throwable ex6) {
                              ex5.addSuppressed(ex6);
                           }
                        }

                        throw ex5;
                     }

                     if (model != null) {
                        model.close();
                     }
                  } catch (Throwable ex7) {
                     if (nDManager != null) {
                        try {
                           nDManager.close();
                        } catch (Throwable ex8) {
                           ex7.addSuppressed(ex8);
                        }
                     }

                     throw ex7;
                  }

                  if (nDManager != null) {
                     nDManager.close();
                  }
               }
            }
         }
      }
   }

   private static void handleList(List<NeuroTrainer.b> bList) {
      for (int i = 0; i < bList.size(); i++) {
         float[] fs = ((NeuroTrainer.b)bList.get(i)).getFloatArray();
         fs[0] = computeFloatValue(fs[0]);
         fs[1] = computeFloatValue(fs[1], -90.0F, 90.0F);
         if (i == 0) {
            fs[2] = 0.0F;
            fs[3] = 0.0F;
         } else {
            float[] fs2 = ((NeuroTrainer.b)bList.get(i - 1)).getFloatArray();
            fs[2] = computeFloatValue(fs[0] - fs2[0]);
            fs[3] = fs[1] - fs2[1];
         }
      }
   }

   private static float computeFloatValue(float f) {
      float f2 = f % 360.0F;
      if (f2 >= 180.0F) {
         f2 -= 360.0F;
      } else if (f2 < -180.0F) {
         f2 += 360.0F;
      }

      return f2;
   }

   private static float computeFloatValue(float f, float f2, float f3) {
      return Math.max(f2, Math.min(f3, f));
   }

   private void handleList(List<NeuroTrainer.b> bList, Consumer<String> consumer) {
      if (bList.size() < 2000) {
         this.handleConsumer(consumer, "Neuro v2: предупреждение — мало данных (" + bList.size() + " строк); для PvP нужно хотя бы несколько тысяч");
      }

      int i = 0;
      int i2 = 0;
      int i3 = 0;
      boolean flag = false;

      for (NeuroTrainer.b b : bList) {
         float[] fs = b.getFloatArray();
         if (fs[14] > 0.0F || fs[15] > 0.0F || fs[16] > 0.0F || fs[17] > 0.0F) {
            i++;
         }

         if (fs[29] > 1.4F) {
            flag = true;
         }

         if (b.getFloatArray2()[2] > 0.0F) {
            i2++;
            if (b.getFloatValue() <= 0.0F) {
               i3++;
            }
         }
      }

      if (i == 0) {
         this.handleConsumer(consumer, "Neuro v2: в датасете нет оружия в руке (held_* = 0); для меча/булавы запиши с оружием");
      }

      if (!flag) {
         this.handleConsumer(consumer, "Neuro v2: цели не похожи на игроков (bbox height < 1.4); для PvP запиши против игроков");
      }

      if (i2 == 0) {
         this.handleConsumer(consumer, "Neuro v2: в датасете нет кликов; click/intent головы не обучатся");
      } else if (i3 == 0) {
         this.handleConsumer(consumer, "Neuro v2: в датасете нет промахов (все клики попали); модель не увидит ошибок");
      }
   }

   private void handlePath(Path path, List<NeuroTrainer.b> bList, Map<NeuroTrainer.c, List<NeuroTrainer.b>> cMap) throws IOException {
      HashMap hashMap = new HashMap();

      for (String text : Files.readAllLines(path, StandardCharsets.UTF_8)) {
         if (!text.isBlank() && !text.startsWith("#") && !text.startsWith("player_yaw,")) {
            String[] texts = text.split(",", -1);
            if (texts.length >= 62 && "human".equals(texts[61])) {
               float[] fs = new float[52];

               for (int i = 0; i < 52; i++) {
                  fs[i] = computeFloatValue(texts[i]);
               }

               float[] fs2 = new float[5];

               for (int i2 = 0; i2 < 5; i2++) {
                  fs2[i2] = computeFloatValue(texts[52 + i2]);
               }

               long l = computeLongValue(texts[58]);
               int i3 = computeIntValue(texts[59]);
               float f = computeFloatValue(texts[57]);
               NeuroTrainer.b b = new NeuroTrainer.b(fs, fs2, l, f);
               bList.add(b);
               hashMap.computeIfAbsent(i3, lambdaArg -> new ArrayList<>()).add(b);
            }
         }
      }

      String text2 = path.getFileName().toString();

      for (Entry entry : hashMap.entrySet()) {
         cMap.put(new NeuroTrainer.c(text2, (Integer)entry.getKey()), (List)entry.getValue());
      }
   }

   private static void handleList(List<NeuroTrainer.d> dList, int i, int i2, float[] fs, float[] fs2) {
      byte b = 0;
      byte b2 = 0;

      for (int i3 = 0; i3 < i2; i3++) {
         NeuroTrainer.d d = (NeuroTrainer.d)dList.get(i + i3);

         for (int i4 = 0; i4 < 16; i4++) {
            System.arraycopy(d.getA1().getFloatArray()[d.getIntValue() + i4], 0, fs, b, 52);
            b += 52;
            System.arraycopy(d.getA1().getFloatArray2()[d.getIntValue() + i4], 0, fs2, b2, 5);
            b2 += 5;
         }
      }
   }

   private void handleConsumer(Consumer<String> consumer, String text) {
      this.text = text;
      consumer.accept(text);
   }

   private static float computeFloatValue(String text) {
      try {
         return Float.parseFloat(text);
      } catch (NumberFormatException ex) {
         return 0.0F;
      }
   }

   private static int computeIntValue(String text) {
      try {
         return Integer.parseInt(text);
      } catch (NumberFormatException ex) {
         return 0;
      }
   }

   private static long computeLongValue(String text) {
      try {
         return Long.parseLong(text);
      } catch (NumberFormatException ex) {
         return 0L;
      }
   }

   private static final class a {
      private final float[][] floatArray;
      private final float[][] floatArray2;

      private a(float[][] fs, float[][] fs2) {
         this.floatArray = fs;
         this.floatArray2 = fs2;
      }

      public float[][] getFloatArray() {
         return this.floatArray;
      }

      public float[][] getFloatArray2() {
         return this.floatArray2;
      }
   }

   private static final class b {
      private final float[] floatArray;
      private final float[] floatArray2;
      private final long longValue;
      private final float floatValue;

      private b(float[] fs, float[] fs2, long l, float f) {
         this.floatArray = fs;
         this.floatArray2 = fs2;
         this.longValue = l;
         this.floatValue = f;
      }

      public float[] getFloatArray() {
         return this.floatArray;
      }

      public float[] getFloatArray2() {
         return this.floatArray2;
      }

      public long getLongValue() {
         return this.longValue;
      }

      public float getFloatValue() {
         return this.floatValue;
      }
   }

   private static final class c {
      private final String text;
      private final int intValue;

      private c(String text, int i) {
         this.text = text;
         this.intValue = i;
      }

      public String getText() {
         return this.text;
      }

      public int getIntValue() {
         return this.intValue;
      }
   }

   private static final class d {
      private final NeuroTrainer.a a1;
      private final int intValue;

      private d(NeuroTrainer.a a, int i) {
         this.a1 = a;
         this.intValue = i;
      }

      public NeuroTrainer.a getA1() {
         return this.a1;
      }

      public int getIntValue() {
         return this.intValue;
      }
   }
}
