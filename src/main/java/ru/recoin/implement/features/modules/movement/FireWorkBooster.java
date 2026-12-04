package ru.recoin.implement.features.modules.movement;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.events.player.FireworkEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.movement.fireworkbooster.BoosterSectionHeaderSetting;
import ru.recoin.implement.features.modules.movement.fireworkbooster.BoosterModeSetting;
import ru.recoin.implement.features.modules.movement.fireworkbooster.FireworkBoostCoefficients;

public class FireWorkBooster extends Module {
   public final SelectSetting mode;
   public final BooleanSetting drawAngles;

   public final BoosterSectionHeaderSetting horizontalHeader;

   public final ValueSetting horizontal0To5;
   public final ValueSetting horizontal5To10;
   public final ValueSetting horizontal10To15;
   public final ValueSetting horizontal15To20;
   public final ValueSetting horizontal20To25;
   public final ValueSetting horizontal25To30;
   public final ValueSetting horizontal30To35;
   public final ValueSetting horizontal35To40;
   public final ValueSetting horizontal40To45;

   public final BoosterSectionHeaderSetting verticalHeader;
   public final ValueSetting vertical0To5;
   public final ValueSetting vertical5To10;
   public final ValueSetting vertical10To15;
   public final ValueSetting vertical15To20;
   public final ValueSetting vertical20To25;
   public final ValueSetting vertical25To30;
   public final ValueSetting vertical30To35;
   public final ValueSetting vertical35To40;
   public final ValueSetting vertical40To45;

   private final transient FireWorkBooster.AnimatedNumber animatedYaw;

   private final transient FireWorkBooster.AnimatedNumber animatedPitch;

   public FireWorkBooster() {
      super("FireWorkBooster", "FireWork Booster", ModuleCategory.MOVEMENT);
      this.mode = new BoosterModeSetting("Мод").value("ReallyWorld 1.16.5", "ReallyWorld 1.21.11", "BravoHvH", "Custom");
      this.drawAngles = new BooleanSetting("Рисовать текущий Yaw или Pitch", "").setValue(false);
      this.horizontalHeader = new BoosterSectionHeaderSetting("Бустер по X", () -> this.mode.isSelected("Custom"));
      this.horizontal0To5 = new ValueSetting("0-5 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.horizontal5To10 = new ValueSetting("5-10 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.horizontal10To15 = new ValueSetting("10-15 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.horizontal15To20 = new ValueSetting("15-20 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.horizontal20To25 = new ValueSetting("20-25 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.horizontal25To30 = new ValueSetting("25-30 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.horizontal30To35 = new ValueSetting("30-35 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.horizontal35To40 = new ValueSetting("35-40 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.horizontal40To45 = new ValueSetting("40-45 По X", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.verticalHeader = new BoosterSectionHeaderSetting("Бустер по Y", () -> this.mode.isSelected("Custom"));
      this.vertical0To5 = new ValueSetting("0-5 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.vertical5To10 = new ValueSetting("5-10 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.vertical10To15 = new ValueSetting("10-15 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.vertical15To20 = new ValueSetting("15-20 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.vertical20To25 = new ValueSetting("20-25 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.vertical25To30 = new ValueSetting("25-30 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.vertical30To35 = new ValueSetting("30-35 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.vertical35To40 = new ValueSetting("35-40 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.vertical40To45 = new ValueSetting("40-45 По Y", "").setValue(1.5F).range(1.5F, 2.5F).step(0.01F).visible(() -> this.mode.isSelected("Custom"));
      this.animatedYaw = new FireWorkBooster.AnimatedNumber();
      this.animatedPitch = new FireWorkBooster.AnimatedNumber();

      this.setup(
         this.mode,
         this.horizontalHeader,
         this.horizontal0To5,
         this.horizontal5To10,
         this.horizontal10To15,
         this.horizontal15To20,
         this.horizontal20To25,
         this.horizontal25To30,
         this.horizontal30To35,
         this.horizontal35To40,
         this.horizontal40To45,
         this.verticalHeader,
         this.vertical0To5,
         this.vertical5To10,
         this.vertical10To15,
         this.vertical15To20,
         this.vertical20To25,
         this.vertical25To30,
         this.vertical30To35,
         this.vertical35To40,
         this.vertical40To45,
         this.drawAngles
      );
   }

private float textWidth(String text) {
      return font().getStringWidth(text);
   }

public float getHorizontalBoost() {
      FireworkBoostCoefficients boost = new FireworkBoostCoefficients(1.5F, 1.5F, 1.5F);
      this.calculateBoost(boost);
      return boost.getXBoostMultiplier();
   }

   @EventHandler
public void onDraw(DrawEvent event) {
      if (this.drawAngles.isValue() && mc.player != null && mc.world != null) {
         int yawDegrees = (int)this.foldAngle(mc.player.getYaw());
         int pitchDegrees = (int)this.foldAngle(mc.player.getPitch());
         this.animatedYaw.setNumber(yawDegrees);
         this.animatedPitch.setNumber(pitchDegrees);
         float centerX = mc.getWindow().getScaledWidth() / 2.0F;
         float centerY = mc.getWindow().getScaledHeight() / 2.0F;
         MatrixStack matrix = MatrixStackCompat.from(event.getDrawContext().getMatrices());
         this.update(matrix, "Yaw: ", this.animatedYaw, centerX, centerY + 40.0F);
         this.update(matrix, "Pitch: ", this.animatedPitch, centerX, centerY + 70.0F);

      }
   }

private float foldAngle(float angle) {
      float foldedAngle = angle % 180.0F;
      if (foldedAngle > 90.0F) {
         foldedAngle -= 180.0F;
      } else if (foldedAngle < -90.0F) {
         foldedAngle += 180.0F;
      }

      return foldedAngle;
   }

private void update(MatrixStack matrix, String label, FireWorkBooster.AnimatedNumber number, float centerX, float y) {
      String digitsText = number.getText();
      String fullText = label + digitsText + "°";
      float leftX = centerX - (font().getStringWidth(fullText) * 1.05F) / 2.0F;
      int textColor = 0xFFEBEBEB;
      int accentColor = ColorUtil.getClientColor();
      font().drawString(matrix, label, leftX, y, textColor);
      float digitsX = leftX + this.textWidth(label);
      long now = System.nanoTime();

      for (int digitIndex = 0; digitIndex < number.digits.size(); digitIndex++) {
         FireWorkBooster.AnimatedDigit digit = number.digits.get(digitIndex);
         float digitX = digitsX + this.textWidth(digitsText.substring(0, digitIndex));
         float progress = digit.progress(now);
         float easedProgress = 1.0F - (float)Math.pow(1.0F - progress, 3.0);
         if (progress < 1.0F) {
            font().drawString(matrix, digit.previous, digitX, y + easedProgress * 6.0F, withAlpha(textColor, 1.0F - easedProgress));
            float accentPulse = (float)Math.sin(progress * Math.PI);
            int digitColor = blendArgb(textColor, accentColor, accentPulse * 0.28F);
            font().drawString(matrix, digit.current, digitX, y - 6.0F + easedProgress * 6.0F, withAlpha(digitColor, easedProgress));
         } else {
            font().drawString(matrix, digit.current, digitX, y, textColor);
         }
      }

      float suffixX = digitsX + this.textWidth(digitsText);
      font().drawString(matrix, "°", suffixX, y, textColor);
   }

public void calculateBoost(FireworkBoostCoefficients boost) {
      if (mc.player == null) return;
      float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
      float pitch = mc.player.getPitch();
      float foldedYaw = this.foldAngle(yaw);
      float yawDeviation = Math.abs(foldedYaw);
      float horizontalMultiplier = 1.5F;
      float verticalMultiplier = 1.5F;
      if (yawDeviation > 45.0F) {
         yawDeviation = 90.0F - yawDeviation;
      }

      float foldedPitch = this.foldAngle(pitch);
      float pitchDeviation = Math.abs(foldedPitch);
      if (pitchDeviation > 45.0F) {
         pitchDeviation = 90.0F - pitchDeviation;
      }

      if (this.mode.isSelected("ReallyWorld 1.16.5")) {
         if (yawDeviation <= 5.0F && pitchDeviation <= 5.0F) {
            horizontalMultiplier = 1.6F;
         } else if (yawDeviation <= 10.0F && pitchDeviation <= 10.0F) {
            horizontalMultiplier = 1.63F;
         } else if (yawDeviation <= 15.0F && pitchDeviation <= 15.0F) {
            horizontalMultiplier = 1.66F;
         } else if (yawDeviation <= 20.0F && pitchDeviation <= 20.0F) {
            horizontalMultiplier = 1.71F;
         } else if (yawDeviation <= 25.0F && pitchDeviation <= 25.0F) {
            horizontalMultiplier = 1.73F;
         } else if (yawDeviation <= 30.0F && pitchDeviation <= 30.0F) {
            horizontalMultiplier = 1.81F;
         } else if (yawDeviation <= 35.0F && pitchDeviation <= 35.0F) {
            horizontalMultiplier = 1.81F;
         } else if (yawDeviation <= 40.0F && pitchDeviation <= 40.0F) {
            horizontalMultiplier = 1.81F;
         } else if (yawDeviation <= 45.0F || pitchDeviation <= 45.0F) {
            horizontalMultiplier = 1.81F;
         }

         if (pitchDeviation <= 5.0F) {
            verticalMultiplier = 1.6F;
         } else if (pitchDeviation <= 10.0F) {
            verticalMultiplier = 1.62F;
         } else if (pitchDeviation <= 15.0F) {
            verticalMultiplier = 1.6F;
         } else if (pitchDeviation <= 20.0F) {
            verticalMultiplier = 1.62F;
         } else if (pitchDeviation <= 25.0F) {
            verticalMultiplier = 1.64F;
         } else if (pitchDeviation <= 30.0F) {
            verticalMultiplier = 1.68F;
         } else if (pitchDeviation <= 35.0F) {
            verticalMultiplier = 1.75F;
         } else if (pitchDeviation <= 40.0F) {
            verticalMultiplier = 1.9F;
         } else if (pitchDeviation >= 43.0F && pitchDeviation <= 45.0F) {
            verticalMultiplier = 2.26F;
         } else {
            verticalMultiplier = 2.16F;
         }

         if (verticalMultiplier > horizontalMultiplier) {
            horizontalMultiplier = verticalMultiplier;
         }
      }

      if (this.mode.isSelected("ReallyWorld 1.21.11")) {
         if (yawDeviation <= 30.0F && pitchDeviation <= 30.0F) {
            horizontalMultiplier = 1.53F;
         } else if (yawDeviation <= 40.0F && pitchDeviation <= 40.0F) {
            horizontalMultiplier = 2.04F;
         } else {
            horizontalMultiplier = 2.059F;
         }

         verticalMultiplier = pitchDeviation <= 30.0F ? 1.53F : 2.02F;
         horizontalMultiplier = Math.max(horizontalMultiplier, verticalMultiplier);
      }

      if (this.mode.isSelected("BravoHvH")) {
         if (yawDeviation <= 5.0F && pitchDeviation <= 5.0F) {
            horizontalMultiplier = 1.64F;
         } else if (yawDeviation <= 10.0F && pitchDeviation <= 10.0F) {
            horizontalMultiplier = 1.67F;
         } else if (yawDeviation <= 15.0F && pitchDeviation <= 15.0F) {
            horizontalMultiplier = 1.68F;
         } else if (yawDeviation <= 20.0F && pitchDeviation <= 20.0F) {
            horizontalMultiplier = 1.73F;
         } else if (yawDeviation <= 25.0F && pitchDeviation <= 25.0F) {
            horizontalMultiplier = 1.77F;
         } else if (yawDeviation <= 30.0F && pitchDeviation <= 30.0F) {
            horizontalMultiplier = 1.87F;
         } else if (yawDeviation <= 35.0F && pitchDeviation <= 35.0F) {
            horizontalMultiplier = 2.01F;
         } else if (yawDeviation <= 40.0F && pitchDeviation <= 40.0F) {
            horizontalMultiplier = 2.05F;
         } else if (yawDeviation <= 45.0F || pitchDeviation <= 45.0F) {
            horizontalMultiplier = 2.05F;
         }

         if (pitchDeviation <= 5.0F) {
            verticalMultiplier = 1.65F;
         } else if (pitchDeviation <= 10.0F) {
            verticalMultiplier = 1.7F;
         } else if (pitchDeviation <= 15.0F) {
            verticalMultiplier = 1.71F;
         } else if (pitchDeviation <= 20.0F) {
            verticalMultiplier = 1.74F;
         } else if (pitchDeviation <= 25.0F) {
            verticalMultiplier = 1.79F;
         } else if (pitchDeviation <= 30.0F) {
            verticalMultiplier = 1.91F;
         } else if (pitchDeviation <= 35.0F) {
            verticalMultiplier = 2.01F;
         } else if (pitchDeviation <= 40.0F) {
            verticalMultiplier = 2.02F;
         } else {
            verticalMultiplier = 2.02F;
         }
      }

      if (this.mode.isSelected("Custom")) {
         if (yawDeviation <= 5.0F && pitchDeviation <= 5.0F) {
            horizontalMultiplier = this.horizontal0To5.getValue();
         } else if (yawDeviation <= 10.0F && pitchDeviation <= 10.0F) {
            horizontalMultiplier = this.horizontal5To10.getValue();
         } else if (yawDeviation <= 15.0F && pitchDeviation <= 15.0F) {
            horizontalMultiplier = this.horizontal10To15.getValue();
         } else if (yawDeviation <= 20.0F && pitchDeviation <= 20.0F) {
            horizontalMultiplier = this.horizontal15To20.getValue();
         } else if (yawDeviation <= 25.0F && pitchDeviation <= 25.0F) {
            horizontalMultiplier = this.horizontal20To25.getValue();
         } else if (yawDeviation <= 30.0F && pitchDeviation <= 30.0F) {
            horizontalMultiplier = this.horizontal25To30.getValue();
         } else if (yawDeviation <= 35.0F && pitchDeviation <= 35.0F) {
            horizontalMultiplier = this.horizontal30To35.getValue();
         } else if (yawDeviation <= 40.0F && pitchDeviation <= 40.0F) {
            horizontalMultiplier = this.horizontal35To40.getValue();
         } else if (yawDeviation <= 45.0F || pitchDeviation <= 45.0F) {
            horizontalMultiplier = this.horizontal40To45.getValue();
         }

         if (pitchDeviation <= 5.0F) {
            verticalMultiplier = this.vertical0To5.getValue();
         } else if (pitchDeviation <= 10.0F) {
            verticalMultiplier = this.vertical5To10.getValue();
         } else if (pitchDeviation <= 15.0F) {
            verticalMultiplier = this.vertical10To15.getValue();
         } else if (pitchDeviation <= 20.0F) {
            verticalMultiplier = this.vertical15To20.getValue();
         } else if (pitchDeviation <= 25.0F) {
            verticalMultiplier = this.vertical20To25.getValue();
         } else if (pitchDeviation <= 30.0F) {
            verticalMultiplier = this.vertical25To30.getValue();
         } else if (pitchDeviation <= 35.0F) {
            verticalMultiplier = this.vertical30To35.getValue();
         } else if (pitchDeviation <= 40.0F) {
            verticalMultiplier = this.vertical35To40.getValue();
         } else {
            verticalMultiplier = this.vertical40To45.getValue();
         }

         if (verticalMultiplier > horizontalMultiplier) {
            horizontalMultiplier = verticalMultiplier;
         }
      }

      boost.setXBoostMultiplier(horizontalMultiplier);
      boost.setYBoostMultiplier(verticalMultiplier);
      boost.setZBoostMultiplier(horizontalMultiplier);
   }

   @EventHandler
   public void onFirework(FireworkEvent event) {
      if (mc.player == null || mc.world == null) return;
      FireworkBoostCoefficients boost = new FireworkBoostCoefficients(1.5F, 1.5F, 1.5F);
      calculateBoost(boost);
      Vec3d direction = RotationController.INSTANCE.getMoveRotation().toVector();
      Vec3d velocity = event.getVector();
      event.setVector(velocity.add(
            direction.x * (boost.getXBoostMultiplier() - 1.5),
            direction.y * (boost.getYBoostMultiplier() - 1.5),
            direction.z * (boost.getZBoostMultiplier() - 1.5)));
   }

   private static FontRenderer font() {
      return Fonts.getSize(40, Fonts.Type.INTER_SEMI);
   }

   private static int withAlpha(int color, float opacity) {
      int alpha = Math.min(255, Math.max(0, (int)(opacity * 255.0F)));
      return (color & 0xFFFFFF) | (alpha << 24);
   }

   private static int blendArgb(int start, int end, float fraction) {
      int color = 0;
      for (int shift = 0; shift <= 24; shift += 8) {
         int a = (start >>> shift) & 255;
         int b = (end >>> shift) & 255;
         color |= ((int)(a + (b - a) * fraction)) << shift;
      }
      return color;
   }

   private static final class AnimatedNumber {
      private final List<FireWorkBooster.AnimatedDigit> digits = new ArrayList<>();
      private String text = "";
      private Integer pendingValue;

private boolean isAnimating() {
         long now = System.nanoTime();

         for (FireWorkBooster.AnimatedDigit digit : this.digits) {
            if (digit.progress(now) < 1.0F) {
               return true;
            }
         }

         return false;
      }

private void update(String nextText) {
         if (nextText.length() != this.digits.size()) {
            this.text = nextText;
            this.initializeDigits(nextText);
         } else {
            long now = System.nanoTime();

            for (int digitIndex = 0; digitIndex < nextText.length(); digitIndex++) {
               this.digits.get(digitIndex).setDigit(nextText.charAt(digitIndex), now);
            }

            this.text = nextText;
         }
      }

      private String getText() {
         return this.text;
      }

private void initializeDigits(String digitsText) {
         this.digits.clear();

         for (int digitIndex = 0; digitIndex < digitsText.length(); digitIndex++) {
            this.digits.add(new FireWorkBooster.AnimatedDigit(digitsText.charAt(digitIndex)));
         }
      }

private void setNumber(int value) {
         String nextText = Integer.toString(value);
         if (this.text.isEmpty()) {
            this.text = nextText;
            this.initializeDigits(nextText);
         } else {
            this.pendingValue = this.text.equals(nextText) ? null : value;
            if (!this.isAnimating() && this.pendingValue != null) {
               String pendingText = Integer.toString(this.pendingValue);
               this.pendingValue = null;
               this.update(pendingText);
            }
         }
      }
   }

   private static final class AnimatedDigit {
      private String previous;
      private String current;
      private long changedAt;
      private static final float DURATION_NANOS = 1.9E8F;

private void setDigit(char character, long now) {
         String nextDigit = Character.toString(character);
         if (!this.current.equals(nextDigit)) {
            this.previous = this.current;
            this.current = nextDigit;
            this.changedAt = now;
         }
      }

private float progress(long now) {
         if (this.changedAt == 0L) {
            return 1.0F;
         }

         float elapsedFraction = (float)(now - this.changedAt) / DURATION_NANOS;
         return Math.max(0.0F, Math.min(1.0F, elapsedFraction));
      }

private AnimatedDigit(char character) {
         this.previous = Character.toString(character);
         this.current = this.previous;
         this.changedAt = 0L;
      }
   }
}

