package ru.recoin.implement.features.modules.movement;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.GlobalTickEvent;
import ru.recoin.implement.events.player.GlidingVelocityEvent;
import ru.recoin.implement.events.render.DrawEvent;

import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.OnGroundOnly;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class GrimGlide extends Module {
   private transient float timerRate = 1.0F;
   public static float getTimerRate() { var module = ru.recoin.common.util.other.Instance.get(GrimGlide.class); return module != null && module.isState() && mc.player != null && mc.player.isGliding() && module.mode.isSelected("ReallyWorld") ? module.timerRate : 1.0F; }
   private transient int correctionTicks;
   private transient boolean correctionReceived;
   private transient boolean replacedMovementPacket;
   private final SelectSetting mode;

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (mc.player == null) return;
      if (event.isReceive() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
         this.correctionTicks = 2;
         this.correctionReceived = true;
      }

      if (this.mode.isSelected("Обычный") && event.isSend()) {
         if (event.getPacket() instanceof PlayerMoveC2SPacket) {
            if (mc.player.isGliding() && this.correctionTicks == 0 && !this.correctionReceived) {
               ru.recoin.common.util.entity.PlayerIntersectionUtil.sendPacketWithOutEvent(new OnGroundOnly(true, true));
               this.replacedMovementPacket = true;
               event.cancel();
            }

            this.correctionReceived = false;
         }

         if (event.getPacket() instanceof CommonPongC2SPacket) {
            if (mc.player.isGliding() && this.correctionTicks == 0 && !this.correctionReceived) {
               event.cancel();
            }

            this.correctionReceived = false;
         }
      }
   }

   @EventHandler
   public void onGlobalTick(GlobalTickEvent event) {
      if (this.correctionTicks > 0) {
         this.correctionTicks--;
      }
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (mc.player == null || !mc.player.isGliding() || !mode.isSelected("ReallyWorld")) { timerRate = 1.0F; return; }
      if (this.mode.isSelected("ReallyWorld") && mc.player.isGliding()) {
         if (!this.correctionReceived) {
            if (mc.player.age % 2 == 0) {
               timerRate = 1.6F;
            } else {
               timerRate = 0.35F;
            }
         } else {
            timerRate = 1.0F;
         }
      }
   }

   @Override
   public void activate() {
      super.activate();
   }

   @Override
   public void deactivate() {
      timerRate = 1.0F;
      super.deactivate();
   }

   @EventHandler
   public void onGlidingVelocity(GlidingVelocityEvent event) {
      if (mc.player == null) return;
      if (this.mode.isSelected("Обычный")) {
         Vec3d vector = mc.player.getVelocity();
         Vec3d vector2 = mc.player.getRotationVector();
         float pitch = mc.player.getPitch() * ((float) (Math.PI / 180.0));
         double distance = Math.sqrt(vector2.x * vector2.x + vector2.z * vector2.z);
         double distance2 = vector.horizontalLength();
         boolean flag = mc.player.getVelocity().y <= 0.0;
         double distance3 = flag && mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING)
            ? Math.min(mc.player.getFinalGravity(), 0.01)
            : mc.player.getFinalGravity();
         double distance4 = MathHelper.square(Math.cos(pitch));
         vector = vector.add(0.0, distance3 * ((-1.0) + distance4 * 0.75), 0.0);
         if (vector.y < 0.0 && distance > 0.0) {
            double distance5 = vector.y * (-0.1) * distance4;
            vector = vector.add(vector2.x * distance5 / distance, distance5, vector2.z * distance5 / distance);
         }

         if (pitch < 0.0F && distance > 0.0) {
            double distance6 = distance2 * -MathHelper.sin(pitch) * 0.04F;
            vector = vector.add(-vector2.x * distance6 / distance, distance6 * 3.2, -vector2.z * distance6 / distance);
         }

         if (distance > 0.0) {
            vector = vector.add((vector2.x / distance * distance2 - vector.x) * 0.1, 0.0, (vector2.z / distance * distance2 - vector.z) * 0.1);
         }

         double yaw = Math.toRadians(mc.player.getYaw());
         double distance7 = -Math.sin(yaw);
         double distance8 = Math.cos(yaw);
         if (this.correctionTicks >= 1) {
            double distance9 = 0.09F;
            event.setVelocity(vector.multiply(0.99F, 0.98F, 0.99F).add(distance7 * distance9, 0.03F, distance8 * distance9));
         } else {
            event.setVelocity(vector.multiply(0.3F, 0.3F, 0.3F));
         }
      }
   }

   public GrimGlide() {
      super("Grim Glide", "Elytra Exploit", ModuleCategory.MOVEMENT);
      this.mode = new SelectSetting("Mode", "").value("ReallyWorld", "Обычный").selected("ReallyWorld");
      setup(mode);
   }
}
