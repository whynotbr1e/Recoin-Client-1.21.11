package ru.recoin.implement.features.modules.misc;

import ru.recoin.compat.render.BufferRenderer;

import com.mojang.blaze3d.vertex.VertexFormat;

import ru.recoin.compat.render.GlStateManager;
import ru.recoin.common.util.render.LegacyRenderSystem;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.block.Blocks;
import ru.recoin.compat.render.ShaderProgramKeys;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;
import org.apache.commons.lang3.StringUtils;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.entity.SimulatedPlayer;
import ru.recoin.common.util.item.PotionTrackerUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.task.scripts.Script;
import ru.recoin.core.Main;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.draggables.CoolDowns;
import ru.recoin.implement.features.modules.combat.PotionWheelController;
import ru.recoin.implement.features.modules.combat.PotionUseHandler;
import ru.recoin.implement.features.modules.combat.killaura.rotation.*;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.LinearSmoothMode;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.WindChargeSmoothMode;
import ru.recoin.implement.features.modules.render.EntityESP;
import ru.recoin.implement.features.modules.misc.serverhelper.DonationPotionSmoothMode;
import ru.recoin.implement.features.modules.render.ProjectilePrediction;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;
import java.nio.charset.StandardCharsets;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ServerHelper extends Module {
    private static final int RADIUS_SEGMENTS = 90;
    private static final double[] RADIUS_COS = new double[RADIUS_SEGMENTS + 2];
    private static final double[] RADIUS_SIN = new double[RADIUS_SEGMENTS + 2];

    static {
        for (int i = 0; i <= RADIUS_SEGMENTS + 1; i++) {
            double angle = i * Math.PI * 2.0D / RADIUS_SEGMENTS;
            RADIUS_COS[i] = Math.cos(angle);
            RADIUS_SIN[i] = Math.sin(angle);
        }
    }

    public static ServerHelper getInstance() {
        return Instance.get(ServerHelper.class);
    }

    private boolean isFunTimeRotationMode() {
        return isState() && serverSelect.isSelected("FunTime") && ServerUtil.isFunTime();
    }

    private enum ActionState {
        IDLE, SLOWING_DOWN, WAITING_STOP, SWAP_TO_ITEM, USE_ITEM, SWAP_BACK, SPEEDING_UP
    }

    @NonFinal ActionState actionState = ActionState.IDLE;
    @NonFinal int originalSlot = -1;
    @NonFinal int targetSlotId = -1;
    @NonFinal int sourceSlotId = -1;
    @NonFinal long actionTimer = 0;
    @NonFinal boolean keysOverridden = false;

    SelectSetting serverSelect = new SelectSetting("Server", "Выбор сервера")
            .value("HolyWorld", "FunTime", "ReallyWorld").selected("HolyWorld");

    SelectSetting donationThrowMode = new SelectSetting("Режим донбаффов", "Способ использования дон зелий")
            .value("Колесо выбора", "Бинды").selected("Бинды").visible(() -> serverSelect.isSelected("FunTime"));
    PotionWheelController funTimeWheel = new PotionWheelController(() -> isState() && serverSelect.isSelected("FunTime") && donationThrowMode.isSelected("Колесо выбора"));

    public SelectSetting getServerSelect() {
        return serverSelect;
    }

    public SelectSetting getDonationThrowMode() {
        return donationThrowMode;
    }

    public PotionWheelController getFunTimeWheel() {
        return funTimeWheel;
    }

    BooleanSetting autoLootSetting = new BooleanSetting("Auto Loot", "Steals loot from bots at the event")
            .setValue(true).visible(() -> serverSelect.isSelected("HolyWorld"));
    BooleanSetting autoShulkerSetting = new BooleanSetting("Auto Shulker", "Automatically puts loot into shulker")
            .setValue(true).visible(() -> serverSelect.isSelected("HolyWorld"));
    BooleanSetting autoRepairSetting = new BooleanSetting("Auto Repair", "Auto repairs armor with experience bubble at low durability")
            .setValue(true).visible(() -> serverSelect.isSelected("HolyWorld"));
    BooleanSetting consumablesSetting = new BooleanSetting("Consumables Timer", "Displays the time until the consumable runs out")
            .setValue(true).visible(() -> serverSelect.isSelected("FunTime"));
    BooleanSetting autoPointSetting = new BooleanSetting("Auto Point", "Displays information on the event")
            .setValue(true).visible(() -> serverSelect.isSelected("FunTime") || ServerUtil.isSpookyTime());
    BindSetting trapAndPlastBind = new BindSetting("Trap+Plast", "Place plast upward, then use trap")
            .visible(() -> serverSelect.isSelected("FunTime") || ServerUtil.isSpookyTime());
    transient RotationConfig trapPlastRotation = new RotationConfig(new WindChargeSmoothMode(), true, true);
    @NonFinal transient Angle trapPlastAngle;
    @NonFinal transient boolean trapPlastBusy;
    @NonFinal transient int trapPlastGeneration;
    @NonFinal transient int trapPlastStarted;
    BindSetting autoDebuffBind = new BindSetting("AutoDebuff", "Снотворное, Божья аура и Зелье Ассасина")
            .visible(() -> serverSelect.isSelected("FunTime"));
    BooleanSetting donationPotionsUnderSelf = new BooleanSetting("Кидать под себя донки",
            "Бросает выбранные донатные зелья под игрока")
            .setValue(false).visible(() -> serverSelect.isSelected("FunTime")
                    && donationThrowMode.isSelected("Бинды"));
    @NonFinal transient RotationConfig donationPotionRotation = new RotationConfig(new DonationPotionSmoothMode(), true, true);

    private enum DebuffStage {
        IDLE, SLEEPING, AURA, ASSASSIN
    }
    @NonFinal DebuffStage debuffStage = DebuffStage.IDLE;
    @NonFinal int debuffTicks = 0;
    @NonFinal transient Slot autoShulkerSource;
    @NonFinal transient int autoShulkerHotbar = -1;
    @NonFinal transient ItemStack autoShulkerDisplaced;
    @NonFinal transient long autoShulkerStartedAt;
    @NonFinal Slot pendingDonationPotionSlot;
    @NonFinal Angle pendingDonationPotionAngle;
    @NonFinal boolean pendingDonationPotionScheduled;
    @NonFinal int pendingDonationPotionStartedAt;
    @NonFinal transient Angle donationHoldAngle;
    @NonFinal transient int donationHoldUntil;

    transient Map<BlockPos, BlockState> blockStateMap = new HashMap<>();
    List<ServerEvent> serverEvents = new CopyOnWriteArrayList<>();
    transient List<Structure> structures = new ArrayList<>();
    transient Map<UUID, ClientBossBar> structureBossBars = new HashMap<>();
    @NonFinal transient ClientWorld structureWorld;
    List<KeyBind> keyBindings = new ArrayList<>();
    PointFinder pointFinder = new PointFinder();
    StopWatch itemsWatch = new StopWatch(), shulkerWatch = new StopWatch(), repairWatch = new StopWatch();
    Script script = new Script(), script2 = new Script();
    @NonFinal UUID entityUUID;
    Map<Integer, Item> stacks = new HashMap<>();
    private static final long AUTO_POINT_LIFETIME = 240_000L;
    private static final Pattern GPS_PATTERN = Pattern.compile("/gps\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)");
    private static final Pattern EVENT_DELAY_PATTERN = Pattern.compile(
            "(?iu)(?:(\\d+)\\s*(?:мин(?:ут[аы]?)?|m))?\\s*(?:(\\d+)\\s*(?:сек(?:унд[аы]?)?|с|s))?");
    private static final Pattern SPOOKY_EVENT_SPLIT = Pattern.compile("\\n|(?=\\[\\d+\\]\\s)|(?=Статус:)|(?=Координаты:)");
    private static final Pattern SPOOKY_EVENT_NAME_PATTERN = Pattern.compile("^\\[\\d+\\]\\s*([^:]+):");
    private static final Pattern SPOOKY_COORDS_PATTERN = Pattern.compile("Координаты:\\s*\\[?\\s*(-?\\d+)[\\s,]+(-?\\d+)[\\s,]+(-?\\d+)");
    @NonFinal String pendingSpookyEvent;
    @NonFinal int pendingSpookyOpen;
    @NonFinal long lastEventSoundAt;
    @NonFinal long lastEventDelayRequestAt;
    @NonFinal String lastEventSoundMessage = "";

    public void initialize() {
        keyBindings.add(new KeyBind(Items.FIREWORK_STAR, new BindSetting("Anti Fly", "Anti Fly Key").visible(() -> serverSelect.isSelected("ReallyWorld")), 0));
        keyBindings.add(new KeyBind(Items.FLOWER_BANNER_PATTERN, new BindSetting("Experience Scroll", "Experience Scroll Key").visible(() -> serverSelect.isSelected("ReallyWorld")), 0));
        keyBindings.add(new KeyBind(Items.PRISMARINE_SHARD, new BindSetting("Explosive Trap", "Explosive Trap Key").visible(() -> serverSelect.isSelected("HolyWorld")), 5));
        keyBindings.add(new KeyBind(Items.POPPED_CHORUS_FRUIT, new BindSetting("Default Trap", "Default Trap Key").visible(() -> serverSelect.isSelected("HolyWorld")), 0));
        keyBindings.add(new KeyBind(Items.NETHER_STAR, new BindSetting("Stun", "Stun Key").visible(() -> serverSelect.isSelected("HolyWorld")), 30));
        keyBindings.add(new KeyBind(Items.FIRE_CHARGE, new BindSetting("Explosive Thing", "Explosive Thing Key").visible(() -> serverSelect.isSelected("HolyWorld")), 0));
        keyBindings.add(new KeyBind(Items.SNOWBALL, new BindSetting("SnowBall", "SnowBall Key").visible(() -> serverSelect.isSelected("FunTime") || serverSelect.isSelected("HolyWorld")), 0));
        keyBindings.add(new KeyBind(Items.PHANTOM_MEMBRANE, new BindSetting("Gods Aura", "God's Aura Key").visible(() -> serverSelect.isSelected("FunTime")), 0));
        keyBindings.add(new KeyBind(Items.NETHERITE_SCRAP, new BindSetting("Trap", "Trap Key").visible(() -> serverSelect.isSelected("FunTime")), 0));
        keyBindings.add(new KeyBind(Items.DRIED_KELP, new BindSetting("Plast", "Plast Key").visible(() -> serverSelect.isSelected("FunTime")), 0));
        keyBindings.add(new KeyBind(Items.SUGAR, new BindSetting("Clear Dust", "Clear Dust Key").visible(() -> serverSelect.isSelected("FunTime")), 10));
        keyBindings.add(new KeyBind(Items.FIRE_CHARGE, new BindSetting("Fire Charge", "Fire Charge Key").visible(() -> serverSelect.isSelected("FunTime")), 10));
        keyBindings.add(new KeyBind(Items.ENDER_EYE, new BindSetting("Disorientation", "Disorientation Key").visible(() -> serverSelect.isSelected("FunTime")), 10));
        addFunTimePotionBind("\u0425\u043b\u043e\u043f\u0443\u0448\u043a\u0430");
        addFunTimePotionBind("\u0421\u0432\u044f\u0442\u0430\u044f \u0432\u043e\u0434\u0430");
        addFunTimePotionBind("\u0417\u0435\u043b\u044c\u0435 \u0413\u043d\u0435\u0432\u0430");
        addFunTimePotionBind("\u0417\u0435\u043b\u044c\u0435 \u041f\u0430\u043b\u043b\u0430\u0434\u0438\u043d\u0430");
        addFunTimePotionBind("\u0417\u0435\u043b\u044c\u0435 \u0410\u0441\u0441\u0430\u0441\u0438\u043d\u0430");
        addFunTimePotionBind("\u0417\u0435\u043b\u044c\u0435 \u0420\u0430\u0434\u0438\u0430\u0446\u0438\u0438");
        addFunTimePotionBind("\u0421\u043d\u043e\u0442\u0432\u043e\u0440\u043d\u043e\u0435");

        setup(serverSelect, donationThrowMode);
        funTimeWheel.getWheelBind().visible(() -> serverSelect.isSelected("FunTime") && donationThrowMode.isSelected("Колесо выбора"));
        setup(funTimeWheel.getWheelBind(), funTimeWheel.getSavedLayout());
        keyBindings.forEach(bind -> setup(bind.setting));
        setup(autoLootSetting, consumablesSetting, autoPointSetting, autoShulkerSetting, autoRepairSetting,
                trapAndPlastBind, autoDebuffBind, donationPotionsUnderSelf);
    }

    public ServerHelper() {
        super("ServerHelper", "Server Helper", ModuleCategory.MISC);
        initialize();
    }

    private void addFunTimePotionBind(String potionName) {
        keyBindings.add(new KeyBind(
                Items.SPLASH_POTION,
                new BindSetting(potionName, potionName).visible(() -> serverSelect.isSelected("FunTime") && donationThrowMode.isSelected("Бинды")),
                0,
                potionName
        ));
    }

    @Override
    public void activate() {
        clearStructureBossBars();
        structureWorld = mc.world;
        script2.cleanup();
        stacks.clear();
        structures.clear();
        blockStateMap.clear();
        actionState = ActionState.IDLE;
        keysOverridden = false;
        pendingDonationPotionSlot = null;
        pendingDonationPotionAngle = null;
        pendingDonationPotionScheduled = false;
        donationHoldAngle = null;
    }

    @Override
    public void deactivate() {
        clearStructureBossBars();
        structureWorld = null;
        trapPlastGeneration++;
        trapPlastBusy = false;
        trapPlastAngle = null;
        script.cleanup();
        RotationController.INSTANCE.release(this);
        finishAutoShulker();
        structures.clear();
        blockStateMap.clear();
        resetAutoDebuff();
        pendingDonationPotionSlot = null;
        pendingDonationPotionAngle = null;
        pendingDonationPotionScheduled = false;
        donationHoldAngle = null;
        funTimeWheel.deactivate();
        super.deactivate();
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (serverSelect.isSelected("FunTime") && donationThrowMode.isSelected("Колесо выбора")) {
            funTimeWheel.onKey(e);
        }
        if (mc.currentScreen != null || actionState != ActionState.IDLE) return;
        if (trapPlastBusy) {
            if (isAnyBindDown(e)) {
                PlayerInventoryUtil.notifyUseFail(Items.NETHERITE_SCRAP, "Trap+Plast", "ещё выполняется, дождитесь окончания");
            }
            return;
        }
        if (e.isKeyDown(autoDebuffBind.getKey()) && autoDebuffBind.isVisible()) {
            useAutoDebuff();
            return;
        }
        if (e.isKeyDown(trapAndPlastBind.getKey()) && trapAndPlastBind.isVisible()) {
            useTrapAndPlast();
            return;
        }

        keyBindings.stream()
                .filter(bind -> e.isKeyDown(bind.setting.getKey()) && bind.setting.isVisible() && validDistance(bind.distance))
                .forEach(bind -> {
                    if (bind.donationPotionName != null
                            && !(donationPotionsUnderSelf.isValue() && isDonationPotionUnderSelf(bind))) {
                        if (funTimeWheel.getPotionUseHandler().use(stack -> matchesDonationPotion(bind.donationPotionName, stack))) {
                            return;
                        }
                    }
                    String name = bindDisplayName(bind);
                    Slot slot = findSlot(bind);
                    if (slot == null) {
                        PlayerInventoryUtil.notifyUseFail(bind.item, name, "нет в инвентаре");
                        return;
                    }
                    if (PlayerInventoryUtil.notifyCooldown(slot.getStack(), name)) return;
                    if (donationPotionsUnderSelf.isValue() && isDonationPotionUnderSelf(bind)) {
                        if (pendingDonationPotionSlot != null) {
                            PlayerInventoryUtil.notifyUseFail(slot.getStack(), name, "уже бросается другое зелье");
                            return;
                        }
                        queueDonationPotionUnderSelf(slot);
                    } else {
                        useSlot(slot, bind.donationPotionName != null);
                    }
                });
    }

    private String bindDisplayName(KeyBind bind) {
        return bind.donationPotionName != null ? bind.donationPotionName : bind.setting.getName();
    }

    private boolean isAnyBindDown(KeyEvent e) {
        return (e.isKeyDown(autoDebuffBind.getKey()) && autoDebuffBind.isVisible())
                || (e.isKeyDown(trapAndPlastBind.getKey()) && trapAndPlastBind.isVisible())
                || keyBindings.stream().anyMatch(bind -> e.isKeyDown(bind.setting.getKey()) && bind.setting.isVisible());
    }

    private boolean isDonationPotionUnderSelf(KeyBind bind) {
        return bind.donationPotionName != null
                && !bind.donationPotionName.toLowerCase(java.util.Locale.ROOT).matches(".*(радиац|снотворн).*");
    }

    private void queueDonationPotionUnderSelf(Slot slot) {
        if (pendingDonationPotionSlot != null) return;
        if (ServerUtil.isSpookyTime()) {
            pendingDonationPotionSlot = slot;
            pendingDonationPotionScheduled = true;
            pendingDonationPotionStartedAt = mc.player.age;
            useDonationPotionUnderSelf(slot, null);
            return;
        }
        if (isFunTimeRotationMode()) donationPotionRotation = new RotationConfig(
                new ru.recoin.implement.features.modules.misc.clickaction.FunTimeItemSmoothMode(), true, true);
        else donationPotionRotation = new RotationConfig(new DonationPotionSmoothMode(), true, true);
        pendingDonationPotionSlot = slot;
        pendingDonationPotionAngle = new Angle(RotationController.INSTANCE.getRotation().getYaw(), 90.0F);
        pendingDonationPotionScheduled = false;
        pendingDonationPotionStartedAt = mc.player.age;
        donationHoldAngle = pendingDonationPotionAngle;
        donationHoldUntil = mc.player.age + 6;
        RotationController.INSTANCE.rotateTo(donationHoldAngle, 1, donationPotionRotation,
                TaskPriority.CRITICAL_FOR_USER_PROTECTION, this);
    }

    private void useDonationPotionUnderSelf(Slot slot, Angle requested) {
        boolean funTime = ServerUtil.isFunTime();
        Runnable useAction = () -> {
            if (funTime && !ServerUtil.isFunTime()) {
                clearPendingDonationPotion();
                return;
            }
            Angle angle = requested != null ? requested
                    : new Angle(RotationController.INSTANCE.getRotation().getYaw(), 90.0F);
            Angle previous = RotationController.getForcedInteractAngle();
            RotationController.setForcedInteractAngle(angle);
            try {
                PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND, angle);
            } finally {
                RotationController.setForcedInteractAngle(previous);
                clearPendingDonationPotion();
            }
        };
        if (PlayerInventoryUtil.isBundleBackedSlot(slot)) {
            ScreenWalkInventorySync.bundleUseFromHandRestore(slot, useAction);
        } else {
            ScreenWalkInventorySync.swapUseRestore(slot, useAction);
        }
    }

    private void useAutoDebuff() {
        if (mc.player == null || mc.interactionManager == null) return;
        if (debuffStage != DebuffStage.IDLE) return;

        Slot sleepingPotionSlot = findSleepingPotionSlot();
        Slot auraSlot = findAuraSlot();
        Slot assassinPotionSlot = findAssassinPotionSlot();

        ItemCooldownManager cooldowns = mc.player.getItemCooldownManager();
        boolean hasSleeping = sleepingPotionSlot != null && !cooldowns.isCoolingDown(sleepingPotionSlot.getStack());
        boolean hasAura = auraSlot != null && !cooldowns.isCoolingDown(auraSlot.getStack());
        boolean hasAssassin = assassinPotionSlot != null && !cooldowns.isCoolingDown(assassinPotionSlot.getStack());

        if (!hasSleeping && !hasAura && !hasAssassin) {
            boolean none = sleepingPotionSlot == null && auraSlot == null && assassinPotionSlot == null;
            PlayerInventoryUtil.notifyUseFail(Items.SPLASH_POTION, "AutoDebuff",
                    none ? "нет снотворного, ауры и зелья ассасина в инвентаре" : "все дебаффы в кулдауне");
            return;
        }

        debuffTicks = 0;

        if (hasSleeping) {
            debuffStage = DebuffStage.SLEEPING;
        } else if (hasAura) {
            debuffStage = DebuffStage.AURA;
        } else {
            debuffStage = DebuffStage.ASSASSIN;
        }
        handleAutoDebuffTick();
    }

    private void handleAutoDebuffTick() {
        if (mc.player == null || mc.interactionManager == null) {
            resetAutoDebuff();
            return;
        }
        if (PlayerInventoryComponent.isInventoryActionBusy()) return;

        if (debuffTicks > 0) {
            debuffTicks--;
            return;
        }

        ItemCooldownManager cooldowns = mc.player.getItemCooldownManager();
        int delay = 2;

        switch (debuffStage) {
            case SLEEPING -> {
                Slot slot = findSleepingPotionSlot();
                if (slot != null && !cooldowns.isCoolingDown(slot.getStack())) {
                    useSlotPacketDirect(slot, 90.0F);
                }
                debuffStage = DebuffStage.AURA;
                debuffTicks = delay;
            }
            case AURA -> {
                Slot slot = findAuraSlot();
                if (slot != null && !cooldowns.isCoolingDown(slot.getStack())) {
                    useSlotPacketDirect(slot, null);
                }
                debuffStage = DebuffStage.ASSASSIN;
                debuffTicks = delay;
            }
            case ASSASSIN -> {
                Slot slot = findAssassinPotionSlot();
                if (slot != null && !cooldowns.isCoolingDown(slot.getStack())) {
                    useSlotPacketDirect(slot, 90.0F);
                }
                resetAutoDebuff();
            }
            case IDLE -> {}
        }
    }

    private void resetAutoDebuff() {
        debuffStage = DebuffStage.IDLE;
        debuffTicks = 0;
    }

    private Slot findSleepingPotionSlot() {
        return PlayerInventoryUtil.getSlot(Items.SPLASH_POTION, slot ->
                slot.inventory instanceof net.minecraft.entity.player.PlayerInventory
                        && matchesDonationPotion("\u0421\u043d\u043e\u0442\u0432\u043e\u0440\u043d\u043e\u0435", slot.getStack()));
    }

    private Slot findAuraSlot() {
        return PlayerInventoryUtil.getSlot(Items.PHANTOM_MEMBRANE, slot ->
                slot.inventory instanceof net.minecraft.entity.player.PlayerInventory);
    }

    private Slot findAssassinPotionSlot() {
        return PlayerInventoryUtil.getSlot(Items.SPLASH_POTION, slot ->
                slot.inventory instanceof net.minecraft.entity.player.PlayerInventory
                        && matchesDonationPotion("\u0417\u0435\u043b\u044c\u0435 \u0410\u0441\u0441\u0430\u0441\u0438\u043d\u0430", slot.getStack()));
    }

    private void useSlotPacketDirect(Slot rawSlot, Float pitch) {
        if (rawSlot == null || mc.player == null) return;
        boolean offhand = rawSlot.inventory instanceof net.minecraft.entity.player.PlayerInventory && rawSlot.getIndex() == 40;
        Hand hand = offhand ? Hand.OFF_HAND : Hand.MAIN_HAND;
        Runnable useAction = () -> interactWithPitch(hand, pitch);
        if (offhand) {
            PlayerInventoryComponent.runInventoryAction(useAction);
        } else if (PlayerInventoryUtil.isBundleBackedSlot(rawSlot)) {
            ScreenWalkInventorySync.bundleUseFromHandRestore(rawSlot, useAction);
        } else {
            ScreenWalkInventorySync.swapUseRestore(rawSlot, useAction);
        }
    }

    private void interactWithPitch(Hand hand, Float pitch) {
        if (mc.player == null || mc.interactionManager == null) return;
        float originalYaw = mc.player.getYaw();
        float originalPitch = mc.player.getPitch();
        if (pitch != null) {
            RotationController.setForcedInteractAngle(new Angle(originalYaw, pitch));
            mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                    originalYaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision));
        }
        try {
            PlayerIntersectionUtil.interactItem(hand);
            mc.player.swingHand(hand);
        } finally {
            if (pitch != null) {
                RotationController.setForcedInteractAngle(null);
                mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                        originalYaw, originalPitch, mc.player.isOnGround(), mc.player.horizontalCollision));
            }
        }
    }

    private void useTrapAndPlast() {
        if (mc.player == null) return;
        if (!script.isFinished() || trapPlastBusy) {
            PlayerInventoryUtil.notifyUseFail(Items.NETHERITE_SCRAP, "Trap+Plast", "ещё выполняется предыдущее действие");
            return;
        }

        Slot trapSlot = PlayerInventoryUtil.getSlot(Items.NETHERITE_SCRAP);
        Slot plastSlot = findFunTimePlastSlot();
        if (trapSlot == null) {
            PlayerInventoryUtil.notifyUseFail(Items.NETHERITE_SCRAP, "Trap", "нет в инвентаре");
            return;
        }
        if (plastSlot == null) {
            PlayerInventoryUtil.notifyUseFail(Items.DRIED_KELP, "Plast", "нет в инвентаре");
            return;
        }
        if (PlayerInventoryUtil.notifyCooldown(trapSlot.getStack(), "Trap")) return;
        if (PlayerInventoryUtil.notifyCooldown(plastSlot.getStack(), "Plast")) return;

        startTrapAndPlast(trapSlot, plastSlot);
    }

    private void startTrapAndPlast(Slot trapSlot, Slot plastSlot) {
        var player = mc.player;
        Angle trapAngle = AngleUtil.cameraAngle();
        float t = player.age + mc.getRenderTickCounter().getTickProgress(false);
        float noise = (float) (Math.sin(t * 0.31F) * 6.600001001477404D
                + Math.sin(t * 0.73F + 1.1F) * 0.3000001491338646D);
        Angle plastAngle = ServerUtil.isSpookyTime() ? new Angle(trapAngle.getYaw(), -90.0F)
                : new Angle(trapAngle.getYaw() + noise, MathHelper.clamp(-90.0F + noise / 2.0F, -90.0F, 90.0F));
        int generation = ++trapPlastGeneration;
        trapPlastBusy = true;
        trapPlastStarted = player.age;
        Runnable place = () -> ScreenWalkInventorySync.swapUseRestore(plastSlot, () -> {
            if (!isState() || mc.player != player || generation != trapPlastGeneration) return;
            interactTrapPlast(plastAngle);
            ScreenWalkInventorySync.whenIdle(() -> {
                if (!isState() || mc.player != player || generation != trapPlastGeneration) return;
                ScreenWalkInventorySync.swapUseRestore(trapSlot, () -> {
                    if (!isState() || mc.player != player || generation != trapPlastGeneration) return;
                    interactTrapPlast(trapAngle);
                    ScreenWalkInventorySync.whenIdle(() -> {
                        if (generation == trapPlastGeneration) trapPlastBusy = false;
                    });
                });
            });
        });
        if (ServerUtil.isSpookyTime()) {
            place.run();
        } else {
            trapPlastAngle = plastAngle;
            script.cleanup().addTickStep(0, place::run, () ->
                    Math.abs(MathHelper.wrapDegrees(RotationController.INSTANCE.getRotation().getYaw() - plastAngle.getYaw())) <= 2.0F
                            && Math.abs(RotationController.INSTANCE.getRotation().getPitch() - plastAngle.getPitch()) <= 2.0F);
        }
    }

    private void interactTrapPlast(Angle angle) {
        trapPlastAngle = null;
        RotationController.setForcedInteractAngle(angle);
        try {
            PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND, angle);
        } finally {
            RotationController.setForcedInteractAngle(null);
        }
    }

    private void useSlot(Slot slot, boolean potion) {
        Runnable useAction = potion ? PotionUseHandler::throwAtCurrentAim
                : () -> PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND, AngleUtil.cameraAngle());
        if (PlayerInventoryUtil.isBundleBackedSlot(slot)) {
            ScreenWalkInventorySync.bundleUseFromHandRestore(slot, useAction);
        } else {
            ScreenWalkInventorySync.swapUseRestore(slot, useAction);
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (trapPlastBusy && mc.player.age - trapPlastStarted > 60) {
            trapPlastGeneration++;
            trapPlastBusy = false;
            trapPlastAngle = null;
            script.cleanup();
            RotationController.INSTANCE.release(this);
        }
        if (trapPlastAngle != null) {
            RotationController.INSTANCE.rotateTo(trapPlastAngle, 2,
                    trapPlastRotation,
                    TaskPriority.CRITICAL_FOR_USER_PROTECTION, this);
        }
        if (pendingDonationPotionSlot != null && mc.player.age - pendingDonationPotionStartedAt > 40) {
            if (!pendingDonationPotionScheduled) {
                PlayerInventoryUtil.notifyUseFail(pendingDonationPotionSlot.getStack(), null, "не удалось повернуться для броска под себя");
            }
            clearPendingDonationPotion();
        }
        if (donationHoldAngle != null) {
            if (mc.player.age >= donationHoldUntil && pendingDonationPotionSlot == null) {
                donationHoldAngle = null;
            } else {
                RotationController.INSTANCE.rotateTo(donationHoldAngle, 1, donationPotionRotation,
                        TaskPriority.CRITICAL_FOR_USER_PROTECTION, this);
            }
        }
        if (pendingDonationPotionSlot != null && pendingDonationPotionAngle != null) {
            if (e.getType() == EventType.POST && !pendingDonationPotionScheduled
                    && !PlayerInventoryComponent.isInventoryActionBusy()) {
                float pitchError = Math.abs(RotationController.INSTANCE.getRotation().getPitch()
                        - pendingDonationPotionAngle.getPitch());
                Angle sent = RotationController.INSTANCE.getServerAngle();
                float sentPitchError = Math.abs(sent.getPitch()
                        - pendingDonationPotionAngle.getPitch());
                if (pitchError <= 1.0F && sentPitchError <= 1.0F) {
                    boolean funTime = ServerUtil.isFunTime();
                    if (funTime && Math.abs(MathHelper.wrapDegrees(sent.getYaw() - pendingDonationPotionAngle.getYaw())) > 1.0F) return;
                    pendingDonationPotionScheduled = true;
                    Slot slot = pendingDonationPotionSlot;
                    Angle angle = funTime ? new Angle(sent.getYaw(), sent.getPitch()) : pendingDonationPotionAngle;
                    useDonationPotionUnderSelf(slot, angle);
                }
            }
        }

        if (e.getType() != EventType.PRE) return;
        if (autoShulkerSource != null) {
            if (mc.player == null || autoShulkerSource.inventory != mc.player.getInventory()
                    || System.currentTimeMillis() - autoShulkerStartedAt > 3000L) {
                finishAutoShulker();
            } else {
                PlayerInventoryComponent.lockInventoryActions(2);
            }
        }
        processPendingStructureDetections();

        if (keysOverridden) {
            mc.options.forwardKey.setPressed(false);
            mc.options.backKey.setPressed(false);
            mc.options.leftKey.setPressed(false);
            mc.options.rightKey.setPressed(false);
        }

        if (actionState != ActionState.IDLE) {
            handleSmartSwap();
            return;
        }

        if (pendingDonationPotionSlot != null) {
            return;
        }

        if (debuffStage != DebuffStage.IDLE) {
            handleAutoDebuffTick();
        }

        handleAutoRepair();
        handleAutoShulker();
        handleAutoLoot();

        script.cleanupIfFinished().update();
        structures.removeIf(cons -> cons.time - System.currentTimeMillis() <= 0);
        cleanupExpiredAutoPoints();
    }

    private void clearPendingDonationPotion() {
        pendingDonationPotionSlot = null;
        pendingDonationPotionAngle = null;
        pendingDonationPotionScheduled = false;
    }

    private void handleSmartSwap() {
        long elapsed = System.currentTimeMillis() - actionTimer;
        switch (actionState) {
            case IDLE -> {
            }
            case SLOWING_DOWN -> {
                if (elapsed > 50) actionState = ActionState.WAITING_STOP;
            }
            case WAITING_STOP -> {
                if (mc.player.getVelocity().horizontalLength() < 0.1 || elapsed > 150) {
                    actionState = ActionState.SWAP_TO_ITEM;
                    actionTimer = System.currentTimeMillis();
                }
            }
            case SWAP_TO_ITEM -> {
                if (elapsed > 1) {
                    performItemSwap(targetSlotId);
                    actionState = ActionState.USE_ITEM;
                    actionTimer = System.currentTimeMillis();
                }
            }
            case USE_ITEM -> {
                if (elapsed > 2) {
                    PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND, RotationController.INSTANCE.getRotation());
                    mc.player.swingHand(Hand.MAIN_HAND);
                    actionState = ActionState.SWAP_BACK;
                    actionTimer = System.currentTimeMillis();
                }
            }
            case SWAP_BACK -> {
                if (elapsed > 1) {
                    restoreOriginalSlot();
                    actionState = ActionState.SPEEDING_UP;
                    actionTimer = System.currentTimeMillis();
                }
            }
            case SPEEDING_UP -> {
                if (elapsed > 50) {
                    actionState = ActionState.IDLE;
                    keysOverridden = false;

                    updateKey(mc.options.forwardKey);
                    updateKey(mc.options.backKey);
                    updateKey(mc.options.leftKey);
                    updateKey(mc.options.rightKey);
                }
            }
        }
    }
    private void updateKey(net.minecraft.client.option.KeyBinding keyBinding) {
        if (keyBinding == null) return;

        net.minecraft.client.util.InputUtil.Key key = net.minecraft.client.util.InputUtil.fromTranslationKey(keyBinding.getBoundKeyTranslationKey());
        int keyCode = key.getCode();

        long window = mc.getWindow().getHandle();
        boolean isPressed = org.lwjgl.glfw.GLFW.glfwGetKey(window, keyCode) == org.lwjgl.glfw.GLFW.GLFW_PRESS;

        keyBinding.setPressed(isPressed);
    }

    private void performItemSwap(int slotId) {
        if (slotId >= 36 && slotId <= 44) {
            int hotbarSlot = slotId - 36;
            mc.player.getInventory().setSelectedSlot(hotbarSlot);
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(hotbarSlot));
        } else {
            PlayerInventoryUtil.clickSlot(slotId, mc.player.getInventory().getSelectedSlot(), SlotActionType.SWAP, false);
        }
    }

    private void restoreOriginalSlot() {
        if (sourceSlotId < 36 || sourceSlotId > 44) {
            PlayerInventoryUtil.clickSlot(sourceSlotId, mc.player.getInventory().getSelectedSlot(), SlotActionType.SWAP, false);
        }
        if (mc.player.getInventory().getSelectedSlot() != originalSlot) {
            mc.player.getInventory().setSelectedSlot(originalSlot);
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(originalSlot));
        }
    }

    private void handleAutoRepair() {
        if (autoRepairSetting.isValue() && autoRepairSetting.isVisible() && StreamSupport.stream(ru.recoin.common.util.entity.EntityCompat.getArmorItems(mc.player).spliterator(), false).anyMatch(stack -> {
            if ((double) stack.getDamage() / stack.getMaxDamage() < 0.94) return false;
            RegistryEntry<Enchantment> mendingEntry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.MENDING.getValue()).orElse(null);
            return mendingEntry != null && EnchantmentHelper.getLevel(mendingEntry, stack) > 0;
        })) PlayerInventoryUtil.slots().filter(slot -> {
            ItemStack stack = slot.getStack();
            NbtComponent component = stack.get(DataComponentTypes.CUSTOM_DATA);
            return !mc.player.getItemCooldownManager().isCoolingDown(stack) && stack.getItem().equals(Items.EXPERIENCE_BOTTLE)
                    && component != null && component.toString().contains("\"text\":\" - при нажатие ПКМ, полностью ремонтирует\"") && repairWatch.every(5000);
        }).findFirst().ifPresent(slot -> ScreenWalkInventorySync.swapUseRestore(slot,
                () -> PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND)));
    }

    private void handleAutoShulker() {
        if (autoShulkerSource != null || PlayerInventoryComponent.isInventoryActionBusy()
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;
        if (!PlayerInventoryUtil.isServerScreen() && !stacks.isEmpty() && script2.isFinished() && shulkerWatch.finished(300)) {
            PlayerInventoryUtil.slots().filter(s -> s.getStack().get(DataComponentTypes.CONTAINER) != null)
                    .max(Comparator.comparingDouble(s -> s.getStack().getOrDefault(DataComponentTypes.CONTAINER, null).stacks.stream().filter(item -> !item.isEmpty()).toList().size()))
                    .ifPresent(shulker -> {
                        autoShulkerSource = shulker;
                        autoShulkerHotbar = mc.player.getInventory().getSelectedSlot();
                        autoShulkerDisplaced = mc.player.getMainHandStack().copy();
                        autoShulkerStartedAt = System.currentTimeMillis();
                        PlayerInventoryComponent.lockInventoryActions(2);
                        runAutoShulkerInventoryAction(() ->
                                PlayerInventoryUtil.swap(shulker, autoShulkerHotbar, false));
                        PlayerInventoryUtil.closeScreen(false);
                        PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND);
                        script2.cleanup().addTickStep(0, () -> {
                            List<Integer> integers = new ArrayList<>();
                            PlayerInventoryUtil.slots().forEach(slot -> stacks.entrySet().stream().filter(entry -> slot.inventory.equals(mc.player.inventory) && entry.getValue().equals(slot.getStack().getItem()) && entry.getKey() == slot.id).forEach(entry -> {
                                PlayerInventoryUtil.clickSlot(slot, 0, SlotActionType.QUICK_MOVE, false);
                                integers.add(slot.id);
                            }));
                            integers.forEach(stacks::remove);
                            PlayerInventoryUtil.closeScreen(false);
                            finishAutoShulker();
                            PlayerInventoryUtil.closeScreen(false);
                            shulkerWatch.reset();
                        });
                    });
        }
    }

    private void finishAutoShulker() {
        if (autoShulkerSource == null) return;
        if (mc.player != null && autoShulkerSource.inventory == mc.player.getInventory()) {
            Slot source = PlayerInventoryUtil.resolveSlot(autoShulkerSource);
            if (source != null && autoShulkerHotbar >= 0 && autoShulkerDisplaced != null
                    && PlayerInventoryUtil.matchesSwapStack(source.getStack(), autoShulkerDisplaced)
                    && mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                runAutoShulkerInventoryAction(() ->
                        PlayerInventoryUtil.swap(source, autoShulkerHotbar, false));
            }
            PlayerInventoryComponent.unlockInventoryActions();
        }
        autoShulkerSource = null;
        autoShulkerHotbar = -1;
        autoShulkerDisplaced = null;
        script2.cleanup();
    }

    private void runAutoShulkerInventoryAction(Runnable action) {
        var screenWalk = ru.recoin.implement.features.modules.movement.ScreenWalk.getInstance();
        if (screenWalk == null) {
            action.run();
            return;
        }
        try {
            screenWalk.runExternalInventorySwap(action);
        } finally {
            screenWalk.finishExternalInventorySwap();
        }
    }

    private void handleAutoLoot() {
        if (autoLootSetting.isValue() && autoLootSetting.isVisible()) {
            PlayerIntersectionUtil.streamEntities().filter(MerchantEntity.class::isInstance).map(MerchantEntity.class::cast)
                    .filter(m -> m.hasStackEquipped(EquipmentSlot.MAINHAND) || m.hasStackEquipped(EquipmentSlot.OFFHAND)).findFirst().ifPresent(merchant -> {
                        Vec3d attackVector = pointFinder.computeVector(merchant, 6, RotationController.INSTANCE.getRotation(), new LinearSmoothMode().randomValue(), true).getLeft();
                        Angle angle = AngleUtil.calculateAngle(attackVector);

                        itemsWatch.reset();
                        entityUUID = merchant.getUuid();
                        if (mc.player.getEyePos().distanceTo(merchant.getBoundingBox().getCenter()) <= 6) {
                            mc.player.networkHandler.sendPacket(PlayerInteractEntityC2SPacket.interactAt(merchant, false, Hand.MAIN_HAND, merchant.getBoundingBox().getCenter()));
                            mc.player.networkHandler.sendPacket(PlayerInteractEntityC2SPacket.interact(merchant, false, Hand.MAIN_HAND));
                            RotationController.INSTANCE.rotateTo(angle, RotationConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_3, this);
                        }
                    });
        }
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        Packet<?> packet = e.getPacket();
        mc.execute(() -> handlePacket(packet));
    }

    private void handlePacket(Packet<?> packet) {
        if (!PlayerIntersectionUtil.nullCheck()) switch (packet) {
            case ItemPickupAnimationS2CPacket item when autoShulkerSetting.isValue() && autoShulkerSetting.isVisible() && item.getCollectorEntityId() == mc.player.getId() && mc.world.getEntityById(item.getEntityId()) instanceof ItemEntity entity -> {
                ItemStack stack = entity.getStack();
                if (stack.get(DataComponentTypes.CONTAINER) == null) {
                    stacks.put(-MathUtil.getRandom(1, 999999999), stack.getItem());
                    shulkerWatch.reset();
                }
            }
            case ScreenHandlerSlotUpdateS2CPacket slot -> {
                if (slot.getSyncId() == 0) {
                    Item item = slot.getStack().getItem();
                    stacks.entrySet().stream().filter(entry -> entry.getKey() < 0 && entry.getValue().equals(item)).findFirst().ifPresent(entry -> {
                        stacks.put(slot.getSlot() + 18, item);
                        stacks.remove(entry.getKey());
                    });
                }
            }
            case ChunkDeltaUpdateS2CPacket chunkDelta when consumablesSetting.isValue() -> {
                chunkDelta.visitUpdates(this::queueStructureUpdate);
            }
            case BlockUpdateS2CPacket block when consumablesSetting.isValue() ->
                    queueStructureUpdate(block.getPos(), block.getState());
            case GameMessageS2CPacket gameMessage when autoPointSetting.isValue() && autoPointSetting.isVisible() -> {
                Text content = gameMessage.content();
                String contentString = content.toString();
                String message = content.getString();
                playEventAnnouncementSound(message);
                updateEventDelayFromMessage(message);
                if (handleSpookyEventList(message)) return;
                String name = extractAutoPointName(message);
                if (name != null) {
                    String lvl = extractAutoPointLine(message, "Уровень лута: ");
                    String owner = extractAutoPointLine(message, "Призван игроком: ");
                    Vec3d center = extractGpsCenter(contentString);
                    if (center == null) {
                        center = extractGpsCenter(message);
                    }
                    if (center != null) {
                        switch (name) {
                            case "Мистический сундук" -> addEvent(name, lvl, owner, center, "overworld", 300, 0);
                            case "Вулкан" -> addEvent(name, lvl, owner, center, "overworld", 300, 120);
                            case "Метеоритный дождь", "Маяк убийца", "Мистический Алтарь" ->
                                    addEvent(name, lvl, owner, center, "overworld", 360, 0);
                            case "Загадочный маяк" -> addEvent(name, lvl, owner, center, "overworld", 60, 180);
                            case "Гейзер" -> addEvent(name, lvl, owner, center, "overworld", 60, 180);
                            default -> addEvent(name, lvl, owner, center, "overworld", 300, 0);
                        }
                    } else {
                        switch (name) {
                            case "Сундук смерти" ->
                                    addEvent(name, lvl, owner, BlockPos.ofFloored(-155, 64, 205).toCenterPos(), "lobby", 300, 0);
                            case "Адская резня" ->
                                    addEvent(name, lvl, owner, BlockPos.ofFloored(48, 87, 73).toCenterPos(), "lobby", 180, 120);
                        }
                    }
                }
            }
            case GameMessageS2CPacket gameMessage -> {
                String message = gameMessage.content().getString();
                if (message.contains("▶ Повторно активировать Пузырь опыта возможно через")) {
                    String subString = StringUtils.substringBetween(message, "через ", " секунд");
                    if (subString != null && subString.trim().matches("\\d+")) {
                        int duration = Integer.parseInt(subString.trim()) * 20;
                        ItemCooldownManager manager = mc.player.getItemCooldownManager();
                        manager.set(Items.EXPERIENCE_BOTTLE.getDefaultStack(), duration);
                        CoolDowns.getInstance().packet(new PacketEvent(new CooldownUpdateS2CPacket(manager.getGroup(Items.EXPERIENCE_BOTTLE.getDefaultStack()), duration), PacketEvent.Type.RECEIVE));
                    }
                }
            }
            case OpenScreenS2CPacket openScreen when openScreen.getName().getString().contains("Рюкзак") && !stacks.isEmpty() ->
                    script.cleanup().addTickStep(0, script2::update);
            default -> {
            }
        }
    }

    private String extractAutoPointName(String message) {
        String name = StringUtils.substringBetween(message, "|||   [", "]   ");
        if (name != null && !name.isBlank()) {
            return name.trim();
        }

        for (String known : List.of(
                "Мистический сундук",
                "Вулкан",
                "Метеоритный дождь",
                "Маяк убийца",
                "Мистический Алтарь",
                "Загадочный маяк",
                "Гейзер",
                "Сундук смерти",
                "Адская резня",
                "Горящий череп"
        )) {
            if (message.contains(known)) {
                return known;
            }
        }
        return null;
    }

    private boolean handleSpookyEventList(String message) {
        String text = Formatting.strip(message);
        if (text == null || text.isEmpty()) return false;
        boolean handled = false;
        for (String part : SPOOKY_EVENT_SPLIT.split(text.replace(' ', ' '))) {
            String line = part.replace("║", "").replace("|", "").replace("»", "").trim();
            if (line.isEmpty()) continue;
            Matcher name = SPOOKY_EVENT_NAME_PATTERN.matcher(line);
            if (name.find()) {
                String value = name.group(1).trim();
                pendingSpookyEvent = value.startsWith("До ") ? null : value;
                pendingSpookyOpen = 0;
                handled |= pendingSpookyEvent != null;
                continue;
            }
            if (pendingSpookyEvent == null) continue;
            if (line.startsWith("Статус")) {
                pendingSpookyOpen = parseEventDelaySeconds(line.toLowerCase(Locale.ROOT));
                handled = true;
                continue;
            }
            Matcher coords = SPOOKY_COORDS_PATTERN.matcher(line);
            if (coords.find()) {
                Vec3d center = BlockPos.ofFloored(Integer.parseInt(coords.group(1)), Integer.parseInt(coords.group(2)),
                        Integer.parseInt(coords.group(3))).toCenterPos();
                addEvent(pendingSpookyEvent, null, null, center, "overworld", pendingSpookyOpen, 300);
                pendingSpookyEvent = null;
                handled = true;
            }
        }
        return handled;
    }

    private void playEventAnnouncementSound(String message) {
        if (message == null || !serverSelect.isSelected("FunTime")) return;
        String normalized = Formatting.strip(message);
        if (normalized == null) return;
        normalized = normalized.replace('\u00A0', ' ').toLowerCase(Locale.ROOT);
        if (!normalized.contains("появится") || !normalized.matches("(?s).*\\b3\\s*минут.*")) return;

        long now = System.currentTimeMillis();
        if (normalized.equals(lastEventSoundMessage) && now - lastEventSoundAt < 5000L) return;
        lastEventSoundMessage = normalized;
        lastEventSoundAt = now;
        SoundManager.playSound(SoundManager.EVENT);
    }

    private void updateEventDelayFromMessage(String message) {
        if (message == null || serverEvents.isEmpty()) return;
        String lower = message.toLowerCase(Locale.ROOT);
        if (!(lower.contains("до открытия") || lower.contains("до извержения")
                || lower.contains("до появления") || lower.contains("event delay"))) {
            return;
        }

        int seconds = parseEventDelaySeconds(lower);
        if (seconds <= 0) return;
        String eventName = extractAutoPointName(message);
        long now = System.currentTimeMillis();
        for (int i = 0; i < serverEvents.size(); i++) {
            ServerEvent event = serverEvents.get(i);
            if (eventName != null && !event.name.equalsIgnoreCase(eventName)) continue;
            long activeDuration = Math.max(0L, event.timeEnd - event.timeOpen);
            long openAt = now + seconds * 1000L;
            serverEvents.set(i, new ServerEvent(event.name, event.lvl, event.owner, event.vec, event.world,
                    event.anarchy, openAt, openAt + activeDuration, event.createdAt));
            if (eventName != null) break;
        }
    }

    private int parseEventDelaySeconds(String message) {
        Matcher matcher = EVENT_DELAY_PATTERN.matcher(message);
        while (matcher.find()) {
            if (matcher.group(1) == null && matcher.group(2) == null) continue;
            int minutes = matcher.group(1) == null ? 0 : Integer.parseInt(matcher.group(1));
            int seconds = matcher.group(2) == null ? 0 : Integer.parseInt(matcher.group(2));
            int total = minutes * 60 + seconds;
            if (total > 0) return total;
        }
        return 0;
    }

    private void requestEventDelay() {
        long now = System.currentTimeMillis();
        if (mc.player == null || now - lastEventDelayRequestAt < 2000L) return;
        lastEventDelayRequestAt = now;
        mc.player.networkHandler.sendChatCommand("event delay");
    }

    private String extractAutoPointLine(String message, String label) {
        int start = message.indexOf(label);
        if (start < 0) {
            return null;
        }
        start += label.length();
        int end = message.indexOf('\n', start);
        String value = (end >= 0 ? message.substring(start, end) : message.substring(start))
                .replace("║", "")
                .trim();
        return value.isEmpty() ? null : value;
    }

    private Vec3d extractGpsCenter(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        Matcher matcher = GPS_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        try {
            int x = Integer.parseInt(matcher.group(1));
            int y = Integer.parseInt(matcher.group(2));
            int z = Integer.parseInt(matcher.group(3));
            return BlockPos.ofFloored(x, y, z).toCenterPos();
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    @EventHandler
    public void onSetScreen(SetScreenEvent e) {
        if (e.getScreen() instanceof GenericContainerScreen screen && screen.getTitle().getString().contains("Рюкзак") && !script2.isFinished()) {
            e.setScreen(null);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        MatrixStack matrix = e.getStack();
        keyBindings.stream().filter(bind -> {
            if (!PlayerIntersectionUtil.isKey(bind.setting)) return false;
            Slot slot = findSlot(bind);
            return slot != null && !PlayerInventoryUtil.isCoolingDown(slot.getStack());
        }).forEach(bind -> {
            BlockPos playerPos = mc.player.getBlockPos();
            Vec3d smooth = MathUtil.interpolate(Vec3d.of(BlockPos.ofFloored(mc.player.lastX, mc.player.lastY, mc.player.lastZ)), Vec3d.of(playerPos)).subtract(Vec3d.of(playerPos));
            switch (bind.setting.getName()) {
                case "Trap", "Default Trap" -> drawItemCube(playerPos, smooth, 1.99F, ColorUtil.getClientColor());
                case "Disorientation", "Clear Dust" ->
                        drawItemRadius(matrix, bind.distance, ColorUtil.LIGHT_RED);
                case "Explosive Thing" -> drawItemRadius(matrix, 5, ColorUtil.getClientColor());
                case "Plast" -> {
                    float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
                    if (Math.abs(mc.player.getPitch()) > 60) {
                        BlockPos blockPos = playerPos.up().offset(mc.player.getFacing(), 3);
                        Vec3d pos1 = Vec3d.of(blockPos.east(3).south(3).down()).add(smooth);
                        Vec3d pos2 = Vec3d.of(blockPos.west(2).north(2).up()).add(smooth);
                        Render3DUtil.drawBox(new Box(pos1, pos2), ColorUtil.getClientColor(), 3, true, true, true);
                    } else if (yaw <= -157.5F || yaw >= 157.5F) {
                        BlockPos blockPos = playerPos.north(3).up();
                        Vec3d pos1 = Vec3d.of(blockPos.down(2).east(3)).add(smooth);
                        Vec3d pos2 = Vec3d.of(blockPos.up(3).west(2).south(2)).add(smooth);
                        Render3DUtil.drawBox(new Box(pos1, pos2), ColorUtil.getClientColor(), 3, true, true, true);
                    } else if (yaw <= -112.5F) {
                        drawSidePlast(playerPos.east(5).south().down(), smooth, ColorUtil.getClientColor(), -1, true);
                    } else if (yaw <= -67.5F) {
                        BlockPos blockPos = playerPos.east(2).up();
                        Vec3d pos1 = Vec3d.of(blockPos.down(2).south(3)).add(smooth);
                        Vec3d pos2 = Vec3d.of(blockPos.up(3).north(2).east(2)).add(smooth);
                        Render3DUtil.drawBox(new Box(pos1, pos2), ColorUtil.getClientColor(), 3, true, true, true);
                    } else if (yaw <= -22.5F) {
                        drawSidePlast(playerPos.east(5).down(), smooth, ColorUtil.getClientColor(), 1, false);
                    } else if (yaw >= -22.5 && yaw <= 22.5) {
                        BlockPos blockPos = playerPos.south(2).up();
                        Vec3d pos1 = Vec3d.of(blockPos.down(2).east(3)).add(smooth);
                        Vec3d pos2 = Vec3d.of(blockPos.up(3).west(2).south(2)).add(smooth);
                        Render3DUtil.drawBox(new Box(pos1, pos2), ColorUtil.getClientColor(), 3, true, true, true);
                    } else if (yaw <= 67.5F) {
                        drawSidePlast(playerPos.west(4).down(), smooth, ColorUtil.getClientColor(), 1, true);
                    } else if (yaw <= 112.5F) {
                        BlockPos blockPos = playerPos.west(3).up();
                        Vec3d pos1 = Vec3d.of(blockPos.down(2).south(3)).add(smooth);
                        Vec3d pos2 = Vec3d.of(blockPos.up(3).north(2).east(2)).add(smooth);
                        Render3DUtil.drawBox(new Box(pos1, pos2), ColorUtil.getClientColor(), 3, true, true, true);
                    } else if (yaw <= 157.5F) {
                        drawSidePlast(playerPos.west(4).south().down(), smooth, ColorUtil.getClientColor(), -1, false);
                    }
                }
                case "Explosive Trap" -> drawItemCube(playerPos, smooth, 3.99F, ColorUtil.LIGHT_RED);
                case "Stun" -> drawItemCube(playerPos, smooth, 15.01F, ColorUtil.LIGHT_RED);
                case "SnowBall" ->
                        ProjectilePrediction.getInstance().drawPredictionInHand(matrix, List.of(Items.SNOWBALL.getDefaultStack()), AngleUtil.cameraAngle());
            }
        });
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        DrawContext context = e.getDrawContext();
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        EntityESP tagBatch = EntityESP.getInstance();
        long now = System.currentTimeMillis();

        tagBatch.beginTagBatch(context);
        try {
            structures.forEach(cons -> {
                String seconds = formatStructureSeconds(cons.time, now);
                ClientBossBar bar = structureBossBars.get(cons.id);
                if (bar != null) {
                    String title = cons.name + " — " + seconds + " с";
                    if (!bar.getName().getString().equals(title)) bar.setName(Text.literal(title));
                }
                Vec3d displayPos = cons.vec;
                Vec3d vec3d = ProjectionUtil.worldSpaceToScreenSpace(displayPos);

                String text = seconds + "с";
                FontRenderer font = Fonts.getSize(14);
                float width = font.getStringWidth(text);
                float posX = (float) (vec3d.x - (width - 12) / 2);
                float posY = (float) vec3d.y - 3;
                float padding = 2;

                if (ProjectionUtil.canSee(displayPos) && cons.anarchy == ServerUtil.getAnarchy() && ServerUtil.getWorldType().equals(cons.world)) {
                    tagBatch.reserveTagArea(matrix, posX - 14, posY - 2.5F, width + 14 + padding, 10.5F);
                    blur.render(ShapeProperties.create(matrix, posX - padding, posY - padding, width + padding * 2, 10)
                            .round(1.5F).color(ColorUtil.HALF_BLACK).build());
                    font.drawString(matrix, text, posX, posY + 1, ColorUtil.getText());

                    Render2DUtil.defaultDrawStack(context, cons.item.getDefaultStack(), posX - 14, posY - 2.5F, true, false, 0.5F);
                }
            });
        } finally {
            tagBatch.endTagBatch();
        }
    }

    private void drawItemCube(BlockPos playerPos, Vec3d smooth, float size, int color) {
        Box box = new Box(playerPos.up()).offset(smooth).expand(size);
        boolean inBox = mc.world.getPlayers().stream().map(player -> SimulatedPlayer.simulateOtherPlayer(player, 2))
                .anyMatch(simulated -> simulated.player != mc.player && box.intersects(simulated.boundingBox) && !FriendUtils.isFriend(simulated.player));
        Render3DUtil.drawBox(box, inBox ? ColorUtil.getFriendColor() : color, 3, true, true, true);
    }

    private void drawItemRadius(MatrixStack matrix, float distance, int clr) {
        float playerHalfWidth = mc.player.getWidth() / 2;
        int color = validDistance(distance) ? ColorUtil.getFriendColor() : clr;
        Vec3d pos = MathUtil.interpolate(mc.player).add(playerHalfWidth, 0.02, playerHalfWidth);
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        int topColor = ColorUtil.multAlpha(color, 0.2F);
        int bottomColor = ColorUtil.multAlpha(color, 0);
        for (int i = 0; i <= RADIUS_SEGMENTS; i++) {
            double cx = RADIUS_COS[i] * distance;
            double cz = RADIUS_SIN[i] * distance;
            double nx = RADIUS_COS[i + 1] * distance;
            double nz = RADIUS_SIN[i + 1] * distance;
            Vec3d base = pos.add(cx, 0.0D, cz);
            Render3DUtil.vertexLine(matrix, buffer, base, pos.add(cx, 2.0D, cz), topColor, bottomColor);
            Render3DUtil.drawLine(base, pos.add(nx, 0.0D, nz), color, 2, true);
        }
        for (int i = 0; i <= RADIUS_SEGMENTS; i++) {
            double cx = RADIUS_COS[i] * distance;
            double cz = RADIUS_SIN[i] * distance;
            Render3DUtil.vertexLine(matrix, buffer, pos.add(cx, 0.0D, cz), pos.add(cx, -2.0D, cz), topColor, bottomColor);
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.disableBlend();
    }

    private void draw(MatrixStack matrix, FontRenderer font, List<String> list, Vec3d vec3d) {
        float offsetY = 0;
        for (int i = 0; i < list.size(); i++) {
            String string = list.get(i);
            float width = font.getStringWidth(string);
            float posX = (float) (vec3d.x - width / 2);

            blur.render(ShapeProperties.create(matrix, posX - 2, vec3d.y - 2 + offsetY, width + 2 * 2, 10)
                    .softness(3).round(getRound(font, list, i, width)).color(ColorUtil.HALF_BLACK).build());
            font.drawString(matrix, string, posX, vec3d.y + 1 + offsetY, ColorUtil.getText());

            offsetY += 10;
        }
    }

    public void drawSidePlast(BlockPos blockPos, Vec3d smooth, int color, int i, boolean ff) {
        Vec3d vec3d = Vec3d.of(blockPos).add(smooth);
        float width = 2;
        int quadColor = ColorUtil.multAlpha(color, 0.15F);
        drawHorizontalLines(vec3d, color, width, i, ff);
        drawVerticalLines(vec3d, color, width, i, ff);
        drawHorizontalQuads(vec3d, quadColor, i, ff);
        drawVerticalQuads(vec3d, quadColor, i, ff);
    }

    private void drawHorizontalLines(Vec3d vec3d, int color, float width, int i, boolean ff) {
        float x = ff ? i : -i;
        Render3DUtil.drawLine(vec3d, vec3d = vec3d.add(x, 0, 0), color, width, true);
        for (int f = 0; f < 4; f++) {
            Render3DUtil.drawLine(vec3d, vec3d = vec3d.add(0, 0, i), color, width, true);
            Render3DUtil.drawLine(vec3d, vec3d = vec3d.add(x, 0, 0), color, width, true);
        }
        Render3DUtil.drawLine(vec3d, vec3d = vec3d.add(0, 0, i), color, width, true);
        Render3DUtil.drawLine(vec3d, vec3d = vec3d.add(x * -2, 0, 0), color, width, true);
        for (int f = 0; f < 3; f++) {
            Render3DUtil.drawLine(vec3d, vec3d = vec3d.add(0, 0, i * -1), color, width, true);
            Render3DUtil.drawLine(vec3d, vec3d = vec3d.add(x * -1, 0, 0), color, width, true);
        }
        Render3DUtil.drawLine(vec3d, vec3d.add(0, 0, i * -2), color, width, true);
    }

    private void drawVerticalLines(Vec3d vec3d, int color, float width, int i, boolean ff) {
        float x = ff ? i : -i;
        Render3DUtil.drawLine(vec3d, vec3d.add(0, 5, 0), color, width, true);
        Render3DUtil.drawLine(vec3d = vec3d.add(x, 0, 0), vec3d.add(0, 5, 0), color, width, true);
        for (int f = 0; f < 4; f++) {
            Render3DUtil.drawLine(vec3d = vec3d.add(x, 0, i), vec3d.add(0, 5, 0), color, width, true);
        }
        Render3DUtil.drawLine(vec3d = vec3d.add(0, 0, i), vec3d.add(0, 5, 0), color, width, true);
        Render3DUtil.drawLine(vec3d = vec3d.add(x * -2, 0, 0), vec3d.add(0, 5, 0), color, width, true);
        for (int f = 0; f < 3; f++) {
            Render3DUtil.drawLine(vec3d = vec3d.add(x * -1, 0, i * -1), vec3d.add(0, 5, 0), color, width, true);
        }
    }

    private void drawHorizontalQuads(Vec3d vec3d, int color, int i, boolean ff) {
        vec3d = vec3d.add(0, 1e-3, 0);
        float x = ff ? i : -i;
        Render3DUtil.drawQuad(vec3d, vec3d.add(x, 0, 0), vec3d.add(x, 0, i * 2), vec3d.add(0, 0, i * 2), color, true);
        for (int f = 0; f < 3; f++)
            Render3DUtil.drawQuad(vec3d = vec3d.add(x, 0, i), vec3d.add(x, 0, 0), vec3d.add(x, 0, i * 2), vec3d.add(0, 0, i * 2), color, true);
        Render3DUtil.drawQuad(vec3d = vec3d.add(x, 0, i), vec3d.add(x, 0, 0), vec3d.add(x, 0, i), vec3d.add(0, 0, i), color, true);
    }

    private void drawVerticalQuads(Vec3d vec3d, int color, int i, boolean ff) {
        float x = ff ? i : -i;
        Render3DUtil.drawQuad(vec3d, vec3d.add(x, 0, 0), vec3d.add(x, 5, 0), vec3d.add(0, 5, 0), color, true);
        for (int f = 0; f < 4; f++)
            Render3DUtil.drawQuad(vec3d = vec3d.add(x, 0, i), vec3d.add(0, 0, 0).subtract(x, 0, i), vec3d.add(0, 5, 0).subtract(x, 0, i), vec3d.add(0, 5, 0), color, true);
        Render3DUtil.drawQuad(vec3d = vec3d.add(0, 0, i), vec3d.add(x * -2, 0, 0), vec3d.add(x * -2, 5, 0), vec3d.add(0, 5, 0), color, true);
        for (int f = 0; f < 3; f++)
            Render3DUtil.drawQuad(vec3d = vec3d.add(x * -1, 0, i * -1), vec3d.add(0, 0, 0).subtract(x * -1, 0, i * -1), vec3d.add(0, 5, 0).subtract(x * -1, 0, i * -1), vec3d.add(0, 5, 0), color, true);
    }

    private boolean validDistance(float distance) {
        return distance == 0 || mc.player.getEntityPos().distanceTo(mc.player.getEntityPos()) <= distance;
    }

    private void queueStructureUpdate(BlockPos pos, BlockState state) {
        if (state.isAir()) {
            blockStateMap.remove(pos);
            return;
        }
        if (mc.player.squaredDistanceTo(Vec3d.of(pos)) >= 25600.0D) return;
        blockStateMap.put(pos.toImmutable(), state);
    }

    private void processPendingStructureDetections() {
        if (blockStateMap.isEmpty()) return;
        Map<BlockPos, BlockState> updates = new HashMap<>(blockStateMap);
        blockStateMap.clear();
        if (!serverSelect.isSelected("FunTime") || !consumablesSetting.isValue()) return;
        for (StructureDetection detection : detectStructures(updates)) {
            long duration = detection.ticks() * 50L;
            structures.add(new Structure(detection.trap() ? Items.NETHERITE_SCRAP : Items.DRIED_KELP,
                    detection.center(), System.currentTimeMillis() + duration, ServerUtil.getAnarchy(),
                    ServerUtil.getWorldType(), UUID.randomUUID(), detection.name(), duration,
                    detection.bounds(), detection.trap() ? detection.blocks()
                            : completePlastBlocks(detection, mc.world::getBlockState)));
        }
    }

    @EventHandler
    public void onStructureTick(TickEvent event) {
        if (structureWorld != mc.world) {
            clearStructureBossBars();
            structures.clear();
            blockStateMap.clear();
            structureWorld = mc.world;
        }
        if (mc.player == null || mc.world == null || !consumablesSetting.isValue() || !serverSelect.isSelected("FunTime")) {
            clearStructureBossBars();
            return;
        }
        long now = System.currentTimeMillis();
        structures.removeIf(structure -> structure.time <= now);
        Set<UUID> active = new HashSet<>();
        var overlay = mc.inGameHud.getBossBarHud();
        for (Structure structure : structures) {
            if (structure.anarchy != ServerUtil.getAnarchy() || !structure.world.equals(ServerUtil.getWorldType())
                    || !isStructureInRange(structure.item == Items.NETHERITE_SCRAP,
                    structure.bounds, structure.blocks, mc.player.getBoundingBox())) continue;
            active.add(structure.id);
            Text title = Text.literal(structure.name + " — "
                    + formatStructureSeconds(structure.time, now) + " с");
            float progress = MathHelper.clamp((float) (structure.time - now) / structure.duration, 0.0F, 1.0F);
            ClientBossBar bar = structureBossBars.computeIfAbsent(structure.id, id ->
                    new ClientBossBar(id, title, progress, BossBar.Color.WHITE,
                            BossBar.Style.PROGRESS, false, false, false));
            bar.setName(title);
            bar.setPercent(progress);
            overlay.bossBars.put(structure.id, bar);
        }
        structureBossBars.entrySet().removeIf(entry -> {
            if (active.contains(entry.getKey())) return false;
            overlay.bossBars.remove(entry.getKey(), entry.getValue());
            return true;
        });
    }

    private String formatStructureSeconds(long expiresAt, long now) {
        return String.format(Locale.ROOT, "%.1f", Math.max(0L, expiresAt - now) / 1000.0D);
    }

    private void clearStructureBossBars() {
        if (mc.inGameHud != null) {
            var events = mc.inGameHud.getBossBarHud().bossBars;
            structureBossBars.forEach((id, bar) -> events.remove(id, bar));
        }
        structureBossBars.clear();
    }
    private void addEvent(String name, String lvl, String owner, Vec3d vec, String world, int timeOpen, int timeEnd) {
        if ("Адская резня".equalsIgnoreCase(name) || "Сундук смерти".equalsIgnoreCase(name)) return;

        long now = System.currentTimeMillis();
        long openAt = now + timeOpen * 1000L;
        long endAt = openAt + Math.max(0, timeEnd) * 1000L;
        serverEvents.removeIf(event -> event.name.equalsIgnoreCase(name)
                && event.anarchy == ServerUtil.getAnarchy()
                && event.world.equals(world));
        serverEvents.add(new ServerEvent(name, lvl, owner, vec, world, ServerUtil.getAnarchy(), openAt, endAt, now));

        if (mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null) {
            Main.getInstance().getWayRepository().addTemporaryWay(name, BlockPos.ofFloored(vec),
                    mc.getNetworkHandler().getServerInfo().address);
        }
        if (!ServerUtil.isSpookyTime()) requestEventDelay();
    }
    private Vector4f getRound(FontRenderer font, List<String> list, int i, float width) { return new Vector4f(2, 2, 2, 2); }

    public Slot findSlot(KeyBind bind) {
        if (bind == null) return null;
        return PlayerInventoryUtil.getSlot(bind.item, slot ->
                slot.inventory instanceof net.minecraft.entity.player.PlayerInventory
                        && (bind.item != Items.DRIED_KELP || isFunTimePlast(slot.getStack()))
                        && (bind.donationPotionName == null
                        || matchesDonationPotion(bind.donationPotionName, slot.getStack())));
    }

    private Slot findFunTimePlastSlot() {
        return PlayerInventoryUtil.getSlot(Items.DRIED_KELP, slot ->
                slot.inventory instanceof net.minecraft.entity.player.PlayerInventory
                        && isFunTimePlast(slot.getStack()));
    }

    private boolean isFunTimePlast(ItemStack stack) {
        return stack.isOf(Items.DRIED_KELP) && stack.getName().getString().contains("Пласт");
    }

    private boolean matchesDonationPotion(String expectedName, ItemStack stack) {
        String display = stack.getName().getString().toLowerCase(Locale.ROOT);
        String expected = expectedName.toLowerCase(Locale.ROOT);
        String keyword = expected
                .replace("\u0437\u0435\u043b\u044c\u0435 ", "")
                .replace("\u0441\u0432\u044f\u0442\u0430\u044f ", "")
                .replace("\u0445\u043b\u043e\u043f\u0443\u0448\u043a\u0430", "\u0445\u043b\u043e\u043f\u0443\u0448")
                .replace("\u0441\u043d\u043e\u0442\u0432\u043e\u0440\u043d\u043e\u0435", "\u0441\u043d\u043e\u0442\u0432\u043e\u0440")
                .replace("\u0430\u0441\u0441\u0430\u0441\u0438\u043d\u0430", "\u0430\u0441\u0441\u0430\u0441\u0438\u043d");
        if (display.contains(keyword)) return true;

        String resolved = PotionTrackerUtil.resolveDonationPotionNameStrict(stack);
        if (expectedName.equals(resolved)) return true;
        if (resolved == null) return false;
        try {
            String repaired = new String(resolved.getBytes("windows-1251"), StandardCharsets.UTF_8);
            return expectedName.equals(repaired);
        } catch (java.io.UnsupportedEncodingException ignored) {
            return false;
        }
    }

    public record KeyBind(Item item, BindSetting setting, float distance, String donationPotionName) {
        public KeyBind(Item item, BindSetting setting, float distance) {
            this(item, setting, distance, null);
        }
    }
    public record Structure(Item item, Vec3d vec, long time, int anarchy, String world, UUID id,
                            String name, long duration, Box bounds, Set<BlockPos> blocks) {}
    public record ServerEvent(String name, String lvl, String owner, Vec3d vec, String world, int anarchy, long timeOpen, long timeEnd, long createdAt) {}

    public List<KeyBind> getKeyBindings() {
        return Collections.unmodifiableList(keyBindings);
    }

    public List<String> getAutoPointLines(String name) {
        long now = System.currentTimeMillis();
        return serverEvents.stream()
                .filter(event -> event.name.equalsIgnoreCase(name))
                .findFirst()
                .map(event -> {
                    List<String> lines = new ArrayList<>();
                    if (event.lvl != null && !event.lvl.isBlank()) {
                        lines.add("Уровень лута: " + event.lvl);
                    }
                    if (event.owner != null && !event.owner.isBlank()) {
                        lines.add("Призван: " + event.owner);
                    }
                    return lines;
                })
                .orElseGet(List::of);
    }

    public ServerEvent getAutoPoint(String name) {
        for (ServerEvent event : serverEvents) {
            if (event.name.equalsIgnoreCase(name)) return event;
        }
        return null;
    }

    public String getAutoPointTime(String name) {
        long now = System.currentTimeMillis();
        return serverEvents.stream()
                .filter(event -> event.name.equalsIgnoreCase(name))
                .findFirst()
                .map(event -> {
                    double openSeconds = (event.timeOpen - now) / 1000.0D;
                    double endSeconds = (event.timeEnd - now) / 1000.0D;
                    if (openSeconds > 0.0D) return formatAutoPointTime(openSeconds);
                    if (endSeconds > 0.0D) return formatAutoPointTime(endSeconds);
                    return null;
                })
                .orElse(null);
    }

    private String formatAutoPointTime(double seconds) {
        if (seconds >= 60.0D) {
            int total = Math.max(0, (int) Math.ceil(seconds));
            return total / 60 + ":" + String.format(Locale.ROOT, "%02d", total % 60);
        }
        return String.valueOf(MathUtil.round(seconds, seconds < 30.0D ? 0.1F : 1.0F))
                .replace(".0", "") + "с";
    }

    private void cleanupExpiredAutoPoints() {
        long now = System.currentTimeMillis();
        for (ServerEvent event : serverEvents) {
            if (event.timeEnd + 90_000L > now && now - event.createdAt < AUTO_POINT_LIFETIME) continue;
            serverEvents.remove(event);
            Main.getInstance().getWayRepository().deleteTemporaryWay(event.name);
        }
    }

    public int clearAutoPoints() {
        int count = serverEvents.size();
        serverEvents.clear();
        Main.getInstance().getWayRepository().clearTemporaryWays();
        return count;
    }
    private record StructureMaterial(String name, int ticks, Set<Block> blocks) {}
    private record StructureDetection(boolean trap, Vec3d center, int ticks, String name, Box bounds, Set<BlockPos> blocks) {
        static StructureDetection of(boolean trap, StructureMaterial material, StructureBounds bounds, int ticks,
                                     Map<BlockPos, BlockState> blocks) {
            return new StructureDetection(trap, bounds.center(), ticks, material.name, bounds.box(), Set.copyOf(blocks.keySet()));
        }
    }
    private static final List<StructureMaterial> TRAPS = List.of(
            new StructureMaterial("Пламенная трапка", 300, Set.of(Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.MAGMA_BLOCK)),
            new StructureMaterial("Тыквенная трапка", 300, Set.of(Blocks.PUMPKIN, Blocks.CARVED_PUMPKIN, Blocks.JACK_O_LANTERN)),
            new StructureMaterial("Драконья трапка", 600, Set.of(Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.NETHERITE_BLOCK, Blocks.POLISHED_BASALT, Blocks.SMOOTH_STONE_SLAB, Blocks.LODESTONE)),
            new StructureMaterial("Трапка", 300, Set.of(Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.ANDESITE_STAIRS, Blocks.COBBLESTONE, Blocks.ANDESITE)),
            new StructureMaterial("Проклятая трапка", 300, Set.of(Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.CRYING_OBSIDIAN, Blocks.RESPAWN_ANCHOR, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICKS)),
            new StructureMaterial("Мучительная трапка", 300, Set.of(Blocks.POLISHED_BLACKSTONE_WALL, Blocks.COAL_BLOCK, Blocks.BLACKSTONE, Blocks.NETHERITE_BLOCK, Blocks.BLACKSTONE_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.BLACK_CONCRETE)),
            new StructureMaterial("Ледяная трапка", 300, Set.of(Blocks.PACKED_ICE, Blocks.ICE, Blocks.WHITE_CONCRETE, Blocks.SNOW_BLOCK)),
            new StructureMaterial("Неизбежная трапка", 300, Set.of(Blocks.POLISHED_BASALT, Blocks.ANDESITE_STAIRS, Blocks.ANDESITE, Blocks.DEAD_TUBE_CORAL_BLOCK)),
            new StructureMaterial("Коварная трапка", 300, Set.of(Blocks.NETHER_BRICKS, Blocks.NETHER_BRICK_SLAB, Blocks.CHISELED_NETHER_BRICKS, Blocks.NETHER_WART_BLOCK, Blocks.NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_STAIRS)),
            new StructureMaterial("Сингулярная трапка", 300, Set.of(Blocks.BLACK_CONCRETE, Blocks.COAL_BLOCK, Blocks.BLACKSTONE_SLAB)));
    private static final List<StructureMaterial> PLASTS = List.of(
            new StructureMaterial("Пламенный пласт", 400, Set.of(Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.MAGMA_BLOCK)),
            new StructureMaterial("Тыквенный пласт", 400, Set.of(Blocks.PUMPKIN, Blocks.CARVED_PUMPKIN, Blocks.JACK_O_LANTERN)),
            new StructureMaterial("Пласт", 300, Set.of(Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.COBBLESTONE, Blocks.ANDESITE)),
            new StructureMaterial("Драконий пласт", 300, Set.of(Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BASALT, Blocks.POLISHED_BLACKSTONE, Blocks.SMOOTH_STONE, Blocks.LODESTONE)),
            new StructureMaterial("Проклятый пласт", 300, Set.of(Blocks.CRYING_OBSIDIAN, Blocks.RESPAWN_ANCHOR, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.CHISELED_POLISHED_BLACKSTONE)),
            new StructureMaterial("Мучительный пласт", 300, Set.of(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.NETHERITE_BLOCK, Blocks.BLACKSTONE, Blocks.COAL_BLOCK)),
            new StructureMaterial("Ледяной пласт", 300, Set.of(Blocks.PACKED_ICE, Blocks.ICE, Blocks.SNOW_BLOCK)),
            new StructureMaterial("Неизбежный пласт", 300, Set.of(Blocks.POLISHED_BASALT, Blocks.ANDESITE, Blocks.DEAD_TUBE_CORAL_BLOCK)),
            new StructureMaterial("Коварный пласт", 300, Set.of(Blocks.NETHER_BRICKS, Blocks.NETHER_WART_BLOCK, Blocks.CHISELED_NETHER_BRICKS, Blocks.RED_NETHER_BRICKS)),
            new StructureMaterial("Сингулярный пласт", 300, Set.of(Blocks.BLACK_CONCRETE, Blocks.COAL_BLOCK)));
    private static final Set<Block> STRUCTURE_BLOCKS = java.util.stream.Stream.concat(TRAPS.stream(), PLASTS.stream())
            .flatMap(material -> material.blocks.stream()).collect(java.util.stream.Collectors.toSet());

    private record StructureBounds(int x, int y, int z, int dx, int dy, int dz) {
        static StructureBounds of(Map<BlockPos, BlockState> blocks) {
            int x = Integer.MAX_VALUE, y = Integer.MAX_VALUE, z = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (BlockPos pos : blocks.keySet()) {
                x = Math.min(x, pos.getX()); y = Math.min(y, pos.getY()); z = Math.min(z, pos.getZ());
                maxX = Math.max(maxX, pos.getX()); maxY = Math.max(maxY, pos.getY()); maxZ = Math.max(maxZ, pos.getZ());
            }
            return new StructureBounds(x, y, z, maxX - x, maxY - y, maxZ - z);
        }

        Vec3d center() { return new Vec3d(x + (dx + 1) * 0.5D, y + (dy + 1) * 0.5D, z + (dz + 1) * 0.5D); }
        Box box() { return new Box(x, y, z, x + dx + 1, y + dy + 1, z + dz + 1); }
    }

    private static List<StructureDetection> detectStructures(Map<BlockPos, BlockState> updates) {
        if (updates.isEmpty()) return List.of();
        List<StructureDetection> result = new ArrayList<>();
        Set<BlockPos> remaining = new HashSet<>();
        updates.forEach((pos, state) -> { if (STRUCTURE_BLOCKS.contains(state.getBlock())) remaining.add(pos); });
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        while (!remaining.isEmpty()) {
            BlockPos start = remaining.iterator().next();
            remaining.remove(start);
            queue.add(start);
            Map<BlockPos, BlockState> connected = new HashMap<>();
            while (!queue.isEmpty()) {
                BlockPos pos = queue.removeFirst();
                connected.put(pos, updates.get(pos));
                for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                    BlockPos next = pos.add(x, y, z);
                    if (remaining.remove(next)) queue.addLast(next);
                }
            }
            result.addAll(detectConnectedStructure(connected));
        }
        return result;
    }

    private static List<StructureDetection> detectConnectedStructure(Map<BlockPos, BlockState> updates) {
        Set<Block> materials = updates.values().stream().map(BlockState::getBlock).collect(java.util.stream.Collectors.toSet());
        for (StructureMaterial trap : TRAPS) {
            if (!materials.containsAll(trap.blocks)) continue;
            Map<BlockPos, BlockState> blocks = matchingBlocks(updates, trap);
            StructureBounds b = StructureBounds.of(blocks);
            if (b.dx == b.dz && b.dy >= 3 && !blocks.containsKey(new BlockPos(b.x + b.dx / 2, b.y + b.dy / 2, b.z + b.dz / 2))) {
                return List.of(StructureDetection.of(true, trap, b, trap.ticks, blocks));
            }
            break;
        }
        for (StructureMaterial plast : PLASTS) {
            if (!materials.containsAll(plast.blocks)) continue;
            Map<BlockPos, BlockState> blocks = matchingBlocks(updates, plast);
            if (blocks.size() < 8) continue;
            StructureBounds b = StructureBounds.of(blocks);
            boolean isDiagonalStructure = b.dx >= 2 && b.dz >= 2 && b.dy >= 2 && b.dx <= 6 && b.dy <= 6 && b.dz <= 6
                    && (isDiagonalStructure(blocks, b.x, b.y, b.z, b.dx, b.dy, b.dx, -1, 1)
                    || isDiagonalStructure(blocks, b.x, b.y, b.z, b.dx, b.dy, 0, 1, 1)
                    || isDiagonalStructure(blocks, b.x, b.y, b.z, b.dx, b.dy, b.dx, -1, -1)
                    || isDiagonalStructure(blocks, b.x, b.y, b.z, b.dx, b.dy, 0, 1, -1));
            if (isFlatStructure(b.dx, b.dz, b.dy)) return List.of(StructureDetection.of(false, plast, b, 1200, blocks));
            if (isDiagonalStructure || isFlatStructure(b.dx, b.dy, b.dz) || isFlatStructure(b.dz, b.dy, b.dx))
                return List.of(StructureDetection.of(false, plast, b, 400, blocks));
        }
        return List.of();
    }

    private static Map<BlockPos, BlockState> matchingBlocks(Map<BlockPos, BlockState> updates, StructureMaterial material) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        updates.forEach((pos, state) -> { if (material.blocks.contains(state.getBlock())) blocks.put(pos, state); });
        return blocks;
    }

    private static Set<BlockPos> completePlastBlocks(StructureDetection detection, java.util.function.Function<BlockPos, BlockState> stateAt) {
        Set<Block> palette = PLASTS.stream().filter(material -> material.name.equals(detection.name))
                .findFirst().orElseThrow().blocks;
        Set<BlockPos> blocks = new HashSet<>(detection.blocks);
        Box bounds = detection.bounds;
        for (int x = (int) bounds.minX; x < bounds.maxX; x++)
            for (int y = (int) bounds.minY; y < bounds.maxY; y++) for (int z = (int) bounds.minZ; z < bounds.maxZ; z++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (palette.contains(stateAt.apply(pos).getBlock())) blocks.add(pos);
        }
        return Set.copyOf(blocks);
    }

    private static boolean isStructureInRange(boolean trap, Box bounds, Set<BlockPos> blocks, Box playerBox) {
        if (trap) return bounds.contract(1.0D).contains(new Vec3d(
                (playerBox.minX + playerBox.maxX) * 0.5D, playerBox.minY, (playerBox.minZ + playerBox.maxZ) * 0.5D));
        for (BlockPos pos : blocks) {
            double dx = Math.max(Math.max(pos.getX() - playerBox.maxX, playerBox.minX - pos.getX() - 1), 0);
            double dy = Math.max(Math.max(pos.getY() - playerBox.maxY, playerBox.minY - pos.getY() - 1), 0);
            double dz = Math.max(Math.max(pos.getZ() - playerBox.maxZ, playerBox.minZ - pos.getZ() - 1), 0);
            if (dx * dx + dy * dy + dz * dz <= 4.0D) return true;
        }
        return false;
    }

    private static boolean isFlatStructure(int first, int second, int third) {
        return third <= 1 && first >= 2 && first <= 6 && second >= 2 && second <= 6;
    }

    private static boolean isDiagonalStructure(Map<BlockPos, BlockState> updates, int x, int y, int z,
                                    int width, int height, int offset, int direction, int extra) {
        int count = 0;
        for (int i = 0; i <= width; i++) {
            for (int j = 0; j <= height; j++) {
                int px = x + i * direction + offset, py = y + j, pz = z + i;
                for (BlockPos pos : updates.keySet()) {
                    if (pos.getX() == px && pos.getY() == py && (pos.getZ() == pz || pos.getZ() == pz + extra)) count++;
                }
            }
        }
        return count == updates.size();
    }
}
