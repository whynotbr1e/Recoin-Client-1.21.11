package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.draggables.TargetHud;
import ru.recoin.implement.features.modules.render.cosmetics.Cosmetics;
import ru.recoin.implement.features.modules.render.cosmetics.pet.WardrobePetModel;
import ru.recoin.implement.screens.menu.casino.CasinoItems;
import ru.recoin.implement.screens.menu.casino.CasinoWallet;
import ru.recoin.implement.screens.menu.casino.CosmeticCollections;
import ru.recoin.implement.screens.menu.casino.EclipseCollection;
import ru.recoin.implement.screens.menu.casino.NewYearCollection;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static ru.recoin.implement.screens.menu.MenuKit.tr;

final class RoomScreen extends Screen implements QuickImports, RecoinPostGuiScreen {
    private static final int MAX_STACK = RoomView.MAX_LEVEL;
    private static final int MAX_ROOM_PETS = 3;
    private static final int MAX_FLOORS = 5;
    private static final int ROOMS_PER_FLOOR = 4;
    private static final int MAX_SIZE = 12;
    private static final int MAX_NAME = 14;
    private static final long FOOD_PRICE = 25L;
    private static final long TREAT_PRICE = 100L;
    private static final float PANEL_X = 1240.0F;
    private static final float PANEL_Y = 110.0F;
    private static final float PANEL_W = 400.0F;
    private static final float PANEL_H = 860.0F;
    private static final float CELL_W = 86.0F;
    private static final float CELL_H = 100.0F;
    private static final float CELL_GAP = 8.0F;
    private static final float TAB_H = 38.0F;
    private static final float BUTTON_H = 44.0F;
    private static final float TAB_GAP = 3.0F;
    private static final float CARD_X = 280.0F;
    private static final float CARD_Y = 760.0F;
    private static final float CARD_W = 430.0F;
    private static final float CARD_H = 196.0F;
    private static final int COLUMNS = 4;
    private static final int ROWS = 6;
    private static final String[] TABS_RU = {"Мебель", "Декор", "Трофеи", "Стиль", "Питомцы", "Дом"};
    private static final String[] TABS_EN = {"Furniture", "Decor", "Trophies", "Style", "Pets", "House"};
    private static final String[] TIME_LABELS_RU = {"Время: авто", "Время: день", "Время: вечер", "Время: ночь"};
    private static final String[] TIME_LABELS_EN = {"Time: Auto", "Time: Day", "Time: Evening", "Time: Night"};
    private static final int TAB_DECOR = 1;
    private static final int TAB_TROPHIES = 2;
    private static final int TAB_STYLE = 3;
    private static final int TAB_PETS = 4;
    private static final int TAB_HOUSE = 5;
    private static final String ITEM_PREFIX = "item:";
    private static final String CASINO_PREFIX = "casino:";
    private static final String COSMETIC_PREFIX = "cosmetic:";
    private static final String FLOOR_PREFIX = "floor:";
    private static final String WALL_PREFIX = "wall:";
    private static final String PET_PREFIX = "pet:";
    private static final String ROOM_PREFIX = "room:";
    private static final String BUY_ROOM = "buy:room";
    private static final String BUY_FLOOR = "buy:floor";
    private static final String BUY_SIZE = "buy:size";
    private static final Map<String, Long> PRICES = new HashMap<>();
    private static final Map<String, Integer> ITEM_LIGHTS = Map.of(
            ITEM_PREFIX + Registries.ITEM.getId(Items.SEA_LANTERN), 0xFFB8F0FF,
            ITEM_PREFIX + Registries.ITEM.getId(Items.REDSTONE_LAMP), 0xFFFFC27A,
            ITEM_PREFIX + Registries.ITEM.getId(Items.GLOWSTONE), 0xFFFFD98A,
            ITEM_PREFIX + Registries.ITEM.getId(Items.BEACON), 0xFF9AF0FF);
    private static final String JUKEBOX = ITEM_PREFIX + Registries.ITEM.getId(Items.JUKEBOX);
    private static final String CHEST = ITEM_PREFIX + Registries.ITEM.getId(Items.CHEST);
    private static final String FURNACE = ITEM_PREFIX + Registries.ITEM.getId(Items.FURNACE);
    private static final String SMOKER = ITEM_PREFIX + Registries.ITEM.getId(Items.SMOKER);
    private static final float TALK_X = 280.0F;
    private static final float TALK_Y = 640.0F;
    private static final float TALK_W = 660.0F;
    private static final float TALK_H = 330.0F;
    private static final String[] ACTIVITY_LABELS_RU = {"Готовить", "Музыка", "Телевизор", "С питомцем", "Обнять", "Поцеловать", "Свидание"};
    private static final String[] ACTIVITY_LABELS_EN = {"Cook", "Music", "Watch TV", "With Pet", "Hug", "Kiss", "Date"};
    private static final int ACTIVITY_KISS = 5;
    private static final int ACTIVITY_DATE = 6;
    private static final int ACTIVITY_HUG = 4;
    private static final int COUPLE_BOND = 80;
    private static final float COUPLE_BUTTON_W = 190.0F;
    private static final int ACTIVITY_COOK = 0;
    private static final int ACTIVITY_MUSIC = 1;
    private static final int ACTIVITY_TV = 2;
    private static final int ACTIVITY_PETS = 3;
    private static final List<Entry> FURNITURE = new ArrayList<>();
    private static final List<Entry> DECOR = new ArrayList<>();
    private static final List<Theme> STYLES = List.of(
            new Theme("Дуб", "Oak", Items.OAK_PLANKS, 0L),
            new Theme("Ель", "Spruce", Items.SPRUCE_PLANKS, 0L),
            new Theme("Камень", "Stone", Items.STONE_BRICKS, 0L),
            new Theme("Тёмный дуб", "Dark Oak", Items.DARK_OAK_PLANKS, 300L),
            new Theme("Вишня", "Cherry", Items.CHERRY_PLANKS, 600L),
            new Theme("Сланец", "Deepslate", Items.DEEPSLATE_TILES, 900L),
            new Theme("Чернит", "Blackstone", Items.POLISHED_BLACKSTONE_BRICKS, 1_500L),
            new Theme("Пурпур", "Purpur", Items.PURPUR_BLOCK, 3_000L),
            new Theme("Обсидиан", "Obsidian", Items.OBSIDIAN, 5_000L),
            new Theme("Синий лёд", "Blue Ice", Items.BLUE_ICE, 8_000L));

    static {
        furniture("Бочка", "Barrel", Items.BARREL, 60L);
        furniture("Верстак", "Crafting Table", Items.CRAFTING_TABLE, 40L);
        furniture("Сундук", "Chest", Items.CHEST, 80L);
        furniture("Красная кровать", "Red Bed", Items.RED_BED, 150L);
        furniture("Белая кровать", "White Bed", Items.WHITE_BED, 150L);
        furniture("Синяя кровать", "Blue Bed", Items.BLUE_BED, 150L);
        furniture("Чёрная кровать", "Black Bed", Items.BLACK_BED, 200L);
        furniture("Розовая кровать", "Pink Bed", Items.PINK_BED, 200L);
        furniture("Фиолетовая кровать", "Purple Bed", Items.PURPLE_BED, 300L);
        furniture("Книжная полка", "Bookshelf", Items.BOOKSHELF, 150L);
        furniture("Печь", "Furnace", Items.FURNACE, 90L);
        furniture("Коптильня", "Smoker", Items.SMOKER, 180L);
        furniture("Ткацкий станок", "Loom", Items.LOOM, 120L);
        furniture("Картограф", "Cartography Table", Items.CARTOGRAPHY_TABLE, 140L);
        furniture("Лекторий", "Lectern", Items.LECTERN, 200L);
        furniture("Котёл", "Cauldron", Items.CAULDRON, 160L);
        furniture("Улей", "Beehive", Items.BEEHIVE, 220L);
        furniture("Джукбокс", "Jukebox", Items.JUKEBOX, 400L);
        furniture("Нотный блок", "Note Block", Items.NOTE_BLOCK, 150L);
        furniture("Тыква", "Pumpkin", Items.CARVED_PUMPKIN, 70L);
        furniture("Светильник", "Sea Lantern", Items.SEA_LANTERN, 300L);
        furniture("Лампа", "Lamp", Items.REDSTONE_LAMP, 260L);
        furniture("Светокамень", "Glowstone", Items.GLOWSTONE, 240L);
        furniture("Листва", "Leaves", Items.AZALEA_LEAVES, 50L);
        furniture("Мох", "Moss", Items.MOSS_BLOCK, 50L);
        furniture("Эндер-сундук", "Ender Chest", Items.ENDER_CHEST, 1_200L);
        furniture("Шалкер", "Shulker Box", Items.PURPLE_SHULKER_BOX, 1_800L);
        furniture("Стол чар", "Enchanting Table", Items.ENCHANTING_TABLE, 2_500L);
        furniture("Наковальня", "Anvil", Items.ANVIL, 900L);
        furniture("Маяк", "Beacon", Items.BEACON, 12_000L);
        furniture("Кристаллы", "Amethyst", Items.AMETHYST_BLOCK, 700L);
        furniture("Золотой блок", "Gold Block", Items.GOLD_BLOCK, 3_000L);
        furniture("Алмазный блок", "Diamond Block", Items.DIAMOND_BLOCK, 6_000L);
        furniture("Изумрудный блок", "Emerald Block", Items.EMERALD_BLOCK, 5_000L);
        furniture("Незеритовый блок", "Netherite Block", Items.NETHERITE_BLOCK, 25_000L);
        for (RoomDecor.Def def : RoomDecor.ALL.values()) {
            PRICES.put(def.id(), def.price());
            DECOR.add(new Entry(def.id(), def.nameRu(), def.nameEn(), def.price(), 0));
        }
        for (RoomDecor.Scene scene : RoomDecor.WINDOWS.values()) {
            PRICES.put(scene.id(), scene.price());
            DECOR.add(new Entry(scene.id(), scene.nameRu(), scene.nameEn(), scene.price(), 0));
        }
    }

    private final Screen parent;
    private final ParallaxMenuBackground background = new ParallaxMenuBackground();
    private final MenuCat cat = new MenuCat();
    private final RoomView view = new RoomView();
    private final Random random = new Random();
    private RoomStore store;
    private RoomStore.Room room;
    private RoomView.Pet selectedPet;
    private RoomStore.Room selectedPetRoom;
    private PositionedSoundInstance song;
    private String selected;
    private String message = tr("Твой дом. Выбирай вещи справа, кликай по питомцам, лампам и камину", "Your home. Pick items on the right, click pets, lamps, and the fireplace");
    private int messageColor = MenuKit.SOFT;
    private int tab;
    private int page;
    private int songIndex = -1;
    private long lastFrameNanos;
    private boolean pressing;
    private boolean renaming;
    private double pressX;
    private double pressY;
    private boolean dragged;
    private int pressButton;
    private float zoomFactor = 1.0F;
    private float fireTimer;
    private float rainTimer;
    private float purrTimer;
    private boolean talkOpen;
    private AltukhaTalk.Topic topic;
    private String answer;
    private Activity activity;

    RoomScreen(Screen parent) {
        super(Text.literal(tr("Комната", "Room")));
        this.parent = parent;
    }

    private static void furniture(String nameRu, String nameEn, Item item, long price) {
        String id = ITEM_PREFIX + Registries.ITEM.getId(item);
        PRICES.put(id, price);
        FURNITURE.add(new Entry(id, nameRu, nameEn, price, -1));
    }

    private static boolean isBed(String id) {
        return id.endsWith("_bed");
    }

    @Override
    protected void init() {
        lastFrameNanos = System.nanoTime();
        view.frameIcon = RoomScreen::frameIcon;
        if (store == null) {
            store = RoomStore.load();
            migrate();
            pruneTrophies();
            for (RoomStore.Room each : store.rooms) syncPets(each);
            switchRoom(store.rooms.getFirst());
            view.heldId = store.held.isEmpty() ? null : store.held;
            view.outfit = store.outfit;
        }
    }

    private void migrate() {
        boolean changed = false;
        for (RoomStore.Room each : store.rooms) {
            changed |= each.placed.removeIf(item -> {
                boolean outside = item.y >= RoomView.DEPTH;
                if (outside) CasinoWallet.refund(PRICES.getOrDefault(item.id, 0L));
                return outside;
            });
            RoomStore.Placed firstRug = rugOf(each);
            changed |= each.placed.removeIf(item -> {
                boolean extra = isFlat(item.id) && item != firstRug;
                if (extra) CasinoWallet.refund(PRICES.getOrDefault(item.id, 0L));
                return extra;
            });
            changed |= each.frames.removeIf(frame -> frame.side == 3 || (frame.side != 1 && frame.along >= RoomView.DEPTH)
                    || (frame.side == 0 && frame.along == RoomView.DOOR_Z && frame.row < RoomView.DOOR_ROWS));
        }
        if (changed) store.save();
    }

    private void pruneTrophies() {
        Map<String, Integer> left = new HashMap<>();
        for (Entry entry : trophies()) left.put(entry.id(), entry.limit());
        boolean changed = false;
        for (RoomStore.Room each : store.rooms) {
            changed |= each.frames.removeIf(frame -> {
                if (frame.id.startsWith(RoomDecor.WINDOW_PREFIX)) return false;
                int count = left.getOrDefault(frame.id, 0);
                left.put(frame.id, count - 1);
                return count <= 0;
            });
        }
        if (changed) store.save();
    }

    private void switchRoom(RoomStore.Room next) {
        room = next;
        view.active = next;
        syncPets(next);
    }

    private void syncPets(RoomStore.Room target) {
        List<RoomView.Pet> current = view.pets.computeIfAbsent(target, ignored -> new ArrayList<>());
        current.removeIf(pet -> !target.pets.contains(pet.id));
        for (String id : target.pets) {
            boolean present = false;
            for (RoomView.Pet pet : current) present |= pet.id.equals(id);
            if (present) continue;
            WardrobePetModel model = WardrobePetModel.get(id);
            if (model != null) current.add(new RoomView.Pet(id, model, randomX(target), randomZ()));
        }
        if (selectedPet != null && selectedPetRoom == target && !current.contains(selectedPet)) selectedPet = null;
    }

    private float randomX(RoomStore.Room target) {
        return 0.8F + random.nextFloat() * (target.size - 1.6F);
    }

    private float randomZ() {
        return 0.8F + random.nextFloat() * (RoomView.DEPTH - 1.6F);
    }

    private static Identifier frameIcon(String id) {
        if (!id.startsWith(COSMETIC_PREFIX)) return null;
        String path = switch (id.substring(COSMETIC_PREFIX.length())) {
            case EclipseCollection.WINGS -> "wing_eclipse";
            case EclipseCollection.WATCH -> "watch_eclipse";
            case EclipseCollection.MODEL -> "model_eclipse";
            case EclipseCollection.PET -> "pet_eclipse_spirit";
            case NewYearCollection.WINGS -> "wing_snow";
            case NewYearCollection.SANTA -> "model_santa";
            default -> null;
        };
        return path == null ? null : Identifier.of("recoin", "textures/cosmetics/" + path + ".png");
    }

    private ItemStack stack(String id) {
        return view.stacks.computeIfAbsent(id, RoomScreen::resolve);
    }

    private static ItemStack resolve(String id) {
        if (id.startsWith(ITEM_PREFIX)) return Registries.ITEM.get(Identifier.of(id.substring(ITEM_PREFIX.length()))).getDefaultStack();
        if (id.startsWith(CASINO_PREFIX)) {
            CasinoItems.CasinoItem item = CasinoItems.byId(id.substring(CASINO_PREFIX.length()));
            return item == null ? ItemStack.EMPTY : item.icon();
        }
        if (id.startsWith(COSMETIC_PREFIX)) return CosmeticCollections.icon(id.substring(COSMETIC_PREFIX.length()));
        return ItemStack.EMPTY;
    }

    private static boolean isFlat(String id) {
        RoomDecor.Def def = RoomDecor.of(id);
        return def != null && def.kind() == RoomDecor.Kind.RUG;
    }

    private static RoomStore.Placed topAt(RoomStore.Room target, int x, int y) {
        RoomStore.Placed top = null;
        for (RoomStore.Placed item : target.placed) {
            boolean here = item.x == x && (item.y == y || (isBed(item.id) && item.y - 1 == y));
            if (!here) continue;
            if (top == null || (isFlat(top.id) && !isFlat(item.id)) || (!isFlat(item.id) && item.z > top.z)) top = item;
        }
        return top != null ? top : rugOf(target);
    }

    private static RoomStore.Placed rugOf(RoomStore.Room target) {
        for (RoomStore.Placed item : target.placed) if (isFlat(item.id)) return item;
        return null;
    }

    private static int topLevel(RoomStore.Room target, int x, int y) {
        RoomStore.Placed top = topAt(target, x, y);
        return top == null || isFlat(top.id) ? 0 : top.z + 1;
    }

    private float nightness() {
        return switch (store.timeMode) {
            case 1 -> 0.0F;
            case 2 -> 0.55F;
            case 3 -> 1.0F;
            default -> {
                float hour = LocalTime.now().getHour() + LocalTime.now().getMinute() / 60.0F;
                if (hour >= 7.0F && hour <= 18.0F) yield 0.0F;
                if (hour > 18.0F && hour < 21.0F) yield (hour - 18.0F) / 3.0F;
                if (hour >= 5.0F && hour < 7.0F) yield 1.0F - (hour - 5.0F) / 2.0F;
                yield 1.0F;
            }
        };
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        background.render(context, width, height, mouseX, mouseY);
        MenuKit kit = new MenuKit(width, height);
        int right = (int) kit.x(PANEL_X - 8.0F);
        view.layout(store.rooms, store.floors);
        view.night = nightness();
        view.zoom = view.fitZoom(right, height - kit.s(130.0F)) * zoomFactor;
        view.centerX = right / 2.0F;
        view.centerY = height / 2.0F + kit.s(10.0F);

        long now = System.nanoTime();
        float seconds = Math.min(0.05F, (now - lastFrameNanos) / 1.0E9F);
        tickPets(seconds);
        for (RoomView.Resident resident : view.residents) {
            tickResident(resident, seconds);
            resident.sayTime = Math.max(0.0F, resident.sayTime - seconds);
        }
        tickActivity(seconds);
        tickParticles(seconds);
        view.hover = mouseX < right ? view.pick(mouseX, mouseY, RoomScreen::topLevel) : null;

        for (RoomStore.Room each : store.rooms) {
            for (RoomStore.Placed item : each.placed) stack(item.id);
            for (RoomStore.Framed frame : each.frames) stack(frame.id);
        }
        if (view.heldId != null) stack(view.heldId);
        context.state.addSpecialElement(new RoomRenderState(view, 0, 0, right, height));
    }

    @Override
    public void tick() {
        if (store == null || view.sites.isEmpty()) return;
        spawnAmbient();
        spawnActivity();
        if (activity == null && !talkOpen && view.altukha.sayTime <= 0.0F && random.nextFloat() < 0.004F) {
            List<String> lines = store.couple ? AltukhaTalk.coupleAmbient() : AltukhaTalk.ambient();
            speak(view.altukha, lines.get(random.nextInt(lines.size())));
        }
        tickSounds();
    }

    private RoomView.Site siteOf(RoomStore.Room target) {
        for (RoomView.Site site : view.sites) if (site.room() == target) return site;
        return null;
    }

    private void spawnAmbient() {
        for (RoomView.Site site : view.sites) {
            RoomStore.Room each = site.room();
            if (random.nextFloat() < 0.18F) {
                addParticle(site.ox() + random.nextFloat() * each.size, site.oy() + 0.3F + random.nextFloat() * 3.2F, random.nextFloat() * RoomView.DEPTH,
                        (random.nextFloat() - 0.5F) * 0.08F, 0.03F, 0.0F, 3.5F, 0.018F, 0x66FFF3D6);
            }
            if (view.night > 0.5F && random.nextFloat() < 0.07F) {
                addParticle(site.ox() + random.nextFloat() * each.size, site.oy() + 0.4F + random.nextFloat() * 2.0F, random.nextFloat() * RoomView.DEPTH,
                        (random.nextFloat() - 0.5F) * 0.25F, (random.nextFloat() - 0.5F) * 0.2F, (random.nextFloat() - 0.5F) * 0.25F, 3.0F, 0.035F, 0xEEC9FF6A);
            }
            if ("cherry_planks".equals(each.floorTexture) && random.nextFloat() < 0.12F) {
                addParticle(site.ox() + random.nextFloat() * each.size, site.oy() + 3.6F, random.nextFloat() * RoomView.DEPTH,
                        (random.nextFloat() - 0.5F) * 0.15F, -0.3F, 0.0F, 7.0F, 0.04F, 0xDDFFA9C9);
            }
            if ("blue_ice".equals(each.floorTexture) && random.nextFloat() < 0.15F) {
                addParticle(site.ox() + random.nextFloat() * each.size, site.oy() + 3.7F, random.nextFloat() * RoomView.DEPTH,
                        (random.nextFloat() - 0.5F) * 0.1F, -0.35F, 0.0F, 7.0F, 0.03F, 0xEEFFFFFF);
            }
            for (RoomStore.Placed item : each.placed) {
                RoomDecor.Def def = RoomDecor.of(item.id);
                if (def != null && def.kind() == RoomDecor.Kind.FIREPLACE && !item.off && random.nextFloat() < 0.35F) {
                    addParticle(site.ox() + item.x + 0.3F + random.nextFloat() * 0.4F, site.oy() + item.z + 0.3F, site.oz() + item.y + 0.6F,
                            (random.nextFloat() - 0.5F) * 0.2F, 0.5F + random.nextFloat() * 0.5F, 0.03F, 1.1F, 0.022F, 0xFFFF9A3D);
                }
            }
        }
        if (random.nextFloat() < 0.5F) {
            addParticle(view.floorWidths[view.floors - 1] * 0.78F + 0.5F, view.houseHeight + 3.6F, 2.7F, (random.nextFloat() - 0.3F) * 0.25F, 0.5F, 0.0F, 4.0F, 0.16F, 0x55B5B5B5);
        }
    }

    private void addParticle(float x, float y, float z, float vx, float vy, float vz, float life, float size, int color) {
        if (view.particles.size() < 220) view.particles.add(new RoomView.Particle(x, y, z, vx, vy, vz, life, size, color));
    }

    private void tickParticles(float seconds) {
        view.particles.removeIf(p -> {
            p.life -= seconds;
            p.x += p.vx * seconds;
            p.y += p.vy * seconds;
            p.z += p.vz * seconds;
            return p.life <= 0.0F;
        });
    }

    private void tickSounds() {
        boolean fire = false;
        boolean rain = false;
        for (RoomStore.Room each : store.rooms) {
            for (RoomStore.Placed item : each.placed) {
                RoomDecor.Def def = RoomDecor.of(item.id);
                fire |= def != null && def.kind() == RoomDecor.Kind.FIREPLACE && !item.off;
            }
            for (RoomStore.Framed frame : each.frames) {
                RoomDecor.Scene scene = RoomDecor.WINDOWS.get(frame.id);
                rain |= scene != null && scene.rain() && !frame.closed;
            }
        }
        fireTimer -= 0.05F;
        if (fire && fireTimer <= 0.0F) {
            fireTimer = 1.5F + random.nextFloat() * 3.0F;
            mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_FIRE_AMBIENT, 1.0F, 0.35F));
        }
        rainTimer -= 0.05F;
        if (rain && rainTimer <= 0.0F) {
            rainTimer = 5.0F;
            mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.WEATHER_RAIN, 1.0F, 0.12F));
        }
        purrTimer -= 0.05F;
        boolean napping = false;
        for (List<RoomView.Pet> pets : view.pets.values()) {
            for (RoomView.Pet pet : pets) napping |= pet.nap;
        }
        if (napping && purrTimer <= 0.0F) {
            purrTimer = 7.0F + random.nextFloat() * 8.0F;
            mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.ENTITY_CAT_PURR, 1.0F, 0.3F));
        }
    }

    private void tickPets(float seconds) {
        for (RoomStore.Room target : store.rooms) {
            List<RoomView.Pet> pets = view.pets.get(target);
            if (pets == null) continue;
            for (RoomView.Pet pet : pets) tickPet(target, pets, pet, seconds);
        }
    }

    private boolean spotExists(RoomStore.Room target, int x, int y) {
        for (RoomStore.Placed item : target.placed) if (item.x == x && item.y == y) return true;
        return false;
    }

    private void tickPet(RoomStore.Room target, List<RoomView.Pet> pets, RoomView.Pet pet, float seconds) {
        pet.hop = Math.max(0.0F, pet.hop - seconds * 1.6F);
        pet.happy = Math.max(0.0F, pet.happy - seconds);
        if (pet.bedX >= 0 && !spotExists(target, pet.bedX, pet.bedY)) pet.wake();
        if (pet.busy()) {
            pet.sleep -= seconds;
            pet.moving = false;
            if (!pet.busy()) {
                pet.wake();
                pet.wait = 1.0F;
            }
            return;
        }
        float[] waypoint = pet.path.peek();
        float nextX = waypoint != null ? waypoint[0] : pet.targetX;
        float nextZ = waypoint != null ? waypoint[1] : pet.targetZ;
        float dx = nextX - pet.x;
        float dz = nextZ - pet.z;
        float distance = (float) Math.sqrt(dx * dx + dz * dz);
        if (distance > 0.05F) {
            float step = Math.min(distance, seconds * 0.9F);
            pet.x += dx / distance * step;
            pet.z += dz / distance * step;
            float wanted = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float delta = ((wanted - pet.yaw + 540.0F) % 360.0F) - 180.0F;
            pet.yaw += delta * Math.min(1.0F, seconds * 6.0F);
            pet.moving = true;
            return;
        }
        if (waypoint != null) {
            pet.path.poll();
            return;
        }
        pet.moving = false;
        if (pet.heading) {
            pet.heading = false;
            pet.sleep = "sleep".equals(pet.activity) ? 12.0F + random.nextFloat() * 18.0F : 5.0F + random.nextFloat() * 6.0F;
            RoomStore.Placed spot = placedAt(target, pet.bedX, pet.bedY);
            if (spot != null && RoomDecor.of(spot.id) != null && RoomDecor.of(spot.id).kind() == RoomDecor.Kind.BOWL && spot.fill > 0) {
                spot.fill--;
                info(pet.id).feed(30.0F);
                store.save();
            }
            return;
        }
        if (occupied(target, (int) Math.floor(pet.x), (int) Math.floor(pet.z))) pet.wait = 0.0F;
        pet.wait -= seconds;
        if (pet.wait > 0.0F) return;
        pet.wait = 1.5F + random.nextFloat() * 4.0F;
        if (random.nextFloat() < 0.5F && chooseActivity(target, pets, pet)) {
            petPath(target, pet);
            return;
        }
        int[] free = freeTile(target);
        pet.targetX = free[0] + 0.5F;
        pet.targetZ = free[1] + 0.5F;
        petPath(target, pet);
    }

    private void petPath(RoomStore.Room target, RoomView.Pet pet) {
        pet.path.clear();
        List<int[]> cells = gridPath(target.size, RoomView.DEPTH, (int) Math.floor(pet.x), (int) Math.floor(pet.z),
                (int) Math.floor(pet.targetX), (int) Math.floor(pet.targetZ), (x, z) -> !occupied(target, x, z), (x, z, nextX) -> true);
        for (int i = 0; i < cells.size() - 1; i++) pet.path.add(new float[]{cells.get(i)[0] + 0.5F, cells.get(i)[1] + 0.5F});
    }

    private RoomStore.Placed placedAt(RoomStore.Room target, int x, int y) {
        for (RoomStore.Placed item : target.placed) if (item.x == x && item.y == y) return item;
        return null;
    }

    private boolean chooseActivity(RoomStore.Room target, List<RoomView.Pet> pets, RoomView.Pet pet) {
        boolean hungry = info(pet.id).foodNow() < 50.0F;
        List<RoomStore.Placed> spots = new ArrayList<>();
        for (RoomStore.Placed item : target.placed) {
            RoomDecor.Def def = RoomDecor.of(item.id);
            boolean useful = isBed(item.id);
            if (def != null) {
                useful = switch (def.kind()) {
                    case CUSHION, BALL -> true;
                    case FIREPLACE -> !item.off;
                    case BOWL -> hungry && item.fill > 0;
                    default -> false;
                };
            }
            if (!useful) continue;
            boolean taken = false;
            for (RoomView.Pet other : pets) taken |= other != pet && other.bedX == item.x && other.bedY == item.y;
            if (!taken) spots.add(item);
        }
        if (spots.isEmpty()) return false;
        RoomStore.Placed spot = spots.get(random.nextInt(spots.size()));
        RoomDecor.Def def = RoomDecor.of(spot.id);
        pet.bedX = spot.x;
        pet.bedY = spot.y;
        pet.heading = true;
        pet.targetX = spot.x + 0.5F;
        pet.targetZ = spot.y + 0.5F;
        pet.lift = 0.0F;
        pet.nap = false;
        if (isBed(spot.id)) {
            pet.activity = "sleep";
            pet.lift = 0.5625F;
            pet.nap = true;
            pet.targetZ = spot.y;
        } else if (def.kind() == RoomDecor.Kind.CUSHION) {
            pet.activity = "sleep";
            pet.lift = 0.16F;
            pet.nap = true;
        } else if (def.kind() == RoomDecor.Kind.FIREPLACE) {
            pet.activity = "lie";
            pet.targetZ = Math.min(RoomView.DEPTH - 0.4F, spot.y + 1.4F);
            pet.nap = true;
        } else if (def.kind() == RoomDecor.Kind.BALL) {
            pet.activity = "play";
        } else {
            pet.activity = "sit";
        }
        return true;
    }

    private void tickResident(RoomView.Resident me, float seconds) {
        me.petting = Math.max(0.0F, me.petting - seconds);
        if (!me.route.isEmpty()) {
            me.moving = true;
            me.sitting = false;
            me.sleeping = false;
            Vector3f next = me.route.peek();
            float dx = next.x - me.x;
            float dy = next.y - me.y;
            float dz = next.z - me.z;
            float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            float step = seconds * 2.4F;
            me.walk += seconds;
            if (Math.abs(dx) + Math.abs(dz) > 0.01F) me.yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            if (distance <= step) {
                me.x = next.x;
                me.y = next.y;
                me.z = next.z;
                me.route.poll();
                if (me.route.isEmpty()) {
                    me.moving = false;
                    if (me.onArrive != null) {
                        RoomView.Resident.Action action = me.onArrive;
                        me.onArrive = null;
                        action.run();
                    }
                }
            } else {
                me.x += dx / distance * step;
                me.y += dy / distance * step;
                me.z += dz / distance * step;
            }
            return;
        }
        me.moving = false;
        me.rest -= seconds;
        if (me.rest > 0.0F) return;
        me.sitting = false;
        me.sleeping = false;
        chooseResidentTask(me);
    }

    private boolean bedTaken(RoomView.Resident me, float x, float z) {
        for (RoomView.Resident other : view.residents) {
            if (other == me) continue;
            Vector3f end = other.route.peekLast();
            float ox = end != null ? end.x : other.x;
            float oz = end != null ? end.z : other.z;
            if (Math.abs(ox - x) < 0.9F && Math.abs(oz - z) < 0.9F) return true;
        }
        return false;
    }

    private void chooseResidentTask(RoomView.Resident me) {
        List<RoomView.Site> sites = view.sites;
        if (sites.isEmpty()) return;
        if (view.night > 0.7F) {
            for (RoomView.Site site : sites) {
                for (RoomStore.Placed item : site.room().placed) {
                    if (!isBed(item.id) || bedTaken(me, site.ox() + item.x + 0.5F, item.y)) continue;
                    route(me, site, site.ox() + item.x + 0.5F, item.y, () -> {
                        me.sleeping = true;
                        me.rest = 15.0F;
                    });
                    return;
                }
            }
        }
        float roll = random.nextFloat();
        if (store.couple && me == view.altukha && activity == null && roll < 0.3F && !view.player.sleeping) {
            RoomView.Resident partner = view.player;
            RoomView.Site near = siteOnFloor(partner.y);
            route(me, near, Math.min(near.ox() + near.room().size - 0.4F, partner.x + 0.7F), partner.z, () -> {
                me.yaw = 90.0F;
                me.rest = 4.0F;
                heartsAt(me);
                List<String> coupleLines = AltukhaTalk.coupleAmbient();
                speak(me, coupleLines.get(random.nextInt(coupleLines.size())));
            });
            return;
        }
        if (roll < 0.35F) {
            for (RoomView.Site site : sites) {
                List<RoomView.Pet> pets = view.pets.get(site.room());
                if (pets == null || pets.isEmpty()) continue;
                RoomView.Pet pet = pets.get(random.nextInt(pets.size()));
                route(me, site, site.ox() + pet.x, Math.max(0.5F, pet.z - 0.8F), () -> {
                    me.petting = 1.6F;
                    me.rest = 2.2F;
                    pet.happy = 1.6F;
                    pet.hop = 0.25F;
                    info(pet.id).love++;
                });
                return;
            }
        }
        RoomView.Site site = sites.get(random.nextInt(sites.size()));
        if (roll < 0.6F) {
            for (RoomStore.Placed item : site.room().placed) {
                RoomDecor.Def def = RoomDecor.of(item.id);
                if (def == null || def.kind() != RoomDecor.Kind.SEAT || bedTaken(me, site.ox() + item.x + 0.5F, item.y + 0.5F)) continue;
                route(me, site, site.ox() + item.x + 0.5F, item.y + 0.5F, () -> {
                    me.sitting = true;
                    me.rest = 5.0F + random.nextFloat() * 6.0F;
                    me.yaw = item.rot * 90.0F;
                });
                return;
            }
        }
        int[] free = freeTile(site.room());
        route(me, site, site.ox() + free[0] + 0.5F, free[1] + 0.5F, () -> me.rest = 2.0F + random.nextFloat() * 4.0F);
    }

    private static boolean occupied(RoomStore.Room target, int x, int y) {
        for (RoomStore.Placed item : target.placed) {
            if (isFlat(item.id) || item.x != x) continue;
            if (item.y == y || (isBed(item.id) && item.y - 1 == y)) return true;
        }
        return false;
    }

    private int[] freeTile(RoomStore.Room target) {
        for (int attempt = 0; attempt < 24; attempt++) {
            int x = random.nextInt(target.size);
            int y = random.nextInt(RoomView.DEPTH);
            if (occupied(target, x, y)) continue;
            boolean taken = false;
            List<RoomView.Pet> pets = view.pets.get(target);
            if (pets != null) {
                for (RoomView.Pet pet : pets) taken |= (int) pet.targetX == x && (int) pet.targetZ == y;
            }
            if (!taken) return new int[]{x, y};
        }
        return new int[]{(int) (target.size / 2.0F), RoomView.DOOR_Z};
    }

    private interface Cells {
        boolean open(int x, int y);
    }

    private interface Crossing {
        boolean allowed(int x, int y, int nextX);
    }

    private static List<int[]> gridPath(int width, int depth, int fromX, int fromY, int toX, int toY, Cells cells, Crossing crossing) {
        int total = width * depth;
        int start = Math.max(0, Math.min(depth - 1, fromY)) * width + Math.max(0, Math.min(width - 1, fromX));
        int goal = Math.max(0, Math.min(depth - 1, toY)) * width + Math.max(0, Math.min(width - 1, toX));
        int[] parent = new int[total];
        java.util.Arrays.fill(parent, -1);
        parent[start] = start;
        java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
        queue.add(start);
        int[][] moves = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty() && parent[goal] < 0) {
            int cell = queue.poll();
            int x = cell % width;
            int y = cell / width;
            for (int[] move : moves) {
                int nx = x + move[0];
                int ny = y + move[1];
                if (nx < 0 || ny < 0 || nx >= width || ny >= depth) continue;
                int next = ny * width + nx;
                if (parent[next] >= 0) continue;
                if (next != goal && !cells.open(nx, ny)) continue;
                if (move[0] != 0 && !crossing.allowed(x, y, nx)) continue;
                parent[next] = cell;
                queue.add(next);
            }
        }
        List<int[]> result = new ArrayList<>();
        if (parent[goal] < 0) return result;
        for (int cell = goal; cell != start; cell = parent[cell]) result.addFirst(new int[]{cell % width, cell / width});
        return result;
    }

    private void addFloorPath(RoomView.Resident me, int floor, float y, float fromX, float fromZ, float toX, float toZ) {
        int safe = Math.max(0, Math.min(view.floors - 1, floor));
        List<RoomView.Site> sites = new ArrayList<>();
        for (RoomView.Site site : view.sites) if (Math.round(site.oy() / RoomView.FLOOR_GAP) == safe) sites.add(site);
        int width = (int) Math.ceil(view.floorWidths[safe]);
        Cells cells = (x, z) -> {
            if (x < 3) return x >= 2 || z == 0 || z == RoomView.DEPTH - 1;
            for (RoomView.Site site : sites) {
                int local = x - (int) site.ox();
                if (local >= 0 && local < site.room().size) return !occupied(site.room(), local, z);
            }
            return false;
        };
        Crossing crossing = (x, z, nextX) -> {
            int wall = Math.max(x, nextX);
            if (wall == 3 || isWallColumn(sites, wall)) return z == RoomView.DOOR_Z;
            return true;
        };
        List<int[]> cellsPath = gridPath(width, RoomView.DEPTH, (int) Math.floor(fromX), (int) Math.floor(fromZ), (int) Math.floor(toX), (int) Math.floor(toZ), cells, crossing);
        for (int i = 0; i < cellsPath.size() - 1; i++) {
            me.route.add(new Vector3f(cellsPath.get(i)[0] + 0.5F, y, cellsPath.get(i)[1] + 0.5F));
        }
        me.route.add(new Vector3f(toX, y, toZ));
    }

    private static boolean isWallColumn(List<RoomView.Site> sites, int x) {
        for (RoomView.Site site : sites) if ((int) site.ox() == x) return true;
        return false;
    }

    private void route(RoomView.Resident me, RoomView.Site site, float x, float z, RoomView.Resident.Action arrive) {
        me.route.clear();
        float gap = RoomView.FLOOR_GAP;
        int from = Math.round(me.y / gap);
        int to = Math.round(site.oy() / gap);
        float y = from * gap;
        float curX = me.x;
        float curZ = me.z;
        while (from < to) {
            addFloorPath(me, from, y, curX, curZ, 2.5F, 5.5F);
            me.route.add(new Vector3f(0.9F, y, 5.2F));
            y += gap;
            from++;
            me.route.add(new Vector3f(0.9F, y, 0.8F));
            me.route.add(new Vector3f(2.5F, y, 0.5F));
            curX = 2.5F;
            curZ = 0.5F;
        }
        while (from > to) {
            addFloorPath(me, from, y, curX, curZ, 2.5F, 0.5F);
            me.route.add(new Vector3f(0.9F, y, 0.8F));
            y -= gap;
            from--;
            me.route.add(new Vector3f(0.9F, y, 5.2F));
            me.route.add(new Vector3f(2.5F, y, 5.5F));
            curX = 2.5F;
            curZ = 5.5F;
        }
        addFloorPath(me, to, y, curX, curZ, x, z);
        me.onArrive = arrive;
    }

    private RoomStore.PetInfo info(String id) {
        return store.petInfo.computeIfAbsent(id, key -> {
            RoomStore.PetInfo created = new RoomStore.PetInfo();
            created.name = displayPetName(key);
            return created;
        });
    }

    private static String displayPetName(String id) {
        for (String[] pet : Cosmetics.wardrobePets()) if (pet[1].equals(id)) return pet[0];
        return id;
    }

    private static List<Entry> trophies() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String id : CasinoWallet.inventory()) counts.merge(id, 1, Integer::sum);
        List<Entry> result = new ArrayList<>();
        for (String item : EclipseCollection.ITEMS) {
            if (CasinoWallet.isUnlocked(item)) result.add(new Entry(COSMETIC_PREFIX + item, CosmeticCollections.displayName(item), 0L, 1));
        }
        for (String item : NewYearCollection.ITEMS) {
            if (CasinoWallet.isUnlocked(item)) result.add(new Entry(COSMETIC_PREFIX + item, CosmeticCollections.displayName(item), 0L, 1));
        }
        counts.forEach((id, count) -> result.add(new Entry(CASINO_PREFIX + id, CasinoItems.byId(id).name(), 0L, count)));
        return result;
    }

    private static List<Entry> styles() {
        List<Entry> result = new ArrayList<>();
        for (Theme theme : STYLES) result.add(new Entry(FLOOR_PREFIX + pathOf(theme.item()), tr("Пол: ", "Floor: ") + theme.name(), theme.price(), 0));
        for (Theme theme : STYLES) result.add(new Entry(WALL_PREFIX + pathOf(theme.item()), tr("Стены: ", "Walls: ") + theme.name(), theme.price(), 0));
        return result;
    }

    private static List<Entry> pets() {
        List<Entry> result = new ArrayList<>();
        String[][] pets = Cosmetics.wardrobePets();
        for (int i = 0; i < pets.length; i++) {
            result.add(new Entry(PET_PREFIX + pets[i][1], pets[i][0], 1_000L + i * 250L, 0));
        }
        return result;
    }

    private List<Entry> house() {
        List<Entry> result = new ArrayList<>();
        int[] numbers = new int[MAX_FLOORS];
        for (int i = 0; i < store.rooms.size(); i++) {
            RoomStore.Room each = store.rooms.get(i);
            numbers[each.floor]++;
            result.add(new Entry(ROOM_PREFIX + i, tr((each.floor + 1) + " этаж, " + numbers[each.floor], "Floor " + (each.floor + 1) + ", #" + numbers[each.floor]), 0L, 0));
        }
        result.add(new Entry(BUY_ROOM, tr("Новая комната", "New Room"), roomPrice(), 0));
        result.add(new Entry(BUY_FLOOR, tr("Новый этаж", "New Floor"), floorPrice(), 0));
        result.add(new Entry(BUY_SIZE, tr("Расширить", "Expand"), sizePrice(), 0));
        return result;
    }

    private long roomPrice() {
        return 3_000L * store.rooms.size();
    }

    private long floorPrice() {
        return 20_000L * store.floors;
    }

    private long sizePrice() {
        return room.size >= 10 ? 20_000L : 8_000L;
    }

    private List<Entry> entries() {
        return switch (tab) {
            case TAB_DECOR -> DECOR;
            case TAB_TROPHIES -> trophies();
            case TAB_STYLE -> styles();
            case TAB_PETS -> pets();
            case TAB_HOUSE -> house();
            default -> FURNITURE;
        };
    }

    private static String pathOf(Item item) {
        return Registries.ITEM.getId(item).getPath();
    }

    private int pages(List<Entry> list) {
        return Math.max(1, (list.size() + COLUMNS * ROWS - 1) / (COLUMNS * ROWS));
    }

    private Identifier entryTexture(Entry entry) {
        if (entry.id().startsWith(PET_PREFIX)) return Identifier.of("recoin", "textures/cosmetics/pet_" + entry.id().substring(PET_PREFIX.length()) + ".png");
        RoomDecor.Scene scene = RoomDecor.WINDOWS.get(entry.id());
        if (scene != null) return scene.painting()
                ? Identifier.ofVanilla("textures/painting/" + scene.texture() + ".png")
                : Identifier.of("recoin", "textures/room/" + scene.texture() + ".png");
        return frameIcon(entry.id());
    }

    private ItemStack entryStack(Entry entry) {
        String id = entry.id();
        RoomDecor.Def def = RoomDecor.of(id);
        if (def != null) return def.icon().getDefaultStack();
        if (id.startsWith(FLOOR_PREFIX) || id.startsWith(WALL_PREFIX)) return stack(ITEM_PREFIX + "minecraft:" + id.substring(id.indexOf(':') + 1));
        if (id.startsWith(ROOM_PREFIX)) return Items.OAK_DOOR.getDefaultStack();
        if (id.equals(BUY_ROOM)) return Items.DARK_OAK_DOOR.getDefaultStack();
        if (id.equals(BUY_FLOOR)) return Items.LADDER.getDefaultStack();
        if (id.equals(BUY_SIZE)) return Items.SCAFFOLDING.getDefaultStack();
        return stack(id);
    }

    private int framedCount(String id) {
        int count = 0;
        for (RoomStore.Room each : store.rooms) {
            for (RoomStore.Framed frame : each.frames) if (frame.id.equals(id)) count++;
        }
        return count;
    }

    private boolean isActive(Entry entry) {
        String id = entry.id();
        if (id.equals(selected)) return true;
        if (id.equals(FLOOR_PREFIX + room.floorTexture) || id.equals(WALL_PREFIX + room.wallTexture)) return true;
        if (id.startsWith(PET_PREFIX)) return room.pets.contains(id.substring(PET_PREFIX.length()));
        return id.startsWith(ROOM_PREFIX) && store.rooms.indexOf(room) == Integer.parseInt(id.substring(ROOM_PREFIX.length()));
    }

    private boolean isThemeOwned(Entry entry) {
        return entry.price() == 0L || store.themes.contains(entry.id().substring(entry.id().indexOf(':') + 1));
    }

    private String cellCaption(Entry entry) {
        String id = entry.id();
        if (tab == TAB_STYLE) return isActive(entry) ? tr("выбрано", "selected") : isThemeOwned(entry) ? tr("куплено", "owned") : format(entry.price());
        if (tab == TAB_TROPHIES) return framedCount(id) + " / " + entry.limit();
        if (tab == TAB_PETS) {
            String pet = id.substring(PET_PREFIX.length());
            if (room.pets.contains(pet)) return tr("в комнате", "in room");
            if (store.pets.contains(pet)) return tr("куплен", "owned");
            return isLimitedPetLocked(pet) ? tr("лимитка", "limited") : format(entry.price());
        }
        if (tab == TAB_HOUSE) {
            if (id.startsWith(ROOM_PREFIX)) return isActive(entry) ? tr("выбрана", "selected") : tr("выбрать", "select");
            if (id.equals(BUY_SIZE) && room.size >= MAX_SIZE) return tr("максимум", "max");
            return format(entry.price());
        }
        return format(entry.price());
    }

    private static boolean isLimitedPetLocked(String pet) {
        return pet.equals("eclipse_spirit") && !CasinoWallet.isUnlocked(EclipseCollection.PET);
    }

    private static String format(long value) {
        if (value >= 1_000L) return (value / 1_000L) + (value % 1_000L >= 100L ? "." + (value % 1_000L) / 100L : "") + tr("к", "k");
        return String.valueOf(value);
    }

    @Override
    public void renderRecoinOverlay(DrawContext context, int mouseX, int mouseY, float delta) {
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            blur.beginFrame();
            MenuKit kit = new MenuKit(width, height);
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            long now = System.nanoTime();
            float seconds = Math.min(0.05F, (now - lastFrameNanos) / 1.0E9F);
            lastFrameNanos = now;

            if (view.night > 0.01F) kit.rect(matrix, 0.0F, 0.0F, width, height, 0.0F, (int) (view.night * 150.0F) << 24 | 0x060A24, 0);
            drawLabels(matrix, kit);

            float textX = kit.x(280.0F);
            kit.text(matrix, kit.bold(30.0F), tr("Мой дом", "My Home"), textX, kit.y(30.0F), kit.line(30.0F), MenuKit.WHITE);
            kit.text(matrix, kit.medium(12.0F), tr("ПКМ — идти, ЛКМ — выбрать или нажать, X — убрать вещь, R — повернуть", "RMB — walk, LMB — select or interact, X — remove item, R — rotate"),
                    textX, kit.y(68.0F), kit.line(12.0F), MenuKit.SOFT);
            kit.text(matrix, kit.medium(12.0F), tr("Пробел — к персонажу, тянуть ЛКМ — крутить, тянуть ПКМ — двигать, колесо — ближе", "Space — focus character, drag LMB — orbit, drag RMB — pan, scroll — zoom"),
                    textX, kit.y(84.0F), kit.line(12.0F), MenuKit.SOFT);
            kit.text(matrix, kit.medium(14.0F), message, textX, kit.y(1030.0F), kit.line(14.0F), messageColor);
            footerButton(matrix, kit, timeX(kit), kit.y(30.0F), 170.0F, tr(TIME_LABELS_RU[store.timeMode], TIME_LABELS_EN[store.timeMode]), mouseX, mouseY);

            drawPetCard(matrix, kit, mouseX, mouseY);
            drawTalkCard(matrix, kit, mouseX, mouseY);
            drawPanel(context, matrix, kit, mouseX, mouseY);
            FontRenderer.flushQueuedText(context);

            List<MenuCat.Platform> platforms = List.of(new MenuCat.Platform(kit.x(PANEL_X), kit.y(PANEL_Y), kit.s(PANEL_W)));
            cat.update(kit, platforms, height, width, mouseX, seconds, index -> { });
            cat.render(kit, matrix);

            Render2DUtil.onRender(context);
            context.drawDeferredElements();
            drawGlows(context, kit);
        } finally {
            blur.setLiveMode(false);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setQueuedShapeActive(false);
        }
    }

    private float timeX(MenuKit kit) {
        return kit.x(PANEL_X - 190.0F);
    }

    private void drawLabels(MatrixStack matrix, MenuKit kit) {
        float time = System.nanoTime() / 1.0E9F;
        List<float[]> used = new ArrayList<>();
        for (RoomView.Site site : view.sites) {
            List<RoomView.Pet> pets = view.pets.get(site.room());
            if (pets == null) continue;
            for (RoomView.Pet pet : pets) {
                RoomStore.PetInfo data = info(pet.id);
                float[] tag = view.project(site.ox() + pet.x, site.oy() + 1.1F + pet.lift, site.oz() + pet.z);
                FontRenderer font = kit.medium(11.0F);
                String name = data.foodNow() < 25.0F ? data.name + tr(" (голоден)", " (hungry)") : data.name;
                int color = data.foodNow() < 25.0F ? MenuKit.DANGER : pet == selectedPet ? MenuKit.GOLD : MenuKit.WHITE;
                float nameY = placeLabel(used, tag[0], tag[1], kit.width(font, name) + kit.s(4.0F), kit.line(11.0F));
                kit.textCenter(matrix, font, name, tag[0], nameY, kit.line(11.0F), color);
                if (pet.nap && pet.busy()) {
                    float[] sleep = view.project(site.ox() + pet.x, site.oy() + 1.5F + pet.lift + (float) Math.sin(time * 1.5F) * 0.08F, site.oz() + pet.z);
                    float sleepY = placeLabel(used, sleep[0], sleep[1], kit.s(44.0F), kit.line(14.0F));
                    kit.textCenter(matrix, kit.medium(14.0F), "z Z z", sleep[0], sleepY, kit.line(14.0F), MenuKit.WHITE);
                }
            }
        }
        for (RoomView.Resident me : view.residents) {
            float[] tag = view.project(me.x, me.y + 2.15F, me.z);
            FontRenderer tagFont = kit.medium(12.0F);
            float tagY = placeLabel(used, tag[0], tag[1], kit.width(tagFont, residentName(me)) + kit.s(4.0F), kit.line(12.0F));
            kit.textCenter(matrix, tagFont, residentName(me), tag[0], tagY, kit.line(12.0F), me == view.controlled ? 0xFF7BE07B : MenuKit.ACCENT);
            if (me.sayTime > 0.0F) {
                FontRenderer font = kit.medium(12.0F);
                float textW = kit.width(font, me.said);
                float bubbleY = placeLabel(used, tag[0], tagY - kit.s(28.0F), textW + kit.s(16.0F), kit.s(26.0F));
                kit.rect(matrix, tag[0] - textW / 2.0F - kit.s(8.0F), bubbleY, textW + kit.s(16.0F), kit.s(26.0F), kit.s(8.0F), 0xE0F2F4FA, 0);
                kit.textCenter(matrix, font, me.said, tag[0], bubbleY, kit.s(26.0F), 0xFF1A1C28);
            }
        }
    }

    private void drawGlows(DrawContext context, MenuKit kit) {
        float intensity = 0.25F + view.night * 0.75F;
        int right = (int) kit.x(PANEL_X - 8.0F);
        context.enableScissor(0, 0, right, height);
        for (RoomView.Site site : view.sites) {
            for (RoomStore.Placed item : site.room().placed) {
                int color = lightColor(item);
                if (color == 0 || item.off) continue;
                RoomDecor.Def def = RoomDecor.of(item.id);
                float y = def != null && def.kind() == RoomDecor.Kind.LIGHT ? 1.7F : 0.7F;
                float[] point = view.project(site.ox() + item.x + 0.5F, site.oy() + item.z + y, site.oz() + item.y + 0.5F);
                glow(context, point, view.zoom * 4.2F, color, intensity);
            }
            for (RoomStore.Framed frame : site.room().frames) {
                RoomDecor.Scene scene = RoomDecor.WINDOWS.get(frame.id);
                if (scene == null || scene.painting() || frame.closed || frame.side == 3 || frame.row >= site.wallRows(frame.side)) continue;
                float wx = frame.side == 1 ? site.ox() + frame.along + 0.5F : frame.side == 0 ? site.ox() : site.ox() + site.room().size;
                float wz = frame.side == 1 ? site.oz() : site.oz() + frame.along + 0.5F;
                float[] point = view.project(wx, site.oy() + frame.row + 0.5F, wz);
                glow(context, point, view.zoom * 3.0F, view.night > 0.5F ? 0xFF8EA8FF : 0xFFFFE9B8, 0.35F);
            }
        }
        context.disableScissor();
    }

    private static int lightColor(RoomStore.Placed item) {
        RoomDecor.Def def = RoomDecor.of(item.id);
        if (def != null) return def.glow() ? def.glowColor() : 0;
        return ITEM_LIGHTS.getOrDefault(item.id, 0);
    }

    private static void glow(DrawContext context, float[] point, float size, int color, float intensity) {
        int alpha = Math.min(255, (int) (intensity * 170.0F));
        int s = Math.max(2, (int) size);
        context.drawTexture(TargetHud.BLOOM_PIPELINE, TargetHud.BLOOM_TEXTURE, (int) point[0] - s / 2, (int) point[1] - s / 2,
                0.0F, 0.0F, s, s, s, s, s, s, (alpha << 24) | (color & 0xFFFFFF));
    }

    private float tabWidth() {
        return (PANEL_W - 32.0F - (TABS_RU.length - 1) * TAB_GAP) / TABS_RU.length;
    }

    private void drawPetCard(MatrixStack matrix, MenuKit kit, int mouseX, int mouseY) {
        if (selectedPet == null) return;
        RoomStore.PetInfo data = info(selectedPet.id);
        float x = kit.x(CARD_X);
        float y = kit.y(CARD_Y);
        kit.glass(matrix, x, y, kit.s(CARD_W), kit.s(CARD_H), kit.s(16.0F), 0x88121420, MenuKit.GLASS_OUTLINE);
        String name = renaming ? data.name + "_" : data.name;
        kit.text(matrix, kit.bold(19.0F), name, x + kit.s(16.0F), y + kit.s(12.0F), kit.line(19.0F), renaming ? MenuKit.ACCENT : MenuKit.WHITE);
        kit.text(matrix, kit.medium(12.0F), tr("Любовь: ", "Love: ") + data.love, x + kit.s(16.0F), y + kit.s(44.0F), kit.line(12.0F), MenuKit.SOFT);
        float barW = kit.s(CARD_W - 32.0F);
        float barY = y + kit.s(66.0F);
        kit.rect(matrix, x + kit.s(16.0F), barY, barW, kit.s(9.0F), kit.s(4.0F), 0x24FFFFFF, 0);
        float food = data.foodNow() / 100.0F;
        if (food > 0.01F) kit.rect(matrix, x + kit.s(16.0F), barY, Math.max(kit.s(9.0F), barW * food), kit.s(9.0F), kit.s(4.0F), food < 0.25F ? MenuKit.DANGER : 0xFF7BE07B, 0);
        kit.text(matrix, kit.medium(11.0F), tr("Сытость ", "Hunger ") + Math.round(data.foodNow()) + "%", x + kit.s(16.0F), barY + kit.s(11.0F), kit.line(11.0F), MenuKit.SOFT);
        float buttonY = y + kit.s(106.0F);
        footerButton(matrix, kit, x + kit.s(16.0F), buttonY, 128.0F, tr("Корм · ", "Food · ") + FOOD_PRICE, mouseX, mouseY);
        footerButton(matrix, kit, x + kit.s(150.0F), buttonY, 128.0F, tr("Лакомство · ", "Treat · ") + TREAT_PRICE, mouseX, mouseY);
        footerButton(matrix, kit, x + kit.s(284.0F), buttonY, 128.0F, tr("Погладить", "Pet"), mouseX, mouseY);
        footerButton(matrix, kit, x + kit.s(16.0F), buttonY + kit.s(48.0F), 196.0F, renaming ? tr("Готово (Enter)", "Done (Enter)") : tr("Переименовать", "Rename"), mouseX, mouseY);
        footerButton(matrix, kit, x + kit.s(218.0F), buttonY + kit.s(48.0F), 194.0F, tr("Закрыть", "Close"), mouseX, mouseY);
    }

    private boolean clickPetCard(MenuKit kit, double mx, double my) {
        if (selectedPet == null) return false;
        float x = kit.x(CARD_X);
        float y = kit.y(CARD_Y);
        if (!MenuKit.inside(mx, my, x, y, kit.s(CARD_W), kit.s(CARD_H))) return false;
        RoomStore.PetInfo data = info(selectedPet.id);
        float buttonY = y + kit.s(106.0F);
        if (MenuKit.inside(mx, my, x + kit.s(16.0F), buttonY, kit.s(128.0F), kit.s(BUTTON_H))) feed(data, FOOD_PRICE, 30.0F, 0);
        else if (MenuKit.inside(mx, my, x + kit.s(150.0F), buttonY, kit.s(128.0F), kit.s(BUTTON_H))) feed(data, TREAT_PRICE, 70.0F, 5);
        else if (MenuKit.inside(mx, my, x + kit.s(284.0F), buttonY, kit.s(128.0F), kit.s(BUTTON_H))) stroke(selectedPet);
        else if (MenuKit.inside(mx, my, x + kit.s(16.0F), buttonY + kit.s(48.0F), kit.s(196.0F), kit.s(BUTTON_H))) {
            renaming = !renaming;
            store.save();
        } else if (MenuKit.inside(mx, my, x + kit.s(218.0F), buttonY + kit.s(48.0F), kit.s(194.0F), kit.s(BUTTON_H))) {
            selectedPet = null;
            renaming = false;
        }
        return true;
    }

    private void feed(RoomStore.PetInfo data, long price, float food, int love) {
        if (!pay(price)) return;
        data.feed(food);
        data.love += love;
        selectedPet.wake();
        selectedPet.happy = 1.6F;
        selectedPet.hop = 0.3F;
        store.save();
        sound(SoundEvents.ENTITY_GENERIC_EAT.value());
        hearts(selectedPetRoom, selectedPet);
        say(data.name + tr(" доволен", " is happy"), MenuKit.GOLD);
    }

    private void stroke(RoomView.Pet pet) {
        RoomStore.PetInfo data = info(pet.id);
        data.love++;
        pet.wake();
        pet.happy = 1.6F;
        pet.hop = 0.4F;
        pet.wait = 2.0F;
        store.save();
        sound(SoundEvents.ENTITY_CAT_PURREOW);
        hearts(selectedPetRoom, pet);
    }

    private void hearts(RoomStore.Room target, RoomView.Pet pet) {
        RoomView.Site site = siteOf(target);
        if (site == null) return;
        for (int i = 0; i < 6; i++) {
            addParticle(site.ox() + pet.x + (random.nextFloat() - 0.5F) * 0.5F, site.oy() + 0.9F + pet.lift, site.oz() + pet.z,
                    (random.nextFloat() - 0.5F) * 0.2F, 0.6F, 0.0F, 1.2F, 0.05F, 0xFFFF5C7A);
        }
    }

    private void drawPanel(DrawContext context, MatrixStack matrix, MenuKit kit, int mouseX, int mouseY) {
        float x = kit.x(PANEL_X);
        float y = kit.y(PANEL_Y);
        float w = kit.s(PANEL_W);
        kit.glass(matrix, x, y, w, kit.s(PANEL_H), kit.s(18.0F), MenuKit.GLASS, MenuKit.GLASS_OUTLINE);
        kit.text(matrix, kit.medium(15.0F), tr("Коины: ", "Coins: ") + CasinoWallet.balance(), x + kit.s(16.0F), y + kit.s(12.0F), kit.line(15.0F), MenuKit.GOLD);

        float tabW = tabWidth();
        for (int i = 0; i < TABS_RU.length; i++) {
            float tx = x + kit.s(16.0F + i * (tabW + TAB_GAP));
            float ty = y + kit.s(44.0F);
            boolean active = tab == i;
            boolean hovered = MenuKit.inside(mouseX, mouseY, tx, ty, kit.s(tabW), kit.s(TAB_H));
            kit.rect(matrix, tx, ty, kit.s(tabW), kit.s(TAB_H), kit.s(10.0F), active ? 0x6687BDFF : hovered ? MenuKit.GLASS_HOVER : MenuKit.GLASS, 0);
            kit.textCenter(matrix, kit.medium(9.5F), tr(TABS_RU[i], TABS_EN[i]), tx + kit.s(tabW) / 2.0F, ty, kit.s(TAB_H), active ? MenuKit.WHITE : MenuKit.SOFT);
        }

        List<Entry> list = entries();
        page = Math.min(page, pages(list) - 1);
        int start = page * COLUMNS * ROWS;
        int end = Math.min(list.size(), start + COLUMNS * ROWS);
        for (int i = start; i < end; i++) {
            Entry entry = list.get(i);
            float[] cell = cellPosition(kit, i - start);
            boolean hovered = MenuKit.inside(mouseX, mouseY, cell[0], cell[1], kit.s(CELL_W), kit.s(CELL_H));
            kit.rect(matrix, cell[0], cell[1], kit.s(CELL_W), kit.s(CELL_H), kit.s(10.0F),
                    hovered ? MenuKit.GLASS_HOVER : MenuKit.GLASS, isActive(entry) ? MenuKit.ACCENT : 0);
            FontRenderer font = kit.medium(10.0F);
            kit.textCenter(matrix, font, kit.fitText(font, entry.name(), kit.s(CELL_W - 8.0F)), cell[0] + kit.s(CELL_W) / 2.0F,
                    cell[1] + kit.s(60.0F), kit.line(10.0F), MenuKit.WHITE);
            kit.textCenter(matrix, font, cellCaption(entry), cell[0] + kit.s(CELL_W) / 2.0F, cell[1] + kit.s(78.0F), kit.line(10.0F), MenuKit.GOLD);
        }

        float footerY = y + kit.s(PANEL_H - 16.0F - BUTTON_H);
        if (list.isEmpty()) {
            kit.textCenter(matrix, kit.medium(13.0F), tr("Пока пусто: выбей что-нибудь в казино", "Nothing yet: win items in the casino"), x + w / 2.0F, y + kit.s(200.0F), kit.line(13.0F), MenuKit.SOFT);
        }
        footerButton(matrix, kit, x + kit.s(16.0F), footerY, 44.0F, "<", mouseX, mouseY);
        footerButton(matrix, kit, x + kit.s(68.0F), footerY, 44.0F, ">", mouseX, mouseY);
        kit.text(matrix, kit.medium(13.0F), (page + 1) + " / " + pages(list), x + kit.s(122.0F), footerY, kit.s(BUTTON_H), MenuKit.SOFT);
        footerButton(matrix, kit, x + w - kit.s(136.0F), footerY, 120.0F, tr("Назад", "Back"), mouseX, mouseY);

        FontRenderer.flushQueuedText(context);
        Render2DUtil.onRender(context);
        context.drawDeferredElements();
        float iconScale = kit.s(2.4F);
        float iconSize = kit.s(40.0F);
        for (int i = start; i < end; i++) {
            Entry entry = list.get(i);
            float[] cell = cellPosition(kit, i - start);
            float cx = cell[0] + kit.s(CELL_W) / 2.0F;
            float cy = cell[1] + kit.s(32.0F);
            Identifier texture = entryTexture(entry);
            if (texture != null) {
                kit.texture(context, texture, cx - iconSize / 2.0F, cy - iconSize / 2.0F, iconSize, iconSize, 64, 64, MenuKit.WHITE);
                continue;
            }
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(cx, cy);
            context.getMatrices().scale(iconScale, iconScale);
            context.drawItem(entryStack(entry), -8, -8);
            context.getMatrices().popMatrix();
        }
    }

    private void drawWrapped(MatrixStack matrix, MenuKit kit, FontRenderer font, String text, float x, float y, float maxWidth, int color) {
        String line = "";
        float top = y;
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (kit.width(font, next) > maxWidth && !line.isEmpty()) {
                kit.text(matrix, font, line, x, top, kit.line(14.0F), color);
                top += kit.line(14.0F);
                line = word;
            } else {
                line = next;
            }
        }
        if (!line.isEmpty()) kit.text(matrix, font, line, x, top, kit.line(14.0F), color);
    }

    private float placeLabel(List<float[]> used, float cx, float y, float w, float h) {
        float top = y;
        boolean moved = true;
        while (moved) {
            moved = false;
            for (float[] box : used) {
                if (Math.abs(box[0] - cx) < (box[2] + w) / 2.0F && top < box[1] + box[3] && top + h > box[1]) {
                    top = box[1] - h - 1.0F;
                    moved = true;
                }
            }
        }
        used.add(new float[]{cx, top, w, h});
        return top;
    }

    private void footerButton(MatrixStack matrix, MenuKit kit, float x, float y, float width, String label, int mouseX, int mouseY) {
        boolean hovered = MenuKit.inside(mouseX, mouseY, x, y, kit.s(width), kit.s(BUTTON_H));
        kit.rect(matrix, x, y, kit.s(width), kit.s(BUTTON_H), kit.s(12.0F), hovered ? 0x6687BDFF : MenuKit.GLASS_HOVER, 0);
        FontRenderer font = kit.medium(width < 100.0F ? 10.5F : 13.0F);
        kit.textCenter(matrix, font, kit.fitText(font, label, kit.s(width - 8.0F)), x + kit.s(width) / 2.0F, y, kit.s(BUTTON_H), MenuKit.WHITE);
    }

    private float[] cellPosition(MenuKit kit, int index) {
        float x = kit.x(PANEL_X) + kit.s(16.0F + (index % COLUMNS) * (CELL_W + CELL_GAP));
        float y = kit.y(PANEL_Y) + kit.s(94.0F + (index / COLUMNS) * (CELL_H + 8.0F));
        return new float[]{x, y};
    }

    private void say(String text, int color) {
        message = text;
        messageColor = color;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        MenuKit kit = new MenuKit(width, height);
        double mx = click.x();
        double my = click.y();
        int button = click.buttonInfo().button();
        if (button == 0 && cat.pet(mx, my)) {
            mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.ENTITY_CAT_PURREOW, 1.1F, 0.8F));
            return true;
        }
        if (button == 0 && MenuKit.inside(mx, my, timeX(kit), kit.y(30.0F), kit.s(170.0F), kit.s(BUTTON_H))) {
            store.timeMode = (store.timeMode + 1) % TIME_LABELS_RU.length;
            store.save();
            sound(SoundEvents.BLOCK_LEVER_CLICK);
            return true;
        }
        if (button == 0 && clickTalkCard(kit, mx, my)) return true;
        if (button == 0 && clickPetCard(kit, mx, my)) return true;
        if (button == 0 && clickPanel(kit, mx, my)) return true;
        if (mx < kit.x(PANEL_X - 8.0F) && (button == 0 || button == 1)) {
            pressing = true;
            pressButton = button;
            dragged = false;
            pressX = mx;
            pressY = my;
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (pressing) {
            if (Math.abs(click.x() - pressX) + Math.abs(click.y() - pressY) > 5.0D) dragged = true;
            if (dragged && pressButton == 0) {
                view.yaw = Math.max(-30.0F, Math.min(30.0F, view.yaw + (float) deltaX * 0.3F));
                view.pitch = Math.max(12.0F, Math.min(32.0F, view.pitch + (float) deltaY * 0.15F));
            } else if (dragged) {
                view.panX += (float) deltaX;
                view.panY += (float) deltaY;
            }
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (pressing && click.buttonInfo().button() == pressButton) {
            pressing = false;
            if (!dragged) {
                if (pressButton == 0) leftClickRoom(click.x(), click.y());
                else order(click.x(), click.y());
            }
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        zoomFactor = Math.max(0.6F, Math.min(5.0F, zoomFactor + (float) vertical * 0.15F));
        return true;
    }

    private boolean clickPanel(MenuKit kit, double mx, double my) {
        float x = kit.x(PANEL_X);
        float y = kit.y(PANEL_Y);
        float w = kit.s(PANEL_W);
        if (!MenuKit.inside(mx, my, x, y, w, kit.s(PANEL_H))) return false;

        float tabW = tabWidth();
        for (int i = 0; i < TABS_RU.length; i++) {
            float tx = x + kit.s(16.0F + i * (tabW + TAB_GAP));
            if (MenuKit.inside(mx, my, tx, y + kit.s(44.0F), kit.s(tabW), kit.s(TAB_H))) {
                tab = i;
                page = 0;
                return true;
            }
        }
        List<Entry> list = entries();
        float footerY = y + kit.s(PANEL_H - 16.0F - BUTTON_H);
        if (MenuKit.inside(mx, my, x + kit.s(16.0F), footerY, kit.s(44.0F), kit.s(BUTTON_H))) {
            page = Math.max(0, page - 1);
            return true;
        }
        if (MenuKit.inside(mx, my, x + kit.s(68.0F), footerY, kit.s(44.0F), kit.s(BUTTON_H))) {
            page = Math.min(pages(list) - 1, page + 1);
            return true;
        }
        if (MenuKit.inside(mx, my, x + w - kit.s(136.0F), footerY, kit.s(120.0F), kit.s(BUTTON_H))) {
            close();
            return true;
        }
        int start = page * COLUMNS * ROWS;
        for (int i = start; i < Math.min(list.size(), start + COLUMNS * ROWS); i++) {
            float[] cell = cellPosition(kit, i - start);
            if (MenuKit.inside(mx, my, cell[0], cell[1], kit.s(CELL_W), kit.s(CELL_H))) {
                pick(list.get(i));
                return true;
            }
        }
        return true;
    }

    private void pick(Entry entry) {
        switch (tab) {
            case TAB_STYLE -> pickStyle(entry);
            case TAB_PETS -> pickPet(entry);
            case TAB_HOUSE -> pickHouse(entry);
            default -> {
                selected = entry.id().equals(selected) ? null : entry.id();
                boolean wall = tab == TAB_TROPHIES || entry.id().startsWith(RoomDecor.WINDOW_PREFIX);
                String hint = wall ? tr(". Кликни по стене", ". Click on a wall") : tr(". Кликни по полу", ". Click on the floor");
                say(selected == null ? tr("Выбор снят", "Selection cleared") : tr("Выбрано: ", "Selected: ") + entry.name() + hint, MenuKit.SOFT);
            }
        }
    }

    private boolean pay(long price) {
        if (CasinoWallet.spend(price)) return true;
        say(tr("Не хватает коинов: нужно ", "Not enough coins: need ") + price, MenuKit.DANGER);
        return false;
    }

    private void pickStyle(Entry entry) {
        String path = entry.id().substring(entry.id().indexOf(':') + 1);
        if (!isThemeOwned(entry)) {
            if (!pay(entry.price())) return;
            store.themes.add(path);
        }
        if (entry.id().startsWith(FLOOR_PREFIX)) room.floorTexture = path;
        else room.wallTexture = path;
        store.save();
        sound(SoundEvents.BLOCK_WOOD_PLACE);
        say(tr("Готово: ", "Applied: ") + entry.name(), MenuKit.GOLD);
    }

    private void pickPet(Entry entry) {
        String pet = entry.id().substring(PET_PREFIX.length());
        if (room.pets.remove(pet)) {
            syncPets(room);
            store.save();
            say(info(pet).name + tr(" ушёл из комнаты", " left the room"), MenuKit.SOFT);
            return;
        }
        for (RoomStore.Room each : store.rooms) {
            if (each.pets.remove(pet)) syncPets(each);
        }
        if (!store.pets.contains(pet)) {
            if (isLimitedPetLocked(pet)) {
                say(tr("Этот питомец выбивается в рулетке «Затмение»", "This pet is won in the Eclipse roulette"), MenuKit.DANGER);
                return;
            }
            if (!pet.equals("eclipse_spirit") && !pay(entry.price())) return;
            store.pets.add(pet);
        }
        if (room.pets.size() >= MAX_ROOM_PETS) {
            store.save();
            say(tr("В комнате максимум " + MAX_ROOM_PETS + " питомца", "Maximum " + MAX_ROOM_PETS + " pets per room"), MenuKit.DANGER);
            return;
        }
        room.pets.add(pet);
        syncPets(room);
        store.save();
        sound(SoundEvents.ENTITY_CAT_AMBIENT);
        say(info(pet).name + tr(" теперь живёт здесь. Кликни по нему, чтобы покормить или назвать", " now lives here. Click to feed or rename"), MenuKit.GOLD);
    }

    private void pickHouse(Entry entry) {
        String id = entry.id();
        if (id.startsWith(ROOM_PREFIX)) {
            switchRoom(store.rooms.get(Integer.parseInt(id.substring(ROOM_PREFIX.length()))));
            say(tr("Выбрана комната: ", "Selected room: ") + entry.name(), MenuKit.SOFT);
            return;
        }
        if (id.equals(BUY_ROOM)) {
            int count = 0;
            for (RoomStore.Room each : store.rooms) if (each.floor == room.floor) count++;
            if (!fitsBelow(room.floor, 8.0F)) {
                say(tr("Сначала сделай шире этаж ниже, иначе комната повиснет в воздухе", "Expand the floor below first, otherwise the room will float"), MenuKit.DANGER);
                return;
            }
            if (count >= ROOMS_PER_FLOOR) {
                say(tr("На этаже максимум " + ROOMS_PER_FLOOR + " комнаты, купи новый этаж", "Max " + ROOMS_PER_FLOOR + " rooms per floor, buy a new floor"), MenuKit.DANGER);
                return;
            }
            if (!pay(roomPrice())) return;
            addRoom(room.floor);
        } else if (id.equals(BUY_FLOOR)) {
            if (store.floors >= MAX_FLOORS) {
                say(tr("Максимум " + MAX_FLOORS + " этажей", "Maximum " + MAX_FLOORS + " floors"), MenuKit.DANGER);
                return;
            }
            if (!pay(floorPrice())) return;
            store.floors++;
            addRoom(store.floors - 1);
        } else if (id.equals(BUY_SIZE)) {
            if (room.size >= MAX_SIZE) {
                say(tr("Комната уже максимального размера", "Room is already at max size"), MenuKit.DANGER);
                return;
            }
            if (!fitsBelow(room.floor, 2.0F)) {
                say(tr("Сначала сделай шире этаж ниже", "Expand the floor below first"), MenuKit.DANGER);
                return;
            }
            if (!pay(sizePrice())) return;
            room.size += 2;
            say(tr("Ширина комнаты теперь ", "Room width is now ") + room.size, MenuKit.GOLD);
        }
        store.save();
        sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE);
    }

    private boolean fitsBelow(int floor, float extra) {
        return floor == 0 || floor >= view.floorWidths.length || view.floorWidths[floor] + extra <= view.floorWidths[floor - 1];
    }

    private void addRoom(int floor) {
        RoomStore.Room next = new RoomStore.Room();
        next.floor = floor;
        for (RoomStore.Room each : store.rooms) {
            if (each.floor != floor) continue;
            for (RoomStore.Framed frame : new ArrayList<>(each.frames)) {
                if (frame.side != 2) continue;
                each.frames.remove(frame);
                CasinoWallet.refund(PRICES.getOrDefault(frame.id, 0L));
            }
        }
        store.rooms.add(next);
        store.rooms.sort(Comparator.comparingInt(each -> each.floor));
        switchRoom(next);
        say(tr("Новая комната на " + (floor + 1) + " этаже", "New room on floor " + (floor + 1)), MenuKit.GOLD);
    }

    private RoomView.Pet petAt(double mx, double my) {
        for (RoomView.Site site : view.sites) {
            List<RoomView.Pet> pets = view.pets.get(site.room());
            if (pets == null) continue;
            for (RoomView.Pet pet : pets) {
                float height = pet.busy() ? pet.lift + 0.2F : pet.airborne() ? 0.95F : 0.2F;
                Vector3f hit = view.planePoint(mx, my, site.oy() + height);
                if (hit != null && Math.hypot(hit.x - site.ox() - pet.x, hit.z - site.oz() - pet.z) < 0.55D) {
                    selectedPetRoom = site.room();
                    return pet;
                }
            }
        }
        return null;
    }

    private void leftClickRoom(double mx, double my) {
        RoomView.Resident resident = residentAt(mx, my);
        if (resident != null) {
            view.controlled = resident;
            if (resident == view.altukha) {
                view.controlled = view.player;
                openTalk();
                return;
            }
            say(tr("Выбран персонаж: ", "Selected character: ") + residentName(resident) + tr(". ПКМ — куда идти", ". RMB — walk to"), MenuKit.SOFT);
            return;
        }
        RoomView.Pet pet = petAt(mx, my);
        if (pet != null) {
            selectedPet = pet;
            talkOpen = false;
            renaming = false;
            stroke(pet);
            return;
        }
        RoomView.Hit hit = view.pick(mx, my, RoomScreen::topLevel);
        if (hit == null) return;
        if (hit.site().room() != room) switchRoom(hit.site().room());
        if (selected == null) {
            interact(hit);
            return;
        }
        if (selected.startsWith(CASINO_PREFIX) || selected.startsWith(COSMETIC_PREFIX) || selected.startsWith(RoomDecor.WINDOW_PREFIX)) hangOnWall(hit);
        else placeFurniture(hit);
    }

    private void interact(RoomView.Hit hit) {
        if (hit.isWall()) {
            for (RoomStore.Framed frame : room.frames) {
                if (frame.side == hit.side() && frame.along == hit.along() && frame.row == hit.row() && frame.id.startsWith(RoomDecor.WINDOW_PREFIX) && !RoomDecor.WINDOWS.get(frame.id).painting()) {
                    frame.closed = !frame.closed;
                    store.save();
                    sound(SoundEvents.BLOCK_WOOD_PLACE);
                    say(frame.closed ? tr("Шторы закрыты", "Curtains closed") : tr("Шторы открыты", "Curtains opened"), MenuKit.SOFT);
                    return;
                }
            }
            say(tr("Выбрана комната", "Room selected"), MenuKit.SOFT);
            return;
        }
        RoomStore.Placed item = topAt(room, hit.x(), hit.y());
        if (item == null) {
            say(tr("Выбрана комната", "Room selected"), MenuKit.SOFT);
            return;
        }
        RoomDecor.Def def = RoomDecor.of(item.id);
        if (item.id.equals(JUKEBOX)) {
            nextSong();
            return;
        }
        if (item.id.equals(CHEST)) {
            sound(SoundEvents.BLOCK_CHEST_OPEN);
            sparkle(hit, 0xFFFFD36B);
            return;
        }
        if (ITEM_LIGHTS.containsKey(item.id) || (def != null && (def.kind() == RoomDecor.Kind.LIGHT || def.kind() == RoomDecor.Kind.FIREPLACE || def.kind() == RoomDecor.Kind.TV))) {
            item.off = !item.off;
            store.save();
            sound(SoundEvents.BLOCK_LEVER_CLICK);
            say(item.off ? tr("Выключено", "Turned off") : tr("Включено", "Turned on"), MenuKit.SOFT);
            return;
        }
        if (def == null) return;
        switch (def.kind()) {
            case WARDROBE -> {
                if (InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT) || InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT)) nextHeldItem();
                else nextOutfit();
            }
            case BOWL -> {
                if (!pay(FOOD_PRICE)) return;
                item.fill += 3;
                store.save();
                sound(SoundEvents.ENTITY_GENERIC_EAT.value());
                say(tr("Миска наполнена, порций: ", "Bowl filled, portions: ") + item.fill, MenuKit.GOLD);
            }
            case BALL -> {
                sound(SoundEvents.ENTITY_SLIME_JUMP);
                sparkle(hit, 0xFFFF6B6B);
            }
            default -> { }
        }
    }

    private void sparkle(RoomView.Hit hit, int color) {
        RoomView.Site site = hit.site();
        for (int i = 0; i < 12; i++) {
            addParticle(site.ox() + hit.x() + 0.5F, site.oy() + 0.8F, site.oz() + hit.y() + 0.5F,
                    (random.nextFloat() - 0.5F) * 1.2F, random.nextFloat() * 1.2F, (random.nextFloat() - 0.5F) * 1.2F, 0.9F, 0.03F, color);
        }
    }

    private void nextOutfit() {
        List<String> names = List.of(tr("топ и шорты", "top & shorts"), tr("бикини с рубашкой", "bikini & shirt"), tr("худи и джинсы", "hoodie & jeans"));
        view.outfit = (Math.floorMod(view.outfit, names.size()) + 1) % names.size();
        store.outfit = view.outfit;
        store.save();
        sound(SoundEvents.BLOCK_WOODEN_DOOR_OPEN);
        say(tr("Она переоделась: ", "She changed into: ") + names.get(view.outfit) + tr(". Shift + клик — взять вещь из шкафа", ". Shift + click — take item from wardrobe"), MenuKit.GOLD);
    }

    private void nextHeldItem() {
        List<String> weapons = new ArrayList<>();
        for (Entry entry : trophies()) if (frameIcon(entry.id()) == null) weapons.add(entry.id());
        if (weapons.isEmpty()) {
            say(tr("В шкафу пусто: выбей косметику в казино", "Wardrobe is empty: win cosmetics in the casino"), MenuKit.SOFT);
            return;
        }
        int index = view.heldId == null ? -1 : weapons.indexOf(view.heldId);
        view.heldId = index + 1 >= weapons.size() ? null : weapons.get(index + 1);
        store.held = view.heldId == null ? "" : view.heldId;
        store.save();
        sound(SoundEvents.BLOCK_WOODEN_DOOR_OPEN);
        say(view.heldId == null ? tr("Убрал всё обратно в шкаф", "Put everything back in the wardrobe") : tr("Взял из шкафа новую вещь", "Took a new item from the wardrobe"), MenuKit.GOLD);
    }

    private void stopSong() {
        if (song != null) mc.getSoundManager().stop(song);
        song = null;
    }

    private void nextSong() {
        stopSong();
        List<net.minecraft.registry.entry.RegistryEntry<SoundEvent>> tracks = List.of(SoundEvents.MUSIC_DISC_CAT, SoundEvents.MUSIC_DISC_BLOCKS, SoundEvents.MUSIC_DISC_CHIRP,
                SoundEvents.MUSIC_DISC_MELLOHI, SoundEvents.MUSIC_DISC_STAL, SoundEvents.MUSIC_DISC_PIGSTEP);
        songIndex++;
        if (songIndex >= tracks.size()) {
            songIndex = -1;
            say(tr("Джукбокс выключен", "Jukebox turned off"), MenuKit.SOFT);
            return;
        }
        mc.getMusicTracker().stop();
        song = PositionedSoundInstance.ui(tracks.get(songIndex), 1.0F);
        mc.getSoundManager().play(song);
        say(tr("Играет пластинка " + (songIndex + 1) + " из " + tracks.size() + ". Клик — следующая", "Playing disc " + (songIndex + 1) + " of " + tracks.size() + ". Click for next"), MenuKit.GOLD);
    }

    private void placeFurniture(RoomView.Hit hit) {
        if (hit.isWall()) {
            say(tr("Мебель ставится на пол", "Furniture goes on the floor"), MenuKit.SOFT);
            return;
        }
        boolean flat = isFlat(selected);
        int level = flat ? 0 : topLevel(room, hit.x(), hit.y());
        RoomStore.Placed below = topAt(room, hit.x(), hit.y());
        boolean door = hit.y() == RoomView.DOOR_Z && (hit.x() == 0 || hit.x() == room.size - 1);
        boolean bedFootDoor = isBed(selected) && hit.y() - 1 == RoomView.DOOR_Z && (hit.x() == 0 || hit.x() == room.size - 1);
        if (!flat && (door || bedFootDoor)) {
            say(tr("Здесь проход к двери, поставь рядом", "That blocks the doorway, place nearby"), MenuKit.DANGER);
            return;
        }
        if (!flat && level > 0 && (RoomDecor.of(selected) != null || isBed(selected) || RoomDecor.of(below.id) != null)) {
            say(tr("Сверху ставятся только обычные блоки", "Only regular blocks can be stacked on top"), MenuKit.DANGER);
            return;
        }
        if (below != null && isBed(below.id)) {
            say(tr("На кровать ничего не поставить", "Cannot place items on a bed"), MenuKit.DANGER);
            return;
        }
        if (flat) {
            RoomStore.Placed old = rugOf(room);
            if (old != null && old.id.equals(selected)) {
                say(tr("Этот ковёр уже лежит в комнате", "This rug is already in the room"), MenuKit.DANGER);
                return;
            }
            if (old != null) {
                room.placed.remove(old);
                CasinoWallet.refund(PRICES.getOrDefault(old.id, 0L));
            }
        }
        if (level >= MAX_STACK) {
            say(tr("Выше " + MAX_STACK + " ставить нельзя", "Cannot stack higher than " + MAX_STACK), MenuKit.DANGER);
            return;
        }
        if (isBed(selected)) {
            if (hit.y() < 1) {
                say(tr("Кровати нужны две клетки: отодвинь её от стены", "A bed needs two tiles: move it away from the wall"), MenuKit.DANGER);
                return;
            }
            if (level > 0 || topLevel(room, hit.x(), hit.y() - 1) > 0) {
                say(tr("Для кровати нужны две свободные клетки на полу", "A bed needs two free floor tiles"), MenuKit.DANGER);
                return;
            }
        }
        long price = PRICES.getOrDefault(selected, 0L);
        if (price > 0L && !pay(price)) return;
        RoomStore.Placed item = new RoomStore.Placed(selected, hit.x(), hit.y(), level);
        item.placedAt = System.currentTimeMillis();
        room.placed.add(item);
        store.save();
        sound(SoundEvents.BLOCK_STONE_PLACE);
        say("-" + price + tr(" коинов", " coins"), MenuKit.SOFT);
    }

    private void hangOnWall(RoomView.Hit hit) {
        if (!hit.isWall()) {
            say(tr("Это вешается на стену: кликни по стене", "This hangs on a wall: click on a wall"), MenuKit.SOFT);
            return;
        }
        boolean window = selected.startsWith(RoomDecor.WINDOW_PREFIX);
        if (!window) {
            int limit = 0;
            for (Entry entry : trophies()) if (entry.id().equals(selected)) limit = entry.limit();
            if (framedCount(selected) >= limit) {
                say(tr("Этот трофей уже висит на стене", "This trophy is already on the wall"), MenuKit.DANGER);
                return;
            }
        }
        for (RoomStore.Framed frame : room.frames) {
            if (frame.side == hit.side() && frame.along == hit.along() && frame.row == hit.row()) {
                say(tr("Здесь уже что-то висит", "Something is already hanging here"), MenuKit.DANGER);
                return;
            }
        }
        long price = PRICES.getOrDefault(selected, 0L);
        if (window && !pay(price)) return;
        room.frames.add(new RoomStore.Framed(selected, hit.side(), hit.along(), hit.row()));
        store.save();
        sound(SoundEvents.ENTITY_ITEM_FRAME_ADD_ITEM);
        say(window ? RoomDecor.WINDOWS.get(selected).painting() ? tr("Картина повешена", "Painting hung") : tr("Окно готово. Клик по нему двигает шторы", "Window placed. Click it to toggle curtains") : tr("Повешено в рамку", "Placed in frame"), MenuKit.GOLD);
    }

    private String residentName(RoomView.Resident resident) {
        if (resident == view.altukha) return tr("Девушка", "Girl");
        return resident.name.isEmpty() ? mc.getSession().getUsername() : resident.name;
    }

    private RoomView.Resident residentAt(double mx, double my) {
        for (RoomView.Resident resident : view.residents) {
            float[] feet = view.project(resident.x, resident.y, resident.z);
            float[] head = view.project(resident.x, resident.y + 1.9F, resident.z);
            if (Math.abs(mx - feet[0]) < view.zoom * 0.4F && my <= feet[1] && my >= head[1]) return resident;
        }
        return null;
    }

    private void order(double mx, double my) {
        cancelActivity();
        RoomView.Resident me = view.controlled;
        RoomView.Pet pet = petAt(mx, my);
        if (pet != null) {
            RoomView.Site site = siteOf(selectedPetRoom);
            if (site == null) return;
            route(me, site, site.ox() + pet.x, Math.max(0.5F, pet.z - 0.8F), () -> {
                me.petting = 1.6F;
                me.rest = 20.0F;
                pet.wake();
                pet.happy = 1.6F;
                pet.hop = 0.3F;
                info(pet.id).love++;
                store.save();
            });
            say(residentName(me) + tr(" идёт гладить питомца", " is going to pet the pet"), MenuKit.SOFT);
            return;
        }
        RoomView.Hit hit = view.pick(mx, my, RoomScreen::topLevel);
        if (hit == null || hit.isWall()) return;
        RoomView.Site site = hit.site();
        RoomStore.Placed item = topAt(site.room(), hit.x(), hit.y());
        float x = hit.x() + 0.5F;
        float z = hit.y() + 0.5F;
        RoomView.Resident.Action arrive = () -> me.rest = 25.0F;
        if (item != null && isBed(item.id)) {
            z = item.y;
            arrive = () -> {
                me.sleeping = true;
                me.rest = 25.0F;
            };
        } else if (item != null && RoomDecor.of(item.id) != null && RoomDecor.of(item.id).kind() == RoomDecor.Kind.SEAT) {
            int rot = item.rot;
            arrive = () -> {
                me.sitting = true;
                me.rest = 25.0F;
                me.yaw = rot * 90.0F;
            };
        } else if (item != null && !isFlat(item.id)) {
            z = Math.min(RoomView.DEPTH - 0.4F, hit.y() + 1.5F);
        }
        route(me, site, site.ox() + x, z, arrive);
        for (int i = 0; i < 8; i++) {
            addParticle(site.ox() + x + (random.nextFloat() - 0.5F) * 0.6F, site.oy() + 0.1F, z + (random.nextFloat() - 0.5F) * 0.6F,
                    0.0F, 0.5F, 0.0F, 0.6F, 0.03F, 0xFF7BE07B);
        }
    }

    private void speak(RoomView.Resident who, String text) {
        who.said = text;
        who.sayTime = 3.5F;
    }

    private void addBond(int amount) {
        store.bond = Math.max(0, Math.min(100, store.bond + amount));
        store.save();
    }

    private RoomView.Site siteOnFloor(float y) {
        int floor = Math.round(y / RoomView.FLOOR_GAP);
        for (RoomView.Site site : view.sites) {
            if (Math.round(site.oy() / RoomView.FLOOR_GAP) == floor) return site;
        }
        return view.sites.getFirst();
    }

    private void openTalk() {
        cancelActivity();
        talkOpen = true;
        selectedPet = null;
        renaming = false;
        topic = nextTopic();
        answer = null;
        RoomView.Resident her = view.altukha;
        RoomView.Resident me = view.player;
        her.route.clear();
        her.onArrive = null;
        her.moving = false;
        her.rest = 30.0F;
        RoomView.Site site = siteOnFloor(her.y);
        float x = Math.max(site.ox() + 0.5F, her.x - 1.0F);
        route(me, site, x, her.z, () -> {
            me.rest = 30.0F;
            me.yaw = -90.0F;
            her.yaw = 90.0F;
        });
    }

    private float[] talkReplyRow(MenuKit kit, int index) {
        return new float[]{kit.x(TALK_X) + kit.s(16.0F), kit.y(TALK_Y) + kit.s(112.0F + index * 48.0F)};
    }

    private float[] talkActivity(MenuKit kit, int index) {
        return new float[]{kit.x(TALK_X) + kit.s(16.0F + index * 91.0F), kit.y(TALK_Y) + kit.s(TALK_H - 58.0F)};
    }

    private void drawTalkCard(MatrixStack matrix, MenuKit kit, int mouseX, int mouseY) {
        if (!talkOpen) return;
        float x = kit.x(TALK_X);
        float y = kit.y(TALK_Y);
        kit.glass(matrix, x, y, kit.s(TALK_W), kit.s(TALK_H), kit.s(16.0F), 0xB0121420, MenuKit.GLASS_OUTLINE);
        kit.text(matrix, kit.bold(19.0F), tr("Девушка", "Girl"), x + kit.s(16.0F), y + kit.s(10.0F), kit.line(19.0F), MenuKit.WHITE);
        kit.text(matrix, kit.medium(12.0F), AltukhaTalk.level(store.bond, store.couple) + " · " + store.bond + " / 100", x + kit.s(120.0F), y + kit.s(16.0F), kit.line(12.0F), MenuKit.GOLD);
        footerButton(matrix, kit, x + kit.s(TALK_W - 60.0F), y + kit.s(6.0F), 44.0F, "X", mouseX, mouseY);
        if (!store.couple && store.bond >= COUPLE_BOND) {
            footerButton(matrix, kit, x + kit.s(TALK_W - 66.0F - COUPLE_BUTTON_W), y + kit.s(6.0F), COUPLE_BUTTON_W, tr("Предложить встречаться", "Ask to date"), mouseX, mouseY);
        }
        float barW = kit.s(TALK_W - 32.0F);
        kit.rect(matrix, x + kit.s(16.0F), y + kit.s(46.0F), barW, kit.s(6.0F), kit.s(3.0F), 0x24FFFFFF, 0);
        if (store.bond > 0) kit.rect(matrix, x + kit.s(16.0F), y + kit.s(46.0F), Math.max(kit.s(6.0F), barW * store.bond / 100.0F), kit.s(6.0F), kit.s(3.0F), 0xFFE58BC9, 0);
        drawWrapped(matrix, kit, kit.medium(14.0F), answer != null ? answer : topic.line(), x + kit.s(16.0F), y + kit.s(60.0F), kit.s(TALK_W - 32.0F), MenuKit.WHITE);
        if (answer != null) {
            float[] row = talkReplyRow(kit, 0);
            footerButton(matrix, kit, row[0], row[1], TALK_W - 32.0F, tr("Поговорить ещё", "Talk more"), mouseX, mouseY);
        } else {
            for (int i = 0; i < topic.replies().size(); i++) {
                float[] row = talkReplyRow(kit, i);
                footerButton(matrix, kit, row[0], row[1], TALK_W - 32.0F, topic.replies().get(i).text(), mouseX, mouseY);
            }
        }
        for (int i = 0; i < ACTIVITY_LABELS_RU.length; i++) {
            float[] cell = talkActivity(kit, i);
            footerButton(matrix, kit, cell[0], cell[1], 86.0F, tr(ACTIVITY_LABELS_RU[i], ACTIVITY_LABELS_EN[i]), mouseX, mouseY);
        }
    }

    private boolean clickTalkCard(MenuKit kit, double mx, double my) {
        if (!talkOpen) return false;
        float x = kit.x(TALK_X);
        float y = kit.y(TALK_Y);
        if (!MenuKit.inside(mx, my, x, y, kit.s(TALK_W), kit.s(TALK_H))) return false;
        if (MenuKit.inside(mx, my, x + kit.s(TALK_W - 60.0F), y + kit.s(6.0F), kit.s(44.0F), kit.s(BUTTON_H))) {
            talkOpen = false;
            return true;
        }
        if (!store.couple && store.bond >= COUPLE_BOND && MenuKit.inside(mx, my, x + kit.s(TALK_W - 66.0F - COUPLE_BUTTON_W), y + kit.s(6.0F), kit.s(COUPLE_BUTTON_W), kit.s(BUTTON_H))) {
            store.couple = true;
            store.save();
            answer = tr("Я думала, ты никогда не спросишь. Давай попробуем.", "I thought you'd never ask. Let's try.");
            speak(view.altukha, tr("Давай попробуем", "Let's try"));
            sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE);
            heartsAt(view.altukha);
            return true;
        }
        for (int i = 0; i < ACTIVITY_LABELS_RU.length; i++) {
            float[] cell = talkActivity(kit, i);
            if (MenuKit.inside(mx, my, cell[0], cell[1], kit.s(86.0F), kit.s(BUTTON_H))) {
                startActivity(i);
                return true;
            }
        }
        if (answer != null) {
            float[] row = talkReplyRow(kit, 0);
            if (MenuKit.inside(mx, my, row[0], row[1], kit.s(TALK_W - 32.0F), kit.s(BUTTON_H))) {
                topic = nextTopic();
                answer = null;
            }
            return true;
        }
        for (int i = 0; i < topic.replies().size(); i++) {
            float[] row = talkReplyRow(kit, i);
            if (MenuKit.inside(mx, my, row[0], row[1], kit.s(TALK_W - 32.0F), kit.s(BUTTON_H))) {
                AltukhaTalk.Reply reply = topic.replies().get(i);
                answer = reply.answer();
                addBond(reply.bond());
                speak(view.altukha, reply.answer());
                sound(SoundEvents.BLOCK_LEVER_CLICK);
                return true;
            }
        }
        return true;
    }

    private Spot findSpot(java.util.function.Predicate<RoomStore.Placed> test) {
        RoomView.Site current = siteOf(room);
        if (current != null) {
            for (RoomStore.Placed item : room.placed) if (test.test(item)) return new Spot(current, item);
        }
        for (RoomView.Site site : view.sites) {
            for (RoomStore.Placed item : site.room().placed) if (test.test(item)) return new Spot(site, item);
        }
        return null;
    }

    private void startDate() {
        RoomView.Resident her = view.altukha;
        if (!store.couple) {
            speak(her, tr("Сначала позови меня встречаться", "Ask me out first"));
            return;
        }
        Spot spot = findSpot(item -> RoomDecor.of(item.id) != null && RoomDecor.of(item.id).kind() == RoomDecor.Kind.SEAT);
        if (spot == null) {
            speak(her, tr("Нужен стул или диван: они в разделе «Декор»", "We need a chair or sofa: check the Decor tab"));
            return;
        }
        activity = new Activity(ACTIVITY_DATE, spot.site(), spot.item(), null);
        goTogether(spot.site(), spot.site().ox() + spot.item().x + 0.5F, spot.item().y + 0.5F, spot.item().rot * 90.0F);
        talkOpen = false;
    }

    private AltukhaTalk.Topic nextTopic() {
        List<String> names = new ArrayList<>();
        for (RoomStore.Room each : store.rooms) {
            for (String id : each.pets) names.add(info(id).name);
        }
        AltukhaTalk.Topic next = AltukhaTalk.next(random, store.couple, names, store.seenTalks);
        store.save();
        return next;
    }

    private void heartsAt(RoomView.Resident who) {
        for (int i = 0; i < 8; i++) {
            addParticle(who.x + (random.nextFloat() - 0.5F) * 0.7F, who.y + 1.7F, who.z, (random.nextFloat() - 0.5F) * 0.3F, 0.6F, 0.0F, 1.3F, 0.055F, 0xFFFF5C7A);
        }
    }

    private void startHug(int kind) {
        RoomView.Resident me = view.player;
        RoomView.Resident her = view.altukha;
        if (!store.couple && (kind == ACTIVITY_KISS || store.bond < 50)) {
            speak(her, tr("Мы пока не настолько близки", "We're not that close yet"));
            return;
        }
        RoomView.Site site = siteOnFloor(her.y);
        Activity current = new Activity(kind, site, null, null);
        activity = current;
        talkOpen = false;
        her.route.clear();
        her.onArrive = null;
        her.moving = false;
        her.sitting = false;
        her.sleeping = false;
        her.rest = 999.0F;
        me.rest = 999.0F;
        route(me, site, Math.max(site.ox() + 0.4F, her.x - 0.55F), her.z, () -> {
            me.yaw = -90.0F;
            her.yaw = 90.0F;
            if (activity == current) {
                current.arrived = 2;
                beginActivity(current);
            }
        });
    }

    private void startActivity(int kind) {
        cancelActivity();
        if (kind == ACTIVITY_HUG || kind == ACTIVITY_KISS) {
            startHug(kind);
            return;
        }
        if (kind == ACTIVITY_DATE) {
            startDate();
            return;
        }
        RoomView.Resident me = view.player;
        RoomView.Resident her = view.altukha;
        if (kind == ACTIVITY_PETS) {
            for (RoomView.Site site : view.sites) {
                List<RoomView.Pet> pets = view.pets.get(site.room());
                if (pets == null || pets.isEmpty()) continue;
                RoomView.Pet pet = pets.get(random.nextInt(pets.size()));
                activity = new Activity(kind, site, null, pet);
                float z = Math.max(0.6F, pet.z - 0.8F);
                goTogether(site, site.ox() + pet.x, z, 0.0F);
                talkOpen = false;
                return;
            }
            speak(her, tr("У нас нет питомцев. Купи кого-нибудь!", "We don't have any pets. Buy one!"));
            return;
        }
        Spot spot = findSpot(item -> switch (kind) {
            case ACTIVITY_COOK -> item.id.equals(FURNACE) || item.id.equals(SMOKER);
            case ACTIVITY_MUSIC -> item.id.equals(JUKEBOX);
            default -> RoomDecor.of(item.id) != null && RoomDecor.of(item.id).kind() == RoomDecor.Kind.TV;
        });
        if (spot == null) {
            speak(her, kind == ACTIVITY_COOK ? tr("Нам нужна печь: она в разделе «Мебель»", "We need a furnace: check the Furniture tab")
                    : kind == ACTIVITY_MUSIC ? tr("Нам нужен джукбокс: он в разделе «Мебель»", "We need a jukebox: check the Furniture tab")
                    : tr("Нам нужен телевизор: он в разделе «Декор»", "We need a TV: check the Decor tab"));
            return;
        }
        activity = new Activity(kind, spot.site(), spot.item(), null);
        float z = Math.min(RoomView.DEPTH - 0.4F, spot.item().y + 1.6F);
        goTogether(spot.site(), spot.site().ox() + spot.item().x + 0.5F, z, 180.0F);
        talkOpen = false;
    }

    private void goTogether(RoomView.Site site, float x, float z, float yaw) {
        Activity current = activity;
        float low = site.ox() + 0.4F;
        float high = site.ox() + site.room().size - 0.4F;
        float left = Math.max(low, x - 0.6F);
        float right = Math.min(high, x + 0.6F);
        for (RoomView.Resident who : view.residents) {
            who.sitting = false;
            who.sleeping = false;
            who.rest = 999.0F;
            route(who, site, who == view.player ? left : right, z, () -> {
                who.yaw = yaw;
                if (activity == current && ++current.arrived == 2) beginActivity(current);
            });
        }
    }

    private void beginActivity(Activity current) {
        current.timer = current.kind == ACTIVITY_HUG ? 4.0F : current.kind == ACTIVITY_KISS ? 2.5F : 14.0F;
        current.lineTimer = 0.0F;
        if (current.kind == ACTIVITY_KISS) {
            view.player.kiss = 1.0F;
            view.altukha.kiss = 1.0F;
            heartsAt(view.altukha);
            heartsAt(view.player);
            return;
        }
        if (current.kind == ACTIVITY_DATE) {
            view.player.sitting = true;
            view.altukha.sitting = true;
            return;
        }
        if (current.kind == ACTIVITY_HUG) {
            view.player.hug = 1.0F;
            view.altukha.hug = 1.0F;
            heartsAt(view.altukha);
            sound(SoundEvents.ENTITY_CAT_PURREOW);
            return;
        }
        switch (current.kind) {
            case ACTIVITY_COOK -> sound(SoundEvents.BLOCK_SMOKER_SMOKE);
            case ACTIVITY_MUSIC -> {
                current.item.off = false;
                if (song == null || !mc.getSoundManager().isPlaying(song)) {
                    song = null;
                    nextSong();
                }
                view.altukha.dance = 1.0F;
                view.player.dance = 1.0F;
            }
            case ACTIVITY_TV -> {
                current.item.off = false;
                store.save();
            }
            default -> {
            }
        }
    }

    private List<String> activityLines(int kind) {
        return switch (kind) {
            case ACTIVITY_COOK -> AltukhaTalk.cooking();
            case ACTIVITY_MUSIC -> AltukhaTalk.music();
            case ACTIVITY_TV -> AltukhaTalk.movie();
            case ACTIVITY_DATE -> AltukhaTalk.date();
            default -> AltukhaTalk.play();
        };
    }

    private void tickActivity(float seconds) {
        Activity current = activity;
        if (current == null || current.arrived < 2) return;
        current.timer -= seconds;
        current.lineTimer -= seconds;
        if (current.kind != ACTIVITY_HUG && current.kind != ACTIVITY_KISS && current.lineTimer <= 0.0F) {
            current.lineTimer = 4.0F;
            List<String> lines = activityLines(current.kind);
            speak(view.altukha, lines.get(random.nextInt(lines.size())));
        }
        if (current.kind == ACTIVITY_PETS || current.kind == ACTIVITY_COOK) {
            view.player.petting = 0.3F;
            view.altukha.petting = 0.3F;
        }
        if (current.pet != null) current.pet.happy = 0.5F;
        if (current.timer > 0.0F) return;
        finishActivity(current);
    }

    private void finishActivity(Activity current) {
        activity = null;
        for (RoomView.Resident who : view.residents) {
            who.dance = 0.0F;
            who.hug = 0.0F;
            who.kiss = 0.0F;
            who.sitting = false;
            who.rest = 4.0F;
        }
        if (current.kind == ACTIVITY_KISS) {
            addBond(1);
            speak(view.altukha, tr("Ещё увидимся за ужином", "See you at dinner"));
            return;
        }
        if (current.kind == ACTIVITY_DATE) {
            addBond(4);
            heartsAt(view.altukha);
            say(tr("Хорошо посидели вдвоём. Отношения +4", "Nice time together. Bond +4"), MenuKit.GOLD);
            return;
        }
        if (current.kind == ACTIVITY_HUG) {
            addBond(2);
            say(tr("Обнялись. Отношения +2", "Shared a hug. Bond +2"), MenuKit.GOLD);
            return;
        }
        addBond(3);
        if (current.kind == ACTIVITY_COOK) {
            for (RoomStore.Room each : store.rooms) {
                for (String id : each.pets) info(id).feed(15.0F);
            }
            store.save();
            say(store.couple ? tr("Поужинали вместе, питомцам тоже досталось. Отношения +3", "Had dinner together, pets got some too. Bond +3") : tr("Ужин готов: все питомцы немного наелись. Дружба +3", "Dinner is ready: all pets had a snack. Friendship +3"), MenuKit.GOLD);
        } else if (current.pet != null) {
            info(current.pet.id).love += 2;
            store.save();
            say(tr("Поиграли с питомцем. Любовь +2, дружба +3", "Played with the pet. Love +2, friendship +3"), MenuKit.GOLD);
        } else {
            say(tr("Хорошо провели время. Дружба +3", "Had a great time. Friendship +3"), MenuKit.GOLD);
        }
    }

    private void cancelActivity() {
        if (activity == null) return;
        activity = null;
        for (RoomView.Resident who : view.residents) {
            who.dance = 0.0F;
            who.hug = 0.0F;
            who.kiss = 0.0F;
            if (who.rest > 100.0F) who.rest = 2.0F;
        }
    }

    private void spawnActivity() {
        Activity current = activity;
        if (current == null || current.arrived < 2) return;
        RoomView.Site site = current.site;
        if (current.kind == ACTIVITY_COOK && current.item != null) {
            addParticle(site.ox() + current.item.x + 0.5F, site.oy() + current.item.z + 1.1F, site.oz() + current.item.y + 0.5F,
                    (random.nextFloat() - 0.5F) * 0.2F, 0.5F, 0.0F, 1.6F, 0.07F, 0x88D8D8D8);
        } else if (current.kind == ACTIVITY_MUSIC && current.item != null && random.nextFloat() < 0.4F) {
            int color = 0xFF000000 | java.awt.Color.HSBtoRGB(random.nextFloat(), 0.7F, 1.0F) & 0xFFFFFF;
            addParticle(site.ox() + current.item.x + 0.5F, site.oy() + current.item.z + 1.1F, site.oz() + current.item.y + 0.5F,
                    (random.nextFloat() - 0.5F) * 0.5F, 0.8F, 0.0F, 1.4F, 0.05F, color);
        } else if (current.pet != null && random.nextFloat() < 0.25F) {
            addParticle(site.ox() + current.pet.x, site.oy() + 0.9F, site.oz() + current.pet.z, (random.nextFloat() - 0.5F) * 0.3F, 0.6F, 0.0F, 1.1F, 0.05F, 0xFFFF5C7A);
        }
    }

    private void centerOnControlled() {
        RoomView.Resident me = view.controlled;
        float[] point = view.project(me.x, me.y + 1.0F, me.z);
        view.panX += view.centerX - point[0];
        view.panY += view.centerY - point[1];
    }

    private void removeAt(double mx, double my) {
        RoomView.Hit hit = view.pick(mx, my, RoomScreen::topLevel);
        if (hit == null) return;
        RoomStore.Room target = hit.site().room();
        if (hit.isWall()) {
            for (RoomStore.Framed frame : new ArrayList<>(target.frames)) {
                if (frame.side == hit.side() && frame.along == hit.along() && frame.row == hit.row()) {
                    target.frames.remove(frame);
                    long price = PRICES.getOrDefault(frame.id, 0L);
                    if (price > 0L) CasinoWallet.refund(price);
                    store.save();
                    sound(SoundEvents.ENTITY_ITEM_FRAME_REMOVE_ITEM);
                    say(tr("Снято со стены", "Removed from wall"), MenuKit.SOFT);
                    return;
                }
            }
            return;
        }
        RoomStore.Placed top = topAt(target, hit.x(), hit.y());
        if (top == null) return;
        target.placed.remove(top);
        if (top.id.equals(JUKEBOX)) {
            stopSong();
            songIndex = -1;
        }
        long price = PRICES.getOrDefault(top.id, 0L);
        if (price > 0L) CasinoWallet.refund(price);
        store.save();
        sound(SoundEvents.BLOCK_WOOD_BREAK);
        say("+" + price + tr(" коинов", " coins"), MenuKit.SOFT);
    }

    private void sound(SoundEvent sound) {
        mc.getSoundManager().play(PositionedSoundInstance.ui(sound, 1.0F, 0.9F));
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (renaming && selectedPet != null && input.isValidChar()) {
            RoomStore.PetInfo data = info(selectedPet.id);
            if (data.name.length() < MAX_NAME) data.name += input.asString();
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (renaming && selectedPet != null) {
            RoomStore.PetInfo data = info(selectedPet.id);
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE) {
                if (!data.name.isEmpty()) data.name = data.name.substring(0, data.name.length() - 1);
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_ESCAPE) {
                if (data.name.isBlank()) data.name = displayPetName(selectedPet.id);
                renaming = false;
                store.save();
                return true;
            }
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE && talkOpen) {
            talkOpen = false;
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE && selectedPet != null) {
            selectedPet = null;
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_SPACE) {
            centerOnControlled();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_X || input.key() == GLFW.GLFW_KEY_DELETE) {
            removeAt(mc.mouse.getScaledX(mc.getWindow()), mc.mouse.getScaledY(mc.getWindow()));
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_R && view.hover != null && !view.hover.isWall()) {
            RoomStore.Placed item = topAt(view.hover.site().room(), view.hover.x(), view.hover.y());
            if (item != null && RoomDecor.of(item.id) != null) {
                item.rot = (item.rot + 1) % 4;
                store.save();
                sound(SoundEvents.BLOCK_WOOD_PLACE);
            }
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        stopSong();
        store.save();
        mc.setScreen(parent);
    }

    private static final class Activity {
        final int kind;
        final RoomView.Site site;
        final RoomStore.Placed item;
        final RoomView.Pet pet;
        int arrived;
        float timer;
        float lineTimer;

        Activity(int kind, RoomView.Site site, RoomStore.Placed item, RoomView.Pet pet) {
            this.kind = kind;
            this.site = site;
            this.item = item;
            this.pet = pet;
        }
    }

    private record Spot(RoomView.Site site, RoomStore.Placed item) {
    }

    private record Entry(String id, String nameRu, String nameEn, long price, int limit) {
        Entry(String id, String name, long price, int limit) {
            this(id, name, name, price, limit);
        }

        String name() {
            return tr(nameRu, nameEn);
        }
    }

    private record Theme(String nameRu, String nameEn, Item item, long price) {
        String name() {
            return tr(nameRu, nameEn);
        }
    }
}
