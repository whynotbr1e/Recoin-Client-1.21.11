package ru.recoin.implement.features.modules.misc;

import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.network.packet.s2c.play.CommandSuggestionsS2CPacket;
import net.minecraft.network.packet.s2c.play.DeathMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.OpenScreenS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerAbilitiesS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.wardentest.WardenFlyText;
import ru.recoin.common.util.wardentest.WardenTestPaths;
import ru.recoin.common.util.wardentest.Class_12f95fa3;
import ru.recoin.common.util.wardentest.Class_1f7ad3e8;
import ru.recoin.common.util.wardentest.Class_27db0e65;
import ru.recoin.common.util.wardentest.Class_356c1bf9;
import ru.recoin.common.util.wardentest.Class_3a810343;
import ru.recoin.common.util.wardentest.Class_78640d19;
import ru.recoin.common.util.wardentest.Class_a12e00f9;
import ru.recoin.common.util.wardentest.Class_af401e0f;
import ru.recoin.common.util.wardentest.Class_f53982dd;
import ru.recoin.implement.features.modules.player.KTLeave;
import ru.recoin.implement.events.render.WorldRenderEvent;

public final class WardenFly extends Module {
   private static final Logger LOGGER = LoggerFactory.getLogger("recoin/warden-fly");
   private static WardenFly instance;
   private static boolean clientHooksRegistered;

   private final TextSetting anarchySetting = new TextSetting("Анархия фарма", "Номер анархии на FunTime").setText("215").setMin(1).setMax(5);
   private final TextSetting storageClanHomeSetting = new TextSetting("Клановый склад", "Название точки склада для /clan home").setText("storage").setMin(1).setMax(32);
   private final TextSetting returnHomeSetting = new TextSetting("Дом Вардена", "Название точки возврата для /home").setText("home").setMin(1).setMax(32);
   private final TextSetting equipmentContainerSetting = new TextSetting("Табличка припасов", "Текст на сундуке с экипировкой").setText("priv").setMin(1).setMax(32);
   private final TextSetting lootContainerSetting = new TextSetting("Табличка добычи", "Текст на сундуке для сдачи добычи").setText("home").setMin(1).setMax(32);
   private final ValueSetting flightSpeedSetting = new ValueSetting("Скорость полёта", "Скорость маршрута AutoWarden в десятых долях блока за тик")
      .setValue(43.0F).range(1.0F, 43.0F).step(1.0F);
   private final BooleanSetting showHudSetting = new BooleanSetting("Статус в HUD", "Показывать прогресс и таймер сундуков").setValue(true);
   private final BooleanSetting showChestsSetting = new BooleanSetting("Метки сундуков", "Подсвечивать сундуки с подходящими табличками").setValue(true);

   public final Class_f53982dd controller = new Class_f53982dd(this::stop);
   public final Class_a12e00f9 entityScanner = new Class_a12e00f9();
   public final Class_27db0e65 chestEsp = new Class_27db0e65();
   public final Class_12f95fa3 chestStore = new Class_12f95fa3();

   public volatile int sessionId;
   public Class_78640d19 cachedSettings;
   public String cachedAnarchyText;
   public int lastTimerSec = Integer.MIN_VALUE;
   public String timerText = "—";
   public ClientWorld lastWorld;
   private ClientPlayNetworkHandler lastConnection;
   public long worldJoinTime;
   public volatile boolean worldReady;
   public volatile int currentTargetAnarchy = -1;
   public String lastStatusPattern = "";

   public WardenFly() {
      super("WardenFly", "WardenFly", ModuleCategory.MISC);
      instance = this;
      setup(
         anarchySetting,
         storageClanHomeSetting,
         returnHomeSetting,
         equipmentContainerSetting,
         lootContainerSetting,
         flightSpeedSetting,
         showHudSetting,
         showChestsSetting
      );
      WardenTestPaths.cleanupLegacyFiles();
      registerClientHooks();
   }

   private static void registerClientHooks() {
      if (!clientHooksRegistered) {
         clientHooksRegistered = true;
         Class_3a810343.方徸();
         ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && message != null) {
               onChat(message.getString());
            }
         });
      }
   }

   public static WardenFly getInstance() {
      return instance;
   }

   public static boolean shouldKeepRunningInBackground(MinecraftClient client) {
      WardenFly module = getInstance();
      return module != null && module.isState() && client.world != null && Class_1f7ad3e8.方帣();
   }

   @Override
   public void activate() {
      MinecraftClient client = MinecraftClient.getInstance();
      this.sessionId++;
      this.lastWorld = null;
      this.lastConnection = client.getNetworkHandler();
      this.currentTargetAnarchy = -1;
      this.worldReady = false;
      this.entityScanner.方崍();
      this.chestEsp.方属();
      this.controller.方屭(client);
   }

   @Override
   public void deactivate() {
      this.sessionId++;
      this.chestStore.endSession(this.controller.字惙);
      this.controller.字惙.字憒.clear();
      Class_356c1bf9.方屏();
      this.lastTimerSec = Integer.MIN_VALUE;
      this.timerText = "—";
      this.controller.方屬();
      this.entityScanner.方崍();
      this.chestEsp.方属();
   }

   public void beforeTick(MinecraftClient mc) {
      if (this.isState() && mc.player != null && mc.world != null && Class_1f7ad3e8.方帣()) {
         if (this.lastConnection != mc.getNetworkHandler()) {
            this.chestStore.endSession(this.controller.字惙);
            this.activate();
         }
         this.controller.字惛.方忲(mc);
         this.chestStore.方履(mc, this.controller.字惙);
         Class_78640d19 cfg = this.resolveSettings();
         if (cfg != null) {
            int anarchy = Class_1f7ad3e8.方帢();
            long now = System.currentTimeMillis();
            if (mc.world != this.lastWorld) {
               this.lastWorld = mc.world;
               this.worldJoinTime = now;
            }

            this.worldReady = anarchy == cfg.anarchy() || now - this.worldJoinTime >= 250L;
            if (this.worldReady) {
               this.entityScanner.方崎(mc, this.controller.字惙, anarchy);
               this.controller.字惙.方崛();
               this.currentTargetAnarchy = cfg.anarchy();
               this.updateNearestTimer(this.currentTargetAnarchy);
               this.controller.方屩(mc, cfg, flightStep());
               if (this.isState()) {
                  this.controller.方峑(mc);
                  String pattern = this.controller.方岔().replaceAll("[0-9]+", "#");
                  if (!pattern.equals(this.lastStatusPattern)) {
                     this.lastStatusPattern = pattern;
                     Vec3d pos = mc.player.getEntityPos();
                     LOGGER.info(
                        "Статус: {} (анархия {}, позиция {} {} {})",
                        this.controller.方岔(),
                        anarchy,
                        Math.round(pos.x * 10.0) / 10.0,
                        Math.round(pos.y * 10.0) / 10.0,
                        Math.round(pos.z * 10.0) / 10.0
                     );
                  }

                  if (this.showChestsSetting.isValue()) {
                     this.chestEsp.方屠(mc);
                  }
               }
            } else {
               this.controller.chestRotation.release();
               this.controller.方屯("Загрузка мира");
            }
         }
      }
   }

   public void afterTick(MinecraftClient mc) {
      if (this.isState() && mc.player != null && mc.world != null && mc.player.isAlive() && Class_1f7ad3e8.方帣()) {
         this.controller.字惛.方念(mc);
         this.controller.方屨(mc);
      }
   }

   public Vec3d movement(MinecraftClient mc, Vec3d movement) {
      if (!this.isState() || mc.player == null || !mc.player.isAlive() || !Class_1f7ad3e8.方帣()) return movement;
      return this.controller.方屰(mc.player, movement, flightStep());
   }

   private double flightStep() {
      return flightSpeedSetting.getInt() / 10.0D;
   }

   public void outgoing(MinecraftClient mc, Packet<?> packet) {
      if (this.isState() && mc.player != null && Class_1f7ad3e8.方帣()) {
         if (packet instanceof CommandExecutionC2SPacket cmd) {
            this.runOnClient(mc, () -> this.controller.字惙.方崖(cmd.command(), mc.player.getEntityPos(), Class_1f7ad3e8.方帢()));
         }
      }
   }

   public boolean incoming(MinecraftClient mc, Packet<?> packet) {
      if (!this.isState() || mc.player == null || mc.world == null || !Class_1f7ad3e8.方帣()) {
         return false;
      }

      if (!(packet instanceof OpenScreenS2CPacket)) {
         if (packet instanceof ScreenHandlerSlotUpdateS2CPacket slotPacket) {
            this.runOnClient(mc, () -> this.handleSlotUpdate(mc, slotPacket));
         }
         return false;
      } else {
         return !KTLeave.isActive()
            && !this.controller.字惝.方岽() && !this.controller.字惠.方峬();
      }
   }

   public boolean requiresInventoryUpdates() {
      return this.isState() && Class_1f7ad3e8.方帣() && (this.controller.字惝.方岽() || this.controller.字惠.方峭() || this.controller.字惞.方岤());
   }

   public boolean hideLootScreen(GenericContainerScreen screen) {
      return this.isState() && Class_1f7ad3e8.方帣() && this.controller.字惝.方峂(screen.getScreenHandler().syncId);
   }

   public void packetApplied(MinecraftClient mc, Packet<?> packet) {
      if (this.isState() && mc.player != null && mc.world != null && Class_1f7ad3e8.方帣()) {
         this.controller.字惝.方峊(mc, packet);
         this.controller.字惠.方崄(mc, packet);
         this.controller.字惞.方岢(mc, packet);
         if (packet instanceof HealthUpdateS2CPacket health && health.getHealth() <= 0.0F
            || packet instanceof DeathMessageS2CPacket kill && kill.playerId() == mc.player.getId()) {
            this.controller.方屫(mc);
         } else if (packet instanceof CommandSuggestionsS2CPacket suggestions) {
            this.controller.字惜.方岮(mc, suggestions);
         } else if (packet instanceof PlayerAbilitiesS2CPacket abilities) {
            this.controller.字惢 = abilities.allowFlying();
         } else if (packet instanceof PlayerRespawnS2CPacket) {
            this.entityScanner.方崍();
            this.chestEsp.方属();
            this.controller.方岒(mc);
         } else if (packet instanceof EntityTrackerUpdateS2CPacket) {
            this.entityScanner.方崉();
         } else if (packet instanceof PlayerPositionLookS2CPacket && mc.player.isAlive() && !this.controller.字惜.方岯(mc)) {
            this.controller.方岖(mc.player.getEntityPos(), Class_1f7ad3e8.方帢());
         }
      }
   }

   public void blockChanged(BlockPos pos, BlockState state) {
      if (this.isState() && this.worldReady && Class_1f7ad3e8.方帣()) {
         this.controller.字惙.方崕(Class_1f7ad3e8.方帢(), pos, state, false);
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (this.isState() && this.worldReady && Class_1f7ad3e8.方帣()) {
         this.controller.方岧(mc);
      }
      if (this.isState() && this.showChestsSetting.isValue() && mc.world != null && Class_1f7ad3e8.方帣()) {
         this.chestEsp.方屟();
      }
   }

   public boolean showsReport() {
      return this.showHudSetting.isValue();
   }

   public void hideReport() {
      this.showHudSetting.setValue(false);
   }

   public boolean hasActiveReport() {
      return this.isState() && Class_1f7ad3e8.方帣();
   }

   public Report report() {
      int anarchy = this.currentTargetAnarchy;
      return new Report(this.controller.方岔(), this.controller.字惙.字憔,
         this.controller.字惙.方崒(anarchy).size(), this.controller.字惙.方崜(anarchy),
         this.controller.字惟.方峝(anarchy), Class_af401e0f.字慰.size(), this.timerText);
   }

   public record Report(String status, int looted, int found, int timers, int visited, int total, String nextChest) {}

   public boolean isShowHud() {
      return this.showHudSetting.isValue();
   }

   public boolean isReadyForHud() {
      return this.isState() && this.showHudSetting.isValue() && Class_1f7ad3e8.方帣();
   }

   public String getStatusText() {
      return this.controller.方岔();
   }

   public int getTargetAnarchy() {
      return this.currentTargetAnarchy;
   }

   public int getLastTimerSec() {
      return this.lastTimerSec;
   }

   public int getCollectedCount() {
      return this.controller.字惙.字憔;
   }

   public int getFoundCount() {
      return this.controller.字惙.方崒(this.currentTargetAnarchy).size();
   }

   public int getTimersCount() {
      return this.controller.字惙.方崜(this.currentTargetAnarchy);
   }

   public int getRouteVisitedCount() {
      return this.controller.字惟.方峝(this.currentTargetAnarchy);
   }

   public int getRouteTotalCount() {
      return Class_af401e0f.字慰.size();
   }

   public String getNearestTimerText() {
      return this.lastTimerSec == 0 ? WardenFlyText.tr("Готов", "Ready") : this.timerText;
   }

   public void frame(MinecraftClient mc) {
      if (this.isState() && mc.player != null && mc.world != null && mc.player.isAlive() && Class_1f7ad3e8.方帣()) this.controller.方岧(mc);
   }

   public static void onChat(String msg) {
      WardenFly mod = instance;
      if (mod != null && mod.isState() && Class_1f7ad3e8.方帣()) {
         mod.controller.字惙.方崗(msg, Class_1f7ad3e8.方帢());
         mod.controller.字惚.方峖(msg);
         int rejected = mod.controller.字惛.方忰(msg);
         if (rejected == 0) {
            mod.controller.方岐(msg);
         } else {
            mod.stop(WardenFlyText.tr(
               "Сервер отклонил переход на анархию " + rejected + ". Проверь её номер",
               "Server rejected switching to anarchy " + rejected + ". Check its number"
            ));
         }
      }
   }

   public Class_78640d19 resolveSettings() {
      MinecraftClient client = MinecraftClient.getInstance();
      String anarchyStr = safeStrip(this.anarchySetting.getText());
      String storageHome = safeStrip(this.storageClanHomeSetting.getText());
      String wardenHome = safeStrip(this.returnHomeSetting.getText());
      String lootSign = safeStrip(this.lootContainerSetting.getText()).toLowerCase(Locale.ROOT);
      String supplySign = safeStrip(this.equipmentContainerSetting.getText()).toLowerCase(Locale.ROOT);
      if (this.cachedSettings != null
         && anarchyStr.equals(this.cachedAnarchyText)
         && storageHome.equals(this.cachedSettings.storage_clan_home())
         && wardenHome.equals(this.cachedSettings.warden_home())
         && lootSign.equals(this.cachedSettings.loot_container())
         && supplySign.equals(this.cachedSettings.supply_container())) {
         return this.cachedSettings;
      }

      try {
         int anarchyNum = Integer.parseInt(anarchyStr);
         if (!Class_1f7ad3e8.supportsAnarchy(client, anarchyNum)) {
            return stopNull("Этой анархии нет в списке WardenFly", "This anarchy is not in the WardenFly list");
         }
         if (invalidPoint(storageHome)) {
            return stopNull("Укажи имя клан хома без /clan home и пробелов", "Enter the clan home name without /clan home or spaces");
         }
         if (invalidPoint(wardenHome)) {
            return stopNull("Укажи имя дома без /home и пробелов", "Enter the home name without /home or spaces");
         }
         if (lootSign.isEmpty() || supplySign.isEmpty() || lootSign.equals(supplySign)) {
            return stopNull("Укажи разные подписи для сундука снабжения и сундука добычи", "Specify different sign labels for supply and loot chests");
         }
         this.cachedSettings = new Class_78640d19(anarchyNum, storageHome, wardenHome, supplySign, lootSign);
         this.cachedAnarchyText = anarchyStr;
         return this.cachedSettings;
      } catch (NumberFormatException e) {
         return stopNull("Укажи номер анархии", "Enter the anarchy number");
      }
   }

   private static boolean invalidPoint(String value) {
      return value.isEmpty() || value.contains("/") || value.chars().anyMatch(Character::isWhitespace);
   }

   private Class_78640d19 stopNull(String ru, String en) {
      this.stop(WardenFlyText.tr(ru, en));
      return null;
   }

   private static String safeStrip(String s) {
      return s == null ? "" : s.strip();
   }

   public void runOnClient(MinecraftClient mc, Runnable task) {
      int id = this.sessionId;
      ClientPlayNetworkHandler handler = mc.getNetworkHandler();
      ClientPlayerEntity player = mc.player;
      ClientWorld world = mc.world;
      mc.execute(() -> {
         if (id == this.sessionId
            && this.isState()
            && player != null
            && world != null
            && mc.player == player
            && mc.world == world
            && mc.getNetworkHandler() == handler
            && Class_1f7ad3e8.方帣()) {
            task.run();
         }
      });
   }

   private void handleSlotUpdate(MinecraftClient mc, ScreenHandlerSlotUpdateS2CPacket packet) {
      if (mc.player != null) {
         int slot = packet.getSlot();
         ItemStack prev = slot >= 0 && slot < mc.player.currentScreenHandler.slots.size()
            ? mc.player.currentScreenHandler.getSlot(slot).getStack()
            : ItemStack.EMPTY;
         this.controller.字惚.方峗(prev, packet.getStack());
      }
   }

   private void updateNearestTimer(int anarchy) {
      double secs = this.controller.字惙.方崓(anarchy);
      int ceilSec = !Double.isNaN(secs) ? (int)Math.ceil(secs) : -1;
      if (ceilSec != this.lastTimerSec) {
         this.lastTimerSec = ceilSec;
         this.timerText = ceilSec >= 0 ? (ceilSec != 0 ? ceilSec / 60 + ":" + (ceilSec % 60 >= 10 ? "" : "0") + ceilSec % 60 : "Готов") : "—";
      }
   }

   public void stop(String reason) {
      MinecraftClient mc = MinecraftClient.getInstance();
      LOGGER.info("Остановлен: {} (статус: {})", reason, this.controller.方岔());
      if (mc.player != null) {
         mc.player.sendMessage(Text.literal(getName() + ": " + reason), true);
      }
      this.setState(false);
   }
}
