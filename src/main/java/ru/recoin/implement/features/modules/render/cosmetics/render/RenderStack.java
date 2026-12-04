package ru.recoin.implement.features.modules.render.cosmetics.render;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

public class RenderStack {
   private MatrixStack stack;

   public void update(MatrixStack stack) {
      this.stack = stack;
   }

   public void push() {
      this.stack.push();
   }

   public void pop() {
      this.stack.pop();
   }

   public MatrixStack get() {
      return this.stack;
   }

   public void translate(float x, float y, float z) {
      this.stack.translate(x, y, z);
   }

   public void scale(float sx, float sy, float sz) {
      this.stack.scale(sx, sy, sz);
   }

   public void rotateX(float deg) {
      this.stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(deg));
   }

   public void rotateY(float deg) {
      this.stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(deg));
   }

   public void rotateZ(float deg) {
      this.stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(deg));
   }

   public void rotate(float rx, float ry, float rz) {
      if (rz != 0.0F) {
         this.rotateZ(rz);
      }
      if (ry != 0.0F) {
         this.rotateY(ry);
      }
      if (rx != 0.0F) {
         this.rotateX(rx);
      }
   }

   public void rotateDegrees(float rx, float ry, float rz) {
      this.rotate(rx, ry, rz);
   }

   public void rotateXDegrees(float deg) {
      this.rotateX(deg);
   }

   public void rotateYDegrees(float deg) {
      this.rotateY(deg);
   }

   public void rotateZDegrees(float deg) {
      this.rotateZ(deg);
   }
}
