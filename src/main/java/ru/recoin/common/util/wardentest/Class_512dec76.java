package ru.recoin.common.util.wardentest;

import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import ru.recoin.mixins.wardentest.WardenTestInputAccessor;

public final class Class_512dec76 {
   public ClientPlayerEntity 字廳;
   public boolean 字廴;
   public float 字廵;
   public float 字延;
   public float 字廷;
   public float 字廸;
   public float 字廹;
   public float 字建;
   public float 字廻;
   public float 字廼;
   public float 字廽;
   public float 字廾;
   public ClientPlayerEntity 字廿;
   public Input 字开;
   public PlayerInput 字弁;
   public Vec2f 字异;
   public float 字弃;
   public float 字弄;
   public boolean 字弅;
   public Runnable 字弆 = this::方嫡;

   public Class_512dec76() {
      Class_da402f91.方嫗(this.字弆);
   }

   public boolean 方嫝(ClientPlayerEntity var1) {
      return this.字廳 == var1 && !this.字廴;
   }

   public boolean 方嫞(ClientPlayerEntity var1) {
      return this.字廳 == var1 && this.字廴;
   }

   public float 方嫛(ClientPlayerEntity var1) {
      return this.字廳 != var1 ? var1.getYaw() : this.字廵;
   }

   public float 方嫚(ClientPlayerEntity var1) {
      return this.字廳 != var1 ? var1.getPitch() : this.字延;
   }

   public void 方嫙(ClientPlayerEntity var1, float var2, float var3, boolean var4) {
      this.方嫢();
      this.字廳 = var1;
      this.字廴 = var4;
      this.字廵 = var1.getYaw();
      this.字延 = var1.getPitch();
      this.字廷 = var1.lastYaw;
      this.字廸 = var1.lastPitch;
      this.字廹 = var1.headYaw;
      this.字建 = var1.lastHeadYaw;
      this.字廻 = var1.bodyYaw;
      this.字廼 = var1.lastBodyYaw;
      this.字廽 = var1.renderYaw;
      this.字廾 = var1.renderPitch;
      var1.setYaw(var2);
      var1.setPitch(var3);
   }

   public void 方嫢() {
      if (this.字廳 != null) {
         ClientPlayerEntity var1 = this.字廳;
         this.字廳 = null;
         var1.setYaw(this.字廵);
         var1.setPitch(this.字延);
         var1.lastYaw = this.字廷;
         var1.lastPitch = this.字廸;
         var1.headYaw = this.字廹;
         var1.lastHeadYaw = this.字建;
         var1.bodyYaw = this.字廻;
         var1.lastBodyYaw = this.字廼;
         if (this.字廴) {
            var1.lastRenderYaw = this.字廽;
            var1.lastRenderPitch = this.字廾;
            var1.renderYaw = this.字廽 + (this.字廵 - this.字廽) * 0.5F;
            var1.renderPitch = this.字廾 + (this.字延 - this.字廾) * 0.5F;
         }

         this.字廴 = false;
      }
   }

   public void 方嫠(ClientPlayerEntity var1) {
      if (this.方嫞(var1)) {
         Vec2f var2 = var1.input.getMovementInput();
         this.方嫟(var1, var2.x, var2.y);
      }
   }

   public void 方嫜(ClientPlayerEntity var1) {
      if (this.方嫞(var1) && (this.字廿 != var1 || this.字弁 == null)) {
         float var2 = var1.sidewaysSpeed;
         float var3 = var1.forwardSpeed;
         this.方嫟(var1, var2, var3);
         if (this.字廿 == var1 && this.字弁 != null) {
            this.字弃 = var2;
            this.字弄 = var3;
            this.字弅 = true;
            float var4 = (float)Math.sqrt(var2 * var2 + var3 * var3);
            Vec2f var5 = this.字开.getMovementInput();
            var1.sidewaysSpeed = var5.x * var4;
            var1.forwardSpeed = var5.y * var4;
         }
      }
   }

   public void 方嫟(ClientPlayerEntity var1, float var2, float var3) {
      if ((this.字廿 != var1 || this.字弁 == null) && !(var2 * var2 + var3 * var3 < 1.0E-8F)) {
         this.方嫣();
         this.字廿 = var1;
         this.字开 = var1.input;
         this.字弁 = this.字开.playerInput;
         this.字异 = this.字开.getMovementInput();
         float var4 = MathHelper.wrapDegrees(this.字廵 - var1.getYaw()) * (float) (Math.PI / 180.0);
         float var5 = MathHelper.sin(var4);
         float var6 = MathHelper.cos(var4);
         float var7 = var2 * var6 - var3 * var5;
         float var8 = var3 * var6 + var2 * var5;
         Vec2f var9 = Vec2f.ZERO;
         float var10 = -Float.MAX_VALUE;

         for (int var11 = -1; var11 <= 1; var11++) {
            for (int var12 = -1; var12 <= 1; var12++) {
               if (var11 != 0 || var12 != 0) {
                  Vec2f var13 = new Vec2f(var11, var12).normalize();
                  float var14 = var13.x * var7 + var13.y * var8;
                  if (var14 > var10) {
                     var10 = var14;
                     var9 = var13;
                  }
               }
            }
         }

         ((WardenTestInputAccessor)this.字开).nightix$setMoveVector(var9);
         this.字开.playerInput = new PlayerInput(
            var9.y > 1.0E-4F, var9.y < -1.0E-4F, var9.x > 1.0E-4F, var9.x < -1.0E-4F, this.字弁.jump(), this.字弁.sneak(), this.字弁.sprint()
         );
      }
   }

   public void 方嫣() {
      if (this.字廿 != null && this.字开 != null && this.字弁 != null) {
         PlayerInput var1 = this.字开.playerInput;
         this.字开.playerInput = new PlayerInput(this.字弁.forward(), this.字弁.backward(), this.字弁.left(), this.字弁.right(), var1.jump(), var1.sneak(), var1.sprint());
         ((WardenTestInputAccessor)this.字开).nightix$setMoveVector(this.字异);
         if (this.字弅) {
            this.字廿.sidewaysSpeed = this.字弃;
            this.字廿.forwardSpeed = this.字弄;
         }
      }

      this.字廿 = null;
      this.字开 = null;
      this.字弁 = null;
      this.字异 = null;
      this.字弅 = false;
   }

   public void 方嫡() {
      this.方嫢();
      this.方嫣();
   }
}
