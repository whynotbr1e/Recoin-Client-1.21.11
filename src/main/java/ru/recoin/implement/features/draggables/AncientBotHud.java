package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.wardentest.WardenFlyText;
import ru.recoin.implement.features.modules.misc.AncientBot;

public final class AncientBotHud extends FarmStatusHud {
    public static final String NAME = "Ancient Bot";
    private static final AncientBot.Stats PREVIEW = new AncientBot.Stats(
            "Добываю обломки", 12, 76, 64, 5, 3, 12, 4, 1, 1, 217, 35,
            "06:42", 2, true, "36 блоков", "7.0 / 14.0 / 15.0");

    public AncientBotHud() {
        super(NAME, 305, 95);
    }

    @Override public boolean visible() {
        AncientBot bot = AncientBot.getInstance();
        return bot != null && bot.isHudEnabled() && mc.player != null
                && (bot.isState() || PlayerIntersectionUtil.isChat(mc.currentScreen));
    }

    @Override public void drawDraggable(DrawContext context) {
        AncientBot bot = AncientBot.getInstance();
        if (bot == null || mc.player == null || !bot.isHudEnabled()) return;
        boolean ru = WardenFlyText.isRussian();
        AncientBot.Stats s = bot.isState() ? bot.stats() : PREVIEW;
        int accent = HudKit.accent();
        Row[] rows = {
                new Row(ru ? "Обломки" : "Debris", s.debris()+" / 64", accent),
                new Row(ru ? "Добыто / сдано" : "Mined / stored", s.mined()+" / "+s.deposited(), HudKit.SUCCESS),
                new Row(ru ? "Рядом / видно" : "Nearby / visible", s.nearby()+" / "+s.visible(), accent),
                new Row(ru ? "TNT / взрывов" : "TNT / blasts", s.tnt()+" / "+s.explosions(), accent),
                new Row(ru ? "Огнива / кирки" : "Igniters / picks", s.igniters()+" / "+s.picks(), accent),
                new Row(ru ? "Элитры / замена" : "Elytra / swap", s.durability()+" / "+s.threshold(), accent),
                new Row(ru ? "Огнестойкость" : "Fire resistance", s.fireTime()+" · ×"+s.potions(), accent),
                new Row(ru ? "Последний взрыв" : "Last blast", s.lastBlast(), accent),
                new Row(ru ? "Радиус / шаг / отход" : "Radius / gap / retreat", s.distances(), accent)
        };
        drawList(context, ru, "AncientBot", HudKit.GEM, s.flight() ? "FLY ON" : "FLY OFF", s.status(), rows);
    }
}
