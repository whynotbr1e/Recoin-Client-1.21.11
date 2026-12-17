package ru.recoin.common.util.warden.navigation;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public final class WardenReachMap {
   public static final int FALL = 12;
   public static final int GAP = 5;
   private static final int CAP = 400000;
   private static final int[][] DIRS = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
   private WardenReachMap.Probe probe;
   private final int minX;
   private final int maxX;
   private final int minZ;
   private final int maxZ;
   private final int minY;
   private final int maxY;
   private final LongOpenHashSet seen = new LongOpenHashSet(4096);
   private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue(4096);
   private final long createdAt;
   private boolean done;
   private boolean partial;
   private boolean sawUnloaded;

   public WardenReachMap(
      WardenReachMap.Probe probeA,
      int countFTQ,
      int countFTR,
      int countFTS,
      int countFTT,
      int countFTU,
      int countFTV,
      int countFTW,
      int countFTX,
      int countFTY,
      long timestampACI
   ) {
      this.probe = probeA;
      this.minX = countFTQ;
      this.maxX = countFTR;
      this.minZ = countFTS;
      this.maxZ = countFTT;
      this.minY = countFTU;
      this.maxY = countFTV;
      this.createdAt = timestampACI;
      int countFTZ = this.findStand(countFTW, countFTX, countFTY);
      if (countFTZ == Integer.MIN_VALUE) {
         this.done = true;
         this.partial = true;
         this.probe = null;
      } else {
         this.add(countFTW, countFTZ, countFTY);
      }
   }

   public long createdAt() {
      return this.createdAt;
   }

   public boolean done() {
      return this.done;
   }

   public boolean partial() {
      return this.partial;
   }

   public boolean sawUnloaded() {
      return this.sawUnloaded;
   }

   public boolean decisive() {
      return this.done && !this.partial;
   }

   public boolean deadCell(int countFUA, int countFUB, int countFUC) {
      return this.decisive() && !this.seen.contains(pack(countFUA, countFUB, countFUC));
   }

   public int size() {
      return this.seen.size();
   }

   public boolean seen(int countFUD, int countFUE, int countFUF) {
      return this.seen.contains(pack(countFUD, countFUE, countFUF));
   }

   public boolean step(long timestampACJ) {
      if (this.done) {
         return true;
      }

      long timestampACK = System.nanoTime() + timestampACJ;
      int countFUG = 0;

      while (!this.queue.isEmpty()) {
         long timestampACL = this.queue.dequeueLong();
         this.expand(unpackX(timestampACL), unpackY(timestampACL), unpackZ(timestampACL));
         if (this.seen.size() > 400000) {
            this.partial = true;
            this.done = true;
            this.probe = null;
            this.queue.clear();
            return true;
         }

         if ((++countFUG & 31) == 0 && System.nanoTime() >= timestampACK) {
            return false;
         }
      }

      this.done = true;
      this.probe = null;
      return true;
   }

   public boolean cutOff(int countFUH, int countFUI, int countFUJ, int countFUK) {
      if (this.done && !this.partial) {
         for (int countFUL = countFUH - countFUK; countFUL <= countFUH + countFUK; countFUL++) {
            for (int countFUM = countFUJ - countFUK; countFUM <= countFUJ + countFUK; countFUM++) {
               for (int countFUN = countFUI - countFUK - 1; countFUN <= countFUI + 3; countFUN++) {
                  if (this.seen.contains(pack(countFUL, countFUN, countFUM))) {
                     return false;
                  }
               }
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private int findStand(int countFUO, int countFUP, int countFUQ) {
      if (this.standable(countFUO, countFUP, countFUQ)) {
         return countFUP;
      } else if (this.standable(countFUO, countFUP - 1, countFUQ)) {
         return countFUP - 1;
      } else {
         return this.standable(countFUO, countFUP + 1, countFUQ) ? countFUP + 1 : Integer.MIN_VALUE;
      }
   }

   private boolean inBox(int countFUR, int countFUS, int countFUT) {
      return countFUR >= this.minX && countFUR <= this.maxX && countFUT >= this.minZ && countFUT <= this.maxZ && countFUS >= this.minY && countFUS <= this.maxY;
   }

   private boolean known(int countFUU, int countFUV) {
      if (this.probe.loaded(countFUU, countFUV)) {
         return true;
      }

      this.sawUnloaded = true;
      return false;
   }

   private boolean standable(int countFUW, int countFUX, int countFUY) {
      if (this.inBox(countFUW, countFUX, countFUY) && this.known(countFUW, countFUY)) {
         return this.probe.open(countFUW, countFUX, countFUY) && this.probe.open(countFUW, countFUX + 1, countFUY)
            ? this.probe.fluid(countFUW, countFUX, countFUY)
               || this.probe.solid(countFUW, countFUX - 1, countFUY)
               || this.probe.climb(countFUW, countFUX, countFUY)
               || this.probe.climb(countFUW, countFUX - 1, countFUY)
            : false;
      } else {
         return false;
      }
   }

   private void add(int countFUZ, int countFVA, int countFVB) {
      if (this.seen.add(pack(countFUZ, countFVA, countFVB))) {
         this.queue.enqueue(pack(countFUZ, countFVA, countFVB));
      }
   }

   private void tryAdd(int countFVC, int countFVD, int countFVE) {
      if (!this.seen.contains(pack(countFVC, countFVD, countFVE)) && this.standable(countFVC, countFVD, countFVE)) {
         this.add(countFVC, countFVD, countFVE);
      }
   }

   private void expand(int countFVF, int countFVG, int countFVH) {
      int countFVI = !this.probe.climb(countFVF, countFVG, countFVH)
            && !this.probe.climb(countFVF, countFVG - 1, countFVH)
            && !this.probe.fluid(countFVF, countFVG, countFVH)
         ? 0
         : 1;
      if (countFVI != 0) {
         this.tryAdd(countFVF, countFVG + 1, countFVH);
         this.tryAdd(countFVF, countFVG - 1, countFVH);
      }

      for (int[] countArrayEJ : DIRS) {
         int countFVJ = countFVF + countArrayEJ[0];
         int countFVK = countFVH + countArrayEJ[1];
         if (this.inBox(countFVJ, countFVG, countFVK) && this.known(countFVJ, countFVK)) {
            byte countFVL = 0;

            for (int countFVM = 1; countFVM >= -1; countFVM--) {
               if (!this.seen.contains(pack(countFVJ, countFVG + countFVM, countFVK)) && this.standable(countFVJ, countFVG + countFVM, countFVK)) {
                  this.add(countFVJ, countFVG + countFVM, countFVK);
                  countFVL = 1;
               } else if (this.seen.contains(pack(countFVJ, countFVG + countFVM, countFVK))) {
                  countFVL = 1;
               }
            }

            if (countFVL == 0 && this.probe.open(countFVJ, countFVG, countFVK) && this.probe.open(countFVJ, countFVG + 1, countFVK)) {
               for (int countFVN = 2; countFVN <= 12; countFVN++) {
                  if (this.standable(countFVJ, countFVG - countFVN, countFVK)) {
                     this.tryAdd(countFVJ, countFVG - countFVN, countFVK);
                     break;
                  }

                  if (!this.probe.open(countFVJ, countFVG - countFVN, countFVK) && !this.probe.fluid(countFVJ, countFVG - countFVN, countFVK)) {
                     break;
                  }
               }
            }
         }
      }

      for (int countFVO = 0; countFVO < 4; countFVO++) {
         int countFVP = DIRS[countFVO][0];
         int countFVQ = DIRS[countFVO][1];
         if (!this.hasFloorAhead(countFVF, countFVG, countFVH, countFVP, countFVQ)) {
            for (int countFVR = 2;
               countFVR <= 5
                  && this.probe.open(countFVF + countFVP * (countFVR - 1), countFVG, countFVH + countFVQ * (countFVR - 1))
                  && this.probe.open(countFVF + countFVP * (countFVR - 1), countFVG + 1, countFVH + countFVQ * (countFVR - 1));
               countFVR++
            ) {
               for (int countFVS = 1; countFVS >= -2; countFVS--) {
                  this.tryAdd(countFVF + countFVP * countFVR, countFVG + countFVS, countFVH + countFVQ * countFVR);
               }
            }
         }
      }
   }

   private boolean hasFloorAhead(int countFVT, int countFVU, int countFVV, int countFVW, int countFVX) {
      int countFVY = countFVT + countFVW;
      int countFVZ = countFVV + countFVX;
      return this.probe.solid(countFVY, countFVU - 1, countFVZ)
         || this.probe.solid(countFVY, countFVU, countFVZ)
         || this.probe.fluid(countFVY, countFVU, countFVZ)
         || this.probe.climb(countFVY, countFVU, countFVZ);
   }

   private static long pack(int countFWA, int countFWB, int countFWC) {
      return (countFWA + 33554432 & 67108863L) << 38 | (countFWC + 33554432 & 67108863L) << 12 | countFWB + 2048 & 4095L;
   }

   private static int unpackX(long timestampACM) {
      return (int)(timestampACM >>> 38 & 67108863L) - 33554432;
   }

   private static int unpackZ(long timestampACN) {
      return (int)(timestampACN >>> 12 & 67108863L) - 33554432;
   }

   private static int unpackY(long timestampACO) {
      return (int)(timestampACO & 4095L) - 2048;
   }

   public interface Probe {
      boolean loaded(int var1, int var2);

      boolean open(int var1, int var2, int var3);

      boolean solid(int var1, int var2, int var3);

      boolean fluid(int var1, int var2, int var3);

      boolean climb(int var1, int var2, int var3);
   }
}
