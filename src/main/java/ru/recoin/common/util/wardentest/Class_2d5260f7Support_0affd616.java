package ru.recoin.common.util.wardentest;
import java.util.function.BooleanSupplier;

public record Class_2d5260f7Support_0affd616(String text, boolean fast, BooleanSupplier valid, Runnable onSent) {

   public boolean isValid() {
      return this.valid == null ? true : this.valid.getAsBoolean();
   }

   public String text() {
      return this.text;
   }

   public boolean fast() {
      return this.fast;
   }

   public Runnable onSent() {
      return this.onSent;
   }
}
