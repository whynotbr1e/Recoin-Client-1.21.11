package ru.recoin.implement.features.modules.misc;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.WorldSavePath;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ChestTracker extends Module {
    private static final Gson GSON = new Gson();
    private final BindSetting menuBind = new BindSetting("Menu bind", "Open the list of visited chests");
    private final BooleanSetting throughWalls = new BooleanSetting("Through walls", "Show the selected chest through blocks").setValue(true);
    private final ValueSetting opacity = new ValueSetting("Fill opacity", "Selected chest highlight opacity")
            .setValue(45).range(10, 100).step(5);
    private final ButtonSetting open = new ButtonSetting("Open tracker", "Search contents of previously opened chests")
            .setButtonName("Открыть").setRunnable(this::openTracker);
    private final ButtonSetting clear = new ButtonSetting("Clear chests", "Forget all tracked chests")
            .setButtonName("Очистить").setRunnable(this::clearChests);
    private final TextSetting saved = new TextSetting("Tracked chests", "Stored chest snapshots")
            .setText("").visible(() -> false);
    private transient Pending pending;
    private transient GenericContainerScreen activeScreen;
    private transient Pending activeChest;
    private transient Chest selected;
    private transient Chest lastSnapshot;

    public ChestTracker() {
        super("ChestTracker", "Chest Tracker", ModuleCategory.MISC);
        setup(menuBind, throughWalls, opacity, open, clear, saved);
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (menuBind.getKey() >= 0 && event.isKeyDown(menuBind.getKey()) && mc.currentScreen == null) openTracker();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() || !(event.getPacket() instanceof PlayerInteractBlockC2SPacket packet) || mc.world == null) return;
        BlockPos pos = packet.getBlockHitResult().getBlockPos();
        var state = mc.world.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock)) return;
        BlockPos other = state.get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE ? pos : pos.offset(ChestBlock.getFacing(state));
        if (!mc.world.getBlockState(other).isOf(state.getBlock())) other = pos;
        pending = new Pending(mc.world, pos, other, Util.getMeasuringTimeMs() + 2500);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (pending != null && (pending.world() != mc.world || Util.getMeasuringTimeMs() > pending.expires())) pending = null;
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            activeScreen = null;
            activeChest = null;
            return;
        }
        if (activeScreen != screen) {
            activeScreen = screen;
            activeChest = pending;
            pending = null;
        }
        if (activeChest == null || activeChest.world() != mc.world) return;
        var inventory = screen.getScreenHandler().getInventory();
        Map<String, Integer> contents = new LinkedHashMap<>();
        for (int i = 0; i < inventory.size(); i++) {
            var stack = inventory.getStack(i);
            if (!stack.isEmpty()) contents.merge(stack.getName().getString(), stack.getCount(), Integer::sum);
        }
        BlockPos pos = activeChest.pos();
        BlockPos other = activeChest.other();
        long first = Math.min(pos.asLong(), other.asLong());
        long second = Math.max(pos.asLong(), other.asLong());
        Chest chest = new Chest(scope(), first, second, screen.getTitle().getString(), contents);
        if (chest.equals(lastSnapshot)) return;
        lastSnapshot = chest;
        List<Chest> all = new ArrayList<>(readChests());
        all.removeIf(old -> old.scope().equals(chest.scope()) && old.first() == chest.first() && old.second() == chest.second());
        all.add(chest);
        saved.setText(GSON.toJson(all));
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (selected == null || mc.world == null || !selected.scope().equals(scope())) return;
        Box box = new Box(BlockPos.fromLong(selected.first())).union(new Box(BlockPos.fromLong(selected.second()))).expand(0.004);
        int tint = ColorUtil.getClientColor();
        Render3DUtil.drawBox(event.getStack().peek(), box, ColorUtil.replAlpha(tint, opacity.getValue() / 100.0F),
                1.0F, false, true, !throughWalls.isValue());
        Render3DUtil.drawBox(event.getStack().peek(), box, ColorUtil.replAlpha(tint, 1.0F),
                1.5F, true, false, !throughWalls.isValue());
    }

    private String scope() {
        String world = mc.getServer() != null ? mc.getServer().getSavePath(WorldSavePath.ROOT).toString()
                : mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "";
        return world + "|" + mc.world.getRegistryKey().getValue();
    }

    private List<Chest> readChests() {
        try {
            Chest[] records = GSON.fromJson(saved.getText(), Chest[].class);
            return records == null ? List.of() : List.of(records);
        } catch (JsonParseException ignored) {
            return List.of();
        }
    }

    private void clearChests() {
        saved.setText("");
        lastSnapshot = null;
        selected = null;
    }

    private void openTracker() {
        if (mc.world != null) {
            String scope = scope();
            mc.setScreen(new TrackerScreen(readChests().stream().filter(chest -> scope.equals(chest.scope())).toList()));
        }
    }

    @Override
    public void deactivate() {
        pending = null;
        activeScreen = null;
        activeChest = null;
        lastSnapshot = null;
        selected = null;
        super.deactivate();
    }

    private record Pending(ClientWorld world, BlockPos pos, BlockPos other, long expires) {}
    private record Chest(String scope, long first, long second, String title, Map<String, Integer> items) {
        String label() {
            BlockPos pos = BlockPos.fromLong(first);
            return title + " · " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        }
    }

    private final class TrackerScreen extends Screen {
        private final List<Chest> records;
        private final List<ButtonWidget> rows = new ArrayList<>();
        private TextFieldWidget search;
        private List<Chest> filtered = List.of();
        private ButtonWidget next;
        private ButtonWidget previous;
        private int page;
        private Chest preview;
        private int itemOffset;

        private TrackerScreen(List<Chest> records) {
            super(Text.literal("Chest Tracker"));
            this.records = records;
        }

        @Override
        protected void init() {
            rows.clear();
            int left = width / 2 - 150;
            search = addDrawableChild(new TextFieldWidget(textRenderer, left, 28, 300, 20, Text.literal("Поиск предмета")));
            search.setPlaceholder(Text.literal("Предмет или название сундука"));
            int count = Math.max(1, (height - 90) / 22);
            for (int row = 0; row < count; row++) {
                int index = row;
                rows.add(addDrawableChild(ButtonWidget.builder(Text.empty(), button -> {
                    preview = filtered.get(page * rows.size() + index);
                    selected = preview;
                    itemOffset = 0;
                }).dimensions(left, 54 + row * 22, 147, 20).build()));
            }
            previous = addDrawableChild(ButtonWidget.builder(Text.literal("<"), button -> { page--; refresh(); })
                    .dimensions(left, height - 27, 24, 20).build());
            next = addDrawableChild(ButtonWidget.builder(Text.literal(">"), button -> { page++; refresh(); })
                    .dimensions(left + 29, height - 27, 24, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Снять метку"), button -> selected = null)
                    .dimensions(left + 57, height - 27, 90, 20).build());
            search.setChangedListener(value -> { page = 0; preview = null; itemOffset = 0; refresh(); });
            page = 0;
            refresh();
        }

        private void refresh() {
            String query = search.getText().toLowerCase(Locale.ROOT).strip();
            filtered = records.stream().filter(chest -> chest.title().toLowerCase(Locale.ROOT).contains(query)
                    || chest.items().keySet().stream().anyMatch(item -> item.toLowerCase(Locale.ROOT).contains(query)))
                    .sorted(Comparator.comparing(Chest::label)).toList();
            for (int i = 0; i < rows.size(); i++) {
                int index = page * rows.size() + i;
                ButtonWidget button = rows.get(i);
                button.visible = index < filtered.size();
                if (button.visible) button.setMessage(Text.literal(textRenderer.trimToWidth(filtered.get(index).label(), 138)));
            }
            previous.active = page > 0;
            next.active = (page + 1) * rows.size() < filtered.size();
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFFFF);
            if (filtered.isEmpty()) {
                context.drawTextWithShadow(textRenderer, "Сундуки не найдены", width / 2 - 149, 58, 0xFFD0D0D0);
            }
            if (preview == null) return;
            int y = 57;
            int index = 0;
            for (var item : preview.items().entrySet()) {
                if (index++ < itemOffset) continue;
                if (y >= height - 25) break;
                String line = item.getKey() + " ×" + item.getValue();
                context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(line, 145), width / 2 + 4, y, 0xFFFFFFFF);
                y += 12;
            }
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
            if (preview != null && mouseX >= width / 2.0 && mouseY >= 54 && mouseY < height - 25 && vertical != 0) {
                int visible = Math.max(1, (height - 71) / 12);
                int last = Math.max(0, preview.items().size() - visible);
                itemOffset = Math.clamp(itemOffset + (vertical < 0 ? 1 : -1), 0, last);
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
