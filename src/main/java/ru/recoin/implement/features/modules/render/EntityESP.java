package ru.recoin.implement.features.modules.render;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import ru.recoin.implement.events.player.EntityRemovalEvent;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.item.ItemModelManager;
import ru.recoin.common.util.render.GuiItemState;
import net.minecraft.client.world.ClientWorld;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.MatrixStackCompat;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.ItemTags;
import ru.recoin.core.Main;
import ru.recoin.mixins.DrawContextAccessor;

import net.minecraft.scoreboard.Team;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.util.Language;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.MathHelper;
import org.joml.*;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.item.FunTimeDurabilityUtil;

import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.common.util.item.PotionTrackerUtil;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.AntiBot;

import java.util.*;
import ru.recoin.common.util.render.ScreenRectIndex;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class EntityESP extends Module {
    private static final float HEALTH_GAP = 2.0F;
    private static final int FRIEND_TAG_RGB = 0x1E8A3A;
    private static final int CRUSHER_SLOT = 0x80E8615A;
    private static final String DARK_TAGS = "Тёмный";
    private static final long TAG_SHIMMER_PERIOD = 2_600_000_000L;
    private static final float DARK_ARMOR_PADDING = 1.5F;
    private static final int CONTENT_LINES = 6;
    private static final String ITEM_COLUMNS = "Чёрный фон";
    private static final float ITEM_ICON_SIZE = 8.0F;
    private static final float ITEM_ROW_HEIGHT = 10.0F;
    private static final float ITEM_COLUMN_PADDING = 2.0F;
    private static final float ITEM_DIVIDER_X = ITEM_COLUMN_PADDING + ITEM_ICON_SIZE + 2.0F;
    private static final float ITEM_NAME_X = ITEM_DIVIDER_X + 3.0F;
    private static final int TAG_FONT_SIZE = 13;
    private static final int ITEM_FONT_SIZE = 12;
    private static final int ITEM_TAG_CACHE_LIMIT = 2048;
    private static final List<String> ACCESSORY_PREFIXES = List.of("сфера ", "талисман ", "шар ", "sphere ", "talisman ", "orb ");
    private static final Comparator<ProjectedTag> FAR_FIRST = Comparator.comparingDouble((ProjectedTag tag) -> tag.distance).reversed();
    private static final Comparator<ProjectedTag> ITEM_ROW_ORDER = Comparator.comparingInt(tag -> tag.entity.getId());

    public static EntityESP getInstance() {
        return Instance.get(EntityESP.class);
    }

    transient List<ItemStack> armorItems = new ArrayList<>();
    transient ItemTagEntry[] armorEntries = new ItemTagEntry[6];
    transient ProjectionUtil.EntityProjection projection = new ProjectionUtil.EntityProjection();
    transient List<ProjectedTag> projectedTags = new ArrayList<>();
    transient TagOrder playerOrder = new TagOrder();
    transient TagOrder worldOrder = new TagOrder();
    transient List<ProjectedTag> tagPool = new ArrayList<>();
    transient ScreenRectIndex pendingTags = new ScreenRectIndex();
    transient Vector3f tagCorner = new Vector3f();
    @lombok.experimental.NonFinal
    transient DrawContext tagContext;
    @lombok.experimental.NonFinal
    transient boolean useTagLayers;
    @lombok.experimental.NonFinal
    transient boolean hasTagLayers;
    @lombok.experimental.NonFinal
    transient boolean prevTextBatchActive;
    private static final Map<FontRenderer, TagFontMetrics> TAG_FONT_METRICS = new IdentityHashMap<>();

    static long NAMETAG_REFRESH_MS = 350L;
    @lombok.experimental.NonFinal
    transient long drawFrameCounter;
    @lombok.experimental.NonFinal
    transient int frameSlotBackgroundColor;
    @lombok.experimental.NonFinal
    transient boolean frameDarkTags;
    transient Int2ObjectLinkedOpenHashMap<NametagEntry> nametagCache = new Int2ObjectLinkedOpenHashMap<>();
    transient Int2ObjectLinkedOpenHashMap<NametagEntry> livingTagCache = new Int2ObjectLinkedOpenHashMap<>();
    transient Int2ObjectLinkedOpenHashMap<TntTagEntry> tntTagCache = new Int2ObjectLinkedOpenHashMap<>();
    transient Int2ObjectOpenHashMap<List<EffectTracker>> effectTrackers = new Int2ObjectOpenHashMap<>();
    transient IntArrayList mergedDurations = new IntArrayList();
    transient ServerTagIndex serverTags = new ServerTagIndex();
    transient List<StatusEffectInstance> mergedEffects = new ArrayList<>();
    transient Reference2ObjectLinkedOpenHashMap<ItemStack, ItemTagEntry> itemTagCache = new Reference2ObjectLinkedOpenHashMap<>();
    transient Reference2ObjectLinkedOpenHashMap<NbtComponent, String> accessoryMetadataCache = new Reference2ObjectLinkedOpenHashMap<>();
    transient Long2ObjectOpenHashMap<DroppedItemColumn> itemColumns = new Long2ObjectOpenHashMap<>();
    @lombok.experimental.NonFinal
    transient int itemColumnCount;
    transient List<DroppedItemColumn> itemColumnPool = new ArrayList<>();
    transient Map<StatusEffect, Int2ObjectOpenHashMap<EffectVisual>> effectVisualCache = new IdentityHashMap<>();
    @lombok.experimental.NonFinal
    transient Language effectVisualLanguage;
    @lombok.experimental.NonFinal
    transient FontRenderer effectVisualFont;
    transient Int2ObjectLinkedOpenHashMap<EffectDurationVisual> effectDurationCache = new Int2ObjectLinkedOpenHashMap<>();
    @lombok.experimental.NonFinal
    transient FontRenderer effectDurationFont;
    @lombok.experimental.NonFinal
    transient net.minecraft.client.world.ClientWorld cachedWorld;
    @lombok.experimental.NonFinal
    transient boolean cachedSpecialSymbols = true;
    @lombok.experimental.NonFinal
    transient float cachedDarkOpacityValue = -1.0F;
    @lombok.experimental.NonFinal
    transient int cachedDarkBackground;
    @lombok.experimental.NonFinal
    transient double frameShimmerCycle = -1.0D;

    public MultiSelectSetting entityType = new MultiSelectSetting("Entity Type", "Entity that will be displayed")
            .value("Self", "Player", "Naked Player", "Mob", "Animal", "Villager", "Item", "TNT")
            .selected("Player", "Item", "TNT");
    MultiSelectSetting playerSetting = new MultiSelectSetting("Player Settings", "Settings for players")
            .value("Box", "Armor", "Prefix", "Hand Items", "Effects").selected("Box", "Armor", "Prefix", "Hand Items", "Effects")
            .visible(() -> entityType.isSelected("Self") || entityType.isSelected("Player") || entityType.isSelected("Naked Player"));
    BooleanSetting highlightCrusher = new BooleanSetting("Подсветка Крушителя", "Подсвечивать вещи Крушителя в слотах экипировки")
            .setValue(true).visible(() -> playerSetting.isSelected("Armor"));
    BooleanSetting showAccessory = new BooleanSetting("Талисман или сфера", "Писать название талисмана, сферы или шара рядом с именем")
            .setValue(true).visible(() -> entityType.isSelected("Self") || entityType.isSelected("Player")
                    || entityType.isSelected("Naked Player"));
    BooleanSetting specialSymbols = new BooleanSetting("Спецсимволы", "Показывать символы и серверные шрифты в тегах; выключите для обычного текста")
            .setValue(true);
    SelectSetting tagStyle = new SelectSetting("Стиль тегов", "Стиль фона неймтегов")
            .value("Обычный", DARK_TAGS).selected("Обычный");
    SelectSetting itemTagStyle = new SelectSetting("Стиль тегов предметов", "Второй вид показывает иконки предметов на общей плашке")
            .value("Обычный", ITEM_COLUMNS).selected("Обычный").visible(() -> entityType.isSelected("Item"));
    BooleanSetting stackDroppedItems = new BooleanSetting("Группировать предметы", "Собирать предметы в одном блоке в общий список")
            .setValue(true).visible(this::usesItemColumns);
    SelectSetting itemTagPosition = new SelectSetting("Положение тегов предметов", "Расположение плашки относительно предмета")
            .value("Сверху", "Снизу", "Слева", "Справа", "По центру",
                    "Сверху слева", "Сверху справа", "Снизу слева", "Снизу справа")
            .selected("Сверху").visible(this::usesItemColumns);
    BooleanSetting itemDisplayName = new BooleanSetting("Визуальное имя предмета", "Показывать имя с учётом переименования предмета")
            .setValue(true).visible(() -> entityType.isSelected("Item"));
    BooleanSetting largerDonationTags = new BooleanSetting("Крупные теги донат-предметов", "Увеличивать теги сфер, талисманов и шаров")
            .setValue(false).visible(() -> entityType.isSelected("Item"));
    ValueSetting tagOpacity = new ValueSetting("Прозрачность тегов", "Прозрачность фона неймтегов")
            .setValue(0.28F).range(0.0F, 1.0F);
    SelectSetting durabilityMode = new SelectSetting("Durability", "FunTime: show synced armor durability values")
            .value("Обычный", "FunTime").selected("Обычный")
            .visible(() -> playerSetting.isSelected("Armor"));
    public EntityESP() {
        super("EntityESP", "Entity ESP", ModuleCategory.RENDER);
        setup(entityType, playerSetting, durabilityMode, highlightCrusher, showAccessory, specialSymbols, tagStyle,
                itemTagStyle, stackDroppedItems, itemTagPosition, itemDisplayName, largerDonationTags, tagOpacity);
    }

    private boolean isDarkTagStyle() {
        return tagStyle.isSelected(DARK_TAGS);
    }

    public void drawPlayerPreview(DrawContext context, PlayerEntity player, Vector4d bounds, float tagLift) {
        if (!entityType.isSelected("Self") && !entityType.isSelected("Player")
                && !entityType.isSelected("Naked Player")) return;
        frameDarkTags = isDarkTagStyle();
        frameSlotBackgroundColor = ColorUtil.getColor(0, tagOpacity.getValue());
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        NametagEntry tag = new NametagEntry();
        updateTag(tag, font, getTextPlayer(player, false), player);
        double center = ProjectionUtil.centerX(bounds);
        if (playerSetting.isSelected("Box") || playerSetting.isSelected("Flat Box")) {
            drawFlatBox(matrix, ColorUtil.getClientColor(), bounds);
        }
        if (playerSetting.isSelected("Armor")) {
            drawArmor(context, matrix, player, (float) center, (float) bounds.y - tagLift - 5.0F, tag.boxHeight, false);
        }
        drawHealthTag(matrix, tag, (float) center, (float) bounds.y - tagLift - 5.0F, false);
        double bottom = playerSetting.isSelected("Hand Items") ? drawHands(matrix, player, bounds) : bounds.w;
        if (playerSetting.isSelected("Effects")) {
            drawEffects(matrix, player, Fonts.getSize(12, Fonts.Type.INTER_SEMI), center, (float) bottom + 1.5F);
        }
    }

    private boolean usesItemColumns() {
        return entityType.isSelected("Item") && itemTagStyle.isSelected(ITEM_COLUMNS);
    }

    @Override
    public void clearWorldState() {
        serverTags.labels.clear();
        endServerTagPass();
        armorItems.clear();
        clearProjectedTags();
        pendingTags.clear();
        clearItemColumns();
        nametagCache.clear();
        livingTagCache.clear();
        tntTagCache.clear();
        itemTagCache.clear();
        accessoryMetadataCache.clear();
        effectVisualCache.clear();
        effectVisualLanguage = null;
        effectVisualFont = null;
        effectDurationCache.clear();
        effectDurationFont = null;
        effectTrackers.clear();
        mergedEffects.clear();
        mergedDurations.clear();
        cachedWorld = null;
        frameShimmerCycle = -1.0D;
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (!e.isReceive()) return;
        if (e.getPacket() instanceof WorldEventS2CPacket packet && packet.getEventId() == 2002) {
            PotionTracker.DonationPotion potion = PotionTracker.DonationPotion.byColor(packet.getData());
            if (potion == null) return;
            BlockPos pos = packet.getPos();
            mc.execute(() -> recordSplash(pos, potion));
        } else if (e.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 35) {
            mc.execute(() -> {
                if (mc.world == null) return;
                Entity entity = status.getEntity(mc.world);
                if (entity != null) effectTrackers.remove(entity.getId());
            });
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.world == null || effectTrackers.isEmpty()) return;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.getActiveItem().isOf(Items.MILK_BUCKET) || player.getItemUseTimeLeft() != 1) continue;
            effectTrackers.remove(player.getId());
        }
    }

    @EventHandler
    public void onEntityRemoved(EntityRemovalEvent event) {
        Entity entity = event.entity();
        if (entity.getEntityWorld() != mc.world) return;
        int id = entity.getId();
        effectTrackers.remove(id);
        serverTags.labels.remove(id);
        nametagCache.remove(id);
        livingTagCache.remove(id);
        tntTagCache.remove(id);
    }

    private void recordSplash(BlockPos pos, PotionTracker.DonationPotion potion) {
        if (mc.world == null) return;
        Vec3d splash = pos.toCenterPos();
        Box area = new Box(pos.getX() - 4.0D, pos.getY() - 4.0D, pos.getZ() - 4.0D,
                pos.getX() + 5.0D, pos.getY() + 5.0D, pos.getZ() + 5.0D);
        var donationEffects = PotionTrackerUtil.donationEffects(potion.displayName);
        for (PlayerEntity player : mc.world.getEntitiesByClass(PlayerEntity.class, area, LivingEntity::isAlive)) {
            Box box = player.getBoundingBox();
            double dx = splash.x - MathHelper.clamp(splash.x, box.minX, box.maxX);
            double dy = splash.y - MathHelper.clamp(splash.y, box.minY, box.maxY);
            double dz = splash.z - MathHelper.clamp(splash.z, box.minZ, box.maxZ);
            double factor = 1.0D - java.lang.Math.sqrt(dx * dx + dy * dy + dz * dz) / 4.0D;
            if (factor <= 0.0D) continue;
            List<StatusEffectInstance> effects = new ArrayList<>();
            for (StatusEffectInstance effect : donationEffects) {
                int duration = java.lang.Math.max(0, MathHelper.floor(effect.getDuration() * factor + 0.5D));
                if (duration > 20) effects.add(new StatusEffectInstance(effect.getEffectType(), duration, effect.getAmplifier()));
            }
            if (!effects.isEmpty()) effectTrackers.computeIfAbsent(player.getId(), id -> new ArrayList<>())
                    .add(new EffectTracker(effects, player.age));
        }
    }

    private Collection<StatusEffectInstance> trackedEffects(LivingEntity living) {
        List<EffectTracker> trackers = effectTrackers.get(living.getId());
        if (trackers == null) return living.getStatusEffects();
        mergedEffects.clear();
        mergedDurations.clear();
        for (int i = trackers.size() - 1; i >= 0; i--) {
            EffectTracker tracker = trackers.get(i);
            int elapsed = living.age - tracker.age();
            boolean alive = false;
            if (elapsed >= 0) {
                for (StatusEffectInstance effect : tracker.effects()) {
                    int duration = effect.getDuration();
                    if (duration <= elapsed) continue;
                    alive = true;
                    mergeEffect(effect, duration > 1_000_000 ? duration : duration - elapsed);
                }
            }
            if (!alive) trackers.remove(i);
        }
        if (trackers.isEmpty()) effectTrackers.remove(living.getId());
        if (mergedEffects.isEmpty()) return living.getStatusEffects();
        for (StatusEffectInstance effect : living.getStatusEffects()) mergeEffect(effect, effect.getDuration());
        return mergedEffects;
    }

    // Keep the remaining ticks separate so the source instances stay untouched between frames.
    private void mergeEffect(StatusEffectInstance effect, int duration) {
        for (int i = 0; i < mergedEffects.size(); i++) {
            StatusEffectInstance existing = mergedEffects.get(i);
            if (!existing.getEffectType().equals(effect.getEffectType())) continue;
            if (effect.getAmplifier() > existing.getAmplifier()
                    || effect.getAmplifier() == existing.getAmplifier() && duration > mergedDurations.getInt(i)) {
                mergedEffects.set(i, effect);
                mergedDurations.set(i, duration);
            }
            return;
        }
        mergedEffects.add(effect);
        mergedDurations.add(duration);
    }

    private record EffectTracker(List<StatusEffectInstance> effects, int age) {
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        if (mc.world == null || mc.player == null) {
            deactivate();
            return;
        }
        if (cachedSpecialSymbols != specialSymbols.isValue()) {
            nametagCache.clear();
            livingTagCache.clear();
            tntTagCache.clear();
            itemTagCache.clear();
            cachedSpecialSymbols = specialSymbols.isValue();
        }
        if (cachedWorld != mc.world) {
            serverTags.labels.clear();
            nametagCache.clear();
            livingTagCache.clear();
            tntTagCache.clear();
            effectTrackers.clear();
            itemTagCache.clear();
            accessoryMetadataCache.clear();
            cachedWorld = mc.world;
        }
        DrawContext context = e.getDrawContext();
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        drawFrameCounter++;
        frameSlotBackgroundColor = ColorUtil.getColor(0, tagOpacity.getValue());
        frameDarkTags = isDarkTagStyle();
        projection.begin(e.getPartialTicks());
        frameShimmerCycle = computeShimmerCycle();
        beginTagBatch(context, Render2DUtil.isQueuedShapeActive());
        try {
            renderTags(context, matrix);
        } finally {
            frameShimmerCycle = -1.0D;
            try {
                if (hasTagLayers) {
                    submitTagElements();
                    GuiRenderFlusher.flush();
                } else if (tagContext != null) {
                    FontRenderer.flushQueuedText(tagContext);
                }
            } finally {
                clearItemColumns();
                clearProjectedTags();
                endTagBatch();
            }
        }
    }

    public void beginTagBatch(DrawContext context) {
        beginTagBatch(context, false);
    }

    private void beginTagBatch(DrawContext context, boolean useLayers) {
        tagContext = context;
        useTagLayers = useLayers;
        hasTagLayers = false;
        pendingTags.clear();
        prevTextBatchActive = FontRenderer.isMenuTextBatchActive();
        FontRenderer.setMenuTextBatchActive(true);
    }

    public void endTagBatch() {
        FontRenderer.setMenuTextBatchActive(prevTextBatchActive);
        tagContext = null;
        useTagLayers = false;
        hasTagLayers = false;
        pendingTags.clear();
    }

    private void renderTags(DrawContext context, MatrixStack matrix) {
        boolean showSelf = entityType.isSelected("Self");
        boolean showPlayers = entityType.isSelected("Player");
        boolean showNakedPlayers = entityType.isSelected("Naked Player");
        boolean showMobs = entityType.isSelected("Mob");
        boolean showAnimals = entityType.isSelected("Animal");
        boolean showVillagers = entityType.isSelected("Villager");
        boolean showItems = entityType.isSelected("Item");
        boolean showTnt = entityType.isSelected("TNT");
        net.minecraft.util.math.Vec3d cameraPos = mc.getEntityRenderDispatcher().camera.getCameraPos();

        if (showSelf || showPlayers || showNakedPlayers) {
            long now = System.currentTimeMillis();
            int clientColor = ColorUtil.getClientColor();
            int friendColor = ColorUtil.getFriendColor();

            boolean flatBox = playerSetting.isSelected("Box") || playerSetting.isSelected("Flat Box");
            boolean armor = playerSetting.isSelected("Armor");
            boolean handItems = playerSetting.isSelected("Hand Items");
            boolean effects = playerSetting.isSelected("Effects");
            boolean prefix = playerSetting.isSelected("Prefix");
            boolean accessory = showAccessory.isValue();
            FontRenderer effectFont = effects ? Fonts.getSize(12, Fonts.Type.INTER_SEMI) : null;
            boolean showLocalPlayer = showSelf && !mc.options.getPerspective().isFirstPerson();

            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player) {
                    if (!showLocalPlayer) continue;
                } else if (showPlayers == showNakedPlayers ? !showPlayers : isNaked(player) != showNakedPlayers) {
                    continue;
                }
                addProjectedTag(player, cameraPos);
            }
            playerOrder.sort(projectedTags, tagPool);

            if (flatBox) {
                for (ProjectedTag projected : projectedTags) {
                    PlayerEntity player = (PlayerEntity) projected.entity;
                    projected.friend = FriendUtils.isFriend(player);
                    drawFlatBox(matrix, projected.friend ? friendColor : clientColor, projected.bounds);
                }
            }

            for (ProjectedTag projected : projectedTags) {
                PlayerEntity player = (PlayerEntity) projected.entity;
                Vector4d vec4d = projected.bounds;
                boolean friend = flatBox ? projected.friend : FriendUtils.isFriend(player);
                NametagEntry tag = getCachedTag(player, friend, now, prefix, accessory);

                double handsBottom = handItems ? drawHands(matrix, player, vec4d) : vec4d.w;
                float tagCenter = (float) ProjectionUtil.centerX(vec4d);
                float tagBottom = (float) vec4d.y - 5.0F;

                if (armor) {
                    drawArmor(context, matrix, player, tagCenter, tagBottom, tag.boxHeight, true);
                }

                drawHealthTag(matrix, tag, tagCenter, tagBottom, friend);
                if (effects) drawEffects(matrix, player, effectFont, tagCenter, (float) handsBottom + 1.5F);
            }
            clearProjectedTags();
        }

        if (!showItems && !showTnt && !showMobs && !showAnimals && !showVillagers) return;

        boolean includeLiving = showMobs || showAnimals || showVillagers;
        boolean hasLiving = false;
        RenderEntityIndex index = RenderEntityIndex.of(mc.world);
        Iterable<? extends Entity> candidates = index.tagTargets(showItems, includeLiving, showTnt);
        for (Entity entity : candidates) {
            if (entity instanceof LivingEntity living) {
                if (living instanceof PlayerEntity || !shouldShowLiving(living, showMobs, showAnimals, showVillagers)) continue;
                if (addProjectedTag(living, cameraPos)) hasLiving = true;
            } else {
                addProjectedTag(entity, cameraPos);
            }
        }
        if (projectedTags.isEmpty()) return;
        worldOrder.sort(projectedTags, tagPool);
        long livingNow = System.currentTimeMillis();
        boolean itemTagPanels = usesItemColumns();
        boolean stackItemTags = itemTagPanels && stackDroppedItems.isValue();

        if (hasLiving) {
            for (ProjectedTag projected : projectedTags) {
                if (projected.entity instanceof LivingEntity living) {
                    drawFlatBox(matrix, getLivingColor(living), projected.bounds);
                }
            }
        }

        for (ProjectedTag projected : projectedTags) {
            Entity entity = projected.entity;
            Vector4d vec4d = projected.bounds;
            if (entity instanceof ItemEntity item) {
                if (itemTagPanels) collectItemColumn(item, projected, stackItemTags);
                else drawDroppedItemTag(matrix, item.getStack(), (float) ProjectionUtil.centerX(vec4d), (float) vec4d.y);
            } else if (entity instanceof TntEntity tnt) {
                drawTntText(matrix, tnt, ProjectionUtil.centerX(vec4d), vec4d.y);
            } else if (entity instanceof LivingEntity living) {
                NametagEntry tag = getCachedLivingTag(living, livingNow);
                drawHealthTag(matrix, tag, (float) ProjectionUtil.centerX(vec4d), (float) vec4d.y - 5.0F, false);
            }
        }
        if (itemTagPanels) drawItemColumns(context, matrix);
    }

    private boolean addProjectedTag(Entity entity, Vec3d cameraPos) {
        double distance = cameraPos.squaredDistanceTo(entity.getX(), entity.getY(), entity.getZ());
        if (distance < 1.0D) return false;
        int index = projectedTags.size();
        if (index == tagPool.size()) tagPool.add(new ProjectedTag(index));
        ProjectedTag tag = tagPool.get(index);
        if (!projection.project(entity, tag.bounds, true) || ProjectionUtil.cantSee(tag.bounds)) return false;
        tag.entity = entity;
        tag.distance = distance;
        projectedTags.add(tag);
        return true;
    }

    // Each pass has its own previous permutation. Never reuse stale distances:
    // validate against this frame, including stable encounter order on ties.
    private static final class TagOrder {
        private int[] previous = new int[0];
        private int count;

        void sort(List<ProjectedTag> tags, List<ProjectedTag> pool) {
            int n = tags.size();
            if (n < 2) return;
            if (n >= 16 && n == count) {
                if (repairOrder(pool)) {
                    for (int i = 0; i < n; i++) tags.set(i, pool.get(previous[i]));
                    return;
                }
                count = 0;
            }
            for (int i = 1; i < n; i++) {
                if (FAR_FIRST.compare(tags.get(i - 1), tags.get(i)) <= 0) continue;
                tags.sort(FAR_FIRST);
                if (n >= 16) {
                    if (previous.length < n) previous = new int[java.lang.Math.max(n, previous.length * 2)];
                    count = n;
                    for (int j = 0; j < n; j++) previous[j] = tags.get(j).slot;
                }
                break;
            }
        }

        private boolean repairOrder(List<ProjectedTag> pool) {
            // A camera move typically swaps a few neighbours. Limit shifts to
            // one per entry on average, then fall back to the untouched input.
            int budget = count;
            for (int i = 1; i < count; i++) {
                int next = previous[i];
                ProjectedTag tag = pool.get(next);
                int j = i;
                while (j > 0) {
                    int last = previous[j - 1];
                    int order = FAR_FIRST.compare(pool.get(last), tag);
                    if (order < 0 || order == 0 && last < next) break;
                    if (budget-- == 0) return false;
                    previous[j--] = last;
                }
                if (j != i) previous[j] = next;
            }
            return true;
        }
    }

    private void clearProjectedTags() {
        for (int i = 0; i < projectedTags.size(); i++) {
            ProjectedTag tag = projectedTags.get(i);
            tag.entity = null;
            tag.itemTag = null;
        }
        projectedTags.clear();
    }

    private static final class ProjectedTag {
        final int slot;
        ProjectedTag(int slot) { this.slot = slot; }
        final Vector4d bounds = new Vector4d();
        Entity entity;
        double distance;
        boolean friend;
        DroppedItemTag itemTag;
    }

    public void reserveTagArea(MatrixStack matrix, float x, float y, float width, float height) {
        if (tagContext == null) return;
        Matrix4f position = matrix.peek().getPositionMatrix();
        float left, top, right, bottom;
        if (position.m01() == 0.0F && position.m10() == 0.0F && position.m00() > 0.0F && position.m11() > 0.0F) {
            float sx = position.m00();
            float sy = position.m11();
            left = x * sx + position.m30();
            top = y * sy + position.m31();
            right = left + width * sx;
            bottom = top + height * sy;
        } else {
            position.transformPosition(x, y, 0.0F, tagCorner);
            float x1 = tagCorner.x;
            float y1 = tagCorner.y;
            position.transformPosition(x + width, y + height, 0.0F, tagCorner);
            left = java.lang.Math.min(x1, tagCorner.x);
            top = java.lang.Math.min(y1, tagCorner.y);
            right = java.lang.Math.max(x1, tagCorner.x);
            bottom = java.lang.Math.max(y1, tagCorner.y);
        }
        if (pendingTags.overlaps(left, top, right, bottom)) splitTagBatch();
        pendingTags.add(left, top, right, bottom);
    }

    private void splitTagBatch() {
        submitTagElements();
        if (useTagLayers) {
            tagContext.createNewRootLayer();
            hasTagLayers = true;
        } else {
            GuiRenderFlusher.flush();
        }
        pendingTags.clear();
    }

    private void submitTagElements() {
        Render2DUtil.onRender(tagContext);
        FontRenderer.flushQueuedText(tagContext);
    }

    private boolean shouldShowLiving(LivingEntity entity, boolean mobs, boolean animals, boolean villagers) {
        if (entity instanceof VillagerEntity) return villagers;
        if (entity instanceof AnimalEntity) return animals;
        return entity instanceof HostileEntity && mobs;
    }

    private int getLivingColor(LivingEntity entity) {
        if (entity instanceof HostileEntity) return 0xFFFF5555;
        if (entity instanceof VillagerEntity) return 0xFFFFAA00;
        if (entity instanceof AnimalEntity) return 0xFF55FF55;
        return ColorUtil.getClientColor();
    }

    public boolean rendersNametag(LivingEntity entity) {
        if (!isState()) return false;

        if (entity instanceof PlayerEntity player) {
            if (player == mc.player) {
                return entityType.isSelected("Self") && !mc.options.getPerspective().isFirstPerson();
            }
            boolean armored = entityType.isSelected("Player");
            boolean naked = entityType.isSelected("Naked Player");
            return armored == naked ? armored : isNaked(player) == naked;
        }

        return shouldShowLiving(entity,
                entityType.isSelected("Mob"),
                entityType.isSelected("Animal"),
                entityType.isSelected("Villager"));
    }

    private static final class ServerLabel {
        String raw, clean, matchedName;
        int playerIndex = -1;

        ServerLabel update(Text text) {
            String value = text.getLiteralString();
            if (value == null) value = text.getString();
            if (!value.equals(raw)) {
                raw = value;
                clean = sanitizeNametagText(value);
                matchedName = null;
            }
            return this;
        }

        boolean matches(String name) {
            if (matchedName != null && matchedName.equals(name)) return true;
            if (!containsProfileName(clean, name)) return false;
            matchedName = name;
            return true;
        }
    }

    private static final class ServerTagIndex {
        final Int2ObjectLinkedOpenHashMap<ServerLabel> labels = new Int2ObjectLinkedOpenHashMap<>();
        final Long2IntOpenHashMap heads = new Long2IntOpenHashMap();
        int[] next = new int[0];
        boolean collecting;
        int indexedCount = -1;

        ServerLabel label(int id) {
            ServerLabel label = labels.getAndMoveToLast(id);
            if (label == null) {
                if (labels.size() >= 2048) labels.removeFirst();
                labels.put(id, label = new ServerLabel());
            }
            return label;
        }

        static long key(int x, int z) {
            return ((long) x << 32) | (z & 0xffffffffL);
        }

        // One-based links leave zero as the empty bucket. No world or entity references survive the pass.
        void build(List<? extends PlayerEntity> players) {
            heads.clear();
            int size = players.size();
            if (next.length < size) next = new int[size * 2];
            for (int i = 0; i < size; i++) {
                PlayerEntity player = players.get(i);
                long cell = key(MathHelper.floor(player.getX()) >> 1, MathHelper.floor(player.getZ()) >> 1);
                next[i] = heads.put(cell, i + 1);
            }
            indexedCount = size;
        }
    }

    public void beginServerTagPass() {
        serverTags.collecting = true;
        serverTags.indexedCount = -1;
    }

    public void endServerTagPass() {
        serverTags.collecting = false;
    }

    private boolean nearServerTag(PlayerEntity player, double x, double z, double labelY) {
        double dx = x - player.getX(), dz = z - player.getZ();
        if (dx * dx + dz * dz > 0.75 * 0.75) return false;
        double aboveHead = labelY - player.getBoundingBox().maxY;
        return aboveHead >= -0.5 && aboveHead <= 1.25 && rendersNametag(player);
    }

    public boolean replacesServerTag(Entity carrier, Text text, double labelY) {
        if (!isState() || mc.world == null || text == null) return false;
        // Server plugins either mount a label or teleport it along with the player.
        for (Entity vehicle = carrier.getVehicle(); vehicle != null; vehicle = vehicle.getVehicle()) {
            if (vehicle instanceof PlayerEntity player) {
                return rendersNametag(player) && serverTags.label(carrier.getId()).update(text).matches(player.getGameProfile().name());
            }
        }
        var players = mc.world.getPlayers();
        int size = players.size();
        if (size == 0) return false;
        double x = carrier.getX(), z = carrier.getZ();
        ServerLabel label = serverTags.labels.getAndMoveToLast(carrier.getId());
        int previous = label == null ? -1 : label.playerIndex;
        boolean updated = false;
        if (previous >= 0 && previous < size) {
            PlayerEntity player = players.get(previous);
            if (nearServerTag(player, x, z, labelY)) {
                if (label.update(text).matches(player.getGameProfile().name())) return true;
                updated = true;
            }
        }
        boolean grid = serverTags.collecting && size > 16;
        if (grid && serverTags.indexedCount != size) serverTags.build(players);
        int minX = grid ? MathHelper.floor(x - 0.75) >> 1 : 0;
        int maxX = grid ? MathHelper.floor(x + 0.75) >> 1 : 0;
        int minZ = grid ? MathHelper.floor(z - 0.75) >> 1 : 0;
        int maxZ = grid ? MathHelper.floor(z + 0.75) >> 1 : 0;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                int link = grid ? serverTags.heads.get(ServerTagIndex.key(cx, cz)) : size;
                while (link != 0) {
                    int i = link - 1;
                    link = grid ? serverTags.next[i] : i;
                    if (i == previous) continue;
                    PlayerEntity player = players.get(i);
                    if (!nearServerTag(player, x, z, labelY)) continue;
                    if (label == null) label = serverTags.label(carrier.getId());
                    if (!updated) {
                        label.update(text);
                        updated = true;
                    }
                    if (label.matches(player.getGameProfile().name())) {
                        label.playerIndex = i;
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean containsProfileName(String label, String name) {
        if (name == null || name.isEmpty()) return false;
        for (int start = 0, end = name.length(); end <= label.length(); start++, end++) {
            if (start > 0 && isNameCharacter(label.charAt(start - 1))) continue;
            if (end < label.length() && isNameCharacter(label.charAt(end))) continue;
            if (label.regionMatches(true, start, name, 0, name.length())) return true;
        }
        return false;
    }

    private static boolean isNameCharacter(char c) {
        return c == '_' || Character.isLetterOrDigit(c);
    }

    private boolean isNaked(PlayerEntity player) {
        return player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
                && player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                && player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
                && player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }

    private void drawFlatBox(MatrixStack matrix, int client, Vector4d vec) {
        int black = ColorUtil.HALF_BLACK;

        float posX = (float) vec.x;
        float posY = (float) vec.y;
        float endPosX = (float) vec.z;
        float endPosY = (float) vec.w;
        float size = (endPosX - posX) / 3;

        if (Render2DUtil.isQueuedShapeActive()
                && ShapeShaderRenderer.renderFlatBox(matrix, posX, posY, endPosX, endPosY, size, client, black)) {
            return;
        }

        ru.recoin.api.system.shape.implement.Rectangle.beginBatch();
        try {
            drawFlatBoxQuads(matrix, client, black, posX, posY, endPosX, endPosY, size);
        } finally {
            ru.recoin.api.system.shape.implement.Rectangle.endBatch();
        }
    }

    private void drawFlatBoxQuads(MatrixStack matrix, int client, int black, float posX, float posY,
                                  float endPosX, float endPosY, float size) {
        drawEspQuad(matrix, posX - 1F, posY - 1, size + 1, 1.5F, black);
        drawEspQuad(matrix, posX - 1F, posY + 0.5F, 1.5F, size + 0.5F, black);
        drawEspQuad(matrix, posX - 1F, endPosY - size - 1, 1.5F, size, black);
        drawEspQuad(matrix, posX - 1F, endPosY - 1, size + 1, 1.5F, black);
        drawEspQuad(matrix, endPosX - size + 0.5F, posY - 1, size + 1, 1.5F, black);
        drawEspQuad(matrix, endPosX, posY + 0.5F, 1.5F, size + 0.5F, black);
        drawEspQuad(matrix, endPosX, endPosY - size - 1, 1.5F, size, black);
        drawEspQuad(matrix, endPosX - size + 0.5F, endPosY - 1, size + 1, 1.5F, black);

        drawEspQuad(matrix, posX - 0.5F, posY - 0.5F, size, 0.5F, client);
        drawEspQuad(matrix, posX - 0.5F, posY, 0.5F, size + 0.5F, client);
        drawEspQuad(matrix, posX - 0.5F, endPosY - size - 0.5F, 0.5F, size, client);
        drawEspQuad(matrix, posX - 0.5F, endPosY - 0.5F, size, 0.5F, client);
        drawEspQuad(matrix, endPosX - size + 1, posY - 0.5F, size, 0.5F, client);
        drawEspQuad(matrix, endPosX + 0.5F, posY, 0.5F, size + 0.5F, client);
        drawEspQuad(matrix, endPosX + 0.5F, endPosY - size - 0.5F, 0.5F, size, client);
        drawEspQuad(matrix, endPosX - size + 1, endPosY - 0.5F, size, 0.5F, client);
    }

    private void drawEspQuad(MatrixStack matrix, float x, float y, float width, float height, int color) {
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height).color(color).build());
    }

    private void collectArmorItems(PlayerEntity player) {
        armorItems.clear();

        ItemStack head = player.getEquippedStack(EquipmentSlot.HEAD);
        if (!head.isEmpty()) armorItems.add(head);
        ItemStack chest = player.getEquippedStack(EquipmentSlot.CHEST);
        if (!chest.isEmpty()) armorItems.add(chest);
        ItemStack legs = player.getEquippedStack(EquipmentSlot.LEGS);
        if (!legs.isEmpty()) armorItems.add(legs);
        ItemStack feet = player.getEquippedStack(EquipmentSlot.FEET);
        if (!feet.isEmpty()) armorItems.add(feet);

        ItemStack mainHand = player.getMainHandStack();
        ItemStack offHand = player.getOffHandStack();
        if (!mainHand.isEmpty() && !offHand.isEmpty()) {
            if (heldItemPriority(mainHand) <= heldItemPriority(offHand)) {
                armorItems.add(mainHand);
                armorItems.add(offHand);
            } else {
                armorItems.add(offHand);
                armorItems.add(mainHand);
            }
        } else if (!mainHand.isEmpty()) {
            armorItems.add(mainHand);
        } else if (!offHand.isEmpty()) {
            armorItems.add(offHand);
        }
    }

    private boolean isCrusher(ItemStack stack, ItemTagEntry entry) {
        if (stack.isEmpty()) return false;
        Language language = Language.getInstance();
        if (entry.crusherLanguage != language) {
            String name = stack.getName().getString().toLowerCase(Locale.ROOT);
            entry.crusher = name.contains("крушител") || name.contains("crusher");
            entry.crusherLanguage = language;
        }
        return entry.crusher;
    }

    private int heldItemPriority(ItemStack stack) {
        if (stack.isOf(Items.TOTEM_OF_UNDYING)) return 0;
        if (stack.isIn(ItemTags.SWORDS)) return 1;
        if (stack.get(DataComponentTypes.FOOD) != null) return 2;
        return 3;
    }

    private void drawArmor(DrawContext context, MatrixStack matrix, PlayerEntity player, float centerX,
                           float tagBottom, float blockSize, boolean drawBackground) {
        collectArmorItems(player);
        if (armorItems.isEmpty()) return;

        float gap = 1.5F;
        float step = blockSize + gap;
        float width = armorItems.size() * step - gap;
        float startX = centerX - width * 0.5F;
        float top = tagBottom - blockSize * 2.0F - 1.0F;
        boolean darkTags = drawBackground && frameDarkTags;
        boolean highlightArmor = drawBackground && highlightCrusher.isValue();
        if (darkTags) {
            top -= DARK_ARMOR_PADDING;
            drawEntityTagBackground(matrix, startX - DARK_ARMOR_PADDING, top - DARK_ARMOR_PADDING,
                    width + DARK_ARMOR_PADDING * 2.0F, blockSize + DARK_ARMOR_PADDING * 2.0F);
        }

        float itemScale = MathHelper.clamp((blockSize - 3.0F) / 16.0F, 0.42F, 0.55F);
        // defaultDrawStack adds a one-pixel inset before drawing its 16-pixel icon.
        float itemInset = (blockSize - 16.0F * itemScale) * 0.5F - 1.0F;
        boolean funTimeDurability = durabilityMode.isSelected("FunTime");
        boolean drawSlotBackgrounds = drawBackground && !darkTags;
        int slotBackground = drawSlotBackgrounds ? frameSlotBackgroundColor : 0;
        if (drawSlotBackgrounds) {
            reserveTagArea(matrix, startX, top, width, blockSize);
        }
        int count = armorItems.size();
        for (int i = 0; i < count; i++) {
            armorEntries[i] = getItemEntry(armorItems.get(i));
        }
        if (drawSlotBackgrounds || highlightArmor) {
            for (int i = 0; i < count; i++) {
                float slotX = startX + i * step;
                if (drawSlotBackgrounds) drawTagPanelUnreserved(matrix, slotX, top, blockSize, blockSize, 2.0F, slotBackground);
                if (highlightArmor && isCrusher(armorItems.get(i), armorEntries[i])) {
                    drawRoundRect(matrix, slotX, top, blockSize, blockSize, darkTags ? 2.0F : 0.0F, CRUSHER_SLOT);
                }
            }
        }
        float[] shaderColor = LegacyRenderSystem.getShaderColor();
        ClientWorld world = mc.world;
        boolean fastItemSubmit = drawBackground
                && world != null
                && Render2DUtil.getRenderAlpha() >= 0.999F
                && shaderColor[3] >= 0.999F
                && shaderColor[0] == 1.0F && shaderColor[1] == 1.0F && shaderColor[2] == 1.0F;
        if (fastItemSubmit) {
            GuiRenderState guiState = ((DrawContextAccessor) context).recoin$getState();
            Main main = Main.getInstance();
            ScreenRect scissor = main == null ? null : main.getScissorManager().currentScreenRect();
            ItemModelManager itemModelManager = mc.getItemModelManager();
            ItemCooldownManager cooldownManager = mc.player != null ? mc.player.getItemCooldownManager() : null;
            Matrix3x2fStack matrices = context.getMatrices();
            for (int i = 0; i < count; i++) {
                ItemTagEntry entry = armorEntries[i];
                armorEntries[i] = null;
                float slotX = startX + i * step;
                submitArmorIcon(context, guiState, scissor, entry, funTimeDurability, itemModelManager, world,
                        cooldownManager, matrices, slotX + itemInset, top + itemInset, itemScale);
            }
        } else {
            for (int i = 0; i < count; i++) {
                ItemTagEntry entry = armorEntries[i];
                armorEntries[i] = null;
                float slotX = startX + i * step;
                Render2DUtil.defaultDrawStack(context, getArmorIconStack(entry, funTimeDurability),
                        slotX + itemInset, top + itemInset, false, true, itemScale);
            }
        }
    }

    private void submitArmorIcon(DrawContext context, GuiRenderState guiState, ScreenRect scissor, ItemTagEntry entry,
                                 boolean funTimeDurability, ItemModelManager itemModelManager, ClientWorld world,
                                 ItemCooldownManager cooldownManager, Matrix3x2fStack matrices,
                                 float x, float y, float scale) {
        ItemStack armorStack = getArmorIconStack(entry, funTimeDurability);
        if (entry.armorRenderState == null
                || entry.armorRenderWorld != world
                || entry.armorRenderFunTime != funTimeDurability
                || (entry.armorRenderFrame != drawFrameCounter
                && (entry.armorRenderState.isAnimated() || (drawFrameCounter - entry.armorRenderFrame) >= 120L))) {
            // Same-frame submissions may still reference the old layers.
            GuiItemState refreshed = entry.armorRenderState;
            if (refreshed == null || entry.armorRenderFrame == drawFrameCounter) refreshed = new GuiItemState();
            itemModelManager.clearAndUpdate(refreshed, armorStack, ItemDisplayContext.GUI, world, null, 0);
            entry.armorRenderState = refreshed;
            entry.armorRenderWorld = world;
            entry.armorRenderFunTime = funTimeDurability;
            entry.armorRenderFrame = drawFrameCounter;
            if (entry.armorRenderName == null) {
                entry.armorRenderName = armorStack.getItem().getName().toString();
            }
        }
        // GUI state owns its transform. Only overlays need the live stack changed.
        Matrix3x2f iconMatrix = new Matrix3x2f(matrices).translate(x + 1.0F, y + 1.0F).scale(scale, scale);
        guiState.addItem(new ItemGuiElementRenderState(
                entry.armorRenderName,
                iconMatrix,
                entry.armorRenderState,
                0,
                0,
                scissor
        ));
        if (armorStack.getCount() != 1
                || armorStack.isItemBarVisible()
                || (cooldownManager != null && cooldownManager.isCoolingDown(armorStack))) {
            matrices.pushMatrix();
            try {
                matrices.set(iconMatrix);
                context.drawStackOverlay(mc.textRenderer, armorStack, 0, 0);
            } finally {
                matrices.popMatrix();
            }
        }
    }

    private double drawHands(MatrixStack matrix, PlayerEntity player, Vector4d vec) {
        double centerX = ProjectionUtil.centerX(vec);
        ItemStack mainHand = player.getMainHandStack();
        ItemStack offHand = player.getOffHandStack();
        double bottom = drawHandTag(matrix, mainHand, centerX, vec.w);
        return offHand == mainHand ? bottom : drawHandTag(matrix, offHand, centerX, bottom);
    }

    private ItemTagEntry getItemEntry(ItemStack stack) {
        ItemTagEntry entry = itemTagCache.getAndMoveToLast(stack);
        if (entry != null && entry.verifiedFrame == drawFrameCounter) {
            return entry;
        }
        if (entry == null || entry.snapshot.getCount() != stack.getCount()
                || !ItemStack.areItemsAndComponentsEqual(entry.snapshot, stack)) {
            if (entry == null && itemTagCache.size() >= ITEM_TAG_CACHE_LIMIT) itemTagCache.removeFirst();
            entry = new ItemTagEntry();
            entry.snapshot = stack.copy();
            itemTagCache.put(stack, entry);
        }
        entry.verifiedFrame = drawFrameCounter;
        return entry;
    }

    private static boolean shouldStripArmorGlint(ItemStack stack) {
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable != null && equippable.slot().isArmorSlot()) return true;
        return stack.isIn(ItemTags.SWORDS)
                || stack.isIn(ItemTags.AXES)
                || stack.isOf(Items.BOW)
                || stack.isOf(Items.CROSSBOW)
                || stack.isOf(Items.TRIDENT)
                || stack.isOf(Items.SHIELD)
                || stack.isOf(Items.MACE);
    }

    private static ItemStack getArmorIconStack(ItemTagEntry entry, boolean funTimeDurability) {
        if (funTimeDurability) {
            if (entry.armorDurabilityStack == null) {
                entry.armorDurabilityStack = prepareArmorIconStack(
                        entry.snapshot, FunTimeDurabilityUtil.forVanillaBar(entry.snapshot));
            }
            return entry.armorDurabilityStack;
        }
        if (entry.armorPlainStack == null) {
            entry.armorPlainStack = prepareArmorIconStack(entry.snapshot, entry.snapshot);
        }
        return entry.armorPlainStack;
    }

    private static ItemStack prepareArmorIconStack(ItemStack snapshot, ItemStack base) {
        if (base.hasGlint() && shouldStripArmorGlint(base)) {
            ItemStack copy = base == snapshot ? base.copy() : base;
            copy.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
            return copy;
        }
        return base;
    }

    private ItemTagEntry getItemTag(ItemStack stack) {
        ItemTagEntry entry = getItemEntry(stack);
        Language language = Language.getInstance();
        if (language != entry.language) {
            String accessory = accessoryName(stack);
            MutableText name = (accessory.isEmpty() ? itemName(stack, true) : accessoryDisplayName(stack, accessory)).copy();
            if (stack.getCount() > 1) name.append(Text.literal(" x" + stack.getCount()).formatted(Formatting.GRAY));
            entry.empty = name.getString().isBlank();
            FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
            entry.name = layoutTagText(font, name);
            entry.width = entry.name.width();
            entry.boxHeight = tagTextHeight(font) + 3.0F;
            entry.contentLines = contentLines(stack).stream().map(line -> layoutTagText(font, line)).toList();
            entry.contentWidth = 0.0F;
            for (TagLabel line : entry.contentLines) {
                entry.contentWidth = java.lang.Math.max(entry.contentWidth, line.width());
            }
            entry.language = language;
        }
        return entry;
    }

    private Text itemName(ItemStack stack, boolean displayName) {
        return (displayName ? stack.getName() : stack.getItem().getName()).copy()
                .styled(style -> style.getColor() == null ? style.withColor(stack.getRarity().getFormatting()) : style);
    }

    private DroppedItemTag getDroppedItemTag(ItemStack stack, boolean columns) {
        if (stack.isEmpty()) return null;
        ItemTagEntry entry = getItemEntry(stack);
        boolean displayName = itemDisplayName.isValue();
        boolean enlarge = largerDonationTags.isValue();
        Language language = Language.getInstance();
        DroppedItemTag tag = entry.dropped;
        if (tag == null || tag.enlarge() != enlarge || tag.displayName() != displayName
                || tag.columns() != columns || tag.language() != language) {
            int fontSize = columns ? ITEM_FONT_SIZE : TAG_FONT_SIZE;
            if (enlarge && isDonationItem(stack)) fontSize = java.lang.Math.round(fontSize * 1.2F);
            MutableText name = Text.empty().append(itemName(stack, displayName));
            if (!columns) {
                name.append(Text.literal(" x" + stack.getCount()).formatted(Formatting.GRAY));
            }
            FontRenderer font = Fonts.getSize(fontSize);
            TagLabel label = layoutTagText(font, name);
            float height = java.lang.Math.max(columns ? ITEM_ROW_HEIGHT : 0.0F, tagTextHeight(font) + 3.0F);
            tag = new DroppedItemTag(enlarge, displayName, columns, language, font, label, height);
            entry.dropped = tag;
        }
        return tag.width() <= 0.0F ? null : tag;
    }

    private void drawDroppedItemTag(MatrixStack matrix, ItemStack stack, float centerX, float top) {
        DroppedItemTag tag = getDroppedItemTag(stack, false);
        if (tag == null) return;
        float x = centerX - tag.width() * 0.5F;
        float y = top - tag.height();
        float padding = frameDarkTags ? 4.0F : 2.0F;
        drawEntityTagBackground(matrix, x - padding, y, tag.width() + 2.0F * padding, tag.height());
        drawTagText(matrix, tag.font(), tag.text(), x, y, tag.height(), 0xFFFFFFFF);
    }

    private static boolean usesVanillaTagFont(FontRenderer font, Style style, int codePoint) {
        // A server font can use any code point, including ASCII, for a bitmap or spacing glyph.
        if (!StyleSpriteSource.DEFAULT.equals(style.getFont()) || style.isObfuscated()) return true;
        if (Character.isWhitespace(codePoint)) return false;
        return !font.hasGlyph(codePoint);
    }

    private TagLabel layoutTagText(FontRenderer font, Text text) {
        List<TagTextRun> runs = new ArrayList<>();
        StringBuilder customPart = new StringBuilder();
        boolean[] customBold = {false};
        int[] customColor = {Integer.MIN_VALUE};
        List<OrderedText> vanillaParts = new ArrayList<>(4);
        StringBuilder vanillaPart = new StringBuilder();
        Style[] vanillaStyle = {null};
        boolean plain = !specialSymbols.isValue();
        boolean[] previousWhitespace = {true};
        float vanillaScale = vanillaTagScale(font);
        text.asOrderedText().accept((index, style, codePoint) -> {
            if (plain) {
                boolean whitespace = Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
                if (isIconOrBrokenGlyph(codePoint) || !whitespace && !Character.isLetterOrDigit(codePoint)
                        && (codePoint < 0x21 || codePoint > 0x7E)) return true;
                if (whitespace && previousWhitespace[0]) return true;
                previousWhitespace[0] = whitespace;
                if (whitespace) codePoint = ' ';
                style = style.withFont(StyleSpriteSource.DEFAULT).withObfuscated(false);
            }
            boolean bold = style.isBold();
            boolean vanilla = usesVanillaTagFont(bold ? Fonts.getSize(font.getFont().getSize(), Fonts.Type.INTER_BOLD) : font, style, codePoint);
            if (vanilla) {
                if (!customPart.isEmpty()) {
                    runs.add(customTagTextRun(font, customBold[0], customPart.toString()));
                    customPart.setLength(0);
                    customColor[0] = Integer.MIN_VALUE;
                }
                if (!vanillaPart.isEmpty() && !style.equals(vanillaStyle[0])) {
                    vanillaParts.add(OrderedText.styledForwardsVisitedString(vanillaPart.toString(), vanillaStyle[0]));
                    vanillaPart.setLength(0);
                }
                vanillaPart.appendCodePoint(codePoint);
                vanillaStyle[0] = style;
            } else {
                if (!vanillaPart.isEmpty() || !vanillaParts.isEmpty()) {
                    flushVanillaRuns(runs, vanillaParts, vanillaPart, vanillaStyle[0], vanillaScale);
                    vanillaStyle[0] = null;
                }
                int argb = style.getColor() == null ? -1 : (0xFF000000 | style.getColor().getRgb());
                if (!customPart.isEmpty() && bold != customBold[0]) {
                    runs.add(customTagTextRun(font, customBold[0], customPart.toString()));
                    customPart.setLength(0);
                    customColor[0] = Integer.MIN_VALUE;
                }
                if (customPart.isEmpty()) {
                    customBold[0] = bold;
                    if (argb != -1) {
                        customPart.append('\u23CF').append(argb).append('\u23CF');
                    }
                    customColor[0] = argb;
                } else if (argb != customColor[0]) {
                    customPart.append('\u23CF').append(argb).append('\u23CF');
                    customColor[0] = argb;
                }
                customPart.appendCodePoint(codePoint);
            }
            return true;
        });
        if (!customPart.isEmpty()) runs.add(customTagTextRun(font, customBold[0], customPart.toString()));
        if (!vanillaPart.isEmpty() || !vanillaParts.isEmpty()) {
            flushVanillaRuns(runs, vanillaParts, vanillaPart, vanillaStyle[0], vanillaScale);
        }
        float width = 0.0F;
        for (TagTextRun run : runs) width += run.width();
        return new TagLabel(runs, width);
    }

    private static TagTextRun customTagTextRun(FontRenderer font, boolean bold, String text) {
        Style style = bold ? Style.EMPTY.withBold(true) : Style.EMPTY;
        float width = tagRunFont(font, style).getStringWidth(text);
        return new TagTextRun(style, text, null, width);
    }

    private static void flushVanillaRuns(List<TagTextRun> runs, List<OrderedText> vanillaParts,
                                         StringBuilder vanillaPart, Style lastStyle, float scale) {
        if (!vanillaPart.isEmpty() && lastStyle != null) {
            vanillaParts.add(OrderedText.styledForwardsVisitedString(vanillaPart.toString(), lastStyle));
            vanillaPart.setLength(0);
        }
        if (vanillaParts.isEmpty()) return;
        OrderedText merged = vanillaParts.size() == 1 ? vanillaParts.get(0) : OrderedText.concat(List.copyOf(vanillaParts));
        vanillaParts.clear();
        runs.add(new TagTextRun(Style.EMPTY, "", merged, mc.textRenderer.getWidth(merged) * scale));
    }

    private record TagLabel(List<TagTextRun> runs, float width) {}

    private record TagTextRun(Style style, String text, OrderedText glyphs, float width) {}

    private static TagFontMetrics tagFontMetrics(FontRenderer font) {
        TagFontMetrics metrics = TAG_FONT_METRICS.get(font);
        if (metrics == null) {
            FontRenderer.TextBounds bounds = font.getStringBounds("НруAg");
            float height = bounds.height();
            float centerY = bounds.y() + height * 0.5F;
            float vanillaScale = java.lang.Math.min(1.0F, (height + 2.0F) / mc.textRenderer.fontHeight);
            metrics = new TagFontMetrics(height, centerY, vanillaScale, mc.textRenderer.fontHeight * vanillaScale);
            TAG_FONT_METRICS.put(font, metrics);
        }
        return metrics;
    }

    private record TagFontMetrics(float height, float centerY, float vanillaScale, float vanillaBoxHeight) {}

    private static float vanillaTagScale(FontRenderer font) {
        return tagFontMetrics(font).vanillaScale();
    }

    private static float tagTextHeight(FontRenderer font) {
        return tagFontMetrics(font).height();
    }

    private static void drawTagText(MatrixStack matrix, FontRenderer font, String text, float x, float top,
                                    float height, int color) {
        float y = top + height * 0.5F - tagFontCenterY(font) - Render2DUtil.getTextYOffset();
        font.drawString(matrix, text, x, y, color);
    }

    private static float tagFontCenterY(FontRenderer font) {
        return tagFontMetrics(font).centerY();
    }

    private static FontRenderer.TextBounds centeredTagBounds(FontRenderer font, String text) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        return new FontRenderer.TextBounds(bounds.x(), bounds.y() - tagFontCenterY(font), bounds.width(), bounds.height());
    }

    private static FontRenderer.TextBounds measureTagLabel(FontRenderer font, TagLabel label) {
        FontRenderer.TextBounds bounds = new FontRenderer.TextBounds(0.0F, 0.0F, 0.0F, 0.0F);
        float cursor = 0.0F;
        for (TagTextRun run : label.runs()) {
            FontRenderer.TextBounds runBounds;
            if (run.glyphs() != null) {
                float height = tagFontMetrics(font).vanillaBoxHeight();
                runBounds = new FontRenderer.TextBounds(0.0F, -height * 0.5F, run.width(), height);
            } else {
                runBounds = centeredTagBounds(tagRunFont(font, run.style()), run.text());
            }
            bounds = mergeTagBounds(bounds, runBounds, cursor);
            cursor += run.width();
        }
        return bounds;
    }

    private static FontRenderer.TextBounds mergeTagBounds(FontRenderer.TextBounds left,
                                                           FontRenderer.TextBounds right, float offsetX) {
        if (right.width() <= 0.0F) return left;
        float rightX = right.x() + offsetX;
        if (left.width() <= 0.0F) {
            return new FontRenderer.TextBounds(rightX, right.y(), right.width(), right.height());
        }
        float x = java.lang.Math.min(left.x(), rightX);
        float y = java.lang.Math.min(left.y(), right.y());
        float maxX = java.lang.Math.max(left.x() + left.width(), rightX + right.width());
        float maxY = java.lang.Math.max(left.y() + left.height(), right.y() + right.height());
        return new FontRenderer.TextBounds(x, y, maxX - x, maxY - y);
    }

    private static FontRenderer tagRunFont(FontRenderer font, Style style) {
        return style.isBold() ? Fonts.getSize(font.getFont().getSize(), Fonts.Type.INTER_BOLD) : font;
    }

    private static void drawTagText(MatrixStack matrix, FontRenderer font, TagLabel label, float x, float top,
                                      float height, int color) {
        float cursor = x;
        for (TagTextRun run : label.runs()) {
            if (run.glyphs() != null) {
                drawVanillaTagRun(matrix, font, run, cursor, top, height, color);
            } else {
                drawCustomTagRun(matrix, tagRunFont(font, run.style()), run, cursor, top, height, color);
            }
            cursor += run.width();
        }
    }

    private static void drawVanillaTagRun(MatrixStack matrix, FontRenderer font, TagTextRun run, float x, float top,
                                          float height, int color) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null) return;
        float scale = vanillaTagScale(font);
        var transform = matrix.peek().getPositionMatrix();
        var pose = context.getMatrices();
        pose.pushMatrix();
        try {
            pose.set(transform.m00(), transform.m01(), transform.m10(), transform.m11(), transform.m30(), transform.m31());
            pose.translate(x, top + (height - mc.textRenderer.fontHeight * scale) * 0.5F);
            pose.scale(scale, scale);
            context.drawText(mc.textRenderer, run.glyphs(),
                    0, 0, Render2DUtil.applyRenderAlpha(color), false);
        } finally {
            pose.popMatrix();
        }
    }

    private static void drawCustomTagRun(MatrixStack matrix, FontRenderer runFont, TagTextRun run, float x, float top,
                                         float height, int color) {
        Style style = run.style();
        int runColor = style.getColor() == null ? color : color & 0xFF000000 | style.getColor().getRgb();
        drawTagText(matrix, runFont, run.text(), x, top, height, runColor);
    }

    private void collectItemColumn(ItemEntity entity, ProjectedTag projected, boolean grouped) {
        DroppedItemTag tag = getDroppedItemTag(entity.getStack(), true);
        if (tag == null) return;
        // Pool indices preserve first appearance in the far-to-near list.
        long key = grouped ? entity.getBlockPos().asLong() : 0L;
        DroppedItemColumn column = grouped ? itemColumns.get(key) : null;
        if (column == null) {
            int index = itemColumnCount++;
            if (index == itemColumnPool.size()) itemColumnPool.add(new DroppedItemColumn());
            column = itemColumnPool.get(index);
            column.bounds = projected.bounds;
            if (grouped) itemColumns.put(key, column);
        }
        column.width = java.lang.Math.max(column.width, ITEM_NAME_X + tag.width() + ITEM_COLUMN_PADDING);
        column.height += tag.height();
        projected.itemTag = tag;
        if (!column.unsorted && !column.rows.isEmpty()
                && column.rows.getLast().entity.getId() > projected.entity.getId()) column.unsorted = true;
        column.rows.add(projected);
    }

    private void clearItemColumns() {
        for (int i = 0; i < itemColumnCount; i++) {
            DroppedItemColumn column = itemColumnPool.get(i);
            column.rows.clear();
            column.unsorted = false;
            column.width = column.height = 0.0F;
            column.bounds = null;
        }
        itemColumnCount = 0;
        itemColumns.clear();
    }

    private void drawItemColumns(DrawContext context, MatrixStack matrix) {
        String position = itemTagPosition.getSelected();
        int viewportHeight = context.getScaledWindowHeight();
        boolean darkTags = frameDarkTags;
        int viewportWidth = context.getScaledWindowWidth();
        for (int i = 0; i < itemColumnCount; i++) {
            DroppedItemColumn column = itemColumnPool.get(i);
            if (column.unsorted) column.rows.sort(ITEM_ROW_ORDER);
            float height = column.height;
            float width = column.width;
            Vector4d bounds = column.bounds;
            float x = switch (position) {
                case "Слева", "Сверху слева", "Снизу слева" -> (float) bounds.x - width - 2.0F;
                case "Справа", "Сверху справа", "Снизу справа" -> (float) bounds.z + 2.0F;
                default -> (float) ProjectionUtil.centerX(bounds) - width * 0.5F;
            };
            float y = switch (position) {
                case "Снизу", "Снизу слева", "Снизу справа" -> (float) bounds.w + 2.0F;
                case "Слева", "Справа", "По центру" -> (float) ((bounds.y + bounds.w) * 0.5D) - height * 0.5F;
                default -> (float) bounds.y - height - 2.0F;
            };
            x = java.lang.Math.clamp(x, 0.0F, java.lang.Math.max(0.0F, viewportWidth - width));
            y = java.lang.Math.clamp(y, 0.0F, java.lang.Math.max(0.0F, viewportHeight - height));
            if (darkTags) {
                drawEntityTagBackground(matrix, x, y, width, height);
            } else {
                drawTagPanel(matrix, x, y, width, height, 2.5F, 0xC614151D);
            }
            for (int j = 0; j < column.rows.size(); j++) {
                ProjectedTag row = column.rows.get(j);
                if (y > viewportHeight + 2.0F) break;
                DroppedItemTag tag = row.itemTag;
                float dividerHeight = 4.0F;
                drawRoundRect(matrix, x + ITEM_DIVIDER_X, y + (tag.height() - dividerHeight) * 0.5F,
                        0.5F, dividerHeight, 0.25F, 0x48FFFFFF);
                Render2DUtil.defaultDrawStack(context, ((ItemEntity) row.entity).getStack(), x + ITEM_COLUMN_PADDING - 1.0F,
                        y + (tag.height() - ITEM_ICON_SIZE) * 0.5F - 1.0F,
                        false, true, ITEM_ICON_SIZE / 16.0F);
                drawTagText(matrix, tag.font(), tag.text(), x + ITEM_NAME_X, y, tag.height(), 0xFFFFFFFF);
                y += tag.height();
            }
        }
    }

    private static final class DroppedItemColumn {
        private boolean unsorted;
        private Vector4d bounds;
        private float width;
        private float height;
        private final List<ProjectedTag> rows = new ArrayList<>();
    }

    private List<Text> contentLines(ItemStack stack) {
        List<ItemStack> inside = new ArrayList<>();
        ContainerComponent container = stack.get(DataComponentTypes.CONTAINER);
        if (container != null) container.streamNonEmpty().forEach(inside::add);
        BundleContentsComponent bundle = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
        if (bundle != null) bundle.stream().filter(item -> !item.isEmpty()).forEach(inside::add);
        if (inside.isEmpty()) return List.of();
        if (inside.stream().allMatch(item -> item.isOf(net.minecraft.item.Items.PAPER) && item.getComponentChanges().isEmpty())) {
            return List.of();
        }

        Map<String, ContentGroup> groups = new LinkedHashMap<>();
        for (ItemStack item : inside) {
            MutableText name = item.getName().copy();
            boolean colored = name.getStyle().getColor() != null;
            if (!colored) name = name.formatted(item.getRarity().getFormatting());
            String key = sanitizeNametagText(name.getString());
            if (key.isEmpty()) continue;
            boolean special = colored || isDonationItem(item) || item.getRarity() != Rarity.COMMON;
            ContentGroup group = groups.computeIfAbsent(key, ignored -> new ContentGroup());
            group.name = name;
            group.count += item.getCount();
            group.special |= special;
        }
        List<ContentGroup> sorted = new ArrayList<>(groups.values());
        sorted.sort(Comparator.comparing((ContentGroup group) -> !group.special).thenComparing(group -> -group.count));

        List<Text> lines = new ArrayList<>();
        int shown = java.lang.Math.min(sorted.size(), CONTENT_LINES);
        for (int i = 0; i < shown; i++) {
            ContentGroup group = sorted.get(i);
            MutableText line = group.name.copy();
            if (group.count > 1) line.append(Text.literal(" x" + group.count).formatted(Formatting.GRAY));
            lines.add(line);
        }
        if (sorted.size() > shown) {
            lines.add(Text.literal("и ещё " + (sorted.size() - shown)).formatted(Formatting.GRAY));
        }
        return lines;
    }

    private static final class ContentGroup {
        MutableText name;
        int count;
        boolean special;
    }

    private double drawHandTag(MatrixStack matrix, ItemStack stack, double centerX, double bottom) {
        if (stack.isEmpty()) return bottom;
        ItemTagEntry tag = getItemTag(stack);
        if (tag.empty) return bottom;

        float lineStep = tag.boxHeight + 0.5F;
        float width = java.lang.Math.max(tag.width, tag.contentWidth);
        float height = tag.boxHeight + tag.contentLines.size() * lineStep;
        float left = (float) centerX - width * 0.5F - 2.0F;
        float top = (float) bottom + 2.0F;
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        drawEntityTagBackground(matrix, left, top, width + 4.0F, height);
        drawTagText(matrix, font, tag.name, (float) centerX - tag.width * 0.5F, top, tag.boxHeight, 0xFFFFFFFF);
        float y = top + lineStep;
        for (TagLabel line : tag.contentLines) {
            drawTagText(matrix, font, line, (float) centerX - line.width() * 0.5F, y, tag.boxHeight, 0xFFFFFFFF);
            y += lineStep;
        }
        return top + height;
    }

    private record DroppedItemTag(boolean enlarge, boolean displayName, boolean columns, Language language, FontRenderer font,
                                  TagLabel text, float height) {
        private float width() {
            return text.width();
        }
    }


    private static final class ItemTagEntry {
        long verifiedFrame = -1L;
        ItemStack snapshot;
        ItemStack armorPlainStack;
        ItemStack armorDurabilityStack;
        GuiItemState armorRenderState;
        ClientWorld armorRenderWorld;
        boolean armorRenderFunTime;
        long armorRenderFrame = -1L;
        String armorRenderName;
        DroppedItemTag dropped;
        Language language;
        Language accessoryLanguage;
        String accessoryName;
        Language crusherLanguage;
        boolean crusher;
        TagLabel name;
        float width;
        float boxHeight;
        boolean empty;
        List<TagLabel> contentLines;
        float contentWidth;
    }

    private void drawTntText(MatrixStack matrix, TntEntity tnt, double startX, double startY) {
        Text text = tnt.getStyledDisplayName();
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        Language language = Language.getInstance();
        TntTagEntry entry = tntTagCache.getAndMoveToLast(tnt.getId());
        if (entry == null || entry.language != language
                || (entry.sourceName != text && !text.equals(entry.sourceName))) {
            if (entry == null) {
                entry = new TntTagEntry();
                if (tntTagCache.size() >= 512) tntTagCache.removeFirst();
                tntTagCache.put(tnt.getId(), entry);
            }
            entry.sourceName = text;
            entry.language = language;
            entry.label = layoutTagText(font, text);
            entry.width = entry.label.width();
            entry.height = tagTextHeight(font) + 3.0F;
        }
        float left = (float) startX - entry.width * 0.5F;
        float top = (float) startY - entry.height;
        drawEntityTagBackground(matrix, left - 2.0F, top, entry.width + 4.0F, entry.height);
        drawTagText(matrix, font, entry.label, left, top, entry.height, 0xFFFFFFFF);
    }

    private static final class TntTagEntry {
        Text sourceName;
        Language language;
        TagLabel label;
        float width;
        float height;
    }

    private void drawText(MatrixStack matrix, Text text, double startX, double startY) {
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        TagLabel label = layoutTagText(font, text);
        float width = label.width();
        float height = tagTextHeight(font) + 3.0F;
        float left = (float) startX - width * 0.5F;
        float top = (float) startY - height;
        drawEntityTagBackground(matrix, left - 2.0F, top, width + 4.0F, height);
        drawTagText(matrix, font, label, left, top, height, 0xFFFFFFFF);
    }

    private void drawHealthTag(MatrixStack matrix, NametagEntry tag, float centerX, float bottom, boolean friend) {
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        FontRenderer.TextBounds bounds = tag.bounds;
        float left = centerX - bounds.width() * 0.5F;
        float top = bottom - tag.boxHeight;
        float padding = frameDarkTags ? 4.0F : 2.0F;
        drawEntityTagBackground(matrix, left - padding, top, bounds.width() + padding * 2.0F, tag.boxHeight, friend);

        float textX = left - bounds.x();
        float textTop = top - bounds.y() - bounds.height() * 0.5F;
        drawTagText(matrix, font, tag.text, textX, textTop, tag.boxHeight, 0xFFFFFFFF);
        drawTagText(matrix, font, tag.healthText, textX + tag.healthX, textTop, tag.boxHeight, 0xFFFF5555);
    }

    private void drawEffects(MatrixStack matrix, PlayerEntity player, FontRenderer font, double centerX, float top) {
        Collection<StatusEffectInstance> effects = trackedEffects(player);
        if (effects.isEmpty()) return;
        float paddingX = 2.0F;
        float paddingY = 2.0F;
        Language language = Language.getInstance();
        if (effectVisualLanguage != language || effectVisualFont != font) {
            effectVisualCache.clear();
            effectVisualLanguage = language;
            effectVisualFont = font;
        }
        if (effectDurationFont != font) {
            effectDurationCache.clear();
            effectDurationFont = font;
        }
        float rowTop = top;
        int rowCount = 0;
        for (StatusEffectInstance effect : effects) {
            StatusEffect type = effect.getEffectType().value();
            int amplifier = effect.getAmplifier();
            Int2ObjectOpenHashMap<EffectVisual> byAmp = effectVisualCache.get(type);
            if (byAmp == null) {
                byAmp = new Int2ObjectOpenHashMap<>(4);
                effectVisualCache.put(type, byAmp);
            }
            EffectVisual visual = byAmp.get(amplifier);
            if (visual == null) {
                String label = type.getName().getString() + (amplifier > 0 ? " " + roman(amplifier + 1) : "");
                float labelWidth = font.getStringWidth(label);
                float height = font.getStringHeight(label) / 2.15F + paddingY * 2.0F;
                visual = new EffectVisual(label, labelWidth, height, effectColor(effect));
                byAmp.put(amplifier, visual);
            }
            String duration;
            float durationWidth;
            if (effect.isInfinite()) {
                duration = "";
                durationWidth = 0.0F;
            } else {
                int ticks = effects == mergedEffects ? mergedDurations.getInt(rowCount) : effect.getDuration();
                int seconds = java.lang.Math.max(1, ticks / 20);
                EffectDurationVisual cachedDuration = effectDurationCache.getAndMoveToLast(seconds);
                if (cachedDuration == null) {
                    String text = " " + StringUtil.getDuration(seconds);
                    cachedDuration = new EffectDurationVisual(text, font.getStringWidth(text));
                    if (effectDurationCache.size() >= 1024) effectDurationCache.removeFirst();
                    effectDurationCache.put(seconds, cachedDuration);
                }
                duration = cachedDuration.text();
                durationWidth = cachedDuration.width();
            }
            float width = visual.labelWidth() + durationWidth;
            float height = visual.height();
            float posX = (float) (centerX - width / 2.0F);
            EffectRow row;
            if (rowCount == pendingEffectRows.size()) {
                row = new EffectRow();
                pendingEffectRows.add(row);
            } else {
                row = pendingEffectRows.get(rowCount);
            }
            row.x = posX;
            row.y = rowTop;
            row.width = width;
            row.height = height;
            row.visual = visual;
            row.duration = duration;
            rowCount++;
            rowTop += height + 1.0F;
        }
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < rowCount; i++) {
            EffectRow row = pendingEffectRows.get(i);
            minX = java.lang.Math.min(minX, row.x - paddingX);
            maxX = java.lang.Math.max(maxX, row.x + row.width + paddingX);
        }
        if (maxX > minX && rowTop - 1.0F > top) {
            reserveTagArea(matrix, minX, top, maxX - minX, (rowTop - 1.0F) - top);
        }
        for (int i = 0; i < rowCount; i++) {
            EffectRow row = pendingEffectRows.get(i);
            drawEntityTagBackground(matrix, row.x - paddingX, row.y, row.width + paddingX * 2.0F, row.height, false, false);
        }
        for (int i = 0; i < rowCount; i++) {
            EffectRow row = pendingEffectRows.get(i);
            float textY = row.y + paddingY + 0.5F;
            font.drawString(matrix, row.visual.label(), row.x, textY, row.visual.color());
            if (!row.duration.isEmpty()) {
                font.drawString(matrix, row.duration, row.x + row.visual.labelWidth(), textY, 0xFFB4B8C4);
            }
            row.visual = null;
            row.duration = null;
        }
    }

    private final List<EffectRow> pendingEffectRows = new ArrayList<>(8);

    private static final class EffectRow {
        float x;
        float y;
        float width;
        float height;
        EffectVisual visual;
        String duration;
    }

    private record EffectVisual(String label, float labelWidth, float height, int color) {
    }

    private record EffectDurationVisual(String text, float width) {
    }

    private static int effectColor(StatusEffectInstance effect) {
        int rgb = effect.getEffectType().value().getColor();
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        int max = java.lang.Math.max(r, java.lang.Math.max(g, b));
        if (max < 200) {
            float lift = 0.45F;
            r += (int) ((255 - r) * lift);
            g += (int) ((255 - g) * lift);
            b += (int) ((255 - b) * lift);
        }
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static String roman(int number) {
        return switch (number) {
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            case 8 -> "VIII";
            case 9 -> "IX";
            case 10 -> "X";
            default -> String.valueOf(number);
        };
    }

    private static String tagHealth(LivingEntity entity) {
        float health = PlayerIntersectionUtil.getHealth(entity);
        return !Float.isFinite(health) || health < 0.0F ? "Неизвестно" : "[" + (int) health + "]";
    }

    public void drawTagBackground(MatrixStack matrix, float x, float y, float width, float height) {
        drawTagBackground(matrix, x, y, width, height, false);
    }

    public void drawTagBackground(MatrixStack matrix, float x, float y, float width, float height, boolean friend) {
        int background = ColorUtil.getColor(0, tagOpacity.getValue());
        if (friend) background = (background & 0xFF000000) | FRIEND_TAG_RGB;
        drawTagPanel(matrix, x, y, width, height, 2.0F, background);
    }

    private void drawEntityTagBackground(MatrixStack matrix, float x, float y, float width, float height) {
        drawEntityTagBackground(matrix, x, y, width, height, false);
    }

    private static double computeShimmerCycle() {
        return (double) java.lang.Math.floorMod(System.nanoTime(), TAG_SHIMMER_PERIOD) / TAG_SHIMMER_PERIOD;
    }

    private int darkTagBackgroundColor() {
        float settingOpacity = tagOpacity.getValue();
        if (cachedDarkOpacityValue != settingOpacity) {
            float opacity = 1.0F - (float) java.lang.Math.pow(1.0F - settingOpacity, 5.0D);
            cachedDarkBackground = ColorUtil.multAlpha(0xF20C0C0D, opacity);
            cachedDarkOpacityValue = settingOpacity;
        }
        return cachedDarkBackground;
    }

    private void drawEntityTagBackground(MatrixStack matrix, float x, float y, float width, float height, boolean friend) {
        drawEntityTagBackground(matrix, x, y, width, height, friend, true);
    }

    private void drawEntityTagBackground(MatrixStack matrix, float x, float y, float width, float height, boolean friend, boolean reserve) {
        if (!frameDarkTags) {
            int background = frameSlotBackgroundColor;
            if (friend) background = (background & 0xFF000000) | FRIEND_TAG_RGB;
            if (reserve) drawTagPanel(matrix, x, y, width, height, 2.0F, background);
            else drawTagPanelUnreserved(matrix, x, y, width, height, 2.0F, background);
            return;
        }
        int background = darkTagBackgroundColor();
        float radius = java.lang.Math.min(6.0F, height * 0.31F);
        if (reserve) reserveTagArea(matrix, x, y, width, height);
        double shimmerCycle = frameShimmerCycle >= 0.0D ? frameShimmerCycle : computeShimmerCycle();
        if (!ShapeShaderRenderer.renderDarkTag(matrix, x, y, width, height, radius, background, shimmerCycle)) {
            rectangle.render(ShapeProperties.create(matrix, x, y, width, height).round(radius).color(background).build());
        }
    }

    private void drawTagPanel(MatrixStack matrix, float x, float y, float width, float height, float radius, int background) {
        reserveTagArea(matrix, x, y, width, height);
        drawTagPanelUnreserved(matrix, x, y, width, height, radius, background);
    }

    private void drawTagPanelUnreserved(MatrixStack matrix, float x, float y, float width, float height, float radius, int background) {
        drawRoundRect(matrix, x, y, width, height, radius, background);
    }

    private void drawRoundRect(MatrixStack matrix, float x, float y, float width, float height, float radius, int color) {
        if (!ShapeShaderRenderer.renderRoundRect(matrix, x, y, width, height, radius, radius, radius, radius, 0.0F,
                color, color, color, color)) {
            rectangle.render(ShapeProperties.create(matrix, x, y, width, height).round(radius).color(color).build());
        }
    }

    private NametagEntry getCachedTag(PlayerEntity player, boolean friend, long now,
                                      boolean prefixVisible, boolean accessoryVisible) {
        NametagEntry entry = nametagCache.getAndMoveToLast(player.getId());
        boolean bot = AntiBot.isBot(player);
        net.minecraft.scoreboard.AbstractTeam team = player.getScoreboardTeam();
        ItemStack mainHand = player.getMainHandStack();
        ItemStack offHand = player.getOffHandStack();
        if (entry != null && entry.friend == friend && entry.accessoryVisible == accessoryVisible
                && entry.prefixVisible == prefixVisible && entry.bot == bot && entry.team == team
                && entry.lastMainHand == mainHand && entry.lastOffHand == offHand
                && now - entry.time < NAMETAG_REFRESH_MS) {
            updateTagHealth(entry, Fonts.getSize(TAG_FONT_SIZE), player);
            return entry;
        }
        if (entry == null) {
            entry = new NametagEntry();
            if (nametagCache.size() >= 512) nametagCache.removeFirst();
            nametagCache.put(player.getId(), entry);
        }
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        updateTag(entry, font, getTextPlayer(player, friend, entry, bot, prefixVisible, accessoryVisible), player);
        entry.friend = friend;
        entry.accessoryVisible = accessoryVisible;
        entry.prefixVisible = prefixVisible;
        entry.bot = bot;
        entry.team = team;
        entry.lastMainHand = mainHand;
        entry.lastOffHand = offHand;
        entry.time = now + ((player.getId() & 7) * 25L);
        return entry;
    }

    private NametagEntry getCachedLivingTag(LivingEntity living, long now) {
        NametagEntry entry = livingTagCache.getAndMoveToLast(living.getId());
        if (entry != null && now - entry.time < NAMETAG_REFRESH_MS) {
            updateTagHealth(entry, Fonts.getSize(TAG_FONT_SIZE), living);
            return entry;
        }
        if (entry == null) {
            entry = new NametagEntry();
            if (livingTagCache.size() >= 1024) livingTagCache.removeFirst();
            livingTagCache.put(living.getId(), entry);
        }
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        updateTag(entry, font, living.getDisplayName(), living);
        entry.time = now;
        return entry;
    }

    private void updateTag(NametagEntry entry, FontRenderer font, Text name, LivingEntity living) {
        Language language = Language.getInstance();
        boolean nameChanged = entry.language != language || !name.equals(entry.sourceName);
        if (nameChanged) {
            entry.sourceName = name;
            entry.language = language;
            entry.text = layoutTagText(font, name);
            entry.nameBounds = measureTagLabel(font, entry.text);
        }
        updateTagHealth(entry, font, living, nameChanged);
    }

    private static void updateTagHealth(NametagEntry entry, FontRenderer font, LivingEntity living) {
        updateTagHealth(entry, font, living, false);
    }

    private static void updateTagHealth(NametagEntry entry, FontRenderer font, LivingEntity living, boolean force) {
        float health = PlayerIntersectionUtil.getHealth(living);
        int encodedHealth = (!Float.isFinite(health) || health < 0.0F) ? -1 : (int) health;
        if (force || entry.lastHealth != encodedHealth) {
            entry.lastHealth = encodedHealth;
            entry.healthText = encodedHealth < 0 ? "Неизвестно" : "[" + encodedHealth + "]";
            FontRenderer.TextBounds healthBounds = centeredTagBounds(font, entry.healthText);
            entry.healthX = entry.nameBounds.x() + entry.nameBounds.width() + HEALTH_GAP - healthBounds.x();
            entry.bounds = mergeTagBounds(entry.nameBounds, healthBounds, entry.healthX);
            entry.boxHeight = java.lang.Math.max(tagTextHeight(font), entry.bounds.height()) + 3.0F;
        }
    }

    private static final class NametagEntry {
        Text sourceName;
        Language language;
        TagLabel text;
        FontRenderer.TextBounds nameBounds;
        FontRenderer.TextBounds bounds;
        String healthText = "";
        int lastHealth = Integer.MIN_VALUE;
        float healthX;
        float boxHeight;
        boolean friend;
        boolean accessoryVisible;
        boolean prefixVisible;
        boolean bot;
        net.minecraft.scoreboard.AbstractTeam team;
        ItemStack lastMainHand;
        ItemStack lastOffHand;
        String rawProfileName;
        String sanitizedProfileName;
        String sanitizedProfileNameLower;
        long time;
    }

    private MutableText getTextPlayer(PlayerEntity player, boolean friend) {
        return getTextPlayer(player, friend, null, AntiBot.isBot(player),
                playerSetting.isSelected("Prefix"), showAccessory.isValue());
    }

    private MutableText getTextPlayer(PlayerEntity player, boolean friend, NametagEntry cache,
                                      boolean bot, boolean prefixVisible, boolean accessoryVisible) {

        MutableText text = Text.empty();
        if (friend) text.append(Text.literal("[F]").formatted(Formatting.GREEN)).append(" ");
        if (bot) {
            text.append(Text.literal("[BOT]").formatted(Formatting.DARK_RED)).append(" ");
        }

        String rawName = player.getName().getString();
        String profileName;
        String profileNameLower;
        if (cache != null && rawName.equals(cache.rawProfileName) && cache.sanitizedProfileName != null) {
            profileName = cache.sanitizedProfileName;
            profileNameLower = cache.sanitizedProfileNameLower;
        } else {
            profileName = sanitizeNametagText(rawName).trim();
            profileNameLower = profileName.toLowerCase(Locale.ROOT);
            if (cache != null) {
                cache.rawProfileName = rawName;
                cache.sanitizedProfileName = profileName;
                cache.sanitizedProfileNameLower = profileNameLower;
            }
        }

        if (prefixVisible) {
            text.append(getVanillaNametag(player, profileName, profileNameLower));
        } else {
            Formatting nameColor = player.getScoreboardTeam() != null
                    && player.getScoreboardTeam().getColor() != Formatting.RESET
                    ? player.getScoreboardTeam().getColor()
                    : Formatting.WHITE;
            text.append(Text.literal(profileName).formatted(nameColor));
        }

        if (accessoryVisible) {
            ItemStack accessory = player.getOffHandStack();
            String name = accessoryName(accessory);
            if (name.isEmpty()) {
                accessory = player.getMainHandStack();
                name = accessoryName(accessory);
            }
            if (!name.isEmpty()) {
                String label = shortAccessoryLabel(name);
                if (label != null) {
                    text.append(" ").append(Text.literal("[" + label + "]").formatted(Formatting.RED));
                } else {
                    text.append(" [").append(accessoryDisplayName(accessory, name).copy()).append("]");
                }
            }
        }
        return text;
    }

    private static String shortAccessoryLabel(String name) {
        String normalized = name.toLowerCase(Locale.ROOT);
        if (normalized.contains("крушител") || normalized.contains("crusher") || normalized.contains("kryshitela")) {
            return "KRYSHITELA";
        }
        if (normalized.contains("арес") || normalized.contains("ares")) return "ARESA";
        if (normalized.contains("бести") || normalized.contains("bestia") || normalized.contains("beast")) return "BESTIA";
        return null;
    }

    private Text getVanillaNametag(PlayerEntity player, String profileName, String profileNameLower) {
        Text vanillaName = player.getDisplayName();
        MutableText result;

        if (vanillaName != null && !vanillaName.getString().isBlank()) {
            result = vanillaName.copy();
        } else {
            result = Team.decorateName(player.getScoreboardTeam(), player.getName().copy());
        }

        String visibleNametag = sanitizeNametagText(result.getString()).trim();
        if (!profileName.isEmpty()
                && !visibleNametag.toLowerCase(Locale.ROOT).contains(profileNameLower)) {
            Formatting nameColor = player.getScoreboardTeam() != null
                    && player.getScoreboardTeam().getColor() != Formatting.RESET
                    ? player.getScoreboardTeam().getColor()
                    : Formatting.WHITE;
            if (!visibleNametag.isEmpty()) result.append(" ");
            result.append(Text.literal(profileName).formatted(nameColor));
        }
        return result;
    }

    private static String sanitizeNametagText(String text) {
        if (text == null || text.isEmpty()) return "";
        StringBuilder builder = new StringBuilder();
        for (int offset = 0; offset < text.length(); ) {
            int codePoint = text.codePointAt(offset);
            int charCount = Character.charCount(codePoint);
            if (codePoint == '\u00A7' && offset + charCount < text.length()) {
                offset += charCount + Character.charCount(text.codePointAt(offset + charCount));
                continue;
            }
            if (!isIconOrBrokenGlyph(codePoint)) {
                builder.appendCodePoint(codePoint);
            }
            offset += charCount;
        }
        return normalizeWhitespace(builder.toString());
    }

    private static String normalizeWhitespace(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && text.charAt(start) <= ' ') start++;
        while (end > start && text.charAt(end - 1) <= ' ') end--;
        if (start == end) return "";

        StringBuilder normalized = new StringBuilder(end - start);
        boolean whitespace = false;
        for (int i = start; i < end; i++) {
            char character = text.charAt(i);
            boolean currentWhitespace = character == ' ' || character >= '\t' && character <= '\r';
            if (currentWhitespace) {
                whitespace = true;
            } else {
                if (whitespace && !normalized.isEmpty()) normalized.append(' ');
                normalized.append(character);
                whitespace = false;
            }
        }
        return normalized.toString();
    }

    private static boolean isIconOrBrokenGlyph(int codePoint) {
        return codePoint >= 0xE000 && codePoint <= 0xF8FF
                || codePoint == 0xFFFD
                || codePoint == '\u00C2';
    }

    private String accessoryName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        ItemTagEntry entry = getItemEntry(stack);
        Language language = Language.getInstance();
        if (entry.accessoryLanguage != language) {
            entry.accessoryName = resolveAccessoryName(stack);
            entry.accessoryLanguage = language;
        }
        return entry.accessoryName;
    }

    private Text accessoryDisplayName(ItemStack stack, String name) {
        Text displayName = stack.getName();
        return displayName.getString().equals(stack.getItem().getName().getString())
                ? Text.literal(name).formatted(Formatting.GOLD) : displayName;
    }

    private String resolveAccessoryName(ItemStack stack) {
        StringBuilder visible = new StringBuilder();
        stack.getName().visit((style, part) -> {
            if (!style.isObfuscated()) visible.append(part);
            return Optional.empty();
        }, Style.EMPTY);
        String displayName = sanitizeNametagText(visible.toString());
        String normalized = displayName.toLowerCase(Locale.ROOT);
        for (String prefix : ACCESSORY_PREFIXES) {
            if (normalized.contains(prefix)) return displayName;
        }

        NbtComponent component = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (component == null) return "";
        String identifier = accessoryMetadataCache.getAndMoveToLast(component);
        if (identifier == null) {
            NbtCompound data = component.copyNbt();
            String raw = data.getString("don-item").orElse("");
            identifier = data.getInt("tslevel").orElse(0) > 0 || raw.startsWith("sphere-")
                    || raw.startsWith("talisman-") || raw.startsWith("orb-") ? raw : "";
            if (accessoryMetadataCache.size() >= 256) accessoryMetadataCache.removeFirst();
            accessoryMetadataCache.put(component, identifier);
        }
        if (identifier.isEmpty()) return "";
        if (!displayName.isBlank() && !displayName.equals(stack.getItem().getName().getString())) return displayName;
        if (identifier.startsWith("sphere-")) return "Сфера " + identifier.substring(7);
        if (identifier.startsWith("talisman-")) return "Талисман " + identifier.substring(9);
        if (identifier.startsWith("orb-")) return "Шар " + identifier.substring(4);
        return identifier;
    }

    private boolean isDonationItem(ItemStack stack) {
        return !accessoryName(stack).isEmpty();
    }
}
