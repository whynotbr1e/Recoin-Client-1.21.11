package ru.recoin.implement.features.modules.render.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmetic;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmeticRepository;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmeticType;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class CosmeticWeaponModels {
    private static final Identifier SWORD = Identifier.of("minecraft", "cosmetics/sword");
    private static final Identifier MACE = Identifier.of("minecraft", "cosmetics/mace");
    private static final Identifier CROSSBOW = Identifier.of("minecraft", "cosmetics/crossbow");
    private static final Identifier TOTEM = Identifier.of("minecraft", "cosmetics/totem");
    private static final Map<String, CustomModelDataComponent> SWORDS = load(SWORD);
    private static final Map<String, CustomModelDataComponent> MACES = load(MACE);
    private static final Map<String, CustomModelDataComponent> CROSSBOWS = load(CROSSBOW);
    private static final Map<String, CustomModelDataComponent> TOTEMS = load(TOTEM);
    private static final Map<ItemStack, UserCosmetic> USER_PREVIEWS = Collections.synchronizedMap(new WeakHashMap<>());

    private CosmeticWeaponModels() {
    }

    public static boolean isCosmeticModel(ItemStack stack) {
        Identifier model = stack.get(DataComponentTypes.ITEM_MODEL);
        return SWORD.equals(model) || MACE.equals(model) || CROSSBOW.equals(model) || TOTEM.equals(model);
    }

    public static ItemStack applyTotem(ItemStack stack, String selected) {
        return apply(stack, selected, TOTEM, TOTEMS);
    }

    public static ItemStack apply(ItemStack stack, String selected, boolean mace) {
        if (ru.recoin.implement.screens.menu.casino.CosmeticCollections.isLocked(selected)) return stack;
        if (UserCosmeticRepository.getInstance().find(selected, mace ? UserCosmeticType.MACE : UserCosmeticType.SWORD) != null) return stack;
        return apply(stack, selected, mace ? MACE : SWORD, mace ? MACES : SWORDS);
    }

    public static ItemStack preview(ItemStack stack, String selected, boolean mace) {
        if (markUserPreview(stack, selected, mace ? UserCosmeticType.MACE : UserCosmeticType.SWORD)) return stack;
        return apply(stack, selected, mace ? MACE : SWORD, mace ? MACES : SWORDS);
    }

    public static ItemStack previewTotem(ItemStack stack, String selected) {
        if (markUserPreview(stack, selected, UserCosmeticType.TOTEM)) return stack;
        return applyTotem(stack, selected);
    }

    public static UserCosmetic userPreview(ItemStack stack) {
        return USER_PREVIEWS.isEmpty() ? null : USER_PREVIEWS.get(stack);
    }

    private static boolean markUserPreview(ItemStack stack, String selected, UserCosmeticType type) {
        UserCosmetic model = UserCosmeticRepository.getInstance().find(selected, type);
        if (model == null) return false;
        USER_PREVIEWS.put(stack, model);
        return true;
    }

    public static ItemStack applyCrossbow(ItemStack stack, String selected) {
        return apply(stack, selected, CROSSBOW, CROSSBOWS);
    }

    public static boolean shouldReplaceCrossbow(ItemStack stack, LivingEntity owner) {
        if (!stack.isOf(Items.CROSSBOW)) return false;
        if (CROSSBOW.equals(stack.get(DataComponentTypes.ITEM_MODEL))) return true;
        Cosmetics cosmetics = Cosmetics.getInstance();
        if (cosmetics == null || !cosmetics.isState() || !cosmetics.getCrossbowsEnabled().isValue()) return false;
        String selected = cosmetics.getCrossbowModel().getSelected();
        return selected != null && CROSSBOWS.containsKey(selected)
                && (!cosmetics.getCrossbowsSelfOnly().isValue() || owner == MinecraftClient.getInstance().player);
    }

    private static ItemStack apply(ItemStack stack, String selected, Identifier model,
                                   Map<String, CustomModelDataComponent> models) {
        if (selected == null || selected.isEmpty()) return stack;
        CustomModelDataComponent data = models.get(selected);
        if (data == null) return stack;
        if (data.equals(stack.get(DataComponentTypes.CUSTOM_MODEL_DATA))
                && model.equals(stack.get(DataComponentTypes.ITEM_MODEL))) return stack;
        ItemStack renderedStack = stack.copy();
        renderedStack.set(DataComponentTypes.ITEM_MODEL, model);
        renderedStack.set(DataComponentTypes.CUSTOM_MODEL_DATA, data);
        return renderedStack;
    }

    private static Map<String, CustomModelDataComponent> load(Identifier model) {
        String path = "/assets/" + model.getNamespace() + "/items/" + model.getPath() + ".json";
        try (InputStream stream = CosmeticWeaponModels.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing cosmetic item definition: " + path);
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                Map<String, CustomModelDataComponent> models = new HashMap<>();
                for (JsonElement entry : JsonParser.parseReader(reader).getAsJsonObject()
                        .getAsJsonObject("model").getAsJsonArray("cases")) {
                    String name = entry.getAsJsonObject().get("when").getAsString();
                    CustomModelDataComponent data = new CustomModelDataComponent(List.of(), List.of(), List.of(name), List.of());
                    models.put(name, data);
                    models.put(name.replace("'", ""), data);
                }
                return Map.copyOf(models);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load cosmetic item definition: " + path, e);
        }
    }
}
