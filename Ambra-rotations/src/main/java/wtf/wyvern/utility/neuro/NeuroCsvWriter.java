package wtf.wyvern.utility.neuro;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public final class NeuroCsvWriter implements AutoCloseable {
   private static final int INT_CONST = 8192;
   private static final int INT_CONST2 = 40;
   private final Path path;
   private final BufferedWriter bufferedWriter;
   private final BlockingQueue<String> blockingQueue = new LinkedBlockingQueue<>(8192);
   private final AtomicLong atomicLong = new AtomicLong();
   private final Thread thread;
   private volatile boolean flag = true;

   private NeuroCsvWriter(Path path, BufferedWriter bufferedWriter) {
      this.path = path;
      this.bufferedWriter = bufferedWriter;
      this.thread = new Thread(this::update, "NeuroV2-Writer");
      this.thread.setDaemon(true);
      this.thread.start();
   }

   public static NeuroCsvWriter computeNeuroCsvWriter(Path path, String text, String text2) throws IOException {
      Files.createDirectories(path);
      Path path2 = path.resolve(text + ".csv");
      BufferedWriter bufferedWriter = Files.newBufferedWriter(
         path2, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE
      );
      bufferedWriter.write("# " + text2);
      bufferedWriter.newLine();
      bufferedWriter.write(NeuroSessionInfo.STRING);
      bufferedWriter.newLine();
      bufferedWriter.flush();
      return new NeuroCsvWriter(path2, bufferedWriter);
   }

   public void handleNeuroSessionInfo(NeuroSessionInfo neuroSessionInfo) {
      if (this.flag) {
         if (!this.blockingQueue.offer(neuroSessionInfo.getString2())) {
            this.atomicLong.incrementAndGet();
         }
      }
   }

   public Path getPath() {
      return this.path;
   }

   public long getLongValue() {
      return this.atomicLong.get();
   }

   @Override
   public void close() {
      this.flag = false;
      this.thread.interrupt();

      try {
         this.thread.join(3000L);
      } catch (InterruptedException ex) {
         Thread.currentThread().interrupt();
      }

      try {
         this.bufferedWriter.close();
      } catch (IOException ex2) {
      }
   }

   private void update() {
      int i = 0;

      try {
         while (this.flag || !this.blockingQueue.isEmpty()) {
            String text;
            try {
               text = this.blockingQueue.poll(200L, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ex) {
               if (!this.flag && this.blockingQueue.isEmpty()) {
                  break;
               }
               continue;
            }

            if (text != null) {
               this.bufferedWriter.write(text);
               this.bufferedWriter.newLine();
               if (++i >= 40) {
                  this.bufferedWriter.flush();
                  i = 0;
               }
            }
         }
      } catch (IOException ex2) {
         ex2.printStackTrace();
      } finally {
         try {
            this.bufferedWriter.flush();
         } catch (IOException ex3) {
         }
      }
   }
}
