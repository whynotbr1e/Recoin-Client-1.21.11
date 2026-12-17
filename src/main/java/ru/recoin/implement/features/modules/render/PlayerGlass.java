package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.pipeline.PlayerGlassPipeline;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public final class PlayerGlass extends Module {
    SelectSetting shader = new SelectSetting("Шейдер", "Эффект заливки игроков")
            .value("Стекло", "Аура", "Огонь", "Туманность", "Плазма", "Черная дыра",
                    "Галактика", "Лава", "Электро", "Матрица", "Свечение 2",
                    "Black Hole", "Aurora", "Stardust", "Deep Space", "Nebula", "Summer", "Horizon",
                    "Synthwave", "Gas Giant", "Rift", "Blood Moon", "Crimson", "Cosmic")
            .selected("Стекло");
    MultiSelectSetting targets = new MultiSelectSetting("Цели", "Кого заливать стеклом")
            .value("Себя", "Игроков", "Друзей")
            .selected("Себя", "Игроков", "Друзей");
    SelectSetting colorMode = new SelectSetting("Цвет", "Цвет темы или свой оттенок стекла")
            .value("Тема", "Свой").selected("Тема");
    ColorSetting tint = new ColorSetting("Оттенок", "Оттенок жидкого стекла")
            .setColor(0xFF9CC8FF)
            .visible(() -> colorMode.isSelected("Свой"));
    ValueSetting tintAmount = new ValueSetting("Насыщенность", "Сила оттенка стекла")
            .setValue(0.3F).range(0.0F, 1.0F).step(0.05F);
    ValueSetting refraction = new ValueSetting("Преломление", "Насколько стекло искажает фон")
            .setValue(1.0F).range(0.0F, 3.0F).step(0.05F).visible(this::isGlass);
    ValueSetting blur = new ValueSetting("Размытие", "Матовость стекла")
            .setValue(0.6F).range(0.0F, 2.0F).step(0.05F).visible(this::isGlass);
    ValueSetting rim = new ValueSetting("Блики", "Яркость бликов по краям")
            .setValue(1.0F).range(0.0F, 2.0F).step(0.05F);
    ValueSetting chroma = new ValueSetting("Радуга", "Хроматическая аберрация на краях")
            .setValue(0.4F).range(0.0F, 1.0F).step(0.05F).visible(this::isGlass);
    ValueSetting wave = new ValueSetting("Жидкость", "Волны внутри стекла")
            .setValue(1.0F).range(0.0F, 2.0F).step(0.05F).visible(this::isGlass);
    ValueSetting speed = new ValueSetting("Скорость", "Скорость анимации шейдера")
            .setValue(1.0F).range(0.0F, 3.0F).step(0.05F).visible(() -> !isGlass());
    ValueSetting brightness = new ValueSetting("Яркость", "Яркость заливки шейдера")
            .setValue(1.0F).range(0.2F, 3.0F).step(0.05F).visible(() -> !isGlass());
    ValueSetting opacity = new ValueSetting("Прозрачность", "Непрозрачность заливки")
            .setValue(1.0F).range(0.2F, 1.0F).step(0.05F);

    public PlayerGlass() {
        super("PlayerGlass", "Player Glass", ModuleCategory.RENDER);
        setup(shader, targets, colorMode, tint, tintAmount, refraction, blur, rim, chroma, wave, speed, brightness, opacity);
    }

    public static PlayerGlass getInstance() {
        return Instance.get(PlayerGlass.class);
    }

    public boolean shouldGlass(Entity entity) {
        if (!isState() || !(entity instanceof PlayerEntity player) || player.isInvisible()) return false;
        if (player == mc.player) return targets.isSelected("Себя");
        boolean friends = targets.isSelected("Друзей");
        boolean others = targets.isSelected("Игроков");
        return friends == others ? friends : FriendUtils.isFriend(player) == friends;
    }

    public int getMarkerColor() {
        return PlayerGlassPipeline.MARKER_COLOR;
    }

    private boolean isGlass() {
        return shader.isSelected("Стекло") || !shader.getList().contains(shader.getSelected());
    }

    public void capture(net.minecraft.client.gl.Framebuffer main) {
        capture(main, PlayerGlassPipeline.getInstance());
    }

    public void capture(net.minecraft.client.gl.Framebuffer main, PlayerGlassPipeline pipeline) {
        pipeline.capture(main, selectedShader());
    }

    private String selectedShader() {
        return isGlass() ? "Стекло" : shader.getSelected();
    }

    public void draw(net.minecraft.client.gl.Framebuffer main, net.minecraft.client.gl.Framebuffer outline) {
        draw(main, outline, PlayerGlassPipeline.getInstance());
    }

    public void draw(net.minecraft.client.gl.Framebuffer main, net.minecraft.client.gl.Framebuffer outline,
                     PlayerGlassPipeline pipeline) {
        int color = colorMode.isSelected("Тема") ? ColorUtil.getClientColor() : tint.getColor();
        pipeline.draw(main, outline, color, tintAmount.getValue(), refraction.getValue(),
                blur.getValue(), rim.getValue(), chroma.getValue(), wave.getValue(), opacity.getValue(),
                selectedShader(), speed.getValue(), brightness.getValue());
    }
}
