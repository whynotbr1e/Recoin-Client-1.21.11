package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerActionResponseS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

public final class Class_1d497ace {
   public static Class_1d497ace current() {
      return ru.recoin.implement.features.modules.misc.WardenFly.getInstance().packets;
   }
   public Class_b29ca868 字撏 = new Class_b29ca868();
   public Class_214346eb 字撐 = new Class_214346eb();
   public List<ItemStack> 字撑 = new ArrayList<>(Collections.nCopies(46, ItemStack.EMPTY));
   public ConcurrentLinkedQueue<Class_a4a8ac57> 字撒 = new ConcurrentLinkedQueue<>();
   public volatile int 字撓;
   public int 字撔;
   public ClientPlayerEntity 字撕;
   public ClientWorld 字撖;

   public void 方怀(MinecraftClient var1) {
      if (this.字撕 != var1.player || this.字撖 != var1.world) {
         this.字撒.clear();
         this.字撏.方怏();
         this.字撓 = 0;
         this.字撔 = 0;
         this.字撕 = var1.player;
         this.字撖 = var1.world;

         for (int var2 = 0; var2 < this.字撑.size(); var2++) {
            this.字撑.set(var2, this.字撕 != null ? this.字撕.playerScreenHandler.getSlot(var2).getStack() : ItemStack.EMPTY);
         }
      }
   }

   public void 方态(int var1) {
      this.字撏.方怏();
      this.字撏.方怋(() -> this.字撓 = var1);
   }

   public void 方忶() {
      this.字撏.方怏();
      this.字撓 = 0;
      this.方忻(MinecraftClient.getInstance(), 0);
   }

   public boolean 方忹() {
      return this.字撓 > 0 && this.字撐.方怄(100L);
   }

   public boolean 方忺() {
      return this.字撐.方怇();
   }

   public ItemStack 方忷(int var1) {
      return this.字撑.get(var1);
   }

   public void 方怂(MinecraftClient var1) {
      if (var1.player != null) {
         if (this.字撐.方怄(100L)) {
            this.字撏.方怐();
            this.方忻(var1, this.字撓);
         }

         if (!this.方忹()) {
            for (int var2 = 0; var2 < var1.player.playerScreenHandler.slots.size(); var2++) {
               this.字撑.set(var2, var1.player.playerScreenHandler.getSlot(var2).getStack());
            }
         }
      }
   }

   public boolean 方忿(ClientPlayNetworkHandler var1, Packet<?> var2) {
      MinecraftClient var3 = MinecraftClient.getInstance();
      if (!(var2 instanceof TeleportConfirmC2SPacket)) {
         if (var2 instanceof CommonPongC2SPacket && this.方忹()) {
            this.字撒.add(new Class_a4a8ac57(var2, var1, System.currentTimeMillis()));
            return true;
         } else {
            return false;
         }
      } else {
         this.方忻(var3, 0);
         this.字撐.方怈();
         return false;
      }
   }

   public boolean 方忸(ClientPlayNetworkHandler var1, Packet<?> var2) {
      if (!this.方忹()) {
         return false;
      }

      MinecraftClient var3 = MinecraftClient.getInstance();
      if (!(var2 instanceof InventoryS2CPacket) && !(var2 instanceof ScreenHandlerSlotUpdateS2CPacket)) {
         if (var2 instanceof EntityVelocityUpdateS2CPacket var4 && (var3.player == null || var4.getEntityId() != var3.player.getId())) {
            return false;
         } else {
            if (!(var2 instanceof EntityVelocityUpdateS2CPacket)
               && !(var2 instanceof BlockUpdateS2CPacket)
               && !(var2 instanceof ChunkDeltaUpdateS2CPacket)
               && !(var2 instanceof PlayerActionResponseS2CPacket)
               && !(var2 instanceof ExplosionS2CPacket)) {
               return false;
            }

            if (var2 instanceof ExplosionS2CPacket var5) {
               var3.execute(() -> 方忾(var3, var1, var5));
            }

            this.字撒.add(new Class_a4a8ac57(var2, var1, System.currentTimeMillis()));
            return true;
         }
      } else {
         this.字撒.add(new Class_a4a8ac57(var2, var1, System.currentTimeMillis()));
         return false;
      }
   }

   public void 方忻(MinecraftClient var1, int var2) {
      this.字撔 = MathHelper.clamp(this.字撔 + 1, 0, var2);
      long var3 = System.currentTimeMillis();
      this.字撒.removeIf(var5 -> this.方忼(var1, var5, var3, var2 * 50L));
   }

   public boolean 方忼(MinecraftClient mc, Class_a4a8ac57 entry, long now, long delayMs) {
      if (now - entry.received() < delayMs) {
         return false;
      }
      if (mc.getNetworkHandler() != entry.listener() || !entry.listener().getConnection().isOpen()) {
         return true;
      }
      ClientPlayNetworkHandler handler = entry.listener();
      Packet<?> pkt = entry.packet();
      if (pkt instanceof BlockUpdateS2CPacket p) {
         handler.onBlockUpdate(p);
      } else if (pkt instanceof ChunkDeltaUpdateS2CPacket p) {
         handler.onChunkDeltaUpdate(p);
      } else if (pkt instanceof EntityVelocityUpdateS2CPacket p) {
         handler.onEntityVelocityUpdate(p);
      } else if (pkt instanceof PlayerActionResponseS2CPacket p) {
         handler.onPlayerActionResponse(p);
      } else if (pkt instanceof ExplosionS2CPacket p) {
         if (mc.player != null) {
            p.playerKnockback().ifPresent(mc.player::addVelocity);
         }
      } else if (pkt instanceof InventoryS2CPacket p) {
         if (p.syncId() == 0) {
            int n = Math.min(this.字撑.size() - 1, p.contents().size());
            for (int i = 0; i < n; i++) {
               this.字撑.set(i, p.contents().get(i));
            }
         }
      } else if (pkt instanceof ScreenHandlerSlotUpdateS2CPacket p) {
         if (p.getSyncId() == 0 && p.getSlot() >= 0 && p.getSlot() < this.字撑.size()) {
            this.字撑.set(p.getSlot(), p.getStack());
         }
      } else if (pkt instanceof CommonPongC2SPacket p) {
         this.方忽(handler, p);
      }
      return true;
   }

   public void 方忽(ClientPlayNetworkHandler var1, CommonPongC2SPacket var2) {
      var1.getConnection().send(var2, null, true);
   }

   public static void 方忾(MinecraftClient var0, ClientPlayNetworkHandler var1, ExplosionS2CPacket var2) {
      if (var0.world != null && var0.getNetworkHandler() == var1) {
         Vec3d var3 = var2.center();
         float var4 = var0.world.getRandom().nextFloat();
         float var5 = var0.world.getRandom().nextFloat();
         float var6 = (1.0F + (var4 - var5) * 0.2F) * 0.7F;
         var0.world.playSoundClient(var3.x, var3.y, var3.z, var2.explosionSound().value(), SoundCategory.BLOCKS, 4.0F, var6, false);
         var0.world.addParticleClient(var2.explosionParticle(), var3.x, var3.y, var3.z, 1.0, 0.0, 0.0);
      }
   }
}
