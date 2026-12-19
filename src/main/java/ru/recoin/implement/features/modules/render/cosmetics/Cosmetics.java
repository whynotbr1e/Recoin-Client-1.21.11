package ru.recoin.implement.features.modules.render.cosmetics;

import lombok.Getter;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.GroupSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.implement.features.modules.render.cosmetics.pet.RecoinPetController;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.render.custompet.CustomPetVariant;
import ru.recoin.implement.features.modules.render.custompet.control.CustomPetFollowerController;
import ru.recoin.implement.features.modules.render.custompet.entity.CustomPetEntity;
import ru.recoin.implement.features.modules.render.cosmetics.loader.CosmeticLoader;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmetic;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmeticRepository;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmeticType;
import ru.recoin.implement.features.modules.render.cosmetics.model.CosmeticModel;
import ru.recoin.implement.features.modules.render.cosmetics.render.KnifeViewRenderer;
import ru.recoin.implement.screens.cosmetics.CosmeticEditorScreen;

@Getter
public final class Cosmetics extends Module {
    private static final String[] SWORD_WEAPONS = new String[]{
            "Клинок Затмения", "Леденцовый меч", "Abominable Blade", "Abominable Great Saber", "Acidic Cleaver", "Amethyst Shuriken", "Ancient Royal Great Sword",
            "Aquatic Sacred Blade", "Ashura's Blade", "Awakened Lichblade", "Blood Edge", "Bramblethorn", "Brimstone Claymore",
            "Carian Knight's Sword", "Chrono Blade", "Corrupted Mythic Blade", "Creation Splitter", "Cyber Katana",
            "Cyber Mantis Blade", "Cyber Sword", "Cybernetic Chainsaw Blade", "Cybernetic Katana", "Cybernetic Knife",
            "Dainsleif", "Dark Blade", "Dark Cleaver", "Death Knight's Dagger", "Death Knight's Sword", "Demon Lord's Sword",
            "Demonic Blade", "Demonic Cleaver", "Divine Justice", "Divine Punisher", "Dragon Slaying blade", "Edge Of The Astral Plane",
            "Emberblade", "Enigma", "Epic Sword", "Estoc", "Fallen God's Spear", "Fallen God's Sword", "Floral Longsword",
            "Floral Sabre", "Forest Guardian's Glaive", "Frost Blade", "Hearthflame", "Hero Sword", "Holy Moonlight Sword",
            "Hornet's Needle", "Jade Halberd", "Katana", "Legendary Sword", "Longsword", "Masamune", "Mjolnir", "Molten Blade",
            "Molten Sword", "Muramasa", "Mystical Spellblade", "Mythic Blade", "Ocean's Rage", "Partisan", "Pharaoh's Treasure",
            "Pheonix Grace", "Plague Longsword", "Power Fuse Hammer", "Power Fuse Sword", "Ribbon Cleaver", "Righteous Relic",
            "Rivers Of Blood", "Royal Chakram", "Royal Rapier", "Sabre", "Scissor Blade", "Sculk Cleaver", "Sculk Scythe",
            "Sculk Sword", "Sentinel's Will", "Silverine Blade", "Soul Claws", "Soul Collector", "Soul Devourer", "Soul Edge",
            "Soul Harvester", "Soul Stealer", "Soulrender", "Star's Edge", "Steel Sword", "Stop Sign", "Storm Bringer",
            "Storm's Edge", "Sunbreak", "Tengen's Blade", "Terra Blade", "Thousand Demon Daggers", "Thunder Bringer",
            "Thunderbrand", "True Excalibur", "Vampiric Needle", "Wakizashi", "Watcher Claymore", "Watching Warglaive",
            "Waxweaver", "Whisperwind", "Wickpiercer", "Yoru"
    };

    private static final String[] MACE_WEAPONS = new String[]{
            "Молот Затмения", "Ёлочная булава", "Abominable Scythe", "Arcanethyst", "Bloody Death", "Crescent Rose",
            "Demigod's Unholy Blade", "Demigod's Unholy Halberd", "Demon Lord's Great Axe",
            "Divine Axe Rhitta", "Divine Reaper", "Icewhisper", "Magi Scythe",
            "Requiem of the Ninth Abyss", "Wraith Scythe", "Anchor Mace", "Bell Mace", "Brazier Mace", "Geode Mace",
            "Jester Mace", "Lollipop Mace", "Mushroom Mace", "Skull Mace", "Solar Mace", "Urchin Mace", "Тыквенная булава"
    };

    private static final String CLAUDE_PET = "Клод";
    private static final String[][] WARDROBE_PETS = {
            {"Корги", "corgi"}, {"Капибара", "capybara"}, {"Панда", "panda_cub"}, {"Красная панда", "red_panda"},
            {"Мишка", "teddy_bear"}, {"Пингвин", "penguin"}, {"Аксолотль", "axolotl"}, {"Ёжик", "hedgehog"},
            {"Огненный лис", "ember_fox"}, {"Кот-призрак", "ghost_cat"}, {"Звёздный кролик", "star_bunny"}, {"Облачная овца", "cloud_sheep"},
            {"Йети", "yeti_cub"}, {"Динозаврик", "dino_hatchling"}, {"Мини-дракон", "mini_dragon"}, {"Феникс", "baby_phoenix"},
            {"Тёмный ворон", "shadow_raven"}, {"Мех-сова", "mech_owl"}, {"Пчела", "bumble_bee"}, {"Дух светлячка", "firefly_spirit"},
            {"Дух кои", "koi_spirit"}, {"Медуза", "jellyfish"}, {"Осьминог", "sea_octopus"}, {"Хрустальная черепаха", "crystal_turtle"},
            {"Принц-лягушка", "frog_prince"}, {"Слайм", "slime"}, {"Грибочек", "mushroom_buddy"}, {"Тыква", "pumpkin_lantern"},
            {"Голем", "golem_pup"}, {"Робо-шар", "robot_ball"}, {"НЛО-дрон", "ufo_drone"}, {"Дух Затмения", "eclipse_spirit"},
            {CLAUDE_PET, RecoinPetController.MODEL_ID},
            {"Пэтрик", "petrik"}
    };
    private static final String[] PET_KINDS = java.util.stream.Stream.concat(
            java.util.stream.Stream.of("Жаба", "Робот", "Сова"),
            java.util.Arrays.stream(WARDROBE_PETS).map(pet -> pet[0])).toArray(String[]::new);
    private static final String[] CROSSBOW_WEAPONS = new String[]{"Калаш", "AWP", "РПГ"};
    private static final String[] TOTEMS = new String[]{
            "Пингвин Tux", "Рыжий кот", "Серый кот", "Чёрный кот", "Лягушка",
            "Слайм", "Плюшевый крипер", "Призрак", "Сердечко"
    };
    private static final String[] ROBOT_TYPES =new String[]{"Робот 1", "Робот 2", "Робот 3", "Робот 4"};

    private static final String[] WINGS = new String[]{
            "Крылья ангела", "Крылья вулкана", "Крылья дракончика", "Снежные крылья", "Крылья Затмения"
    };

    private static final String[] BACKPACKS = new String[]{
            "Frog Backpack", "Backpack 1", "Backpack 2", "Backpack 3", "Backpack 4",
            "Backpack 5", "Backpack 6", "Backpack 7", "Backpack 8", "Backpack 9"
    };

    public static final String SAHUR = "Sahur";
    public static final String BEER = "Beer";
    public static final String CRAZY_RABBIT = "CrazyRabbit";
    public static final String ALIEN = "Инопланетянин";
    public static final String SANTA = "Дед Мороз";
    public static final String ECLIPSE = "Страж Затмения";
    public static final String PETER = "Питер Гриффин";
    public static final String ARIA = "Ария";
    private static final String[] CUSTOM_MODELS = new String[]{SAHUR, BEER, CRAZY_RABBIT, ALIEN, SANTA, ECLIPSE, PETER, ARIA};

    private static Cosmetics instance;

    private final BooleanSetting swordsEnabled = new BooleanSetting("Включить мечи", "Заменять модели мечей").setValue(false);
    private final BooleanSetting swordsSelfOnly = new BooleanSetting("Только свой меч", "Заменять модель только у себя").setValue(true);
    private final SelectSetting swordModel = new SelectSetting("Модель меча", "Выбор модели меча").value(cleanDisplayNames(SWORD_WEAPONS)).selected(cleanDisplayNames(SWORD_WEAPONS)[2]);
    private final GroupSetting swordsGroup = new GroupSetting("Мечи", "Кастомные скины мечей", false)
            .settings(swordsEnabled, swordsSelfOnly, swordModel);

    private final SelectSetting knifeModel = new SelectSetting("Модель ножа", "Выбор ножа от первого лица").value(KnifeViewRenderer.names()).selected(KnifeViewRenderer.names()[0]);
    private final BindSetting knifeInspectKey = new BindSetting("Осмотр ножа", "Клавиша анимации осмотра");
    private final GroupSetting knivesGroup = new GroupSetting("Ножи", "Анимированные ножи от первого лица вместо мечей")
            .setValue(false)
            .settings(knifeModel, knifeInspectKey);

    private final SelectSetting maceModel = new SelectSetting("Модель булавы", "Выбор модели булавы").value(cleanDisplayNames(MACE_WEAPONS)).selected(cleanDisplayNames(MACE_WEAPONS)[2]);
    private final BooleanSetting macesEnabled = new BooleanSetting("Включить булавы", "Заменять модели булав").setValue(false);
    private final BooleanSetting macesSelfOnly = new BooleanSetting("Только своя булава", "Заменять модель только у себя").setValue(true);
    private final GroupSetting macesGroup = new GroupSetting("Булавы", "Кастомные скины булав", false)
            .settings(macesEnabled, macesSelfOnly, maceModel);

    private final BooleanSetting crossbowsEnabled = new BooleanSetting("Включить арбалет", "Заменять модель арбалета").setValue(false);
    private final BooleanSetting crossbowsSelfOnly = new BooleanSetting("Только свой арбалет", "Заменять модель только у себя").setValue(true);
    private final SelectSetting crossbowModel = new SelectSetting("Модель арбалета", "Выбор модели арбалета").value(CROSSBOW_WEAPONS).selected(CROSSBOW_WEAPONS[0]);
    private final GroupSetting crossbowsGroup = new GroupSetting("Арбалет", "Кастомные скины арбалета", false)
            .settings(crossbowsEnabled, crossbowsSelfOnly, crossbowModel);

    private final BooleanSetting totemsEnabled = new BooleanSetting("Включить тотемы", "Заменять текстуру тотема").setValue(false);
    private final BooleanSetting totemsSelfOnly = new BooleanSetting("Только свой тотем", "Заменять тотем только у себя").setValue(true);
    private final SelectSetting totemModel = new SelectSetting("Модель тотема", "Выбор скина тотема").value(TOTEMS).selected(TOTEMS[0]);
    private final GroupSetting totemsGroup = new GroupSetting("Тотемы", "Кастомные скины тотемов", false)
            .settings(totemsEnabled, totemsSelfOnly, totemModel);

    private final SelectSetting petKind =new SelectSetting("Питомец", "Тип питомца").value(PET_KINDS).selected(PET_KINDS[0]);
    private final SelectSetting petVariant = new SelectSetting("Вид жабы", "Вариант скина жабы").value(CustomPetVariant.settingValues()).selected(CustomPetVariant.NITWIT.getSettingValue())
            .visible(() -> "Жаба".equals(petKind.getSelected()));
    private final SelectSetting robotType = new SelectSetting("Тип робота", "Выбор скина робота").value(ROBOT_TYPES).selected(ROBOT_TYPES[0])
            .visible(() -> "Робот".equals(petKind.getSelected()));
    private final ValueSetting recoinPetSize = new ValueSetting("Размер Клода", "Размер питомца Клод")
            .range(0.5F, 2.0F).step(0.05F).setValue(1.0F).visible(() -> petKind.isSelected(CLAUDE_PET));
    private final BooleanSetting recoinPetBeam = new BooleanSetting("Луч Клода", "Луч от питомца к боевой цели")
            .setValue(true).visible(() -> petKind.isSelected(CLAUDE_PET));
    private final GroupSetting petsGroup = new GroupSetting("Питомцы", "Компаньоны и питомцы")
            .setValue(false)
            .settings(petKind, petVariant, robotType, recoinPetSize, recoinPetBeam);

    private final SelectSetting wingModel = new SelectSetting("Модель крыльев", "Выбор модели крыльев").value(WINGS).selected(WINGS[0]);
    private final GroupSetting wingsGroup = new GroupSetting("Крылья", "Кастомные крылья")
            .setValue(false)
            .settings(wingModel);

    private final SelectSetting backpackModel = new SelectSetting("Модель рюкзака", "Выбор модели рюкзака").value(BACKPACKS).selected(BACKPACKS[0]);
    private final GroupSetting backpacksGroup = new GroupSetting("Рюкзаки", "Кастомные рюкзаки")
            .setValue(false)
            .settings(backpackModel);

    private static final String[] WATCHES = new String[]{
            "Rolex Submariner", "Rolex Daytona Gold", "Rolex Datejust Blue", "Casio G-Shock", "Apple Watch", "Часы Затмения"
    };
    private final SelectSetting watchModel = new SelectSetting("Модель часов", "Выбор часов на руке").value(WATCHES).selected(WATCHES[0]);
    private final GroupSetting watchesGroup = new GroupSetting("Часы", "Наручные часы")
            .setValue(false)
            .settings(watchModel);

    private final SelectSetting customModel = new SelectSetting("Модель игрока", "Выбор кастомной модели игрока").value(CUSTOM_MODELS).selected(CUSTOM_MODELS[0]);
    private final BooleanSetting customModelFriends = new BooleanSetting("Друзья", "Отображать кастомные модели на друзьях").setValue(true);
    private final SelectSetting peterPose = new SelectSetting("Поза Питера", "Анимация модели Питера")
            .value("Обычная", "Танец", "Смерть").selected("Обычная").visible(() -> customModel.isSelected(PETER));
    private final GroupSetting customModelsGroup = new GroupSetting("Кастомные модели", "Кастомные 3D модели игрока")
            .setValue(false)
            .settings(customModel, customModelFriends, peterPose);

    private final ButtonSetting editor = new ButtonSetting("Редактор косметики", "Создание своих 3D мечей, кос, булав и тотемов прямо в клиенте")
            .setButtonName("Открыть").setRunnable(() -> mc.setScreen(new CosmeticEditorScreen()));

    private final CustomPetFollowerController localPetController = new CustomPetFollowerController();
    private final ru.recoin.implement.features.modules.render.cosmetics.pet.WardrobePetController wardrobePet = new ru.recoin.implement.features.modules.render.cosmetics.pet.WardrobePetController();
    private final RecoinPetController recoinPet = new RecoinPetController();

    public Cosmetics() {
        super("Cosmetics", "Cosmetics", ModuleCategory.RENDER);
        instance = this;
        setup(editor, swordsGroup, knivesGroup, macesGroup, crossbowsGroup, totemsGroup, petsGroup, wingsGroup, backpacksGroup, watchesGroup, customModelsGroup);
        refreshUserModels();
    }

    public void refreshUserModels() {
        UserCosmeticRepository repository = UserCosmeticRepository.getInstance();
        updateValues(swordModel, cleanDisplayNames(SWORD_WEAPONS), repository.displayNames(UserCosmeticType.SWORD));
        updateValues(maceModel, cleanDisplayNames(MACE_WEAPONS), repository.displayNames(UserCosmeticType.MACE));
        updateValues(totemModel, TOTEMS, repository.displayNames(UserCosmeticType.TOTEM));
        updateValues(customModel, CUSTOM_MODELS, repository.displayNames(UserCosmeticType.PLAYER));
    }

    private static void updateValues(SelectSetting setting, String[] base, java.util.List<String> extra) {
        String selected = setting.getSelected();
        String[] values = java.util.Arrays.copyOf(base, base.length + extra.size());
        for (int i = 0; i < extra.size(); i++) values[base.length + i] = extra.get(i);
        setting.value(values);
        if (selected != null && setting.getList().contains(selected)) setting.setSelected(selected);
    }

    public void applyUserModel(UserCosmetic model) {
        if (model == null) return;
        String value = model.displayName();
        switch (model.type) {
            case SWORD -> {
                swordModel.setSelected(value);
                swordsEnabled.setValue(true);
            }
            case MACE -> {
                maceModel.setSelected(value);
                macesEnabled.setValue(true);
            }
            case TOTEM -> {
                totemModel.setSelected(value);
                totemsEnabled.setValue(true);
            }
            case PLAYER -> {
                customModel.setSelected(value);
                customModelsGroup.setValue(true);
            }
        }
        if (!isState()) setState(true);
    }

    public static UserCosmetic resolveUserItem(net.minecraft.item.ItemStack stack, net.minecraft.entity.Entity owner) {
        if (stack == null || stack.isEmpty()) return null;
        boolean totem = stack.isOf(net.minecraft.item.Items.TOTEM_OF_UNDYING);
        boolean mace = !totem && stack.isOf(net.minecraft.item.Items.MACE);
        boolean sword = !totem && !mace && stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS);
        if (!totem && !mace && !sword) return null;
        UserCosmetic preview = CosmeticWeaponModels.userPreview(stack);
        if (preview != null) return preview;
        if (CosmeticWeaponModels.isCosmeticModel(stack)) return null;
        boolean self = owner == null || owner == net.minecraft.client.MinecraftClient.getInstance().player;
        UserCosmeticRepository repository = UserCosmeticRepository.getInstance();
        Cosmetics cosmetics = getInstance();
        if (cosmetics != null && cosmetics.isState()) {
            if (totem) {
                return cosmetics.totemsEnabled.isValue() && (self || !cosmetics.totemsSelfOnly.isValue())
                        ? repository.find(cosmetics.totemModel.getSelected(), UserCosmeticType.TOTEM) : null;
            }
            if (mace && cosmetics.macesEnabled.isValue() && (self || !cosmetics.macesSelfOnly.isValue())) {
                return repository.find(cosmetics.maceModel.getSelected(), UserCosmeticType.MACE);
            }
            if (sword && cosmetics.swordsEnabled.isValue() && (self || !cosmetics.swordsSelfOnly.isValue())) {
                return repository.find(cosmetics.swordModel.getSelected(), UserCosmeticType.SWORD);
            }
        }
        if (mace) {
            ru.recoin.implement.features.modules.render.CustomMace customMace = ru.recoin.implement.features.modules.render.CustomMace.getInstance();
            if (customMace != null && customMace.isState() && (self || !ru.recoin.implement.features.modules.render.CustomMace.isSelfOnly())) {
                return repository.find(customMace.getSelectedWeapon(), UserCosmeticType.MACE);
            }
        }
        return null;
    }

    @EventHandler
    public void onKnifeInspectKey(KeyEvent event) {
        if (knivesGroup.isValue() && event.isKeyDown(knifeInspectKey.getKey())) {
            KnifeViewRenderer.getInstance().inspect();
        }
    }

    public static Cosmetics getInstance() {
        return Instance.get(Cosmetics.class);
    }

    public boolean isCustomModelsActive() {
        return isState() && customModelsGroup.isValue();
    }

    public String getActiveCustomModel() {
        String selected = customModel.getSelected();
        return ru.recoin.implement.screens.menu.casino.CosmeticCollections.isLocked(selected) ? "" : selected;
    }

    public boolean shouldApplyCustomModel(net.minecraft.entity.PlayerLikeEntity player) {
        if (!isCustomModelsActive() || player == null || player.isSpectator()) {
            return false;
        }

        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        boolean localPlayer = client != null && client.player != null && player == client.player;
        if (localPlayer) {
            return true;
        }

        return customModelFriends.isValue() && player.getName() != null && ru.recoin.api.repository.friend.FriendUtils.isFriend(player.getName().getString());
    }

    public static String[][] wardrobePets() {
        return WARDROBE_PETS;
    }

    private static final java.util.Map<String, String> PET_IDS = new java.util.HashMap<>();
    static {
        for (String[] pet : WARDROBE_PETS) PET_IDS.putIfAbsent(pet[0], pet[1]);
    }

    public static String wardrobePetId(String name) {
        return PET_IDS.get(name);
    }

    @Override
    public void deactivate() {
        recoinPet.reset();
        localPetController.reset();
        wardrobePet.reset();
    }

    @EventHandler
    public void onWorldRender(ru.recoin.implement.events.render.WorldRenderEvent event) {
        if (!petsGroup.isValue() || mc.player == null || mc.world == null) return;
        if (petKind.isSelected(CLAUDE_PET)) {
            recoinPet.render(event.getStack(), mc.getRenderTickCounter().getTickProgress(true),
                    recoinPetSize.getValue(), recoinPetBeam.isValue());
            return;
        }
        wardrobePet.render(event.getStack(), mc.getRenderTickCounter().getTickProgress(true));
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isState()) return;

        if (mc.player == null || mc.world == null) {
            recoinPet.reset();
            localPetController.reset();
            wardrobePet.reset();
            return;
        }

        if (ru.recoin.implement.screens.menu.casino.CosmeticCollections.isLocked(petKind.getSelected())) {
            recoinPet.reset();
            localPetController.reset();
            wardrobePet.reset();
            return;
        }

        if (petsGroup.isValue() && petKind.isSelected(CLAUDE_PET)) {
            localPetController.reset();
            wardrobePet.reset();
            return;
        }
        recoinPet.reset();
        String wardrobeId = petsGroup.isValue() ? wardrobePetId(petKind.getSelected()) : null;
        if (wardrobeId != null) {
            localPetController.reset();
            wardrobePet.tick(mc.player, wardrobeId);
            return;
        }
        wardrobePet.reset();

        if (petsGroup.isValue()) {
            try {
                CustomPetVariant variant = getSelectedPetVariant();
                boolean isOwl = "Сова".equals(petKind.getSelected());
                localPetController.tick(mc.player, variant, isOwl);
                CustomPetEntity pet = localPetController.getPet();
                if (pet != null) {
                    pet.setRobotType(getSelectedRobotType());
                }
            } catch (Throwable ignored) {}
        } else {
            localPetController.reset();
        }
    }

    private static final java.util.Map<String, String> SWORD_MAP = new java.util.HashMap<>();
    private static final java.util.Map<String, String> MACE_MAP = new java.util.HashMap<>();
    private static final java.util.Map<String, CustomPetVariant> VARIANT_MAP = new java.util.HashMap<>();
    private static final java.util.Map<String, Integer> ROBOT_MAP = new java.util.HashMap<>();
    static {
        for (String weapon : SWORD_WEAPONS) {
            String displayName = weapon.replace("'", "");
            SWORD_MAP.put(displayName, weapon);
            SWORD_MAP.put(weapon, weapon);
            SWORD_MAP.put(displayName.toLowerCase(java.util.Locale.ROOT), weapon);
        }
        for (String weapon : MACE_WEAPONS) {
            String displayName = weapon.replace("'", "");
            MACE_MAP.put(displayName, weapon);
            MACE_MAP.put(weapon, weapon);
            MACE_MAP.put(displayName.toLowerCase(java.util.Locale.ROOT), weapon);
        }
        for (CustomPetVariant v : CustomPetVariant.values()) {
            VARIANT_MAP.put(v.getSettingValue().toLowerCase(), v);
        }
        for (int i = 0; i < ROBOT_TYPES.length; i++) {
            ROBOT_MAP.put(ROBOT_TYPES[i].toLowerCase(), i);
        }
    }

    public String getActualSword() {
        String selected = swordModel.getSelected();
        if (selected == null) return "";
        String original = SWORD_MAP.get(selected);
        if (original == null) original = SWORD_MAP.get(selected.toLowerCase(java.util.Locale.ROOT));
        return original != null ? original : selected;
    }

    public String getActualMace() {
        String selected = maceModel.getSelected();
        if (selected == null) return "";
        String original = MACE_MAP.get(selected);
        if (original == null) original = MACE_MAP.get(selected.toLowerCase(java.util.Locale.ROOT));
        return original != null ? original : selected;
    }

    private CustomPetVariant getSelectedPetVariant() {
        if ("Робот".equals(petKind.getSelected())) return CustomPetVariant.ROBOT;
        String name = petVariant.getSelected();
        if (name == null) return CustomPetVariant.NITWIT;
        CustomPetVariant v = VARIANT_MAP.get(name.toLowerCase());
        return v != null ? v : CustomPetVariant.NITWIT;
    }

    private int getSelectedRobotType() {
        String sel = robotType.getSelected();
        if (sel == null) return 0;
        Integer val = ROBOT_MAP.get(sel.toLowerCase());
        return val != null ? val : 0;
    }

    private static String[] cleanDisplayNames(String[] original) {
        String[] res = new String[original.length];
        for (int i = 0; i < original.length; i++) {
            res[i] = original[i].replace("'", "");
        }
        return res;
    }

    private static final java.util.Map<String, String> WING_FILE_MAP = new java.util.HashMap<>();
    private static final java.util.Map<String, String> BACKPACK_FILE_MAP = new java.util.HashMap<>();
    private final java.util.Map<String, CosmeticModel> cachedModels = new java.util.concurrent.ConcurrentHashMap<>();

    private static final java.util.Map<String, String> WATCH_FILES = new java.util.HashMap<>();

    static {
        for (int i = 0; i < WATCHES.length; i++) WATCH_FILES.putIfAbsent(WATCHES[i], "cosmetic_" + (40 + i) + ".json");
        WING_FILE_MAP.put("крылья ангела", "cosmetic_22.json");
        WING_FILE_MAP.put("крылья вулкана", "cosmetic_26.json");
        WING_FILE_MAP.put("крылья дракончика", "cosmetic_23.json");
        WING_FILE_MAP.put("снежные крылья", "cosmetic_91.json");
        WING_FILE_MAP.put("крылья затмения", "cosmetic_92.json");
        WING_FILE_MAP.put("angel wings", "cosmetic_22.json");
        WING_FILE_MAP.put("vulcano wings", "cosmetic_26.json");
        WING_FILE_MAP.put("baby dragon wings", "cosmetic_23.json");

        BACKPACK_FILE_MAP.put("frog backpack", "cosmetic_28.json");
        BACKPACK_FILE_MAP.put("backpack 1", "cosmetic_37.json");
        BACKPACK_FILE_MAP.put("backpack 2", "cosmetic_36.json");
        BACKPACK_FILE_MAP.put("backpack 3", "cosmetic_35.json");
        BACKPACK_FILE_MAP.put("backpack 4", "cosmetic_33.json");
        BACKPACK_FILE_MAP.put("backpack 5", "cosmetic_29.json");
        BACKPACK_FILE_MAP.put("backpack 6", "cosmetic_30.json");
        BACKPACK_FILE_MAP.put("backpack 7", "cosmetic_31.json");
        BACKPACK_FILE_MAP.put("backpack 8", "cosmetic_32.json");
        BACKPACK_FILE_MAP.put("backpack 9", "cosmetic_34.json");
    }

    public CosmeticModel getActiveWingModel() {
        String sel = wingModel.getSelected();
        if (sel == null || ru.recoin.implement.screens.menu.casino.CosmeticCollections.isLocked(sel)) return null;
        String fileName = WING_FILE_MAP.get(sel.toLowerCase());
        if (fileName == null) return null;
        return getOrLoadCosmetic(fileName);
    }

    public CosmeticModel getActiveBackpackModel() {
        String sel = backpackModel.getSelected();
        if (sel == null) return null;
        String fileName = BACKPACK_FILE_MAP.get(sel.toLowerCase());
        if (fileName == null) return null;
        return getOrLoadCosmetic(fileName);
    }

    public CosmeticModel getActiveWatchModel() {
        String sel = watchModel.getSelected();
        if (ru.recoin.implement.screens.menu.casino.CosmeticCollections.isLocked(sel)) return null;
        String file = WATCH_FILES.get(sel);
        return file == null ? null : getOrLoadCosmetic(file);
    }

    private CosmeticModel getOrLoadCosmetic(String fileName) {
        return cachedModels.computeIfAbsent(fileName, f ->
                CosmeticLoader.getInstance().loadFromResource("/assets/recoin/cosmetics/models/" + f)
        );
    }
}
