package ru.recoin.implement.features.modules.movement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.block.BlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityPose;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.KeepAliveC2SPacket;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.shape.VoxelShape;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.PostTickEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.CameraPositionEvent;
import ru.recoin.implement.features.modules.movement.noclip.NoClipCameraSmoothing;
import ru.recoin.implement.features.modules.movement.noclip.NoClipHiddenBlocks;
import ru.recoin.implement.features.modules.movement.noclip.NoClipStopwatch;

public class NoClip extends Module {
   private static NoClip instance;

   private static final Set<BlockPos> BREAKING_BLOCKS = ConcurrentHashMap.newKeySet();
   private final SelectSetting mode;
   private final ValueSetting flightDelay;
   private final ValueSetting jumpDelay;
   private final ValueSetting breakingSpeed;
   private final BooleanSetting increasePing;
   private final ValueSetting pingDelay;
   private final BooleanSetting reorderBreaking;
   private final BooleanSetting oneBlockCrawling;
   private final BooleanSetting antiCrawl;
   private final BooleanSetting dearBypass;
   private final BooleanSetting alternateDistance;
   private final BooleanSetting breakOccupiedBlocks;
   private final BooleanSetting antiPhantom;
   private final BooleanSetting fixHitboxShrink;
   private final ValueSetting rebreakInterval;
   private final transient NoClipStopwatch jumpTimer;
   private final transient NoClipStopwatch rebreakTimer;
   private final transient List<BlockPos> breakingQueue;
   private final ValueSetting blocksPerSecond;
   private final BooleanSetting hideBreaking;
   private final transient List<BlockPos> packetBreakingQueue;
   private final transient Map<BlockPos, Long> pendingBlocks;
   private final transient NoClipStopwatch bypassTimer;
   private final transient CopyOnWriteArrayList<Packet<?>> delayedPackets;
   private final transient NoClipStopwatch packetTimer;
   private transient BlockPos currentBreakingBlock;
   private transient long breakingStartedAt;
   private transient int restoreSlot;
   private transient boolean breaking;

   private transient BlockPos currentPacketBlock;
   private transient long packetBreakStartedAt;
   private transient long nextPacketBreakAt;
   private transient boolean bypassBreaking;
   private transient boolean bypassWaiting;
   private transient int bypassDistance;

   private transient BlockPos bypassOrigin;
   private transient boolean flushingPackets;
   private transient boolean instantBreak;
   private transient boolean pendingJump;
   private transient long lastWarningAt;

   private void restoreSelectedSlot() {
      if (this.restoreSlot != -1) {
         if (mc.player != null && mc.interactionManager != null) {
            mc.player.getInventory().setSelectedSlot(this.restoreSlot);
            mc.interactionManager.syncSelectedSlot();
         }

         this.restoreSlot = -1;
      }
   }

private boolean isMiningTool(ItemStack stack) {
      return stack.isIn(ItemTags.PICKAXES) || stack.isIn(ItemTags.AXES) || stack.isIn(ItemTags.SHOVELS);
   }

   private Text enchantmentWarning() {
      return Text.literal("ВНИМАНИЕ !!! ").formatted(Formatting.RED, Formatting.BOLD).append(Text.literal("Для использования модуля нужно зачарование на кирке/топоре/лопате эффективность 7. Иначе модуль будет работать хуже.").formatted(Formatting.YELLOW));
   }

private void clearSneaking() {
      mc.player.setSneaking(false);
      if (mc.player.input != null && mc.player.input.playerInput != null) {
         PlayerInput input = mc.player.input.playerInput;
         mc.player.input.playerInput = new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), input.jump(), false, input.sprint());
      }
   }

   private void finishPacketBreak() {
      this.restoreSelectedSlot();
      this.currentPacketBlock = null;
      this.nextPacketBreakAt = System.currentTimeMillis() + (long)(1000.0 / this.blocksPerSecond.getValue());
   }

private void breakWithProgress(BlockPos pos) {
      if (pos != null && !mc.world.isAir(pos) && this.selectMiningTool(pos)) {
         this.trackBlock(pos);
         Direction face = this.closestFace(pos);
         mc.interactionManager.attackBlock(pos, face);
         this.swing();
         mc.interactionManager.blockBreakingCooldown = 0;
         mc.interactionManager.currentBreakingProgress = this.breakingSpeed.getValue();
         mc.interactionManager.updateBlockBreakingProgress(pos, face);
      }
   }

private void tickBypass() {
      if (!this.bypassWaiting) {
         if (!this.bypassBreaking) {
            this.queueBypassBlocks(this.bypassDistance);
            this.bypassOrigin = this.playerBlockPos();
            this.bypassBreaking = true;
         }

         this.tickPacketBreaking();
         if (this.packetBreakingQueue.isEmpty() && this.currentPacketBlock == null) {
            this.bypassBreaking = false;
            this.bypassWaiting = true;
            this.bypassTimer.reset();
         }
      } else {
         int travelledDistance = this.distanceFromBypassOrigin(this.playerBlockPos());
         if (travelledDistance >= this.bypassDistance || this.bypassTimer.hasElapsed(4000L)) {
            this.bypassWaiting = false;
            if (this.alternateDistance.isValue()) {
               this.bypassDistance = this.bypassDistance == 1 ? 2 : 1;
            }
         }
      }
   }

   private void swing() {
      if (mc.player != null) {
         mc.player.swingHand(Hand.MAIN_HAND);
      }
   }

private void expirePendingBlocks() {
      long expirationCutoff = System.currentTimeMillis() - 8000L;
      this.pendingBlocks.forEach((pos, trackedAt) -> {
         if (trackedAt < expirationCutoff && this.pendingBlocks.remove(pos, trackedAt)) {
            BREAKING_BLOCKS.remove(pos);
         }
      });
   }

private void queueBypassBlocks(int distance) {
      this.packetBreakingQueue.clear();
      BlockPos origin = this.playerBlockPos();
      Direction facing = mc.player.getHorizontalFacing();

      for (int forwardOffset = 1; forwardOffset <= distance; forwardOffset++) {
         BlockPos columnPos = origin.offset(facing, forwardOffset);

         for (int heightOffset = 0; heightOffset < 2; heightOffset++) {
            BlockPos candidatePos = columnPos.up(heightOffset);
            if (!mc.world.isAir(candidatePos)) {
               this.packetBreakingQueue.add(candidatePos);
            }
         }
      }

      if (this.breakOccupiedBlocks.isValue()) {
         for (int occupiedHeight = 0; occupiedHeight < 2; occupiedHeight++) {
            BlockPos occupiedPos = origin.up(occupiedHeight);
            if (!mc.world.isAir(occupiedPos)) {
               this.packetBreakingQueue.add(occupiedPos);
            }
         }
      }
   }

   @EventHandler
private void onInput(InputEvent event) {
      if (!this.isState()) {
         this.pendingJump = false;
      } else if (this.mode.isSelected("Флай (RW)")) {
         this.pendingJump = false;
         setSneak(event, false);
      } else {
         boolean blockMode = this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2");
         if (!blockMode) {
            this.pendingJump = false;
         } else {
            if (this.fixHitboxShrink.isValue()) {
               setSneak(event, false);
            }

            if (this.pendingJump) {
               event.setJumping(true);
               this.pendingJump = false;
            }
         }
      }
   }

   public NoClip() {
      super("NoClip", "NoClip", ModuleCategory.MOVEMENT);
      instance = this;
      this.mode = new SelectSetting("Режим", "").value("Блоки", "Флай (RW)");
      this.flightDelay = new ValueSetting("Задержка", "").setValue(500.0F).range(0.0F, 500.0F).step(50.0F).visible(() -> this.mode.isSelected("Флай (RW)"));
      this.jumpDelay = new ValueSetting("Задержка прыжка", "").setValue(0.0F).range(0.0F, 10.0F).step(1.0F);
      this.breakingSpeed = new ValueSetting("Скорость ломания", "").setValue(1.0F).range(0.1F, 1.0F).step(0.05F).visible(() -> this.mode.isSelected("Блоки"));
      this.increasePing = new BooleanSetting("Увеличивать пинг", "").setValue(false).visible(() -> this.mode.isSelected("Блоки"));
      this.pingDelay = new ValueSetting("Пинг)", "").setValue(200.0F).range(50.0F, 2000.0F).step(25.0F).visible(this.increasePing::isValue);
      this.reorderBreaking = new BooleanSetting("Менять порядок ломания", "").setValue(false).visible(() -> this.mode.isSelected("Блоки"));
      this.oneBlockCrawling = new BooleanSetting("Ломать только один блок перед собой в позе лежа", "").setValue(false).visible(() -> this.mode.isSelected("Блоки"));
      this.antiCrawl = new BooleanSetting("Анти-лежак", "").setValue(false).visible(() -> this.mode.isSelected("Блоки"));
      this.dearBypass = new BooleanSetting("Байпассик дорогой", "").setValue(false).visible(() -> this.mode.isSelected("Блоки"));
      this.alternateDistance = new BooleanSetting("Бурмалдаяц", "").setValue(false).visible(() -> this.mode.isSelected("Блоки"));
      this.breakOccupiedBlocks = new BooleanSetting("Ломать блоки в которых ты находишься", "").setValue(false).visible(() -> this.mode.isSelected("Блоки"));
      this.antiPhantom = new BooleanSetting("Анти-фантом", "").setValue(false).visible(() -> this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2"));
      this.fixHitboxShrink = new BooleanSetting("Фикс усадки хитбокса", "").setValue(false).visible(() -> this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2"));

      this.rebreakInterval = new ValueSetting("Интервал перелома (мс)", "").setValue(200.0F).range(0.0F, 2000.0F).step(10.0F).visible(() -> this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2"));
      this.jumpTimer = new NoClipStopwatch();
      this.rebreakTimer = new NoClipStopwatch();
      this.breakingQueue = new ArrayList<>();
      this.blocksPerSecond = new ValueSetting("БПС", "").setValue(12.0F).range(1.0F, 20.0F).step(1.0F).visible(() -> this.mode.isSelected("Блоки 2"));
      this.hideBreaking = new BooleanSetting("Скрывать ломание", "").setValue(true).visible(() -> this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2"));

      this.packetBreakingQueue = new ArrayList<>();
      this.pendingBlocks = new ConcurrentHashMap<>();
      this.bypassTimer = new NoClipStopwatch();
      this.delayedPackets = new CopyOnWriteArrayList<>();
      this.packetTimer = new NoClipStopwatch();

      this.restoreSlot = -1;
      this.bypassDistance = 1;
      this.bypassOrigin = BlockPos.ORIGIN;

      this.setup(this.mode, this.flightDelay, this.jumpDelay, this.breakingSpeed, this.antiCrawl, this.blocksPerSecond, this.hideBreaking, this.fixHitboxShrink, this.rebreakInterval);
   }

private int findBestTool(BlockState state) {
      int bestSlot = -1;
      float bestSpeed = 1.0F;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (!stack.isEmpty() && this.isTool(stack)) {
            float miningSpeed = stack.getMiningSpeedMultiplier(state);
            int efficiencyLevel = this.inspect(stack);
            if (miningSpeed > 1.0F && efficiencyLevel > 0) {
               miningSpeed += efficiencyLevel * efficiencyLevel + 1.0F;
            }

            if (miningSpeed > bestSpeed) {
               bestSpeed = miningSpeed;
               bestSlot = slot;
            }
         }
      }

      return bestSlot;
   }

   @Override
   public void deactivate() {
      super.deactivate();
      if (mc.player != null) {
         mc.player.noClip = false;
      }

      NoClipCameraSmoothing.reset();
      this.finishProgressBreaking();
      this.packetBreakingQueue.clear();
      this.currentPacketBlock = null;
      BREAKING_BLOCKS.clear();
      this.pendingBlocks.clear();
      NoClipHiddenBlocks.POSITIONS.clear();
      this.pendingJump = false;
      this.bypassBreaking = false;
      this.bypassWaiting = false;
      this.bypassDistance = 1;
      this.bypassOrigin = BlockPos.ORIGIN;
      this.restoreSelectedSlot();
      this.flushPackets();
      if (mc.player != null && (this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2"))) {
         this.clearSneaking();
      }
   }

private boolean isTool(ItemStack stack) {
      return stack.isIn(ItemTags.PICKAXES) || stack.isIn(ItemTags.AXES) || stack.isIn(ItemTags.SHOVELS) || stack.isIn(ItemTags.HOES);
   }

   private Text weakToolWarning() {
      return Text.literal("На предмете нет зачарования \"Эффективность 7\", будьте аккуратны тк есть шанс кика.").formatted(Formatting.GOLD);
   }

private void tickPacketBreaking() {
      long now = System.currentTimeMillis();
      if (this.currentPacketBlock != null) {
         if (mc.world.isAir(this.currentPacketBlock)) {
            this.finishPacketBreak();
         } else if (now - this.packetBreakStartedAt > 200L) {
            mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, this.currentPacketBlock, this.closestFace(this.currentPacketBlock)));
            this.finishPacketBreak();
         }
      } else if (now >= this.nextPacketBreakAt) {
         while (!this.packetBreakingQueue.isEmpty()) {
            BlockPos pos = this.packetBreakingQueue.removeFirst();
            if (!mc.world.isAir(pos)) {
               int selectedSlot = mc.player.getInventory().getSelectedSlot();
               int toolSlot = this.findBestTool(mc.world.getBlockState(pos));
               if (toolSlot != -1 && toolSlot != selectedSlot) {
                  this.restoreSlot = selectedSlot;
                  mc.player.getInventory().setSelectedSlot(toolSlot);
                  mc.interactionManager.syncSelectedSlot();
               } else {
                  this.restoreSlot = -1;
               }

               this.trackBlock(pos);
               mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, pos, this.closestFace(pos)));
               this.swing();
               this.currentPacketBlock = pos;
               this.packetBreakStartedAt = now;
               return;
            }
         }
      }
   }

private void delayOutgoingPacket(PacketEvent event) {
      if (this.isState() && this.increasePing.isValue() && this.mode.isSelected("Блоки") && !this.flushingPackets) {
         Packet packet = event.getPacket();
         if (!(packet instanceof KeepAliveC2SPacket) && !(packet instanceof CommonPongC2SPacket)) {
            event.cancel();
            this.delayedPackets.add(packet);
         }
      }
   }

private int distanceFromBypassOrigin(BlockPos pos) {
      int offsetX = pos.getX() - this.bypassOrigin.getX();
      int offsetZ = pos.getZ() - this.bypassOrigin.getZ();

      return switch (mc.player.getHorizontalFacing()) {
         case EAST -> offsetX;
         case WEST -> -offsetX;
         case SOUTH -> offsetZ;
         case NORTH -> -offsetZ;
         default -> 0;
      };
   }

private void trackBlock(BlockPos pos) {
      if (pos != null) {
         BlockPos immutablePos = pos.toImmutable();
         this.pendingBlocks.put(immutablePos, System.currentTimeMillis());
         if (this.hideBreaking.isValue()) {
            BREAKING_BLOCKS.add(immutablePos);
         }
      }
   }

private boolean isTracked(BlockPos pos) {
      return this.pendingBlocks.containsKey(pos) || BREAKING_BLOCKS.contains(pos) || NoClipHiddenBlocks.POSITIONS.contains(pos);
   }

private void onIncomingPacket(PacketEvent event) {
      if (this.isState() && (this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2"))) {
         Packet packet = event.getPacket();
         if (packet instanceof BlockBreakingProgressS2CPacket breakingProgress) {
            if (this.hideBreaking.isValue() && BREAKING_BLOCKS.contains(breakingProgress.getPos())) {
               event.cancel();
            }
         } else if (packet instanceof WorldEventS2CPacket worldEvent) {
            if (this.hideBreaking.isValue() && worldEvent.getEventId() == 2001 && BREAKING_BLOCKS.contains(worldEvent.getPos())) {
               event.cancel();
            }
         } else if (packet instanceof PlaySoundS2CPacket sound) {
            BlockPos soundPos = BlockPos.ofFloored(sound.getX(), sound.getY(), sound.getZ());
            if (this.hideBreaking.isValue() && BREAKING_BLOCKS.contains(soundPos)) {
               event.cancel();
            }
         } else if (packet instanceof BlockUpdateS2CPacket blockUpdate) {
            BlockPos updatedPos = blockUpdate.getPos().toImmutable();
            if (this.isTracked(updatedPos)) {
               if (blockUpdate.getState().isAir()) {
                  this.onBlockBroken(updatedPos);
                  if (this.hideBreaking.isValue()) {
                     event.cancel();
                  }
               } else {
                  this.onBlockRestored(updatedPos);
                  if (this.antiPhantom.isValue()) {
                     event.cancel();
                     this.rebreakBlock(updatedPos);
                  }
               }
            }
         } else if (packet instanceof ChunkDeltaUpdateS2CPacket chunkUpdate) {
            boolean[] cancelChunkUpdate = new boolean[]{false};
            chunkUpdate.visitUpdates((changedPos, changedState) -> {
               BlockPos immutablePos = changedPos.toImmutable();
               if (this.isTracked(immutablePos)) {
                  if (changedState.isAir()) {
                     this.onBlockBroken(immutablePos);
                     if (this.hideBreaking.isValue()) {
                        cancelChunkUpdate[0] = true;
                     }
                  } else {
                     this.onBlockRestored(immutablePos);
                     if (this.antiPhantom.isValue()) {
                        cancelChunkUpdate[0] = true;
                        this.rebreakBlock(immutablePos);
                     }
                  }
               }
            });
            if (cancelChunkUpdate[0]) {
               event.cancel();
            }
         }
      }
   }

private int inspect(ItemStack stack) {
      return EnchantmentHelper.getLevel(
         mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), stack
      );
   }

   private void startNextBlock() {
      if (this.breakingQueue.isEmpty()) {
         this.finishProgressBreaking();
      } else {
         this.currentBreakingBlock = this.breakingQueue.removeFirst();
         if (!this.selectMiningTool(this.currentBreakingBlock)) {
            this.currentBreakingBlock = null;
            if (this.breakingQueue.isEmpty()) {
               this.finishProgressBreaking();
            } else {
               this.startNextBlock();
            }
         } else {
            this.trackBlock(this.currentBreakingBlock);
            mc.interactionManager.attackBlock(this.currentBreakingBlock, this.closestFace(this.currentBreakingBlock));
            this.swing();
         }
      }
   }

   @EventHandler
private void onTick(TickEvent event) {
      if (this.isState() && mc.player != null && mc.world != null && mc.interactionManager != null) {
         this.pendingJump = false;
         if (this.mode.isSelected("Флай (RW)")) {
            boolean forwardPressed = mc.options.forwardKey.isPressed();
            boolean jumpPressed = mc.options.jumpKey.isPressed();
            boolean sneakPressed = mc.options.sneakKey.isPressed();
            if (!mc.player.isOnGround()) {
               double verticalOffset = (jumpPressed ? 1.0 : 0.0) - (sneakPressed ? 1.0 : 0.0);
               if (forwardPressed || verticalOffset != 0.0) {
                  if (this.jumpTimer.hasElapsed((long)this.flightDelay.getValue())) {
                     double yawRadians = Math.toRadians(mc.player.getYaw());
                     double offsetX = forwardPressed ? -Math.sin(yawRadians) : 0.0;
                     double offsetZ = forwardPressed ? Math.cos(yawRadians) : 0.0;
                     if (mc.options.getPerspective().isFirstPerson()) {
                        NoClipCameraSmoothing.beginTransition(mc.player);
                     } else {
                        NoClipCameraSmoothing.reset();
                     }

                     mc.player.setPosition(mc.player.getX() + offsetX, mc.player.getY() + verticalOffset, mc.player.getZ() + offsetZ);
                     this.jumpTimer.reset();
                  }
               }
            }
         } else {
            boolean blockMode = this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2");
            if (blockMode) {
               if (this.fixHitboxShrink.isValue()) {
                  this.fixPose();
               }

               boolean hideBlockBreaking = this.hideBreaking.isValue();
               mc.player.noClip = false;
               if (!hideBlockBreaking) {
                  BREAKING_BLOCKS.clear();
                  NoClipHiddenBlocks.POSITIONS.clear();
               }

               this.expirePendingBlocks();
               if (this.mode.isSelected("Блоки") && this.antiCrawl.isValue() && this.isCrawling()) {
                  this.breakOccupiedWhileCrawling();
               }

               mc.interactionManager.blockBreakingCooldown = 0;

               mc.player.jumpingCooldown = 0;
               boolean jumpTriggered = false;
               long jumpDelayMillis = (long)this.jumpDelay.getValue() * 50L;
               if (mc.player.isOnGround() && this.jumpTimer.hasElapsed(jumpDelayMillis)) {
                  this.pendingJump = true;
                  this.jumpTimer.reset();
                  jumpTriggered = true;
               }

               if (jumpTriggered) {
                  if (this.mode.isSelected("Блоки") && !this.dearBypass.isValue()) {
                     this.queueProgressBreaking();
                  }

                  if (this.mode.isSelected("Блоки 2") && !this.dearBypass.isValue()) {
                     this.queuePacketBlocks();
                  }
               }
               if (this.mode.isSelected("Блоки")) {
                  if (this.dearBypass.isValue()) {
                     this.tickBypass();
                  } else if (this.breaking) {
                     this.tickProgressBreaking();
                  }
               }

               if (this.mode.isSelected("Блоки 2")) {
                  if (this.dearBypass.isValue()) {
                     this.tickBypass();
                  } else {
                     this.queuePacketBlocks();
                     this.tickPacketBreaking();
                  }
               }

               if (!this.dearBypass.isValue() && this.rebreakInterval.getValue() > 0.0F && !this.breaking && this.rebreakTimer.hasElapsed((long)this.rebreakInterval.getValue())) {
                  if (this.mode.isSelected("Блоки")) {
                     this.queueProgressBreaking();
                  } else {
                     this.queuePacketBlocks();
                  }

                  this.rebreakTimer.reset();
               }

               if (this.increasePing.isValue() && this.mode.isSelected("Блоки")) {
                  if (!this.delayedPackets.isEmpty() && this.packetTimer.elapsed() > (long)this.pingDelay.getValue()) {
                     this.flushPackets();
                  }
               } else if (!this.delayedPackets.isEmpty()) {
                  this.flushPackets();
               }
            }
         }
      }
   }

private void onBlockRestored(BlockPos pos) {
      this.pendingBlocks.remove(pos);
      NoClipHiddenBlocks.POSITIONS.remove(pos);
      if (!this.antiPhantom.isValue()) {
         BREAKING_BLOCKS.remove(pos);
      }
   }

private void onBlockBroken(BlockPos pos) {
      this.pendingBlocks.remove(pos);
      if (this.hideBreaking.isValue()) {
         BREAKING_BLOCKS.add(pos);
         NoClipHiddenBlocks.POSITIONS.add(pos);
      } else {
         BREAKING_BLOCKS.remove(pos);
         NoClipHiddenBlocks.POSITIONS.remove(pos);
      }
   }

   private boolean isCrawling() {
      return mc.player != null && mc.player.getPose() == EntityPose.SWIMMING;
   }

private Direction closestFace(BlockPos pos) {
      BlockState state = mc.world.getBlockState(pos);
      VoxelShape collisionShape = state.getCollisionShape(mc.world, pos);
      Box bounds = collisionShape.isEmpty() ? new Box(pos) : collisionShape.getBoundingBox().offset(pos);
      Vec3d eyePos = mc.player.getEyePos();
      Direction closestFace = null;
      double closestDistance = Double.MAX_VALUE;
      if (eyePos.x <= bounds.minX) {
         closestDistance = bounds.minX - eyePos.x;
         closestFace = Direction.WEST;
      }

      if (eyePos.x >= bounds.maxX && eyePos.x - bounds.maxX < closestDistance) {
         closestDistance = eyePos.x - bounds.maxX;
         closestFace = Direction.EAST;
      }

      if (eyePos.z <= bounds.minZ && bounds.minZ - eyePos.z < closestDistance) {
         closestDistance = bounds.minZ - eyePos.z;
         closestFace = Direction.NORTH;
      }

      if (eyePos.z >= bounds.maxZ && eyePos.z - bounds.maxZ < closestDistance) {
         closestFace = Direction.SOUTH;
      }

      if (closestFace != null) {
         return closestFace;
      } else if (eyePos.y >= bounds.maxY) {
         return Direction.UP;
      } else {
         return eyePos.y <= bounds.minY ? Direction.DOWN : mc.player.getHorizontalFacing().getOpposite();
      }
   }

private boolean selectMiningTool(BlockPos pos) {
      if (pos != null && !mc.world.isAir(pos)) {
         int toolSlot = this.findBestTool(mc.world.getBlockState(pos));
         if (toolSlot == -1) {
            return false;
         }

         ItemStack stack = mc.player.getInventory().getStack(toolSlot);
         if (!this.isMiningTool(stack)) {
            return false;
         }

         mc.player.getInventory().setSelectedSlot(toolSlot);
         mc.interactionManager.syncSelectedSlot();
         return true;
      } else {
         return false;
      }
   }

private void fixPose() {
      if (this.isState() && (this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2")) && mc.player != null && mc.world != null) {
         this.clearSneaking();
         Box standingBox = mc.player.getDimensions(EntityPose.STANDING).getBoxAt(mc.player.getEntityPos());
         if (mc.player.getPose() != EntityPose.STANDING && mc.world.isSpaceEmpty(mc.player, standingBox)) {
            mc.player.setPose(EntityPose.STANDING);
         }
      }
   }

private void queueProgressBreaking() {
      if (!this.breaking) {
         Direction facing = mc.player.getHorizontalFacing();
         BlockPos origin = this.playerBlockPos();
         this.breakingQueue.clear();
         if (this.oneBlockCrawling.isValue() && this.isCrawling()) {
            BlockPos frontPos = origin.offset(facing);
            if (!mc.world.isAir(frontPos)) {
               this.breakingQueue.add(frontPos);
            }
         } else {
            int distance = this.alternateDistance.isValue() ? 2 : 1;

            for (int forwardOffset = 1; forwardOffset <= distance; forwardOffset++) {
               BlockPos columnPos = origin.offset(facing, forwardOffset);

               for (int heightOffset = 0; heightOffset < 2; heightOffset++) {
                  BlockPos candidatePos = columnPos.up(heightOffset);
                  if (!mc.world.isAir(candidatePos)) {
                     this.breakingQueue.add(candidatePos);
                  }
               }
            }
         }

         if (this.breakOccupiedBlocks.isValue()) {
            for (int occupiedHeight = 0; occupiedHeight < 2; occupiedHeight++) {
               BlockPos occupiedPos = origin.up(occupiedHeight);
               if (!mc.world.isAir(occupiedPos)) {
                  this.breakingQueue.add(occupiedPos);
               }
            }
         }

         if (!this.breakingQueue.isEmpty()) {
            boolean allToolsInstant = true;

            for (BlockPos queuedPos : this.breakingQueue) {
               BlockState state = mc.world.getBlockState(queuedPos);
               int toolSlot = this.findBestTool(state);
               if (toolSlot == -1) {
                  allToolsInstant = false;
               } else {
                  ItemStack stack = mc.player.getInventory().getStack(toolSlot);
                  if (!this.isMiningTool(stack) || this.inspect(stack) < 7) {
                     allToolsInstant = false;
                  }
               }
            }

            this.instantBreak = allToolsInstant;
            if (!this.instantBreak && System.currentTimeMillis() - this.lastWarningAt > 3000L) {
               chat(this.weakToolWarning());
               this.lastWarningAt = System.currentTimeMillis();
            }

            if (this.reorderBreaking.isValue()) {
               this.breakingQueue
                  .sort(
                     Comparator.<BlockPos>comparingInt(candidate -> Math.abs(candidate.getX() - origin.getX()) + Math.abs(candidate.getZ() - origin.getZ()))
                        .thenComparingInt(Vec3i::getY)
                  );
            }

            this.restoreSlot = mc.player.getInventory().getSelectedSlot();
            this.breaking = true;
            this.breakingStartedAt = System.currentTimeMillis();
            mc.interactionManager.syncSelectedSlot();
            this.startNextBlock();
         }
      }
   }

   @EventHandler
private void onPostTick(PostTickEvent event) {
      if (this.isState() && mc.player != null && mc.world != null) {
         if ((this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2")) && this.fixHitboxShrink.isValue()) {
            this.fixPose();
         }
      }
   }

private void breakOccupiedWhileCrawling() {
      int selectedSlot = mc.player.getInventory().getSelectedSlot();
      BlockPos origin = this.playerBlockPos();
      this.breakWithProgress(origin);
      this.breakWithProgress(origin.up());
      mc.player.getInventory().setSelectedSlot(selectedSlot);
      mc.interactionManager.syncSelectedSlot();
   }

private void rebreakBlock(BlockPos pos) {
      if (!mc.isOnThread()) {
         ClientWorld world = mc.world;
         ClientPlayNetworkHandler connection = mc.getNetworkHandler();
         mc.execute(() -> {
            if (isState() && mc.world == world && mc.getNetworkHandler() == connection) rebreakBlock(pos);
         });
         return;
      }
      if (mc.player != null && mc.getNetworkHandler() != null && mc.world != null && !mc.world.isAir(pos)) {
         this.trackBlock(pos);
         Direction face = this.closestFace(pos);
         mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, pos, face));
         mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, pos, face));
         this.swing();
      }
   }

public static boolean isBreakingHidden(BlockPos pos) {
      return pos != null && BREAKING_BLOCKS.contains(pos);
   }

private void tickProgressBreaking() {
      if (System.currentTimeMillis() - this.breakingStartedAt > 8000L) {
         this.finishProgressBreaking();
      } else if (!this.instantBreak) {
         if (this.currentBreakingBlock != null && !mc.world.isAir(this.currentBreakingBlock)) {
            mc.interactionManager.blockBreakingCooldown = 0;
            boolean breakingUpdated = mc.interactionManager.updateBlockBreakingProgress(this.currentBreakingBlock, this.closestFace(this.currentBreakingBlock));
            this.swing();
            if (breakingUpdated) {
               mc.interactionManager.cancelBlockBreaking();
               this.currentBreakingBlock = null;
               if (this.breakingQueue.isEmpty()) {
                  this.finishProgressBreaking();
               } else {
                  this.startNextBlock();
               }
            }
         } else {
            this.currentBreakingBlock = null;
            if (this.breakingQueue.isEmpty()) {
               this.finishProgressBreaking();
            } else {
               this.startNextBlock();
            }
         }
      } else {
         if (this.currentBreakingBlock != null) {
            this.breakWithProgress(this.currentBreakingBlock);
         }

         for (BlockPos queuedPos : this.breakingQueue) {
            this.breakWithProgress(queuedPos);
         }

         this.finishProgressBreaking();
      }
   }

public static boolean shouldFlattenHead(int entityId) {
      NoClip module = instance;
      return module != null && module.isState()
         && (module.mode.isSelected("Блоки") || module.mode.isSelected("Блоки 2"))
         && mc.player != null && mc.player.getId() == entityId;
   }

private void flushPackets() {
      if (!this.delayedPackets.isEmpty()) {
         this.flushingPackets = true;

         for (Packet packet : this.delayedPackets) {
            mc.getNetworkHandler().sendPacket(packet);
         }

         this.flushingPackets = false;
         this.delayedPackets.clear();
         this.packetTimer.reset();
      }
   }

private void queuePacketBlocks() {
      if (this.packetBreakingQueue.isEmpty()) {
         BlockPos origin = this.playerBlockPos();
         Direction facing = mc.player.getHorizontalFacing();

         for (int forwardOffset = 1; forwardOffset <= 2; forwardOffset++) {
            BlockPos columnPos = origin.offset(facing, forwardOffset);

            for (int heightOffset = 0; heightOffset < 3; heightOffset++) {
               BlockPos candidatePos = columnPos.up(heightOffset);
               if (!mc.world.isAir(candidatePos)) {
                  this.packetBreakingQueue.add(candidatePos);
               }
            }
         }
      }
   }

   @Override
   public void activate() {
      super.activate();
      if (!this.mode.isSelected("Блоки") && !this.mode.isSelected("Блоки 2") && !this.mode.isSelected("Флай (RW)")) {
         this.mode.setSelected("Блоки");
      }
      this.jumpTimer.reset();
      this.pendingJump = false;
      NoClipCameraSmoothing.reset();
      if (this.mode.isSelected("Блоки") || this.mode.isSelected("Блоки 2")) {
         chat(this.enchantmentWarning());
      }
   }

   private BlockPos playerBlockPos() {
      return BlockPos.ofFloored(mc.player.getEntityPos());
   }

   private void finishProgressBreaking() {
      this.breaking = false;
      this.currentBreakingBlock = null;
      this.breakingQueue.clear();
      this.restoreSelectedSlot();
   }

   @EventHandler
   private void onPacket(PacketEvent event) {
      if (event.isSend()) delayOutgoingPacket(event);
      else if (mc.player != null && mc.world != null) onIncomingPacket(event);
   }

   @EventHandler(Priority.LOWEST)
   private void onMotion(MotionEvent event) {
      if (isState() && (mode.isSelected("Блоки") || mode.isSelected("Блоки 2"))) event.setPitch(0.0F);
   }

   @EventHandler
   private void onCameraPosition(CameraPositionEvent event) {
      if (mc.player != null && mc.options.getPerspective().isFirstPerson()
            && mc.getCameraEntity() == mc.player) {
         event.setPos(NoClipCameraSmoothing.smooth(mc.player, event.getPos()));
      } else NoClipCameraSmoothing.reset();
   }

   private static void setSneak(InputEvent event, boolean sneak) {
      PlayerInput input = event.getInput();
      event.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(),
            input.jump(), sneak, input.sprint()));
   }

   private static void chat(Text text) {
      mc.inGameHud.getChatHud().addMessage(text);
   }
}
