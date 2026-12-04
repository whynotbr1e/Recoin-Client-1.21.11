package ru.recoin.common.util.crystal;

public final class ActionConfirmation {
   private int sequence = -1;
   private boolean acknowledged;
   private Boolean blockResult;
   private boolean resultReceived;
   private int resultTick;

   public synchronized void acknowledge(int count) {
      if (this.sequence >= 0 && count >= this.sequence) {
         this.acknowledged = true;
      }
   }

   public synchronized void updateBlockResult(boolean flag) {
      if (this.sequence >= 0 && !Boolean.FALSE.equals(this.blockResult)) {
         this.blockResult = flag;
      }
   }

   public synchronized void begin(int count) {
      if (count < 0) {
         throw new IllegalArgumentException("An action sequence must be non-negative");
      } else if (count != this.sequence) {
         this.sequence = count;
         this.acknowledged = false;
         this.blockResult = null;
         this.resultReceived = false;
      }
   }

   public synchronized ActionConfirmation.Status getStatus(int count, boolean flag) {
      if (this.sequence >= 0 && (this.acknowledged || this.blockResult != null)) {
         if (!this.resultReceived) {
            this.resultReceived = true;
            this.resultTick = count;
            return ActionConfirmation.Status.WAITING;
         } else if (count <= this.resultTick) {
            return ActionConfirmation.Status.WAITING;
         } else if (Boolean.FALSE.equals(this.blockResult)) {
            return ActionConfirmation.Status.REJECTED;
         } else if (flag) {
            return ActionConfirmation.Status.CONFIRMED;
         } else {
            return this.acknowledged ? ActionConfirmation.Status.REJECTED : ActionConfirmation.Status.WAITING;
         }
      } else {
         return ActionConfirmation.Status.WAITING;
      }
   }

   public static enum Status {
      WAITING,
      CONFIRMED,
      REJECTED;
   }
}
