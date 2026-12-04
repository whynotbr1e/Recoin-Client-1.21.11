package ru.recoin.implement.features.modules.render.swing;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public final class SwingPresets {
    private static final String[] SECOND_MODES = {
            "2-1", "2-2", "2-3", "2-4", "2-5", "2-6", "2-7", "2-8", "2-9", "2-10", "2-Спин", "2-Без анимации"
    };

    private SwingPresets() {
    }

    public static void apply(MatrixStack matrices, int preset, float progress, float equipProgress,
                             Arm arm, float strength, float scale) {
        if (preset < 13) {
            applyFirst(matrices, progress, equipProgress, arm, strength, Integer.toString(preset + 1));
        } else {
            applySecond(matrices, progress, arm, strength, scale, SECOND_MODES[preset - 13]);
        }
    }

    private static void applyFirst(MatrixStack matrices, float swingProgress, float var3, Arm arm, float value, String mode) {
        int armDirection = arm == Arm.RIGHT ? 1 : -1;
        float squaredSwingSine = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);
        float sqrtSwingSine = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
        float var9 = (float) (Math.sin(swingProgress * Math.PI) * 0.5);
        switch (mode) {
            case "1":
               matrices.translate(armDirection * 0.56F, -0.52F, -0.72F);
               float var21 = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(var21 * -60.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(armDirection * var21 * -30.0F));
               break;
            case "2":
               if (swingProgress > 0.0F) {
                  float var19 = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                  matrices.translate(armDirection * 0.56F, var3 * -0.2F - 0.5F, -0.7F);
                  matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(armDirection * 45));
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(var19 * -85.0F));
                  matrices.translate(armDirection * -0.1F, 0.28F, 0.2F);
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-85.0F));
               } else {
                  float var20 = -0.4F * MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                  float y = 0.2F * MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) (Math.PI * 2));
                  float z = -0.2F * MathHelper.sin(swingProgress * (float) Math.PI);
                  matrices.translate(armDirection * var20, y, z);
                  applyVanillaEquipTransform(matrices, arm, var3);
                  applyVanillaSwingTransform(matrices, arm, swingProgress);
               }
               break;
            case "3":
               float var18 = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
               applyVanillaEquipTransform(matrices, arm, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(50.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(armDirection * -60.0F));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(armDirection * (110.0F + 20.0F * var18)));
               break;
            case "4":
               float var17 = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
               applyVanillaEquipTransform(matrices, arm, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(50.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(armDirection * (-30.0F * (1.0F - var17) - 30.0F)));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(armDirection * 110.0F));
               break;
            case "5":
               float var16 = MathHelper.sin(swingProgress * (float) Math.PI);
               applyVanillaEquipTransform(matrices, arm, 0.0F);
               matrices.translate(armDirection * 0.1F, -0.2F, -0.3F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-30.0F * var16 - 36.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(armDirection * 25.0F * var16));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(armDirection * 12.0F));
               break;
            case "6":
               float var15 = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
               applyVanillaEquipTransform(matrices, arm, 0.0F);
               matrices.translate(0.0F, -0.2F, -0.4F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-120.0F * var15 - 3.0F));
               break;
            case "7":
               matrices.translate(0.56F * armDirection, -0.32F, -0.72F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(60 * armDirection));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60 * armDirection));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sqrtSwingSine * squaredSwingSine * -5.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sqrtSwingSine * squaredSwingSine * -120.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F));
               break;
            case "8":
               matrices.translate(armDirection * 0.56F, -0.32F, -0.72F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(76 * armDirection));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sqrtSwingSine * -5.0F * value));
               matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(sqrtSwingSine * -100.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sqrtSwingSine * -155.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-100.0F));
               break;
            case "9":
               matrices.translate(armDirection * 0.56F, -0.42F, -0.72F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(armDirection * (45.0F + squaredSwingSine * -20.0F * value)));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(armDirection * sqrtSwingSine * -20.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sqrtSwingSine * -80.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(armDirection * -45.0F));
               matrices.translate(0.0, -0.1, 0.0);
               break;
            case "10":
               matrices.translate(armDirection * 0.56F, -0.32F, -0.72F);
               matrices.translate(-var9 * var9 * squaredSwingSine * armDirection * value, 0.0F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(61 * armDirection));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sqrtSwingSine * value));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sqrtSwingSine * squaredSwingSine * -5.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sqrtSwingSine * squaredSwingSine * -30.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(var9 * -60.0F * value));
               break;
            case "11":
               matrices.translate(armDirection * 0.56F, -0.32F, -0.72F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30 * armDirection));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sqrtSwingSine * 75.0F * armDirection * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sqrtSwingSine * -45.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30 * armDirection));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(35 * armDirection));
               break;
            case "12":
               matrices.translate(armDirection * 0.56F, -0.36F, -0.72F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(80 * armDirection));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sqrtSwingSine * -90.0F * value));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((squaredSwingSine - sqrtSwingSine) * 60.0F * armDirection * value));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-30.0F));
               matrices.translate(0.0F, -0.1F, 0.05F);
               break;
            case "13":
               matrices.translate(armDirection * 0.56F, -0.52F, -0.72F);
               float var12 = (float)(System.currentTimeMillis() / 4L % 360L);
               float var13 = (float)Math.sin(swingProgress * (Math.PI / 2) * 2.0);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(var12 + (40.0F + value * 5.0F) * var13));
               break;
            default:
               applyVanillaHandTransform(matrices, arm, swingProgress, var3);
         
        }
    }

    private static void applySecond(MatrixStack matrices, float progress, Arm arm, float value, float projectionScale, String mode) {
        int armDirection = arm == Arm.RIGHT ? 1 : -1;
        matrices.translate(armDirection * 0.56F, -0.52F, -0.72F);
        float swingSine = (float) Math.sin(progress * Math.PI);
        float squaredSwingSine = MathHelper.sin(progress * progress * (float) Math.PI);
        float sqrtSwingSine = MathHelper.sin(MathHelper.sqrt(progress) * (float) Math.PI);
        switch (mode) {
            case "2-5":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.0F, 0.1F, -0.1F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(60.0F));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sqrtSwingSine * squaredSwingSine * -5.0F));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-10.0F - value * 10.0F * swingSine));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F));
               break;
            case "2-6":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.0F, 0.1F, -0.1F);
               matrices.translate(0.5F, -0.1F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sqrtSwingSine * -45.0F));
               matrices.translate(-0.5F, 0.1F, 0.0F);
               matrices.translate(0.5F, -0.1F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sqrtSwingSine * -20.0F));
               matrices.translate(-0.5F, 0.1F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(50.0F));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(50.0F));
               break;
            case "2-1":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.4F, 0.1F, -0.5F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60.0F));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F - value * 10.0F * swingSine));
               break;
            case "2-2":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.0F, 0.0F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15.0F * swingSine));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60.0F * swingSine));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((-90.0F - value) * swingSine));
               break;
            case "2-3":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.4F, 0.0F, -0.5F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-30.0F));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F - value * 10.0F * swingSine));
               break;
            case "2-Спин":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.4F, 0.1F, -0.5F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-45.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-(value * 10.0F) * swingSine));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-30.0F * sqrtSwingSine));
               break;
            case "2-7":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               float var15 = (float)Math.sin(progress * Math.PI);
               matrices.translate(0.1F, -0.3F + 0.6F * var15, -0.1F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F * var15 * (value / 5.0F)));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(20.0F * sqrtSwingSine));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-15.0F * squaredSwingSine));
               break;
            case "2-8":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.0F, 0.1F, -0.1F);
               matrices.translate(0.5F, -0.1F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sqrtSwingSine * -(value * 9.0F)));
               matrices.translate(-0.5F, 0.1F, 0.0F);
               matrices.translate(0.5F, -0.1F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sqrtSwingSine * -(value * 6.0F)));
               matrices.translate(-0.5F, 0.1F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(50.0F));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(40.0F));
               break;
            case "2-9":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.3F, 0.0F, -0.4F - 0.4F * sqrtSwingSine * (value / 5.0F));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(80.0F));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-50.0F));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F + 20.0F * squaredSwingSine));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(10.0F * swingSine));
               break;
            case "2-10":
               float var14 = arm == Arm.RIGHT ? -1.0F : 1.0F;
               matrices.scale(projectionScale, projectionScale, projectionScale);
               matrices.translate(0.1F * var14, 0.0F, -0.2F);
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-90.0F * var14));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30.0F * var14));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-10.0F - value * 10.0F * swingSine));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sqrtSwingSine * squaredSwingSine * -8.0F * var14));
               break;
            case "2-Без анимации":
               matrices.scale(projectionScale, projectionScale, projectionScale);
               break;
            default:
               matrices.scale(projectionScale, projectionScale, projectionScale);
               applyVanillaSwingTransform(matrices, arm, progress);
         
        }
    }

private static void applyVanillaHandTransform(MatrixStack matrices, Arm var2, float var3, float var4) {
      applyVanillaEquipTransform(matrices, var2, var4);
      applyVanillaSwingTransform(matrices, var2, var3);
   }

private static void applyVanillaEquipTransform(MatrixStack matrices, Arm var2, float var3) {
      int var4 = var2 == Arm.RIGHT ? 1 : -1;
      matrices.translate(var4 * 0.56F, -0.52F + var3 * -0.6F, -0.72F);
   }

private static void applyVanillaSwingTransform(MatrixStack matrices, Arm var2, float var3) {
      int var4 = var2 == Arm.RIGHT ? 1 : -1;
      float var5 = MathHelper.sin(var3 * var3 * (float) Math.PI);
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(var4 * (45.0F + var5 * -20.0F)));
      float var6 = MathHelper.sin(MathHelper.sqrt(var3) * (float) Math.PI);
      matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(var4 * var6 * -20.0F));
      matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(var6 * -80.0F));
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(var4 * -45.0F));
   }
}
