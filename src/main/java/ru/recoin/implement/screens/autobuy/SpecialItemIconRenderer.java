package ru.recoin.implement.screens.autobuy;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.google.common.collect.ImmutableMultimap;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.recoin.implement.features.modules.player.AutoBuy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SpecialItemIconRenderer {
    private static final Map<String, ItemStack> CACHE = new HashMap<>();
    private static final Map<String, String> HEAD_TEXTURES = Map.of(
            "Сфера Хаоса", "http://textures.minecraft.net/texture/e7a7ae7cdcf616e8b7a4221a621b2435753c60ed6a258ea060dae3002ffe9e28",
            "Сфера Титана", "http://textures.minecraft.net/texture/81e9698458b7841c96ae4f24ec84ae01724100641c564e2a7b185f406e8ed23",
            "Сфера Ареса", "http://textures.minecraft.net/texture/c16adc6bafcb57fd707dee7dd6a736fe126711d53a1fd6ce789da41b3be13f2a",
            "Сфера Бестии", "http://textures.minecraft.net/texture/5411ac17381b9fce9bab3c72afdb7f198570daf4732bd811d31c227d80fa39b1"
    );

    public static void draw(DrawContext context, AutoBuy.CatalogItem item, int x, int y) {
        context.drawItem(resolve(item), x, y);
    }

    public static ItemStack resolve(AutoBuy.CatalogItem item) {
        return CACHE.computeIfAbsent(item.name(), name -> {
            String texture = HEAD_TEXTURES.get(name);
            if (texture == null) return new ItemStack(switch (name) {
                case "Дезориентация" -> Items.ENDER_EYE;
                case "Явная пыль" -> Items.SUGAR;
                case "Трапка" -> Items.NETHERITE_SCRAP;
                default -> item.item();
            });
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + texture + "\"}}}";
            String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
            Property textureProperty = new Property("textures", value);
            PropertyMap properties = new PropertyMap(
                    ImmutableMultimap.of("textures", textureProperty));
            GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)),
                    "SpecialIcon", properties);
            ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
            stack.set(DataComponentTypes.PROFILE, ProfileComponent.ofStatic(profile));
            return stack;
        });
    }

    private SpecialItemIconRenderer() {}
}
