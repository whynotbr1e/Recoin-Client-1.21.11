package ru.recoin.implement.features.modules.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.DrawContext;
import ru.recoin.common.util.render.MatrixStackCompat;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.ItemTags;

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
    transient ProjectionUtil.EntityProjection projection = new ProjectionUtil.EntityProjection();
    transient List<ProjectedTag> projectedTags = new ArrayList<>();
    transient List<ProjectedTag> tagPool = new ArrayList<>();
    transient List<Vector4f> pendingTagRects = new ArrayList<>();
    @lombok.experimental.NonFinal
    transient int pendingTagCount;
    transient Vector3f tagCorner = new Vector3f();
    @lombok.experimental.NonFinal
    transient DrawContext tagContext;
    @lombok.experimental.NonFinal
    transient boolean useTagLayers;
    @lombok.experimental.NonFinal
    transient boolean hasTagLayers;

    static long NAMETAG_REFRESH_MS = 150L;
    transient Map<Integer, NametagEntry> nametagCache = new HashMap<>();
    transient Map<Integer, NametagEntry> livingTagCache = new HashMap<>();
    transient List<EffectTracker> effectTrackers = new ArrayList<>();
    transient List<StatusEffectInstance> mergedEffects = new ArrayList<>();
    transient Reference2ObjectLinkedOpenHashMap<ItemStack, ItemTagEntry> itemTagCache = new Reference2ObjectLinkedOpenHashMap<>();
    transient Map<NbtComponent, String> accessoryMetadataCache = new IdentityHashMap<>();
    transient Long2ObjectLinkedOpenHashMap<DroppedItemColumn> itemColumns = new Long2ObjectLinkedOpenHashMap<>();
    transient List<DroppedItemColumn> itemColumnPool = new ArrayList<>();
    transient Map<EffectLabelKey, String> effectLabelCache = new HashMap<>();
    @lombok.experimental.NonFinal
    transient String effectLabelLanguage;
    @lombok.experimental.NonFinal
    transient net.minecraft.client.world.ClientWorld cachedWorld;
    @lombok.experimental.NonFinal
    transient boolean cachedSpecialSymbols = true;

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
    public void deactivate() {
        armorItems.clear();
        clearProjectedTags();
        pendingTagCount = 0;
        clearItemColumns();
        nametagCache.clear();
        livingTagCache.clear();
        itemTagCache.clear();
        accessoryMetadataCache.clear();
        effectLabelCache.clear();
        effectTrackers.clear();
        mergedEffects.clear();
        cachedWorld = null;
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
                if (entity != null) effectTrackers.removeIf(tracker -> tracker.entityId() == entity.getId());
            });
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.world == null || effectTrackers.isEmpty()) return;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.getActiveItem().isOf(Items.MILK_BUCKET) || player.getItemUseTimeLeft() != 1) continue;
            effectTrackers.removeIf(tracker -> tracker.entityId() == player.getId());
        }
    }

    private void recordSplash(BlockPos pos, PotionTracker.DonationPotion potion) {
        if (mc.world == null) return;
        Vec3d splash = pos.toCenterPos();
        Box area = new Box(pos.getX() - 4.0D, pos.getY() - 4.0D, pos.getZ() - 4.0D,
                pos.getX() + 5.0D, pos.getY() + 5.0D, pos.getZ() + 5.0D);
        for (PlayerEntity player : mc.world.getEntitiesByClass(PlayerEntity.class, area, LivingEntity::isAlive)) {
            Box box = player.getBoundingBox();
            double dx = splash.x - MathHelper.clamp(splash.x, box.minX, box.maxX);
            double dy = splash.y - MathHelper.clamp(splash.y, box.minY, box.maxY);
            double dz = splash.z - MathHelper.clamp(splash.z, box.minZ, box.maxZ);
            double factor = 1.0D - java.lang.Math.sqrt(dx * dx + dy * dy + dz * dz) / 4.0D;
            if (factor <= 0.0D) continue;
            List<StatusEffectInstance> effects = new ArrayList<>();
            for (StatusEffectInstance effect : PotionTrackerUtil.donationEffects(potion.displayName)) {
                int duration = java.lang.Math.max(0, MathHelper.floor(effect.getDuration() * factor + 0.5D));
                if (duration > 20) effects.add(new StatusEffectInstance(effect.getEffectType(), duration, effect.getAmplifier()));
            }
            if (!effects.isEmpty()) effectTrackers.add(new EffectTracker(List.copyOf(effects), player.getId(), player.age));
        }
    }

    private Collection<StatusEffectInstance> trackedEffects(LivingEntity living) {
        if (effectTrackers.isEmpty()) return living.getStatusEffects();
        mergedEffects.clear();
        for (int i = effectTrackers.size() - 1; i >= 0; i--) {
            EffectTracker tracker = effectTrackers.get(i);
            if (tracker.entityId() != living.getId()) continue;
            if (living.age < tracker.age()) {
                effectTrackers.remove(i);
                continue;
            }
            boolean alive = false;
            for (StatusEffectInstance effect : tracker.effects()) {
                int remaining = effect.getDuration() - java.lang.Math.max(0, living.age - tracker.age());
                if (remaining <= 0) continue;
                alive = true;
                StatusEffectInstance current = effect.getDuration() > 1_000_000 ? effect
                        : new StatusEffectInstance(effect.getEffectType(), remaining, effect.getAmplifier());
                mergeEffect(mergedEffects, current);
            }
            if (!alive) effectTrackers.remove(i);
        }
        if (mergedEffects.isEmpty()) return living.getStatusEffects();
        for (StatusEffectInstance effect : living.getStatusEffects()) {
            mergeEffect(mergedEffects, effect);
        }
        return mergedEffects;
    }

    private static void mergeEffect(List<StatusEffectInstance> effects, StatusEffectInstance effect) {
        for (int i = 0; i < effects.size(); i++) {
            StatusEffectInstance existing = effects.get(i);
            if (!existing.getEffectType().equals(effect.getEffectType())) continue;
            if (effect.getAmplifier() > existing.getAmplifier()
                    || effect.getAmplifier() == existing.getAmplifier() && effect.getDuration() > existing.getDuration()) {
                effects.set(i, effect);
            }
            return;
        }
        effects.add(effect);
    }

    private record EffectTracker(List<StatusEffectInstance> effects, int entityId, int age) {
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        if (mc.world == null || mc.player == null) {
            deactivate();
            return;
        }
        if (nametagCache.size() > 512) nametagCache.clear();
        if (livingTagCache.size() > 1024) livingTagCache.clear();
        if (cachedSpecialSymbols != specialSymbols.isValue()) {
            nametagCache.clear();
            livingTagCache.clear();
            itemTagCache.clear();
            cachedSpecialSymbols = specialSymbols.isValue();
        }
        if (cachedWorld != mc.world) {
            nametagCache.clear();
            livingTagCache.clear();
            effectTrackers.clear();
            itemTagCache.clear();
            accessoryMetadataCache.clear();
            cachedWorld = mc.world;
        }
        DrawContext context = e.getDrawContext();
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        projection.begin(e.getPartialTicks());
        beginTagBatch(context, Render2DUtil.isQueuedShapeActive());
        try {
            renderTags(context, matrix);
        } finally {
            try {
                if (hasTagLayers) {
                    submitTagElements();
                    GuiRenderFlusher.flush();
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
        pendingTagCount = 0;
    }

    public void endTagBatch() {
        tagContext = null;
        useTagLayers = false;
        hasTagLayers = false;
        pendingTagCount = 0;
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
            projectedTags.sort(FAR_FIRST);

            for (ProjectedTag projected : projectedTags) {
                PlayerEntity player = (PlayerEntity) projected.entity;
                Vector4d vec4d = projected.bounds;
                boolean friend = FriendUtils.isFriend(player);
                NametagEntry tag = getCachedTag(player, friend, now);

                if (flatBox) drawFlatBox(matrix, friend ? friendColor : clientColor, vec4d);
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

        for (Entity entity : mc.world.getEntities()) {
            boolean selected = entity instanceof ItemEntity && showItems
                    || entity instanceof TntEntity && showTnt
                    || entity instanceof LivingEntity living
                    && !(living instanceof PlayerEntity)
                    && shouldShowLiving(living, showMobs, showAnimals, showVillagers);
            if (selected) addProjectedTag(entity, cameraPos);
        }
        projectedTags.sort(FAR_FIRST);
        long livingNow = System.currentTimeMillis();
        boolean itemTagPanels = usesItemColumns();
        boolean stackItemTags = itemTagPanels && stackDroppedItems.isValue();

        for (ProjectedTag projected : projectedTags) {
            Entity entity = projected.entity;
            Vector4d vec4d = projected.bounds;
            if (entity instanceof ItemEntity item) {
                if (itemTagPanels) collectItemColumn(item, projected, stackItemTags);
                else drawDroppedItemTag(matrix, item.getStack(), (float) ProjectionUtil.centerX(vec4d), (float) vec4d.y);
            } else if (entity instanceof TntEntity tnt) {
                drawText(matrix, tnt.getStyledDisplayName(), ProjectionUtil.centerX(vec4d), vec4d.y);
            } else if (entity instanceof LivingEntity living) {
                drawFlatBox(matrix, getLivingColor(living), vec4d);
                NametagEntry tag = getCachedLivingTag(living, livingNow);
                drawHealthTag(matrix, tag, (float) ProjectionUtil.centerX(vec4d), (float) vec4d.y - 5.0F, false);
            }
        }
        if (itemTagPanels) drawItemColumns(context, matrix);
    }

    private void addProjectedTag(Entity entity, Vec3d cameraPos) {
        double distance = cameraPos.squaredDistanceTo(entity.getX(), entity.getY(), entity.getZ());
        if (distance < 1.0D) return;
        int index = projectedTags.size();
        if (index == tagPool.size()) tagPool.add(new ProjectedTag());
        ProjectedTag tag = tagPool.get(index);
        if (!projection.project(entity, tag.bounds) || ProjectionUtil.cantSee(tag.bounds)) return;
        tag.entity = entity;
        tag.distance = distance;
        projectedTags.add(tag);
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
        final Vector4d bounds = new Vector4d();
        Entity entity;
        double distance;
        DroppedItemTag itemTag;
    }

    public void reserveTagArea(MatrixStack matrix, float x, float y, float width, float height) {
        if (tagContext == null) return;
        Matrix4f position = matrix.peek().getPositionMatrix();
        position.transformPosition(x, y, 0.0F, tagCorner);
        float x1 = tagCorner.x;
        float y1 = tagCorner.y;
        position.transformPosition(x + width, y + height, 0.0F, tagCorner);
        float left = java.lang.Math.min(x1, tagCorner.x), top = java.lang.Math.min(y1, tagCorner.y);
        float right = java.lang.Math.max(x1, tagCorner.x), bottom = java.lang.Math.max(y1, tagCorner.y);
        for (int i = 0; i < pendingTagCount; i++) {
            Vector4f pending = pendingTagRects.get(i);
            if (left < pending.z && right > pending.x && top < pending.w && bottom > pending.y) {
                splitTagBatch();
                break;
            }
        }
        if (pendingTagCount == pendingTagRects.size()) pendingTagRects.add(new Vector4f());
        pendingTagRects.get(pendingTagCount++).set(left, top, right, bottom);
    }

    private void splitTagBatch() {
        submitTagElements();
        if (useTagLayers) {
            tagContext.createNewRootLayer();
            hasTagLayers = true;
        } else {
            GuiRenderFlusher.flush();
        }
        pendingTagCount = 0;
    }

    private void submitTagElements() {
        Render2DUtil.onRender(tagContext);
        tagContext.drawDeferredElements();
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
            return isNaked(player) ? entityType.isSelected("Naked Player") : entityType.isSelected("Player");
        }

        return shouldShowLiving(entity,
                entityType.isSelected("Mob"),
                entityType.isSelected("Animal"),
                entityType.isSelected("Villager"));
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

    private boolean isCrusher(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ItemTagEntry entry = getItemEntry(stack);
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
        boolean darkTags = drawBackground && isDarkTagStyle();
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
        for (int i = 0; i < armorItems.size(); i++) {
            ItemStack stack = armorItems.get(i);
            float slotX = startX + i * step;
            if (drawBackground && !darkTags) drawTagBackground(matrix, slotX, top, blockSize, blockSize);
            if (highlightArmor && isCrusher(stack)) {
                rectangle.render(ShapeProperties.create(matrix, slotX, top, blockSize, blockSize)
                        .round(darkTags ? 2.0F : 0.0F).color(CRUSHER_SLOT).build());
            }
            Render2DUtil.defaultDrawStack(context, funTimeDurability ? getDurabilityStack(stack) : stack,
                    slotX + itemInset, top + itemInset, false, true, itemScale);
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
        if (entry == null || entry.snapshot.getCount() != stack.getCount()
                || !ItemStack.areItemsAndComponentsEqual(entry.snapshot, stack)) {
            if (entry == null && itemTagCache.size() >= ITEM_TAG_CACHE_LIMIT) itemTagCache.removeFirst();
            entry = new ItemTagEntry();
            entry.snapshot = stack.copy();
            itemTagCache.put(stack, entry);
        }
        return entry;
    }

    private ItemStack getDurabilityStack(ItemStack stack) {
        ItemTagEntry entry = getItemEntry(stack);
        if (entry.durabilityStack == null) {
            entry.durabilityStack = FunTimeDurabilityUtil.forVanillaBar(entry.snapshot);
        }
        return entry.durabilityStack;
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

    private DroppedItemTag getDroppedItemTag(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ItemTagEntry entry = getItemEntry(stack);
        boolean displayName = itemDisplayName.isValue();
        boolean columns = itemTagStyle.isSelected(ITEM_COLUMNS);
        int fontSize = columns ? ITEM_FONT_SIZE : TAG_FONT_SIZE;
        if (largerDonationTags.isValue() && isDonationItem(stack)) fontSize = java.lang.Math.round(fontSize * 1.2F);
        Language language = Language.getInstance();
        DroppedItemTag tag = entry.dropped;
        if (tag == null || tag.fontSize() != fontSize || tag.displayName() != displayName
                || tag.columns() != columns || tag.language() != language) {
            MutableText name = Text.empty().append(itemName(stack, displayName));
            if (!columns) {
                name.append(Text.literal(" x" + stack.getCount()).formatted(Formatting.GRAY));
            }
            FontRenderer font = Fonts.getSize(fontSize);
            TagLabel label = layoutTagText(font, name);
            float height = java.lang.Math.max(columns ? ITEM_ROW_HEIGHT : 0.0F, tagTextHeight(font) + 3.0F);
            tag = new DroppedItemTag(fontSize, displayName, columns, language, font, label, height);
            entry.dropped = tag;
        }
        return tag.width() <= 0.0F ? null : tag;
    }

    private void drawDroppedItemTag(MatrixStack matrix, ItemStack stack, float centerX, float top) {
        DroppedItemTag tag = getDroppedItemTag(stack);
        if (tag == null) return;
        float x = centerX - tag.width() * 0.5F;
        float y = top - tag.height();
        float padding = isDarkTagStyle() ? 4.0F : 2.0F;
        drawEntityTagBackground(matrix, x - padding, y, tag.width() + 2.0F * padding, tag.height());
        drawTagText(matrix, tag.font(), tag.text(), x, y, tag.height(), 0xFFFFFFFF);
    }

    private static boolean usesVanillaTagFont(FontRenderer font, Style style, int codePoint) {
        // A server font can use any code point, including ASCII, for a bitmap or spacing glyph.
        if (!StyleSpriteSource.DEFAULT.equals(style.getFont()) || style.isObfuscated()) return true;
        if (Character.isWhitespace(codePoint)) return false;
        if (Character.isLetterOrDigit(codePoint)) return !font.hasGlyph(codePoint);
        int type = Character.getType(codePoint);
        return codePoint > 0x7F || type == Character.MATH_SYMBOL || type == Character.CURRENCY_SYMBOL
                || type == Character.MODIFIER_SYMBOL || type == Character.OTHER_SYMBOL
                || !font.hasGlyph(codePoint);
    }

    private TagLabel layoutTagText(FontRenderer font, Text text) {
        List<TagTextRun> runs = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        Style[] previousStyle = {null};
        boolean[] previousVanilla = {false};
        boolean plain = !specialSymbols.isValue();
        boolean[] previousWhitespace = {true};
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
            boolean vanilla = usesVanillaTagFont(tagRunFont(font, style), style, codePoint);
            if (!part.isEmpty() && (!style.equals(previousStyle[0]) || vanilla != previousVanilla[0])) {
                runs.add(tagTextRun(font, previousStyle[0], part.toString(), previousVanilla[0]));
                part.setLength(0);
            }
            part.appendCodePoint(codePoint);
            previousStyle[0] = style;
            previousVanilla[0] = vanilla;
            return true;
        });
        if (!part.isEmpty()) runs.add(tagTextRun(font, previousStyle[0], part.toString(), previousVanilla[0]));
        float width = 0.0F;
        for (TagTextRun run : runs) width += run.width();
        return new TagLabel(runs, width);
    }

    private static TagTextRun tagTextRun(FontRenderer font, Style style, String text, boolean vanilla) {
        OrderedText glyphs = vanilla ? OrderedText.styledForwardsVisitedString(text, style) : null;
        float width = vanilla ? mc.textRenderer.getWidth(glyphs) * vanillaTagScale(font)
                : tagRunFont(font, style).getStringWidth(text);
        return new TagTextRun(style, text, glyphs, width);
    }

    private record TagLabel(List<TagTextRun> runs, float width) {}

    private record TagTextRun(Style style, String text, OrderedText glyphs, float width) {}

    private static float vanillaTagScale(FontRenderer font) {
        return java.lang.Math.min(1.0F, (tagTextHeight(font) + 2.0F) / mc.textRenderer.fontHeight);
    }

    private static float tagTextHeight(FontRenderer font) {
        return font.getStringBounds("НруAg").height();
    }

    private static void drawTagText(MatrixStack matrix, FontRenderer font, String text, float x, float top,
                                    float height, int color) {
        float y = top + height * 0.5F - tagFontCenterY(font) - Render2DUtil.getTextYOffset();
        font.drawString(matrix, text, x, y, color);
    }

    private static float tagFontCenterY(FontRenderer font) {
        FontRenderer.TextBounds bounds = font.getStringBounds("НруAg");
        return bounds.y() + bounds.height() * 0.5F;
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
                float height = mc.textRenderer.fontHeight * vanillaTagScale(font);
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
        DroppedItemTag tag = getDroppedItemTag(entity.getStack());
        if (tag == null) return;
        long key = grouped ? entity.getBlockPos().asLong() : entity.getId();
        DroppedItemColumn column = itemColumns.get(key);
        if (column == null) {
            int index = itemColumns.size();
            if (index == itemColumnPool.size()) itemColumnPool.add(new DroppedItemColumn());
            column = itemColumnPool.get(index);
            column.bounds = projected.bounds;
            itemColumns.put(key, column);
        }
        column.width = java.lang.Math.max(column.width, ITEM_NAME_X + tag.width() + ITEM_COLUMN_PADDING);
        column.height += tag.height();
        projected.itemTag = tag;
        column.rows.add(projected);
    }

    private void clearItemColumns() {
        for (int i = 0; i < itemColumns.size(); i++) {
            DroppedItemColumn column = itemColumnPool.get(i);
            column.rows.clear();
            column.width = column.height = 0.0F;
            column.bounds = null;
        }
        itemColumns.clear();
    }

    private void drawItemColumns(DrawContext context, MatrixStack matrix) {
        String position = itemTagPosition.getSelected();
        int viewportHeight = context.getScaledWindowHeight();
        boolean darkTags = isDarkTagStyle();
        for (DroppedItemColumn column : itemColumns.values()) {
            column.rows.sort(ITEM_ROW_ORDER);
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
            x = java.lang.Math.clamp(x, 0.0F, java.lang.Math.max(0.0F, context.getScaledWindowWidth() - width));
            y = java.lang.Math.clamp(y, 0.0F, java.lang.Math.max(0.0F, viewportHeight - height));
            if (darkTags) {
                drawEntityTagBackground(matrix, x, y, width, height);
            } else {
                drawTagPanel(matrix, x, y, width, height, 2.5F, 0xC614151D);
            }
            for (ProjectedTag row : column.rows) {
                if (y > viewportHeight + 2.0F) break;
                DroppedItemTag tag = row.itemTag;
                float dividerHeight = 4.0F;
                rectangle.render(ShapeProperties.create(matrix, x + ITEM_DIVIDER_X,
                                y + (tag.height() - dividerHeight) * 0.5F, 0.5F, dividerHeight)
                        .round(0.25F).color(0x48FFFFFF).build());
                Render2DUtil.defaultDrawStack(context, ((ItemEntity) row.entity).getStack(), x + ITEM_COLUMN_PADDING - 1.0F,
                        y + (tag.height() - ITEM_ICON_SIZE) * 0.5F - 1.0F,
                        false, true, ITEM_ICON_SIZE / 16.0F);
                drawTagText(matrix, tag.font(), tag.text(), x + ITEM_NAME_X, y, tag.height(), 0xFFFFFFFF);
                y += tag.height();
            }
        }
    }

    private static final class DroppedItemColumn {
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

    private record DroppedItemTag(int fontSize, boolean displayName, boolean columns, Language language, FontRenderer font,
                                  TagLabel text, float height) {
        private float width() {
            return text.width();
        }
    }


    private static final class ItemTagEntry {
        ItemStack snapshot;
        ItemStack durabilityStack;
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
        float padding = isDarkTagStyle() ? 4.0F : 2.0F;
        drawEntityTagBackground(matrix, left - padding, top, bounds.width() + padding * 2.0F, tag.boxHeight, friend);

        float textX = left - bounds.x();
        float textTop = top - bounds.y() - bounds.height() * 0.5F;
        drawTagText(matrix, font, tag.text, textX, textTop, tag.boxHeight, 0xFFFFFFFF);
        drawTagText(matrix, font, tag.healthText, textX + tag.healthX, textTop, tag.boxHeight, 0xFFFF5555);
    }

    private void drawEffects(MatrixStack matrix, PlayerEntity player, FontRenderer font, double centerX, float top) {
        float paddingX = 2.0F;
        float paddingY = 2.0F;
        for (StatusEffectInstance effect : trackedEffects(player)) {
            String label = effectLabel(effect);
            String duration = effect.isInfinite() ? "" : " " + StringUtil.getDuration(java.lang.Math.max(1, effect.getDuration() / 20));
            float labelWidth = font.getStringWidth(label);
            float width = labelWidth + font.getStringWidth(duration);
            float height = font.getStringHeight(label) / 2.15F + paddingY * 2.0F;
            float posX = (float) (centerX - width / 2.0F);

            drawEntityTagBackground(matrix, posX - paddingX, top, width + paddingX * 2.0F, height);
            font.drawString(matrix, label, posX, top + paddingY + 0.5F, effectColor(effect));
            if (!duration.isEmpty()) {
                font.drawString(matrix, duration, posX + labelWidth, top + paddingY + 0.5F, 0xFFB4B8C4);
            }
            top += height + 1.0F;
        }
    }

    private String effectLabel(StatusEffectInstance effect) {
        String language = mc.getLanguageManager().getLanguage();
        if (!language.equals(effectLabelLanguage)) {
            effectLabelCache.clear();
            effectLabelLanguage = language;
        }
        EffectLabelKey key = new EffectLabelKey(effect.getEffectType(), effect.getAmplifier());
        String label = effectLabelCache.get(key);
        if (label == null) {
            label = effect.getEffectType().value().getName().getString()
                    + (effect.getAmplifier() > 0 ? " " + roman(effect.getAmplifier() + 1) : "");
            effectLabelCache.put(key, label);
        }
        return label;
    }

    private record EffectLabelKey(net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect, int amplifier) {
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

    private void drawEntityTagBackground(MatrixStack matrix, float x, float y, float width, float height, boolean friend) {
        if (!isDarkTagStyle()) {
            drawTagBackground(matrix, x, y, width, height, friend);
            return;
        }
        float opacity = 1.0F - (float) java.lang.Math.pow(1.0F - tagOpacity.getValue(), 5.0D);
        int background = ColorUtil.multAlpha(0xF20C0C0D, opacity);
        float radius = java.lang.Math.min(6.0F, height * 0.31F);
        reserveTagArea(matrix, x, y, width, height);
        ShapeProperties shape = ShapeProperties.create(matrix, x, y, width, height)
                .round(radius).color(background).build();
        double shimmerCycle = (double) java.lang.Math.floorMod(System.nanoTime(), TAG_SHIMMER_PERIOD) / TAG_SHIMMER_PERIOD;
        if (!ShapeShaderRenderer.renderDarkTag(shape, shimmerCycle)) rectangle.render(shape);
    }

    private void drawTagPanel(MatrixStack matrix, float x, float y, float width, float height, float radius, int background) {
        reserveTagArea(matrix, x, y, width, height);
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(radius)
                .color(background)
                .build());
    }

    private NametagEntry getCachedTag(PlayerEntity player, boolean friend, long now) {
        NametagEntry entry = nametagCache.get(player.getId());
        boolean accessoryVisible = showAccessory.isValue();
        if (entry != null && entry.friend == friend && entry.accessoryVisible == accessoryVisible
                && now - entry.time < NAMETAG_REFRESH_MS) {
            return entry;
        }
        if (entry == null) {
            entry = new NametagEntry();
            nametagCache.put(player.getId(), entry);
        }
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        updateTag(entry, font, getTextPlayer(player, friend), player);
        entry.friend = friend;
        entry.accessoryVisible = accessoryVisible;
        entry.time = now;
        return entry;
    }

    private NametagEntry getCachedLivingTag(LivingEntity living, long now) {
        NametagEntry entry = livingTagCache.get(living.getId());
        if (entry != null && now - entry.time < NAMETAG_REFRESH_MS) {
            return entry;
        }
        if (entry == null) {
            entry = new NametagEntry();
            livingTagCache.put(living.getId(), entry);
        }
        FontRenderer font = Fonts.getSize(TAG_FONT_SIZE);
        updateTag(entry, font, living.getDisplayName(), living);
        entry.time = now;
        return entry;
    }

    private void updateTag(NametagEntry entry, FontRenderer font, Text name, LivingEntity living) {
        Language language = Language.getInstance();
        if (entry.language != language || !name.equals(entry.sourceName)) {
            entry.sourceName = name;
            entry.language = language;
            entry.text = layoutTagText(font, name);
            entry.nameBounds = measureTagLabel(font, entry.text);
        }
        entry.healthText = tagHealth(living);
        FontRenderer.TextBounds healthBounds = centeredTagBounds(font, entry.healthText);
        entry.healthX = entry.nameBounds.x() + entry.nameBounds.width() + HEALTH_GAP - healthBounds.x();
        entry.bounds = mergeTagBounds(entry.nameBounds, healthBounds, entry.healthX);
        entry.boxHeight = java.lang.Math.max(tagTextHeight(font), entry.bounds.height()) + 3.0F;
    }

    private static final class NametagEntry {
        Text sourceName;
        Language language;
        TagLabel text;
        FontRenderer.TextBounds nameBounds;
        FontRenderer.TextBounds bounds;
        String healthText = "";
        float healthX;
        float boxHeight;
        boolean friend;
        boolean accessoryVisible;
        long time;
    }

    private MutableText getTextPlayer(PlayerEntity player, boolean friend) {

        MutableText text = Text.empty();
        if (friend) text.append(Text.literal("[F]").formatted(Formatting.GREEN)).append(" ");
        if (AntiBot.getInstance().isBot(player)) {
            text.append(Text.literal("[BOT]").formatted(Formatting.DARK_RED)).append(" ");
        }

        if (playerSetting.isSelected("Prefix")) {
            text.append(getVanillaNametag(player));
        } else {
            Formatting nameColor = player.getScoreboardTeam() != null
                    && player.getScoreboardTeam().getColor() != Formatting.RESET
                    ? player.getScoreboardTeam().getColor()
                    : Formatting.WHITE;
            text.append(Text.literal(sanitizeNametagText(player.getName().getString())).formatted(nameColor));
        }

        if (showAccessory.isValue()) {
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

    private Text getVanillaNametag(PlayerEntity player) {
        Text vanillaName = player.getDisplayName();
        MutableText result;

        if (vanillaName != null && !vanillaName.getString().isBlank()) {
            result = vanillaName.copy();
        } else {
            result = Team.decorateName(player.getScoreboardTeam(), player.getName().copy());
        }

        String profileName = sanitizeNametagText(player.getName().getString()).trim();
        String visibleNametag = sanitizeNametagText(result.getString()).trim();
        if (!profileName.isEmpty()
                && !visibleNametag.toLowerCase(Locale.ROOT).contains(profileName.toLowerCase(Locale.ROOT))) {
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
        String identifier = accessoryMetadataCache.get(component);
        if (identifier == null) {
            NbtCompound data = component.copyNbt();
            String raw = data.getString("don-item").orElse("");
            identifier = data.getInt("tslevel").orElse(0) > 0 || raw.startsWith("sphere-")
                    || raw.startsWith("talisman-") || raw.startsWith("orb-") ? raw : "";
            if (accessoryMetadataCache.size() >= 256) accessoryMetadataCache.clear();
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
