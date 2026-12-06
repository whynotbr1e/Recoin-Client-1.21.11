package ru.recoin.common.util.wardentest;

import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class Class_fe38d19b {
   public static final float 字愾 = 5.0E7F;
   public Class_eaaea51e 字愿 = new Class_eaaea51e(new Random());
   public int 字慀 = Integer.MIN_VALUE;
   public Object 字慁;
   public ClientPlayerEntity 字慂;
   public Vec3d 字慃;
   public float 字慄;
   public float 字慅;
   public float 字慆;
   public float 字慇;
   public float 字慈;
   public float 字慉;
   public long 字慊;

   public Class_fe38d19b(Object var1) {
      this.字慁 = var1;
   }

   public void 方岹() {
      Class_182ebe02.方徇(this.字慁);
      this.字慂 = null;
      this.字慃 = null;
      this.字慊 = 0L;
      this.字慀 = Integer.MIN_VALUE;
      this.字愿.方姬();
   }

   public void 方岸() {
      Class_182ebe02.方很(this.字慁);
      this.字慃 = null;
      this.字慊 = 0L;
   }

   public void 方岺(MinecraftClient var1, Vec3d var2) {
      Class_4e44cff2 var3 = Class_4e44cff2.between(var1.player.getEyePos(), var2);
      if (this.字慂 != var1.player || this.字慃 == null) {
         this.字愿.方姬();
         this.字慀 = Integer.MIN_VALUE;
         this.字慂 = var1.player;
         boolean var4 = Class_182ebe02.方徂(this.字慁, this.字慂);
         this.字慄 = !var4 ? this.字慂.getYaw() : Class_182ebe02.方徊();
         this.字慅 = !var4 ? this.字慂.getPitch() : Class_182ebe02.方徃();
      }

      this.字慃 = var2;
      if (this.字慀 != this.字慂.age) {
         this.字慀 = this.字慂.age;
         this.字慆 = this.字慄;
         this.字慇 = this.字慅;
         Vec3d var8 = this.字慂.getVelocity();
         Vec3d var5 = var2.subtract(this.字慂.getEyePos());
         Class_eaaea51eSupport_1ab10a92 var6 = new Class_eaaea51eSupport_1ab10a92(
            var5.length(), var8.horizontalLength(), this.字慂.fallDistance, this.字慂.getHandSwingProgress(1.0F), 0.0, -var8.y, -var8.dotProduct(var5.normalize())
         );
         Class_eaaea51eSupport_f58f4d32 var7 = this.字愿.方姭(this.字慀, this.字慄, this.字慅, var3.yaw(), var3.pitch(), Class_5963b469.方庨(), var6);
         this.字慈 = this.字慄 + MathHelper.wrapDegrees(var7.yaw() - this.字慄);
         this.字慉 = MathHelper.clamp(var7.pitch(), -90.0F, 90.0F);
         this.字慊 = System.nanoTime();
         this.方岷(var1);
      }
   }

   public void 方岶(MinecraftClient var1) {
      if (this.字慃 != null && this.字慂 != null && this.字慂 == var1.player && this.字慊 != 0L) {
         float var2 = MathHelper.clamp((float)(System.nanoTime() - this.字慊) / 5.0E7F, 0.0F, 1.0F);
         this.字慄 = this.字慆 + (this.字慈 - this.字慆) * var2;
         this.字慅 = this.字慇 + (this.字慉 - this.字慇) * var2;
         this.方岷(var1);
      }
   }

   public void 方岷(MinecraftClient var1) {
      boolean var2 = Class_182ebe02.方徂(this.字慁, this.字慂);
      if (Class_182ebe02.方彸(this.字慂) && !var2) {
         this.字慄 = this.字慆 = this.字慈 = Class_182ebe02.方徊();
         this.字慅 = this.字慇 = this.字慉 = Class_182ebe02.方徃();
      } else {
         Class_4e44cff2 var3 = !var2 ? new Class_4e44cff2(this.字慂.getPitch(), this.字慂.getYaw()) : new Class_4e44cff2(Class_182ebe02.方徃(), Class_182ebe02.方徊());
         Class_4e44cff2 var4 = new Class_4e44cff2(this.字慅, this.字慄).quantized(var3, (Double)var1.options.getMouseSensitivity().getValue());
         Class_182ebe02.方彾(this.字慁, this.字慂, var4.yaw(), var4.pitch(), 2);
      }
   }
}
