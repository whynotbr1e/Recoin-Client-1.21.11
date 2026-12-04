package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.number.StyledNumberFormat;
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
    private static final String HEALTH_WORD = "(?:hp|health|хп|здоровь[ея])";
    private static final String HEART = "[❤♥♡]\\uFE0F?";
    private static final String HEALTH_NUMBER = "[0-9]+(?:[.,][0-9]+)?";
    private static final int HEALTH_PATTERN_FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern HEALTH_LABEL = Pattern.compile("(?<![\\p{L}])(?:" + HEALTH_WORD
            + "|hearts?)(?![\\p{L}])|" + HEART, HEALTH_PATTERN_FLAGS);
    private static final Pattern HEALTH_TEXT = Pattern.compile("(?<![\\p{L}\\p{N}_,.\\-])(?:"
            + "(?:" + HEALTH_WORD + "|" + HEART + ")\\s*[:=]?\\s*(" + HEALTH_NUMBER + ")(?![\\p{L}\\p{N}_.,])"
            + "|(" + HEALTH_NUMBER + ")\\s*(?:" + HEALTH_WORD + "(?![\\p{L}\\p{N}_])|" + HEART + "))", HEALTH_PATTERN_FLAGS);
    private static final Pattern PLAIN_HEALTH = Pattern.compile(HEALTH_NUMBER);

    public static HealthBypass getInstance() {
        return Instance.get(HealthBypass.class);
    }

    private final SelectSetting mode = new SelectSetting("Mode", "Source of the health value")
            .value("Auto", "Default", "Scoreboard", "TabList", "NameTag")
            .selected("Auto");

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

    public boolean isScoreboardActive(LivingEntity entity) {
        return enabled() && entity != null && (isScoreboardMode()
                || (mode.isSelected("Auto") && getScoreboardHealth(entity, false) >= 0.0F));
    }

    public float scoreboardAbsorption(LivingEntity entity, float total) {
        if (entity == null || !Float.isFinite(total) || total <= 0.0F) return 0.0F;
        float absorption = entity == mc.player ? entity.getAbsorptionAmount() : total - entity.getMaxHealth();
        if (!Float.isFinite(absorption)) return 0.0F;
        return MathHelper.clamp(absorption, 0.0F, total);
    }

    public float resolveHealth(LivingEntity entity) {
        if (entity == null) return -1.0F;
        boolean auto = mode.isSelected("Auto");
        if (isScoreboardMode()) return getScoreboardHealth(entity, true);
        if (auto) {
            float scoreboard = getScoreboardHealth(entity, false);
            if (scoreboard >= 0.0F) return scoreboard;
        }
        if (auto || mode.isSelected("TabList")) {
            float tab = getTabListHealth(entity);
            if (tab >= 0.0F) return tab;
        }
        if (auto || mode.isSelected("NameTag")) {
            float tag = getNameTagHealth(entity);
            if (tag >= 0.0F) return tag;
        }
        return MathHelper.clamp(entity.getHealth(), 0.0F, entity.getMaxHealth()) + entity.getAbsorptionAmount();
    }

    private float getScoreboardHealth(LivingEntity entity, boolean allowPlainBelowName) {
        if (!(entity instanceof PlayerEntity player) || mc.world == null) return -1.0F;

        Scoreboard scoreboard = mc.world.getScoreboard();
        ScoreboardObjective belowName = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
        ScoreboardObjective list = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.LIST);
        float health = readScore(scoreboard, player, belowName, false);
        if (health >= 0.0F) return health;
        health = readScore(scoreboard, player, list, false);
        if (health >= 0.0F) return health;

        for (ScoreboardObjective objective : scoreboard.getObjectives()) {
            if (objective == belowName || objective == list || !isHealthObjective(objective)) continue;
            health = readScore(scoreboard, player, objective, false);
            if (health >= 0.0F) return health;
        }
        return allowPlainBelowName ? readScore(scoreboard, player, belowName, true) : -1.0F;
    }

    private float readScore(Scoreboard scoreboard, PlayerEntity player, ScoreboardObjective objective, boolean allowPlain) {
        if (objective == null) return -1.0F;
        ReadableScoreboardScore score = scoreboard.getScore(player, objective);
        if (score == null) return -1.0F;

        Text text = ReadableScoreboardScore.getFormattedScore(score, objective.getNumberFormatOr(StyledNumberFormat.EMPTY));
        String formatted = ColorUtil.removeFormatting(text.getString());
        float marked = parseHealthFromText(formatted);
        if (marked >= 0.0F) return marked;
        if (!allowPlain && !isHealthObjective(objective)) return -1.0F;
        if (formatted != null && PLAIN_HEALTH.matcher(formatted.strip()).matches()) return parseHealthNumber(formatted.strip());
        return sanitizeHealth(score.getScore());
    }

    private boolean isHealthObjective(ScoreboardObjective objective) {
        return objective.getCriterion() == ScoreboardCriterion.HEALTH
                || objective.getRenderType() == ScoreboardCriterion.RenderType.HEARTS
                || HEALTH_LABEL.matcher(objective.getName().replace('_', ' ')).find()
                || HEALTH_LABEL.matcher(objective.getDisplayName().getString()).find();
    }

    private static float sanitizeHealth(float health) {
        return Float.isFinite(health) && health >= 0.0F && health != (float) Integer.MAX_VALUE ? health : -1.0F;
    }

    private float getTabListHealth(LivingEntity entity) {
        if (!(entity instanceof PlayerEntity player) || mc.getNetworkHandler() == null) return -1.0F;

        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
        Text display = entry != null ? entry.getDisplayName() : null;
        return display == null ? -1.0F : parseHealthFromText(ColorUtil.removeFormatting(display.getString()));
    }

    private float getNameTagHealth(LivingEntity entity) {
        Text name = entity.hasCustomName() ? entity.getCustomName() : entity.getDisplayName();
        return name == null ? -1.0F : parseHealthFromText(ColorUtil.removeFormatting(name.getString()));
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
