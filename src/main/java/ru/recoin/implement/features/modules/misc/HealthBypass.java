package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class HealthBypass extends Module {
    private static final float MAX_PLAYER_HEALTH = 20.0F;
    private static final float MAX_PLAYER_ABSORPTION = 16.0F;
    private static final String HEALTH_WORD = "(?:hp|health|хп|здоровь[ея])";
    private static final String HEART = "[❤♥♡]\\uFE0F?";
    private static final String HEALTH_NUMBER = "[0-9]+(?:[.,][0-9]+)?";
    private static final int HEALTH_PATTERN_FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern HEALTH_TEXT = Pattern.compile("(?<![\\p{L}\\p{N}_,.\\-])(?:"
            + "(?:" + HEALTH_WORD + "|" + HEART + ")\\s*[:=]?\\s*(" + HEALTH_NUMBER + ")(?![\\p{L}\\p{N}_.,])"
            + "|(" + HEALTH_NUMBER + ")\\s*(?:" + HEALTH_WORD + "(?![\\p{L}\\p{N}_])|" + HEART + "))", HEALTH_PATTERN_FLAGS);

    public static HealthBypass getInstance() {
        return Instance.get(HealthBypass.class);
    }

    private final SelectSetting mode = new SelectSetting("Mode", "Source of the health value")
            .value("Default", "Scoreboard", "TabList", "NameTag")
            .selected("Scoreboard");

    public HealthBypass() {
        super("Health Bypass", "Health Bypass", ModuleCategory.MISC);
        setup(mode);
    }

    public boolean enabled() {
        return isState();
    }

    public boolean isScoreboardMode() {
        return mode.isSelected("Scoreboard");
    }

    public float resolveHealth(LivingEntity entity) {
        if (entity == null) return -1.0F;
        if (isScoreboardMode()) return getScoreboardHealth(entity);
        if (mode.isSelected("TabList")) {
            float tab = getTabListHealth(entity);
            if (isPlausibleHealth(entity, tab)) return tab;
        }
        if (mode.isSelected("NameTag")) {
            float tag = getNameTagHealth(entity);
            if (isPlausibleHealth(entity, tag)) return tag;
        }
        return getEntityHealth(entity);
    }

    private float getScoreboardHealth(LivingEntity entity) {
        if (entity.isInvisible()) return -1.0F;
        float score = readBelowNameScore(entity);
        if (score >= 0.0F) return score;
        float health = getBaseEntityHealth(entity);
        return entity instanceof PlayerEntity ? Math.min(health, MAX_PLAYER_HEALTH) : health;
    }

    private float readBelowNameScore(LivingEntity entity) {
        if (!(entity instanceof PlayerEntity player)) return -1.0F;
        Scoreboard scoreboard = player.getEntityWorld().getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
        if (objective == null) return -1.0F;
        ReadableScoreboardScore score = scoreboard.getScore(player, objective);
        return score != null && isPlausibleHealth(entity, score.getScore()) ? score.getScore() : -1.0F;
    }

    private boolean isPlausibleHealth(LivingEntity entity, float health) {
        return Float.isFinite(health) && health >= 0.0F
                && (!isScoreboardMode() || !(entity instanceof PlayerEntity)
                || health <= MAX_PLAYER_HEALTH + MAX_PLAYER_ABSORPTION);
    }

    private static float getBaseEntityHealth(LivingEntity entity) {
        float maximum = entity.getMaxHealth();
        float health = entity.getHealth();
        return Float.isFinite(health) ? MathHelper.clamp(health, 0.0F, maximum) : 0.0F;
    }

    private static float getEntityHealth(LivingEntity entity) {
        float absorption = entity.getAbsorptionAmount();
        return getBaseEntityHealth(entity)
                + (Float.isFinite(absorption) ? Math.max(0.0F, absorption) : 0.0F);
    }

    private static float sanitizeHealth(float health) {
        return Float.isFinite(health) && health >= 0.0F && health != (float) Integer.MAX_VALUE ? health : -1.0F;
    }

    // The parsed number depends only on the current text. Fallback health is always read live.
    private record ParsedHealth(String text, float value) {}
    private final transient ParsedHealth[] parsedHealth = new ParsedHealth[1024];

    private float textHealth(LivingEntity entity, Text text) {
        if (text == null) return -1.0F;
        String raw = text.getString();
        int slot = entity.getId() & (parsedHealth.length - 1);
        ParsedHealth cached = parsedHealth[slot];
        if (cached != null && raw.equals(cached.text())) return cached.value();
        float value = parseHealthFromText(ColorUtil.removeFormatting(raw));
        if (raw.length() <= 512) parsedHealth[slot] = new ParsedHealth(raw, value);
        return value;
    }

    private float getTabListHealth(LivingEntity entity) {
        if (!(entity instanceof PlayerEntity player) || mc.getNetworkHandler() == null) return -1.0F;

        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
        Text display = entry != null ? entry.getDisplayName() : null;
        return textHealth(entity, display);
    }

    private float getNameTagHealth(LivingEntity entity) {
        Text name = entity.hasCustomName() ? entity.getCustomName() : entity.getDisplayName();
        return textHealth(entity, name);
    }

    private static float parseHealthFromText(String text) {
        if (text == null || text.isEmpty()) return -1.0F;
        Matcher matcher = HEALTH_TEXT.matcher(text);
        if (!matcher.find()) return -1.0F;
        return parseHealthNumber(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
    }

    private static float parseHealthNumber(String value) {
        return sanitizeHealth(Float.parseFloat(value.replace(',', '.')));
    }
}
