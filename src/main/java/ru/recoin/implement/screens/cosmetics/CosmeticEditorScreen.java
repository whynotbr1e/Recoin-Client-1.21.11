package ru.recoin.implement.screens.cosmetics;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.screens.wheel.WheelKit;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.implement.features.modules.render.cosmetics.CosmeticWeaponModels;
import ru.recoin.implement.features.modules.render.cosmetics.Cosmetics;
import ru.recoin.implement.features.modules.render.cosmetics.custom.ImportedModelLoader;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmetic;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmeticRepository;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmeticType;
import ru.recoin.implement.features.modules.render.cosmetics.custom.VoxelMesh;
import ru.recoin.implement.features.modules.render.cosmetics.custom.VoxelTemplates;
import ru.recoin.mixins.DrawContextAccessor;

import java.awt.Color;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class CosmeticEditorScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen, QuickImports {
    private static final float PANEL_W = 920.0F;
    private static final float PANEL_H = 500.0F;
    private static final float TOP_H = 38.0F;
    private static final int TEXT = 0xFFF0F3FA;
    private static final int MUTED = 0xFF9096A2;
    private static final int SOFT = 0xFFC4C8D4;
    private static final int LINE = 0x14FFFFFF;
    private static final int ERROR = 0xFFFF6B78;
    private static final int AMBER = 0xFFE8C46A;
    private static final int ISLAND = 0x6503050A;
    private static final int ISLAND_LINE = 0x0FFFFFFF;
    private static final int SHELF_SLOTS = 8;
    private static final int GRIP_COLOR = 0xFFFFD34D;
    private static final long OPEN_TIME = 180L;
    private static final int UNDO_LIMIT = 40;
    private static final UserCosmeticType[] TYPES = {UserCosmeticType.SWORD, UserCosmeticType.MACE, UserCosmeticType.TOTEM};
    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFC9D2DE, 0xFF8590A0, 0xFF4A4F5C, 0xFF1C1F27, 0xFF000000, 0xFF5A3A22, 0xFF7A5232,
            0xFFE3B341, 0xFFB0802A, 0xFFFF8A2A, 0xFFE5484D, 0xFF9E1B32, 0xFFFF6FB5, 0xFFB98CFF, 0xFF7B3FE4,
            0xFF4A1F96, 0xFF4F7CFF, 0xFF39E1FF, 0xFF2FD39B, 0xFF1E8C5A, 0xFF7ED957, 0xFFD6E4F0, 0xFF6A4630
    };
    private static final String[] AXIS_NAMES = {"X", "Y", "Z"};

    private final Screen parent;
    private final UserCosmeticRepository repository = UserCosmeticRepository.getInstance();
    private final List<Hit> hits = new ArrayList<>();
    private final long openedAt = System.currentTimeMillis();
    private final float[] listRect = new float[4];
    private final Deque<int[]> undo = new ArrayDeque<>();
    private final Deque<int[]> redo = new ArrayDeque<>();
    private final Set<Integer> strokeCells = new HashSet<>();
    private final int[] layer = {VoxelMesh.SIZE_X / 2, 2, VoxelMesh.SIZE_Z / 2};
    private final float[] point = new float[2];
    private final float[] corners = new float[16];

    private UserCosmeticType type = UserCosmeticType.SWORD;
    private UserCosmetic working;
    private String originalName;
    private int[] grid = new int[VoxelMesh.SIZE_X * VoxelMesh.SIZE_Y * VoxelMesh.SIZE_Z];
    private int voxelCount;
    private boolean dirty;
    private boolean geometryDirty = true;
    private boolean nameFocused;
    private String nameBuffer = "";
    private int listScroll;
    private long deleteArmedAt;
    private long clearArmedAt;
    private String status = "";
    private boolean statusError;
    private long statusAt;
    private volatile boolean picking;
    private boolean templatesOpen;
    private boolean overUi;
    private long closedAt;
    private float toolHintY;
    private Tool hintTool;
    private final Map<String, float[]> thumbCache = new HashMap<>();

    private Tool tool = Tool.BRUSH;
    private int brushSize = 1;
    private boolean mirror;
    private boolean layerMode;
    private int color = 0xFF7B3FE4;
    private float hue;
    private float saturation;
    private float brightness;

    private float yaw;
    private float pitch;
    private float distance;
    private float targetX;
    private float targetY;
    private float targetZ;
    private float camX;
    private float camY;
    private float camZ;
    private float forwardX;
    private float forwardY;
    private float forwardZ;
    private float rightX;
    private float rightY;
    private float rightZ;
    private float upX;
    private float upY;
    private float upZ;
    private float focal;
    private float centerX;
    private float centerY;

    private float scale = 1.0F;
    private float left;
    private float top;
    private float vpX;
    private float vpY;
    private float vpW;
    private float vpH;
    private float mouseVX;
    private float mouseVY;

    private int[] faceData = new int[4096 * 4];
    private int faceCount;
    private float[] quadPoints = new float[8192];
    private int[] quadColors = new int[1024];
    private int quadCount;
    private long[] sortKeys = new long[1024];
    private float[] facePoints = new float[8192];
    private int[] faceColors = new int[1024];

    private Target hover;
    private boolean stroking;
    private int strokeAxis;
    private int strokeCoord;
    private Drag drag = Drag.NONE;
    private Consumer<Float> dragSlider;
    private float dragSliderX;
    private float dragSliderW;
    private double pressX;
    private double pressY;
    private boolean pressMoved;

    public CosmeticEditorScreen() {
        super(Text.literal("Cosmetic Editor"));
        this.parent = MinecraftClient.getInstance().currentScreen;
        setColor(color);
        List<UserCosmetic> models = repository.list(type);
        open(models.isEmpty() ? null : models.getFirst());
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            scale = Math.min(1.0F, Math.min((width - 12.0F) / PANEL_W, (height - 12.0F) / PANEL_H)) * 0.69F;
            if (closedAt != 0L && System.currentTimeMillis() - closedAt > 165L) {
                MinecraftClient.getInstance().setScreen(parent);
                return;
            }
            Render2DUtil.setRenderAlpha(closedAt != 0L ? WheelKit.fadeOut(closedAt) : WheelKit.fadeIn(openedAt));
            left = (virtualWidth() - PANEL_W) / 2.0F;
            top = (virtualHeight() - PANEL_H) / 2.0F;
            float transform = scale * openScale();
            mouseVX = virtualX(mouseX);
            mouseVY = virtualY(mouseY);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(width / 2.0F, height / 2.0F);
            context.getMatrices().scale(transform, transform);
            context.getMatrices().translate(-virtualWidth() / 2.0F, -virtualHeight() / 2.0F);
            try {
                renderEditor(context, MatrixStackCompat.from(context.getMatrices()), mouseVX, mouseVY);
            } finally {
                context.getMatrices().popMatrix();
            }
        } finally {
            blur.setLiveMode(false);
            Render2DUtil.setRenderAlpha(1.0F);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setQueuedShapeActive(false);
        }
    }

    private void renderEditor(DrawContext context, MatrixStack matrix, float mx, float my) {
        hits.clear();
        int accent = ru.recoin.implement.screens.menu.MenuStyle.accent();
        vpX = left;
        vpY = top + TOP_H;
        vpW = PANEL_W;
        vpH = PANEL_H - TOP_H;

        blur.beginFrame();
        drawPanel(matrix, left, top, PANEL_W, PANEL_H);
        hits.add(new Hit(vpX, vpY, vpW, vpH, Kind.VIEWPORT, null, null));
        if (working != null && working.isImported()) {
            drawImportedPreview(context, matrix, accent);
        } else if (working != null) {
            quadCount = 0;
            updateCamera();
            hover = !overUi && (drag == Drag.NONE || drag == Drag.PAINT) ? computeTarget(mx, my) : null;
            if (!inside(mx, my, vpX, vpY, vpW, vpH) && drag != Drag.PAINT) hover = null;
            buildScene(accent);
            submitMesh(context);
            context.drawDeferredElements();
        }
        boolean disabled = working == null || working.isImported();
        drawTopBar(matrix, accent, mx, my);
        drawTools(matrix, accent, mx, my, disabled);
        drawBrush(matrix, accent, mx, my, disabled);
        if (working == null) drawEmptyViewport(matrix, accent, mx, my);
        else if (!working.isImported()) drawViewportOverlay(matrix, accent, mx, my);
        drawColorIsland(matrix, accent, mx, my, disabled);
        drawModelIsland(matrix, accent, mx, my);
        drawShelf(context, matrix, accent, mx, my);
        if (templatesOpen) drawTemplates(matrix, accent, mx, my);
        drawToolHint(matrix);
        FontRenderer.flushQueuedText(context);
        boolean over = false;
        for (Hit hit : hits) {
            if (hit.kind() != Kind.VIEWPORT && hit.contains(mx, my)) over = true;
        }
        overUi = over || island(mx, my);
    }

    private boolean island(float mx, float my) {
        return inside(mx, my, left + 10.0F, top + 48.0F, 34.0F, 316.0F)
                || inside(mx, my, left + 738.0F, top + 48.0F, 172.0F, 442.0F)
                || inside(mx, my, left + 10.0F, top + 388.0F, 718.0F, 102.0F)
                || inside(mx, my, left + 52.0F, top + 48.0F, 287.0F, 26.0F)
                || inside(mx, my, left + 608.0F, top + 48.0F, 120.0F, 26.0F);
    }

    private void card(MatrixStack matrix, float x, float y, float w, float h) {
        rect(matrix, x, y, w, h, 10.0F, ISLAND);
        outline(matrix, x, y, w, h, 10.0F, 0.6F, ISLAND_LINE);
    }

    private void drawTopBar(MatrixStack matrix, int accent, float mx, float my) {
        rect(matrix, left, top + TOP_H, PANEL_W, 0.6F, 0.0F, LINE);
        MenuKit.icon(matrix, "\uE108", left + 19.0F, top + 19.0F, 14.0F, accent);
        WheelKit.top(Fonts.getSize(21, Fonts.Type.INTER_BOLD), 19, matrix, MenuKit.tr("Редактор косметики", "Cosmetic Editor"), left + 31.0F, top + 14.0F, TEXT);
        float segX = left + 355.0F;
        rect(matrix, segX, top + 8.0F, 210.0F, 22.0F, 7.0F, 0x6503050A);
        outline(matrix, segX, top + 8.0F, 210.0F, 22.0F, 7.0F, 0.6F, ISLAND_LINE);
        String[] icons = {"\uE096", "\uE059", "\uE0BC"};
        int selectedType = 0;
        for (int i = 0; i < TYPES.length; i++) {
            if (TYPES[i] == type) selectedType = i;
        }
        float slide = WheelKit.anim("editorType", selectedType);
        rect(matrix, segX + 2.0F + slide * 69.0F, top + 10.0F, 68.0F, 18.0F, 5.0F, ColorUtil.multAlpha(accent, 0.82F));
        for (int i = 0; i < TYPES.length; i++) {
            UserCosmeticType chip = TYPES[i];
            control(matrix, chip.getTitle(), icons[i], segX + 2.0F + i * 69.0F, top + 10.0F, 68.0F, 18.0F, type == chip ? 'w' : 'g', 5.0F, () -> switchType(chip), mx, my);
        }
        boolean fresh = System.currentTimeMillis() - statusAt < 3500L;
        String info = fresh ? status : dirty ? MenuKit.tr("Не сохранено", "Unsaved") : "";
        if (!info.isEmpty()) {
            FontRenderer small = Fonts.getSize(16, Fonts.Type.INTER_SEMI);
            String text = ellipsis(info, small, 300.0F);
            WheelKit.top(small, 15, matrix, text, left + 870.0F - small.getStringWidth(text), top + 15.0F, fresh ? statusError ? ERROR : accent : MUTED);
        }
        control(matrix, "Esc", "\uE05C", left + 880.0F, top + 8.0F, 30.0F, 22.0F, 's', 6.0F, this::close, mx, my);
    }

    private void drawToolHint(MatrixStack matrix) {
        Tool option = hintTool;
        float amount = WheelKit.hover("editorToolHint", overUi && option != null && inside(mouseVX, mouseVY, left + 14.0F, toolHintY, 26.0F, 26.0F));
        if (option == null || amount < 0.01F) return;
        float previous = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previous * amount);
        FontRenderer font = Fonts.getSize(16, Fonts.Type.INTER_SEMI);
        float w = font.getStringWidth(option.title()) + 12.0F;
        float x = left + 48.0F;
        rect(matrix, x, toolHintY + 4.0F, w, 18.0F, 5.0F, 0xFA0A0C12);
        outline(matrix, x, toolHintY + 4.0F, w, 18.0F, 5.0F, 0.6F, ISLAND_LINE);
        MenuKit.leftCentered(matrix, font, option.title(), x + 6.0F, toolHintY + 13.0F, TEXT);
        Render2DUtil.setRenderAlpha(previous);
    }

    private void drawTools(MatrixStack matrix, int accent, float mx, float my, boolean disabled) {
        float alpha = disabled ? 0.4F : 1.0F;
        float x = left + 10.0F;
        float y = top + 48.0F;
        card(matrix, x, y, 34.0F, 180.0F);
        Tool[] tools = Tool.values();
        String[] icons = {"\uE0A1", "\uE026", "\uE004", "\uE01C", "\uE048"};
        String[] keys = {"B", "E", "P", "I", "G"};
        for (int i = 0; i < tools.length; i++) {
            Tool option = tools[i];
            float by = y + 4.0F + i * 28.0F;
            boolean active = tool == option && !disabled;
            if (active) rect(matrix, x + 4.0F, by, 26.0F, 26.0F, 6.0F, ColorUtil.multAlpha(accent, 0.82F));
            else if (!disabled) WheelKit.hoverFill(matrix, x + 4.0F, by, 26.0F, 26.0F, 6.0F, WheelKit.hover("tool" + i, inside(mx, my, x + 4.0F, by, 26.0F, 26.0F)));
            MenuKit.icon(matrix, icons[i], x + 17.0F, by + 13.0F, 11.0F, ColorUtil.multAlpha(active ? 0xFFFFFFFF : SOFT, alpha));
            WheelKit.top(Fonts.getSize(12, Fonts.Type.INTER_SEMI), 11, matrix, keys[i], x + 23.5F, by + 18.0F, ColorUtil.multAlpha(active ? 0xFFFFFFFF : MUTED, alpha));
            if (!disabled) hits.add(new Hit(x + 4.0F, by, 26.0F, 26.0F, Kind.BUTTON, () -> tool = option, null));
            if (!disabled && inside(mx, my, x + 4.0F, by, 26.0F, 26.0F)) {
                hintTool = option;
                toolHintY = by;
            }
        }
        rect(matrix, x + 7.0F, y + 146.0F, 20.0F, 0.6F, 0.0F, LINE);
        boolean armed = System.currentTimeMillis() - clearArmedAt < 2500L;
        float cy = y + 150.0F;
        if (armed) {
            rect(matrix, x + 4.0F, cy, 26.0F, 26.0F, 6.0F, ColorUtil.multAlpha(ERROR, 0.72F));
            FontRenderer font = Fonts.getSize(15, Fonts.Type.INTER_SEMI);
            String text = MenuKit.tr("Точно? Нажми ещё раз", "Sure? Click again");
            float w = font.getStringWidth(text) + 12.0F;
            rect(matrix, x + 38.0F, cy + 4.0F, w, 18.0F, 5.0F, ColorUtil.multAlpha(ERROR, 0.9F));
            MenuKit.leftCentered(matrix, font, text, x + 44.0F, cy + 13.0F, 0xFFFFFFFF);
        }
        MenuKit.icon(matrix, "\uE025", x + 17.0F, cy + 13.0F, 11.0F, ColorUtil.multAlpha(armed ? 0xFFFFFFFF : ERROR, alpha));
        if (!disabled) hits.add(new Hit(x + 4.0F, cy, 26.0F, 26.0F, Kind.BUTTON, this::clearModel, null));
    }

    private void drawBrush(MatrixStack matrix, int accent, float mx, float my, boolean disabled) {
        float alpha = disabled ? 0.4F : 1.0F;
        float x = left + 10.0F;
        float y = top + 234.0F;
        card(matrix, x, y, 34.0F, 130.0F);
        FontRenderer font = Fonts.getSize(15, Fonts.Type.INTER_SEMI);
        for (int size = 1; size <= 3; size++) {
            int value = size;
            float by = y + 4.0F + (size - 1) * 20.0F;
            boolean active = brushSize == size && !disabled;
            if (active) {
                rect(matrix, x + 4.0F, by, 26.0F, 18.0F, 5.0F, ColorUtil.multAlpha(accent, 0.16F));
                outline(matrix, x + 4.0F, by, 26.0F, 18.0F, 5.0F, 0.7F, ColorUtil.multAlpha(accent, 0.8F));
            }
            MenuKit.centered(matrix, font, size + "×" + size, x + 17.0F, by + 9.0F, ColorUtil.multAlpha(active ? TEXT : SOFT, alpha));
            if (!disabled) hits.add(new Hit(x + 4.0F, by, 26.0F, 18.0F, Kind.BUTTON, () -> brushSize = value, null));
        }
        rect(matrix, x + 7.0F, y + 66.0F, 20.0F, 0.6F, 0.0F, LINE);
        railToggle(matrix, accent, "\uE04C", "M", x, y + 70.0F, mirror, alpha, disabled, () -> mirror = !mirror);
        railToggle(matrix, accent, "\uE095", "L", x, y + 98.0F, layerMode, alpha, disabled, () -> layerMode = !layerMode);
    }

    private void railToggle(MatrixStack matrix, int accent, String glyph, String key, float x, float y, boolean on, float alpha, boolean disabled, Runnable action) {
        if (on && !disabled) {
            rect(matrix, x + 4.0F, y, 26.0F, 26.0F, 6.0F, ColorUtil.multAlpha(accent, 0.16F));
            outline(matrix, x + 4.0F, y, 26.0F, 26.0F, 6.0F, 0.7F, ColorUtil.multAlpha(accent, 0.8F));
        }
        MenuKit.icon(matrix, glyph, x + 17.0F, y + 13.0F, 11.0F, ColorUtil.multAlpha(on && !disabled ? accent : SOFT, alpha));
        WheelKit.top(Fonts.getSize(12, Fonts.Type.INTER_SEMI), 11, matrix, key, x + 23.5F, y + 18.0F, ColorUtil.multAlpha(MUTED, alpha));
        if (!disabled) hits.add(new Hit(x + 4.0F, y, 26.0F, 26.0F, Kind.BUTTON, action, null));
    }

    private void drawViewportOverlay(MatrixStack matrix, int accent, float mx, float my) {
        float x = left + 52.0F;
        float y = top + 48.0F;
        card(matrix, x, y, 287.0F, 26.0F);
        String[] views = {"3D", MenuKit.tr("Спереди", "Front"), MenuKit.tr("Сбоку", "Side"), MenuKit.tr("Сверху", "Top")};
        float[][] angles = {{35.0F, 24.0F}, {0.0F, 0.0F}, {90.0F, 0.0F}, {0.0F, 89.0F}};
        float[] xs = {3.0F, 31.0F, 80.0F, 122.0F};
        float[] ws = {26.0F, 47.0F, 40.0F, 45.0F};
        for (int i = 0; i < views.length; i++) {
            float[] angle = angles[i];
            boolean active = Math.abs(yaw - angle[0]) < 0.5F && Math.abs(pitch - angle[1]) < 0.5F;
            control(matrix, views[i], null, x + xs[i], y + 3.0F, ws[i], 20.0F, active ? 'l' : 'g', 5.0F, () -> setView(angle[0], angle[1]), mx, my);
        }
        rect(matrix, x + 171.0F, y + 5.0F, 0.6F, 16.0F, 0.0F, LINE);
        control(matrix, MenuKit.tr("Отмена", "Undo"), "\uE06D", x + 176.0F, y + 3.0F, 54.0F, 20.0F, 'g', 5.0F, this::undo, mx, my);
        control(matrix, MenuKit.tr("Вернуть", "Redo"), "\uE06C", x + 231.0F, y + 3.0F, 53.0F, 20.0F, 'g', 5.0F, this::redo, mx, my);

        float cx = left + 608.0F;
        card(matrix, cx, y, 120.0F, 26.0F);
        boolean limit = voxelCount >= VoxelMesh.MAX_VOXELS;
        FontRenderer small = Fonts.getSize(13, Fonts.Type.INTER_SEMI);
        WheelKit.top(small, 12, matrix, MenuKit.tr("Вокселей", "Voxels"), cx + 8.0F, y + 5.0F, MUTED);
        FontRenderer count = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        String value = voxelCount + " / " + VoxelMesh.MAX_VOXELS;
        WheelKit.top(count, 13, matrix, value, cx + 112.0F - count.getStringWidth(value), y + 5.0F, limit ? ERROR : TEXT);
        rect(matrix, cx + 8.0F, y + 17.0F, 104.0F, 2.0F, 1.0F, 0x14FFFFFF);
        rect(matrix, cx + 8.0F, y + 17.0F, Math.max(2.0F, 104.0F * voxelCount / VoxelMesh.MAX_VOXELS), 2.0F, 1.0F, limit ? ERROR : accent);

        float ly = top + 388.0F;
        float lx = left + 52.0F;
        card(matrix, lx, ly, 158.0F, 26.0F);
        rect(matrix, lx + 7.0F, ly + 7.5F, 22.0F, 11.0F, 5.5F, layerMode ? ColorUtil.multAlpha(accent, 0.8F) : 0xBF08090C);
        rect(matrix, layerMode ? lx + 19.5F : lx + 9.0F, ly + 9.5F, 7.0F, 7.0F, 3.5F, layerMode ? 0xFFFFFFFF : 0xFFB6BAC5);
        FontRenderer label = Fonts.getSize(16, Fonts.Type.INTER_SEMI);
        MenuKit.leftCentered(matrix, label, MenuKit.tr("По слою", "By layer"), lx + 34.0F, ly + 13.0F, layerMode ? TEXT : SOFT);
        hits.add(new Hit(lx + 4.0F, ly + 3.0F, 70.0F, 20.0F, Kind.BUTTON, () -> layerMode = !layerMode, null));
        control(matrix, "−", null, lx + 76.0F, ly + 4.0F, 18.0F, 18.0F, 's', 5.0F, () -> moveLayer(-1), mx, my);
        int axis = layerAxis();
        rect(matrix, lx + 96.0F, ly + 4.0F, 38.0F, 18.0F, 5.0F, 0x6503050A);
        MenuKit.centered(matrix, Fonts.getSize(15, Fonts.Type.INTER_SEMI), AXIS_NAMES[axis] + " " + layer[axis], lx + 115.0F, ly + 13.0F, layerMode ? TEXT : MUTED);
        control(matrix, "+", null, lx + 136.0F, ly + 4.0F, 18.0F, 18.0F, 's', 5.0F, () -> moveLayer(1), mx, my);

        float hx = left + 216.0F;
        card(matrix, hx, ly, 512.0F, 26.0F);
        MenuKit.centered(matrix, Fonts.getSize(14, Fonts.Type.INTER_SEMI),
                MenuKit.tr(
                        "ЛКМ рисовать    ПКМ вращать, клик стирает    Shift+ПКМ сдвиг    Колесо зум    СКМ пипетка    Ctrl+Колесо и [ ] слой",
                        "LMB draw    RMB orbit, click erase    Shift+RMB pan    Scroll zoom    MMB pick    Ctrl+Scroll & [ ] layer"),
                hx + 256.0F, ly + 13.0F, MUTED);
    }

    private void drawEmptyViewport(MatrixStack matrix, int accent, float mx, float my) {
        float cx = left + 395.0F;
        float cy = top + 240.0F;
        MenuKit.centered(matrix, Fonts.getSize(28, Fonts.Type.INTER_BOLD), MenuKit.tr("Новая модель", "New model"), cx, cy, TEXT);
        MenuKit.centered(matrix, Fonts.getSize(16, Fonts.Type.INTER_SEMI), MenuKit.tr("Начни с заготовки или перетащи сюда .bbmodel / .json", "Start from a template or drop a .bbmodel / .json here"), cx, cy + 18.0F, MUTED);
        int[] order = {2, 1, 0};
        String[] icons = {"\uE052", "\uE096", "\uE0C1"};
        for (int i = 0; i < 3; i++) {
            int template = order[i];
            control(matrix, "+ " + VoxelTemplates.NAMES[template], icons[i], cx - 111.0F + i * 75.0F, cy + 32.0F, 72.0F, 26.0F, i == 0 ? 'p' : 's', 6.0F, () -> createModel(template), mx, my);
        }
    }

    private void drawImportedPreview(DrawContext context, MatrixStack matrix, int accent) {
        ItemStack stack = switch (working.type) {
            case MACE -> CosmeticWeaponModels.preview(new ItemStack(Items.MACE), working.displayName(), true);
            case TOTEM -> CosmeticWeaponModels.previewTotem(new ItemStack(Items.TOTEM_OF_UNDYING), working.displayName());
            default -> CosmeticWeaponModels.preview(new ItemStack(Items.NETHERITE_SWORD), working.displayName(), false);
        };
        float size = 270.0F;
        Render2DUtil.onRender(context);
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(left + 395.0F, top + 210.0F);
        context.getMatrices().scale(size / 16.0F, size / 16.0F);
        context.drawItem(stack, -8, -8);
        context.getMatrices().popMatrix();
        context.drawDeferredElements();
        boolean failed = repository.imported(working) == null;
        String text = failed ? MenuKit.tr("Файл не загрузился", "Failed to load file") : MenuKit.tr("Из файла", "From file");
        FontRenderer font = Fonts.getSize(15, Fonts.Type.INTER_SEMI);
        float w = font.getStringWidth(text) + 32.0F;
        float x = left + 395.0F - w / 2.0F;
        float y = top + 395.0F;
        rect(matrix, x, y, w, 18.0F, 5.0F, failed ? ColorUtil.multAlpha(ERROR, 0.14F) : 0xEB0A0C12);
        outline(matrix, x, y, w, 18.0F, 5.0F, 0.6F, ISLAND_LINE);
        MenuKit.icon(matrix, failed ? "\uE02E" : "\uE058", x + 12.0F, y + 9.0F, 8.0F, failed ? ERROR : MUTED);
        MenuKit.leftCentered(matrix, font, text, x + 22.0F, y + 9.0F, failed ? ERROR : SOFT);
    }

    private void drawColorIsland(MatrixStack matrix, int accent, float mx, float my, boolean disabled) {
        float x = left + 738.0F;
        float y = top + 48.0F;
        float alpha = disabled ? 0.4F : 1.0F;
        card(matrix, x, y, 172.0F, 212.0F);
        WheelKit.top(Fonts.getSize(14, Fonts.Type.INTER_SEMI), 13, matrix, MenuKit.tr("ЦВЕТ", "COLOR"), x + 8.0F, y + 7.0F, ColorUtil.multAlpha(MUTED, alpha));
        rect(matrix, x + 7.0F, y + 18.0F, 32.0F, 32.0F, 7.0F, ColorUtil.multAlpha(color, alpha));
        outline(matrix, x + 7.0F, y + 18.0F, 32.0F, 32.0F, 7.0F, 0.6F, ColorUtil.multAlpha(0x59FFFFFF, alpha));
        rect(matrix, x + 44.0F, y + 18.0F, 121.0F, 32.0F, 6.0F, ColorUtil.multAlpha(0x6503050A, alpha));
        WheelKit.top(Fonts.getSize(21, Fonts.Type.INTER_BOLD), 19, matrix, String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF), x + 51.0F, y + 23.0F, ColorUtil.multAlpha(TEXT, alpha));
        WheelKit.top(Fonts.getSize(13, Fonts.Type.INTER_SEMI), 12, matrix, MenuKit.tr("Текущий цвет кисти", "Current brush color"), x + 51.0F, y + 37.0F, ColorUtil.multAlpha(MUTED, alpha));
        for (int i = 0; i < PALETTE.length; i++) {
            int value = PALETTE[i];
            float sx = x + 7.0F + (i % 8) * 20.0F;
            float sy = y + 56.0F + (i / 8) * 20.0F;
            rect(matrix, sx, sy, 18.0F, 18.0F, 4.0F, ColorUtil.multAlpha(value, alpha));
            boolean active = (value & 0xFFFFFF) == (color & 0xFFFFFF);
            boolean hovered = inside(mx, my, sx, sy, 18.0F, 18.0F);
            if (active || hovered) outline(matrix, sx, sy, 18.0F, 18.0F, 4.0F, active ? 1.2F : 0.7F, active ? 0xFFFFFFFF : 0x90FFFFFF);
            if (!disabled) hits.add(new Hit(sx, sy, 18.0F, 18.0F, Kind.BUTTON, () -> setColor(value), null));
        }
        stepped(matrix, MenuKit.tr("Оттенок", "Hue"), Math.round(hue * 360.0F) + "°", x + 7.0F, y + 120.0F, hue, 24, t -> Color.HSBtoRGB(t, 0.85F, 0.95F), value -> {
            hue = value;
            updateColorFromHsb();
        }, alpha, disabled);
        stepped(matrix, MenuKit.tr("Насыщенность", "Saturation"), Math.round(saturation * 100.0F) + "%", x + 7.0F, y + 151.0F, saturation, 16, t -> Color.HSBtoRGB(hue, t, brightness), value -> {
            saturation = value;
            updateColorFromHsb();
        }, alpha, disabled);
        stepped(matrix, MenuKit.tr("Яркость", "Brightness"), Math.round(brightness * 100.0F) + "%", x + 7.0F, y + 182.0F, brightness, 16, t -> Color.HSBtoRGB(hue, saturation, t), value -> {
            brightness = value;
            updateColorFromHsb();
        }, alpha, disabled);
    }

    private void stepped(MatrixStack matrix, String title, String value, float x, float y, float current, int cells,
                         java.util.function.Function<Float, Integer> colorAt, Consumer<Float> setter, float alpha, boolean disabled) {
        float w = 158.0F;
        FontRenderer font = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        font.drawString(matrix, title, x, y, ColorUtil.multAlpha(MUTED, alpha));
        font.drawString(matrix, value, x + w - font.getStringWidth(value), y, ColorUtil.multAlpha(SOFT, alpha));
        float by = y + 10.0F;
        float cell = w / cells;
        for (int i = 0; i < cells; i++) {
            rect(matrix, x + i * cell, by, cell - 0.75F, 10.0F, i == 0 || i == cells - 1 ? 2.0F : 0.0F, ColorUtil.multAlpha(colorAt.apply((i + 0.5F) / cells) | 0xFF000000, alpha));
        }
        rect(matrix, x + w * current - 2.0F, by - 2.0F, 4.0F, 14.0F, 2.0F, ColorUtil.multAlpha(0xFF101218, alpha));
        rect(matrix, x + w * current - 1.0F, by - 1.0F, 2.0F, 12.0F, 1.0F, ColorUtil.multAlpha(0xFFFFFFFF, alpha));
        if (!disabled) hits.add(new Hit(x, by - 2.0F, w, 14.0F, Kind.SLIDER, null, setter));
    }

    private void drawModelIsland(MatrixStack matrix, int accent, float mx, float my) {
        float x = left + 738.0F;
        float y = top + 266.0F;
        card(matrix, x, y, 172.0F, 224.0F);
        WheelKit.top(Fonts.getSize(14, Fonts.Type.INTER_SEMI), 13, matrix, MenuKit.tr("МОДЕЛЬ", "MODEL"), x + 8.0F, y + 7.0F, MUTED);
        FontRenderer label = Fonts.getSize(16, Fonts.Type.INTER_SEMI);
        if (working == null) {
            WheelKit.top(label, 15, matrix, MenuKit.tr("Нет модели", "No model"), x + 8.0F, y + 22.0F, MUTED);
            return;
        }
        textField(matrix, x + 7.0F, y + 18.0F, 158.0F, 22.0F, accent, mx, my);
        MenuKit.leftCentered(matrix, label, MenuKit.tr("Размер", "Scale"), x + 8.0F, y + 59.0F, SOFT);
        control(matrix, "−", null, x + 79.0F, y + 48.0F, 22.0F, 22.0F, 's', 6.0F, () -> changeScale(-0.1F), mx, my);
        rect(matrix, x + 103.0F, y + 48.0F, 38.0F, 22.0F, 6.0F, 0x6503050A);
        MenuKit.centered(matrix, label, format(working.scale) + "x", x + 122.0F, y + 59.0F, TEXT);
        control(matrix, "+", null, x + 143.0F, y + 48.0F, 22.0F, 22.0F, 's', 6.0F, () -> changeScale(0.1F), mx, my);
        boolean imported = working.isImported();
        if (!imported) {
            MenuKit.leftCentered(matrix, label, MenuKit.tr("Хват", "Grip"), x + 8.0F, y + 87.0F, SOFT);
            MenuKit.icon(matrix, "\uE048", x + 36.0F, y + 87.0F, 11.0F, GRIP_COLOR);
            control(matrix, working.grip == null ? MenuKit.tr("Авто", "Auto") : MenuKit.tr("Сбросить в авто", "Reset to auto"), working.grip == null ? "\uE00E" : null, x + 79.0F, y + 76.0F, 86.0F, 22.0F, working.grip == null ? 'l' : 's', 6.0F, this::resetGrip, mx, my);
        }
        boolean worn = isWorn();
        float wy = imported ? y + 78.0F : y + 106.0F;
        rect(matrix, x + 7.0F, wy, 158.0F, 48.0F, 7.0F, worn ? ColorUtil.multAlpha(AMBER, 0.08F) : 0x6503050A);
        MenuKit.icon(matrix, "\uE01E", x + 19.0F, wy + 12.0F, 10.0F, worn ? AMBER : MUTED);
        WheelKit.top(label, 15, matrix, worn ? MenuKit.tr("Надето: ", "Equipped: ") + working.type.getTitle().toLowerCase(Locale.ROOT) : MenuKit.tr("Сейчас не надета", "Not equipped"), x + 29.0F, wy + 7.0F, worn ? AMBER : SOFT);
        WheelKit.top(Fonts.getSize(13, Fonts.Type.INTER_SEMI), 12, matrix, worn ? MenuKit.tr("Сохранение сразу обновит её", "Saving updates it right away") : MenuKit.tr("«Надеть» сохранит и выберет её", "\"Equip\" saves & selects this"), x + 29.0F, wy + 21.0F, MUTED);
        WheelKit.top(Fonts.getSize(13, Fonts.Type.INTER_SEMI), 12, matrix, worn ? MenuKit.tr("на персонаже", "on your character") : MenuKit.tr("модель", "model"), x + 29.0F, wy + 32.0F, MUTED);
        control(matrix, MenuKit.tr("Сохранить", "Save"), "\uE030", x + 7.0F, y + 163.0F, 102.0F, 22.0F, 's', 6.0F, this::save, mx, my);
        boolean armed = System.currentTimeMillis() - deleteArmedAt < 2500L;
        control(matrix, armed ? MenuKit.tr("Точно?", "Sure?") : MenuKit.tr("Удалить", "Delete"), armed ? null : "\uE0B6", x + 113.0F, y + 163.0F, 52.0F, 22.0F, armed ? 'a' : 'd', 6.0F, this::deleteModel, mx, my);
        control(matrix, MenuKit.tr("Надеть", "Equip"), "\uE05A", x + 7.0F, y + 189.0F, 158.0F, 27.0F, 'p', 6.0F, this::apply, mx, my);
    }

    private boolean isWorn() {
        Cosmetics cosmetics = Cosmetics.getInstance();
        return cosmetics != null && originalName != null && isWorn(cosmetics, working.type, UserCosmeticRepository.PREFIX + originalName);
    }

    private void drawShelf(DrawContext context, MatrixStack matrix, int accent, float mx, float my) {
        float x = left + 10.0F;
        float y = top + 420.0F;
        card(matrix, x, y, 718.0F, 70.0F);
        List<UserCosmetic> models = models();
        FontRenderer caption = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        WheelKit.top(caption, 13, matrix, MenuKit.tr("МОДЕЛИ", "MODELS"), x + 8.0F, y + 5.0F, MUTED);
        WheelKit.top(caption, 13, matrix, String.valueOf(models.size()), x + 42.0F, y + 5.0F, SOFT);
        setRect(listRect, x, y, 718.0F, 70.0F);
        listScroll = MathHelper.clamp(listScroll, 0, Math.max(0, models.size() - SHELF_SLOTS));
        if (models.isEmpty()) {
            WheelKit.top(Fonts.getSize(16, Fonts.Type.INTER_SEMI), 15, matrix, MenuKit.tr("Пусто. Создай первую модель справа", "Empty. Create your first model on the right"), x + 8.0F, y + 34.0F, MUTED);
        }
        FontRenderer name = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
        FontRenderer meta = Fonts.getSize(12, Fonts.Type.INTER_SEMI);
        for (int i = 0; i < SHELF_SLOTS && i + listScroll < models.size(); i++) {
            UserCosmetic model = models.get(i + listScroll);
            float sx = x + 7.0F + i * 72.0F;
            float sy = y + 16.0F;
            boolean selected = originalName != null && model.name.equalsIgnoreCase(originalName);
            boolean hovered = inside(mx, my, sx, sy, 68.0F, 49.0F);
            rect(matrix, sx, sy, 68.0F, 49.0F, 7.0F, selected ? ColorUtil.multAlpha(accent, 0.14F) : 0x6503050A);
            WheelKit.hoverFill(matrix, sx, sy, 68.0F, 49.0F, 7.0F, WheelKit.hover("shelf" + i, hovered));
            outline(matrix, sx, sy, 68.0F, 49.0F, 7.0F, selected ? 1.0F : 0.5F, selected ? ColorUtil.multAlpha(accent, 0.9F) : 0x6503050A);
            if (model.isImported()) MenuKit.icon(matrix, "\uE058", sx + 34.0F, sy + 16.0F, 13.0F, MUTED);
            else drawThumb(context, model, sx + 34.0F, sy + 3.0F, 26.0F);
            MenuKit.centered(matrix, name, ellipsis(model.name, name, 62.0F), sx + 34.0F, sy + 34.0F, selected ? TEXT : SOFT);
            MenuKit.centered(matrix, meta, model.isImported() ? MenuKit.tr("файл", "file") : model.isVoxel() ? String.valueOf(model.voxels.length / 4) : "", sx + 34.0F, sy + 43.0F, MUTED);
            Cosmetics cosmetics = Cosmetics.getInstance();
            if (cosmetics != null && isWorn(cosmetics, model.type, UserCosmeticRepository.PREFIX + model.name)) {
                MenuKit.icon(matrix, "\uE01E", sx + 60.0F, sy + 8.0F, 8.0F, AMBER);
            }
            hits.add(new Hit(sx, sy, 68.0F, 49.0F, Kind.BUTTON, () -> openModel(model), null));
        }
        float nx = x + 602.0F;
        float sy = y + 16.0F;
        rect(matrix, nx, sy, 51.0F, 49.0F, 7.0F, ColorUtil.multAlpha(accent, templatesOpen ? 0.26F : 0.14F));
        rect(matrix, nx + 25.0F - 5.5F, sy + 16.0F - 0.5F, 11.0F, 1.0F, 0.0F, accent);
        rect(matrix, nx + 25.0F - 0.5F, sy + 16.0F - 5.5F, 1.0F, 11.0F, 0.0F, accent);
        MenuKit.centered(matrix, name, MenuKit.tr("Новая", "New"), nx + 25.5F, sy + 34.0F, TEXT);
        MenuKit.centered(matrix, meta, MenuKit.tr("5 заготовок", "5 presets"), nx + 25.5F, sy + 43.0F, MUTED);
        hits.add(new Hit(nx, sy, 51.0F, 49.0F, Kind.BUTTON, () -> templatesOpen = !templatesOpen, null));
        float fx = x + 657.0F;
        rect(matrix, fx, sy, 54.0F, 49.0F, 7.0F, picking ? ColorUtil.multAlpha(accent, 0.14F) : 0x6503050A);
        outline(matrix, fx, sy, 54.0F, 49.0F, 7.0F, 0.6F, picking ? ColorUtil.multAlpha(accent, 0.6F) : ISLAND_LINE);
        MenuKit.icon(matrix, "\uE0AA", fx + 27.0F, sy + 16.0F, 12.0F, picking ? accent : SOFT);
        MenuKit.centered(matrix, name, picking ? MenuKit.tr("Выбор…", "Picking…") : MenuKit.tr("Из файла", "From file"), fx + 27.0F, sy + 34.0F, picking ? TEXT : SOFT);
        MenuKit.centered(matrix, meta, ".bbmodel .json", fx + 27.0F, sy + 43.0F, MUTED);
        hits.add(new Hit(fx, sy, 54.0F, 49.0F, Kind.BUTTON, this::chooseFile, null));
    }

    private void drawTemplates(MatrixStack matrix, int accent, float mx, float my) {
        float w = 150.0F;
        float h = VoxelTemplates.NAMES.length * 31.0F + 8.0F;
        float x = left + 563.0F;
        float y = top + 420.0F - h - 4.0F;
        rect(matrix, x, y, w, h, 10.0F, 0xF50A0C12);
        outline(matrix, x, y, w, h, 10.0F, 0.6F, 0x1AFFFFFF);
        String[] icons = {"\uE0C1", "\uE096", "\uE052", "\uE059", "\uE0BC"};
        String[] hints = {
                MenuKit.tr("Включает режим «По слою»", "Enables \"By layer\" mode"),
                MenuKit.tr("Вкладка Меч", "Sword tab"),
                MenuKit.tr("Вкладка Меч", "Sword tab"),
                MenuKit.tr("Вкладка Булава", "Mace tab"),
                MenuKit.tr("Вкладка Тотем", "Totem tab")
        };
        for (int i = 0; i < VoxelTemplates.NAMES.length; i++) {
            int template = i;
            float ry = y + 4.0F + i * 31.0F;
            WheelKit.hoverFill(matrix, x + 4.0F, ry, w - 8.0F, 29.0F, 6.0F, WheelKit.hover("template" + i, inside(mx, my, x + 4.0F, ry, w - 8.0F, 29.0F)));
            rect(matrix, x + 8.0F, ry + 4.5F, 20.0F, 20.0F, 5.0F, 0x6503050A);
            MenuKit.icon(matrix, icons[i], x + 18.0F, ry + 14.5F, 10.0F, TEXT);
            WheelKit.top(Fonts.getSize(16, Fonts.Type.INTER_SEMI), 15, matrix, VoxelTemplates.NAMES[i], x + 33.0F, ry + 5.0F, TEXT);
            WheelKit.top(Fonts.getSize(13, Fonts.Type.INTER_SEMI), 12, matrix, hints[i], x + 33.0F, ry + 16.0F, MUTED);
            hits.add(new Hit(x + 4.0F, ry, w - 8.0F, 29.0F, Kind.BUTTON, () -> {
                templatesOpen = false;
                createModel(template);
            }, null));
        }
    }

    private void drawThumb(DrawContext context, UserCosmetic model, float cx, float y, float size) {
        if (model.voxels == null || model.voxels.length == 0) return;
        String key = model.name + "|" + java.util.Arrays.hashCode(model.voxels);
        float[] data = thumbCache.computeIfAbsent(key, ignored -> buildThumb(model.voxels));
        int runs = data.length / 5;
        if (runs == 0) return;
        float[] points = new float[runs * 8];
        int[] colors = new int[runs];
        for (int i = 0; i < runs; i++) {
            int o = i * 5;
            float x0 = cx + (data[o] - 0.5F) * size;
            float y0 = y + data[o + 1] * size;
            float x1 = cx + (data[o + 2] - 0.5F) * size;
            float y1 = y + data[o + 3] * size;
            int q = i * 8;
            points[q] = x0;
            points[q + 1] = y0;
            points[q + 2] = x0;
            points[q + 3] = y1;
            points[q + 4] = x1;
            points[q + 5] = y1;
            points[q + 6] = x1;
            points[q + 7] = y0;
            colors[i] = Float.floatToRawIntBits(data[o + 4]);
        }
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        ScreenRect area = new ScreenRect((int) Math.floor(cx - size), (int) Math.floor(y), (int) Math.ceil(size * 2.0F), (int) Math.ceil(size + 2.0F)).transformEachVertex(matrix);
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new MeshElement(matrix, points, colors, runs, area, area));
    }

    private static float[] buildThumb(int[] voxels) {
        int[] cells = VoxelMesh.toGrid(voxels);
        int minX = VoxelMesh.SIZE_X, minY = VoxelMesh.SIZE_Y, maxX = 0, maxY = 0;
        int[][] front = new int[VoxelMesh.SIZE_Y][VoxelMesh.SIZE_X];
        for (int y = 0; y < VoxelMesh.SIZE_Y; y++) {
            for (int x = 0; x < VoxelMesh.SIZE_X; x++) {
                for (int z = VoxelMesh.SIZE_Z - 1; z >= 0; z--) {
                    int value = cells[VoxelMesh.index(x, y, z)];
                    if (value == 0) continue;
                    front[y][x] = value | 0xFF000000;
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x + 1);
                    maxY = Math.max(maxY, y + 1);
                    break;
                }
            }
        }
        if (maxX <= minX) return new float[0];
        float span = Math.max(maxX - minX, maxY - minY);
        float ox = (span - (maxX - minX)) / 2.0F;
        float oy = (span - (maxY - minY)) / 2.0F;
        List<Float> out = new ArrayList<>();
        for (int y = minY; y < maxY; y++) {
            int x = minX;
            while (x < maxX) {
                int value = front[y][x];
                int end = x + 1;
                while (end < maxX && front[y][end] == value) end++;
                if (value != 0) {
                    out.add((ox + x - minX) / span);
                    out.add((oy + maxY - 1 - y) / span);
                    out.add((ox + end - minX) / span);
                    out.add((oy + maxY - y) / span);
                    out.add(Float.intBitsToFloat(value));
                }
                x = end;
            }
        }
        float[] result = new float[out.size()];
        for (int i = 0; i < result.length; i++) result[i] = out.get(i);
        return result;
    }

    private void control(MatrixStack matrix, String title, String glyph, float x, float y, float w, float h, char kind, float round, Runnable action, float mx, float my) {
        boolean hovered = inside(mx, my, x, y, w, h);
        int accent = ru.recoin.implement.screens.menu.MenuStyle.accent();
        int textColor = kind == 'p' || kind == 'a' || kind == 'w' ? 0xFFFFFFFF : kind == 'd' ? ERROR : kind == 'g' ? SOFT : TEXT;
        switch (kind) {
            case 'p' -> rect(matrix, x, y, w, h, round, ColorUtil.multAlpha(accent, hovered ? 1.0F : 0.82F));
            case 'a' -> rect(matrix, x, y, w, h, round, ColorUtil.multAlpha(ERROR, 0.72F));
            case 'd' -> rect(matrix, x, y, w, h, round, ColorUtil.multAlpha(ERROR, hovered ? 0.26F : 0.14F));
            case 'l' -> {
                rect(matrix, x, y, w, h, round, ColorUtil.multAlpha(accent, 0.16F));
                outline(matrix, x, y, w, h, round, 0.7F, ColorUtil.multAlpha(accent, 0.8F));
            }
            case 's' -> {
                rect(matrix, x, y, w, h, round, 0x6503050A);
                WheelKit.hoverFill(matrix, x, y, w, h, round, WheelKit.hover(title + x, hovered));
                outline(matrix, x, y, w, h, round, 0.6F, 0x12FFFFFF);
            }
            case 'w' -> {
            }
            default -> {
                WheelKit.hoverFill(matrix, x, y, w, h, round, WheelKit.hover(title + x, hovered));
            }
        }
        int size = h >= 27.0F ? 17 : title.equals("Esc") ? 12 : title.length() == 1 ? 18 : w == 68.0F || title.equals(MenuKit.tr("Сохранить", "Save")) || title.equals(MenuKit.tr("Удалить", "Delete")) || title.equals(MenuKit.tr("Точно?", "Sure?")) ? 15 : 14;
        if (title.equals("Esc")) textColor = MUTED;
        FontRenderer font = Fonts.getSize(Math.round(size * 1.087F), Fonts.Type.INTER_SEMI);
        float tw = font.getStringWidth(title);
        float iconBox = h >= 27.0F ? 9.0F : 8.0F;
        float iconW = glyph == null ? 0.0F : iconBox + 4.0F;
        float start = x + (w - tw - iconW) / 2.0F;
        if (glyph != null) MenuKit.icon(matrix, glyph, start + iconBox / 2.0F, y + h / 2.0F, iconBox, kind == 'g' && title.equals("Esc") ? MUTED : glyph.equals("\uE05C") ? TEXT : textColor);
        MenuKit.leftCentered(matrix, font, title, start + iconW, y + h / 2.0F, textColor);
        hits.add(new Hit(x, y, w, h, Kind.BUTTON, action, null));
    }

    private void buildScene(int accent) {
        drawFloor();
        if (geometryDirty) rebuildFaces();
        int axis = layerAxis();
        int visible = 0;
        ensureFaceBuffers();
        for (int face = 0; face < faceCount; face++) {
            int offset = face * 4;
            int x = faceData[offset];
            int y = faceData[offset + 1];
            int z = faceData[offset + 2];
            int dir = faceData[offset + 3] & 7;
            int voxelColor = faceData[offset + 3] >>> 8 | 0xFF000000;
            int[] normal = VoxelMesh.DIRECTIONS[dir];
            float cx = x + 0.5F + normal[0] * 0.5F;
            float cy = y + 0.5F + normal[1] * 0.5F;
            float cz = z + 0.5F + normal[2] * 0.5F;
            if ((cx - camX) * normal[0] + (cy - camY) * normal[1] + (cz - camZ) * normal[2] >= 0.0F) continue;
            boolean ok = true;
            int[][] faceCorners = VoxelMesh.FACE_CORNERS[dir];
            for (int corner = 0; corner < 4 && ok; corner++) {
                ok = project(x + faceCorners[corner][0], y + faceCorners[corner][1], z + faceCorners[corner][2], point);
                facePoints[visible * 8 + corner * 2] = point[0];
                facePoints[visible * 8 + corner * 2 + 1] = point[1];
            }
            if (!ok) continue;
            float light = 0.58F + 0.42F * Math.max(0.0F, normal[0] * 0.38F + normal[1] * 0.82F + normal[2] * 0.43F);
            if (normal[1] < 0) light = 0.46F;
            int shaded = shade(voxelColor, light);
            if (layerMode && ghosted(x, y, z, axis)) shaded = (shaded & 0x00FFFFFF) | 0x38000000;
            faceColors[visible] = shaded;
            float depth = (cx - camX) * forwardX + (cy - camY) * forwardY + (cz - camZ) * forwardZ;
            sortKeys[visible] = ((long) Float.floatToIntBits(Math.max(0.0F, depth)) << 32) | visible;
            visible++;
        }
        Arrays.sort(sortKeys, 0, visible);
        for (int i = visible - 1; i >= 0; i--) {
            int index = (int) sortKeys[i];
            System.arraycopy(facePoints, index * 8, corners, 0, 8);
            addQuad(corners, faceColors[index]);
        }
        if (layerMode) drawLayerPlane(accent);
        drawGripMarker();
        if (hover != null) drawHover(accent);
    }

    private boolean ghosted(int x, int y, int z, int axis) {
        int value = axis == 0 ? x : axis == 1 ? y : z;
        float cameraSide = axis == 0 ? camX : axis == 1 ? camY : camZ;
        return cameraSide > layer[axis] + 0.5F ? value > layer[axis] : value < layer[axis];
    }

    private void drawFloor() {
        int sizeX = VoxelMesh.SIZE_X;
        int sizeZ = VoxelMesh.SIZE_Z;
        for (int x = 0; x <= sizeX; x++) {
            line3D(x, 0.0F, 0.0F, x, 0.0F, sizeZ, x % 8 == 0 ? 0.9F : 0.5F, x % 8 == 0 ? 0x40FFFFFF : 0x18FFFFFF);
        }
        for (int z = 0; z <= sizeZ; z++) {
            line3D(0.0F, 0.0F, z, sizeX, 0.0F, z, z % 8 == 0 ? 0.9F : 0.5F, z % 8 == 0 ? 0x40FFFFFF : 0x18FFFFFF);
        }
        wireBox(0.0F, 0.0F, 0.0F, sizeX, VoxelMesh.SIZE_Y, sizeZ, 0.7F, 0x14FFFFFF);
        line3D(0.0F, 0.02F, 0.0F, 6.0F, 0.02F, 0.0F, 1.6F, 0xC0FF6B6B);
        line3D(0.0F, 0.0F, 0.0F, 0.0F, 6.0F, 0.0F, 1.6F, 0xC07CFF8A);
        line3D(0.0F, 0.02F, 0.0F, 0.0F, 0.02F, 6.0F, 1.6F, 0xC06BA8FF);
    }

    private void drawLayerPlane(int accent) {
        int axis = layerAxis();
        float value = layer[axis] + 0.5F;
        float[] size = {VoxelMesh.SIZE_X, VoxelMesh.SIZE_Y, VoxelMesh.SIZE_Z};
        int a = axis == 0 ? 2 : 0;
        int b = axis == 1 ? 2 : 1;
        float[] p = new float[3];
        boolean ok = true;
        float[][] square = {{0, 0}, {size[a], 0}, {size[a], size[b]}, {0, size[b]}};
        for (int corner = 0; corner < 4 && ok; corner++) {
            p[axis] = value;
            p[a] = square[corner][0];
            p[b] = square[corner][1];
            ok = project(p[0], p[1], p[2], point);
            corners[corner * 2] = point[0];
            corners[corner * 2 + 1] = point[1];
        }
        if (ok) addQuad(corners, (accent & 0x00FFFFFF) | 0x1A000000);
        int lineColor = (accent & 0x00FFFFFF) | 0x30000000;
        for (int i = 0; i <= (int) size[a]; i += 4) planeLine(axis, value, a, b, i, 0.0F, i, size[b], lineColor);
        for (int i = 0; i <= (int) size[b]; i += 4) planeLine(axis, value, a, b, 0.0F, i, size[a], i, lineColor);
    }

    private void planeLine(int axis, float value, int a, int b, float a1, float b1, float a2, float b2, int lineColor) {
        float[] start = new float[3];
        float[] end = new float[3];
        start[axis] = value;
        end[axis] = value;
        start[a] = a1;
        start[b] = b1;
        end[a] = a2;
        end[b] = b2;
        line3D(start[0], start[1], start[2], end[0], end[1], end[2], 0.6F, lineColor);
    }

    private void drawGripMarker() {
        int[] grip = currentGrip();
        float pulse = 0.6F + 0.4F * (float) Math.sin(System.currentTimeMillis() / 240.0D);
        int markerColor = (GRIP_COLOR & 0x00FFFFFF) | ((int) (pulse * 255.0F) << 24);
        wireBox(grip[0] - 0.05F, grip[1] - 0.05F, grip[2] - 0.05F, grip[0] + 1.05F, grip[1] + 1.05F, grip[2] + 1.05F,
                tool == Tool.GRIP ? 1.6F : 1.0F, markerColor);
    }

    private void drawHover(int accent) {
        int boxColor = switch (tool) {
            case ERASER -> 0xF0FF5A5A;
            case GRIP -> GRIP_COLOR;
            case PICKER -> 0xF0FFFFFF;
            default -> 0xF0FFFFFF;
        };
        for (int[] cell : affectedCells(hover)) {
            wireBox(cell[0], cell[1], cell[2], cell[0] + 1.0F, cell[1] + 1.0F, cell[2] + 1.0F, 1.4F, boxColor);
            if (tool == Tool.BRUSH && grid[VoxelMesh.index(cell[0], cell[1], cell[2])] == 0) {
                ghostCube(cell, (color & 0x00FFFFFF) | 0x70000000);
            }
        }
    }

    private void ghostCube(int[] cell, int ghostColor) {
        for (int dir = 0; dir < 6; dir++) {
            int[] normal = VoxelMesh.DIRECTIONS[dir];
            float cx = cell[0] + 0.5F + normal[0] * 0.5F;
            float cy = cell[1] + 0.5F + normal[1] * 0.5F;
            float cz = cell[2] + 0.5F + normal[2] * 0.5F;
            if ((cx - camX) * normal[0] + (cy - camY) * normal[1] + (cz - camZ) * normal[2] >= 0.0F) continue;
            boolean ok = true;
            for (int corner = 0; corner < 4 && ok; corner++) {
                int[] c = VoxelMesh.FACE_CORNERS[dir][corner];
                ok = project(cell[0] + c[0], cell[1] + c[1], cell[2] + c[2], point);
                corners[corner * 2] = point[0];
                corners[corner * 2 + 1] = point[1];
            }
            if (ok) addQuad(corners, ghostColor);
        }
    }

    private void rebuildFaces() {
        faceCount = 0;
        voxelCount = 0;
        for (int y = 0; y < VoxelMesh.SIZE_Y; y++) {
            for (int z = 0; z < VoxelMesh.SIZE_Z; z++) {
                for (int x = 0; x < VoxelMesh.SIZE_X; x++) {
                    int value = grid[VoxelMesh.index(x, y, z)];
                    if (value == 0) continue;
                    voxelCount++;
                    for (int dir = 0; dir < 6; dir++) {
                        int nx = x + VoxelMesh.DIRECTIONS[dir][0];
                        int ny = y + VoxelMesh.DIRECTIONS[dir][1];
                        int nz = z + VoxelMesh.DIRECTIONS[dir][2];
                        if (VoxelMesh.inside(nx, ny, nz) && grid[VoxelMesh.index(nx, ny, nz)] != 0) continue;
                        if ((faceCount + 1) * 4 > faceData.length) faceData = Arrays.copyOf(faceData, faceData.length * 2);
                        int offset = faceCount * 4;
                        faceData[offset] = x;
                        faceData[offset + 1] = y;
                        faceData[offset + 2] = z;
                        faceData[offset + 3] = dir | (value & 0xFFFFFF) << 8;
                        faceCount++;
                    }
                }
            }
        }
        geometryDirty = false;
    }

    private void ensureFaceBuffers() {
        if (sortKeys.length < faceCount) {
            int size = Math.max(faceCount, sortKeys.length * 2);
            sortKeys = new long[size];
            facePoints = new float[size * 8];
            faceColors = new int[size];
        }
    }

    private void updateCamera() {
        float yawRad = (float) Math.toRadians(yaw);
        float pitchRad = (float) Math.toRadians(pitch);
        float cosPitch = (float) Math.cos(pitchRad);
        camX = targetX + distance * cosPitch * (float) Math.sin(yawRad);
        camY = targetY + distance * (float) Math.sin(pitchRad);
        camZ = targetZ + distance * cosPitch * (float) Math.cos(yawRad);
        forwardX = targetX - camX;
        forwardY = targetY - camY;
        forwardZ = targetZ - camZ;
        float length = (float) Math.sqrt(forwardX * forwardX + forwardY * forwardY + forwardZ * forwardZ);
        forwardX /= length;
        forwardY /= length;
        forwardZ /= length;
        rightX = -forwardZ;
        rightY = 0.0F;
        rightZ = forwardX;
        float rightLength = (float) Math.sqrt(rightX * rightX + rightZ * rightZ);
        if (rightLength < 1.0E-4F) {
            rightX = (float) Math.cos(yawRad);
            rightZ = -(float) Math.sin(yawRad);
            rightLength = 1.0F;
        }
        rightX /= rightLength;
        rightZ /= rightLength;
        upX = rightY * forwardZ - rightZ * forwardY;
        upY = rightZ * forwardX - rightX * forwardZ;
        upZ = rightX * forwardY - rightY * forwardX;
        focal = vpH * 1.6F;
        centerX = left + 400.0F;
        centerY = vpY + 200.0F;
    }

    private boolean project(float x, float y, float z, float[] out) {
        float dx = x - camX;
        float dy = y - camY;
        float dz = z - camZ;
        float depth = dx * forwardX + dy * forwardY + dz * forwardZ;
        if (depth < 0.5F) return false;
        out[0] = centerX + (dx * rightX + dy * rightY + dz * rightZ) * focal / depth;
        out[1] = centerY - (dx * upX + dy * upY + dz * upZ) * focal / depth;
        return true;
    }

    private Target computeTarget(float mx, float my) {
        if (working == null || working.isImported()) return null;
        float sx = (mx - centerX) / focal;
        float sy = -(my - centerY) / focal;
        float dx = forwardX + rightX * sx + upX * sy;
        float dy = forwardY + rightY * sx + upY * sy;
        float dz = forwardZ + rightZ * sx + upZ * sy;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= length;
        dy /= length;
        dz /= length;
        if (stroking) return planeTarget(dx, dy, dz, strokeAxis, strokeCoord);
        if (layerMode && tool != Tool.PICKER && tool != Tool.GRIP) {
            int axis = layerAxis();
            return planeTarget(dx, dy, dz, axis, layer[axis]);
        }
        int[] hit = raycast(dx, dy, dz);
        if (hit != null) {
            if (tool == Tool.BRUSH) {
                int px = hit[0] + hit[3];
                int py = hit[1] + hit[4];
                int pz = hit[2] + hit[5];
                if (!VoxelMesh.inside(px, py, pz)) return null;
                return new Target(px, py, pz, normalAxis(hit), hit[3] + hit[4] + hit[5] > 0 ? 1 : -1);
            }
            return new Target(hit[0], hit[1], hit[2], normalAxis(hit), 0);
        }
        if (tool == Tool.BRUSH && dy < -1.0E-4F) {
            float t = -camY / dy;
            int cx = (int) Math.floor(camX + dx * t);
            int cz = (int) Math.floor(camZ + dz * t);
            if (VoxelMesh.inside(cx, 0, cz)) return new Target(cx, 0, cz, 1, 1);
        }
        return null;
    }

    private Target planeTarget(float dx, float dy, float dz, int axis, int coord) {
        float origin = axis == 0 ? camX : axis == 1 ? camY : camZ;
        float direction = axis == 0 ? dx : axis == 1 ? dy : dz;
        if (Math.abs(direction) < 1.0E-5F) return null;
        float t = (coord + 0.5F - origin) / direction;
        if (t <= 0.0F) return null;
        int x = (int) Math.floor(camX + dx * t);
        int y = (int) Math.floor(camY + dy * t);
        int z = (int) Math.floor(camZ + dz * t);
        if (axis == 0) x = coord;
        else if (axis == 1) y = coord;
        else z = coord;
        return VoxelMesh.inside(x, y, z) ? new Target(x, y, z, axis, 0) : null;
    }

    private int[] raycast(float dx, float dy, float dz) {
        float tMin = 0.0F;
        float tMax = Float.MAX_VALUE;
        float[] origin = {camX, camY, camZ};
        float[] direction = {dx, dy, dz};
        float[] size = {VoxelMesh.SIZE_X, VoxelMesh.SIZE_Y, VoxelMesh.SIZE_Z};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(direction[i]) < 1.0E-7F) {
                if (origin[i] < 0.0F || origin[i] > size[i]) return null;
                continue;
            }
            float t1 = (0.0F - origin[i]) / direction[i];
            float t2 = (size[i] - origin[i]) / direction[i];
            tMin = Math.max(tMin, Math.min(t1, t2));
            tMax = Math.min(tMax, Math.max(t1, t2));
        }
        if (tMin > tMax) return null;
        float t = tMin + 1.0E-4F;
        int x = MathHelper.clamp((int) Math.floor(origin[0] + dx * t), 0, VoxelMesh.SIZE_X - 1);
        int y = MathHelper.clamp((int) Math.floor(origin[1] + dy * t), 0, VoxelMesh.SIZE_Y - 1);
        int z = MathHelper.clamp((int) Math.floor(origin[2] + dz * t), 0, VoxelMesh.SIZE_Z - 1);
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        float deltaX = Math.abs(dx) < 1.0E-7F ? Float.MAX_VALUE : Math.abs(1.0F / dx);
        float deltaY = Math.abs(dy) < 1.0E-7F ? Float.MAX_VALUE : Math.abs(1.0F / dy);
        float deltaZ = Math.abs(dz) < 1.0E-7F ? Float.MAX_VALUE : Math.abs(1.0F / dz);
        float maxX = Math.abs(dx) < 1.0E-7F ? Float.MAX_VALUE : ((dx > 0 ? x + 1 : x) - origin[0]) / dx;
        float maxY = Math.abs(dy) < 1.0E-7F ? Float.MAX_VALUE : ((dy > 0 ? y + 1 : y) - origin[1]) / dy;
        float maxZ = Math.abs(dz) < 1.0E-7F ? Float.MAX_VALUE : ((dz > 0 ? z + 1 : z) - origin[2]) / dz;
        int normalX = 0;
        int normalY = 0;
        int normalZ = 0;
        float entry = tMin;
        float[] entryCandidates = new float[3];
        for (int i = 0; i < 3; i++) {
            if (Math.abs(direction[i]) < 1.0E-7F) {
                entryCandidates[i] = -Float.MAX_VALUE;
                continue;
            }
            float t1 = (0.0F - origin[i]) / direction[i];
            float t2 = (size[i] - origin[i]) / direction[i];
            entryCandidates[i] = Math.min(t1, t2);
        }
        if (entry > 0.0F) {
            if (entryCandidates[0] >= entryCandidates[1] && entryCandidates[0] >= entryCandidates[2]) normalX = -stepX;
            else if (entryCandidates[1] >= entryCandidates[2]) normalY = -stepY;
            else normalZ = -stepZ;
        }
        for (int i = 0; i < VoxelMesh.SIZE_X + VoxelMesh.SIZE_Y + VoxelMesh.SIZE_Z + 4; i++) {
            if (!VoxelMesh.inside(x, y, z)) return null;
            if (grid[VoxelMesh.index(x, y, z)] != 0) return new int[]{x, y, z, normalX, normalY, normalZ};
            if (maxX < maxY && maxX < maxZ) {
                x += stepX;
                maxX += deltaX;
                normalX = -stepX;
                normalY = 0;
                normalZ = 0;
            } else if (maxY < maxZ) {
                y += stepY;
                maxY += deltaY;
                normalX = 0;
                normalY = -stepY;
                normalZ = 0;
            } else {
                z += stepZ;
                maxZ += deltaZ;
                normalX = 0;
                normalY = 0;
                normalZ = -stepZ;
            }
        }
        return null;
    }

    private static int normalAxis(int[] hit) {
        return hit[3] != 0 ? 0 : hit[4] != 0 ? 1 : 2;
    }

    private int layerAxis() {
        float ax = Math.abs(forwardX);
        float ay = Math.abs(forwardY);
        float az = Math.abs(forwardZ);
        if (distance == 0.0F) return 2;
        return ax > ay && ax > az ? 0 : ay > az ? 1 : 2;
    }

    private List<int[]> affectedCells(Target target) {
        List<int[]> cells = new ArrayList<>();
        if (target == null) return cells;
        int size = tool == Tool.BRUSH || tool == Tool.ERASER || tool == Tool.PAINT ? brushSize : 1;
        int axis = target.axis();
        int a = axis == 0 ? 1 : 0;
        int b = axis == 2 ? 1 : 2;
        int start = -(size - 1) / 2;
        for (int i = start; i < start + size; i++) {
            for (int j = start; j < start + size; j++) {
                int[] cell = {target.x(), target.y(), target.z()};
                cell[a] += i;
                cell[b] += j;
                addCell(cells, cell);
                if (mirror && tool != Tool.PICKER && tool != Tool.GRIP) {
                    addCell(cells, new int[]{VoxelMesh.SIZE_X - 1 - cell[0], cell[1], cell[2]});
                }
            }
        }
        return cells;
    }

    private static void addCell(List<int[]> cells, int[] cell) {
        if (!VoxelMesh.inside(cell[0], cell[1], cell[2])) return;
        for (int[] existing : cells) {
            if (existing[0] == cell[0] && existing[1] == cell[1] && existing[2] == cell[2]) return;
        }
        cells.add(cell);
    }

    private void applyTool(Target target) {
        if (target == null) return;
        boolean changed = false;
        for (int[] cell : affectedCells(target)) {
            int index = VoxelMesh.index(cell[0], cell[1], cell[2]);
            if (stroking && !strokeCells.add(index)) continue;
            switch (tool) {
                case BRUSH -> {
                    if (grid[index] == 0 && voxelCount < VoxelMesh.MAX_VOXELS) {
                        grid[index] = color | 0xFF000000;
                        voxelCount++;
                        changed = true;
                    } else if (grid[index] == 0) {
                        setStatus(MenuKit.tr("Лимит вокселей", "Voxel limit reached"), true);
                    }
                }
                case ERASER -> {
                    if (grid[index] != 0) {
                        grid[index] = 0;
                        voxelCount--;
                        changed = true;
                    }
                }
                case PAINT -> {
                    if (grid[index] != 0 && grid[index] != (color | 0xFF000000)) {
                        grid[index] = color | 0xFF000000;
                        changed = true;
                    }
                }
                case PICKER -> {
                    if (grid[index] != 0) setColor(grid[index]);
                }
                case GRIP -> {
                    working.grip = new int[]{cell[0], cell[1], cell[2]};
                    dirty = true;
                    setStatus(MenuKit.tr("Хват установлен", "Grip set"), false);
                }
            }
        }
        if (changed) {
            geometryDirty = true;
            dirty = true;
        }
    }

    private int[] currentGrip() {
        if (working.grip != null) return working.grip;
        return VoxelMesh.autoGrip(grid, working.type.isWeapon());
    }

    private void line3D(float x1, float y1, float z1, float x2, float y2, float z2, float thickness, int lineColor) {
        if (!project(x1, y1, z1, point)) return;
        float ax = point[0];
        float ay = point[1];
        if (!project(x2, y2, z2, point)) return;
        addLine(ax, ay, point[0], point[1], thickness, lineColor);
    }

    private void wireBox(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, float thickness, int lineColor) {
        line3D(minX, minY, minZ, maxX, minY, minZ, thickness, lineColor);
        line3D(minX, maxY, minZ, maxX, maxY, minZ, thickness, lineColor);
        line3D(minX, minY, maxZ, maxX, minY, maxZ, thickness, lineColor);
        line3D(minX, maxY, maxZ, maxX, maxY, maxZ, thickness, lineColor);
        line3D(minX, minY, minZ, minX, maxY, minZ, thickness, lineColor);
        line3D(maxX, minY, minZ, maxX, maxY, minZ, thickness, lineColor);
        line3D(minX, minY, maxZ, minX, maxY, maxZ, thickness, lineColor);
        line3D(maxX, minY, maxZ, maxX, maxY, maxZ, thickness, lineColor);
        line3D(minX, minY, minZ, minX, minY, maxZ, thickness, lineColor);
        line3D(maxX, minY, minZ, maxX, minY, maxZ, thickness, lineColor);
        line3D(minX, maxY, minZ, minX, maxY, maxZ, thickness, lineColor);
        line3D(maxX, maxY, minZ, maxX, maxY, maxZ, thickness, lineColor);
    }

    private void addQuad(float[] points, int quadColor) {
        ensureCapacity();
        System.arraycopy(points, 0, quadPoints, quadCount * 8, 8);
        quadColors[quadCount++] = quadColor;
    }

    private void addLine(float ax, float ay, float bx, float by, float thickness, int lineColor) {
        float dx = bx - ax;
        float dy = by - ay;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 0.01F) return;
        float nx = -dy / length * thickness * 0.5F;
        float ny = dx / length * thickness * 0.5F;
        ensureCapacity();
        int offset = quadCount * 8;
        quadPoints[offset] = ax + nx;
        quadPoints[offset + 1] = ay + ny;
        quadPoints[offset + 2] = ax - nx;
        quadPoints[offset + 3] = ay - ny;
        quadPoints[offset + 4] = bx - nx;
        quadPoints[offset + 5] = by - ny;
        quadPoints[offset + 6] = bx + nx;
        quadPoints[offset + 7] = by + ny;
        quadColors[quadCount++] = lineColor;
    }

    private void ensureCapacity() {
        if (quadCount < quadColors.length) return;
        quadColors = Arrays.copyOf(quadColors, quadColors.length * 2);
        quadPoints = Arrays.copyOf(quadPoints, quadPoints.length * 2);
    }

    private void submitMesh(DrawContext context) {
        if (quadCount == 0) return;
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        ScreenRect area = new ScreenRect((int) Math.floor(vpX), (int) Math.floor(vpY),
                (int) Math.ceil(vpW), (int) Math.ceil(vpH)).transformEachVertex(matrix);
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new MeshElement(matrix,
                Arrays.copyOf(quadPoints, quadCount * 8), Arrays.copyOf(quadColors, quadCount), quadCount, area, area));
    }

    private void textField(MatrixStack matrix, float x, float y, float w, float h, int accent, float mx, float my) {
        rect(matrix, x, y, w, h, 6.0F, nameFocused ? 0xD1202430 : 0xD1161922);
        outline(matrix, x, y, w, h, 6.0F, nameFocused ? 0.8F : 0.6F, nameFocused ? ColorUtil.multAlpha(accent, 0.95F) : 0x14FFFFFF);
        FontRenderer font = Fonts.getSize(18, Fonts.Type.INTER_SEMI);
        FontRenderer small = Fonts.getSize(13, Fonts.Type.INTER_SEMI);
        boolean caret = nameFocused && (System.currentTimeMillis() / 500L) % 2L == 0L;
        String value = ellipsisStart(nameBuffer, font, w - 44.0F) + (caret ? "_" : "");
        MenuKit.leftCentered(matrix, font, value, x + 7.0F, y + h / 2.0F, TEXT);
        String count = nameBuffer.length() + " / 28";
        MenuKit.rightCentered(matrix, small, count, x + w - 7.0F, y + h / 2.0F, MUTED);
        hits.add(new Hit(x, y, w, h, Kind.TEXT, null, null));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closedAt != 0L) return true;
        float mx = virtualX(click.x());
        float my = virtualY(click.y());
        int button = click.buttonInfo().button();
        boolean wasFocused = nameFocused;
        nameFocused = false;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!hit.contains(mx, my)) continue;
            if (hit.kind() == Kind.TEXT) {
                nameFocused = button == 0;
                return true;
            }
            if (wasFocused) commitName();
            switch (hit.kind()) {
                case BUTTON -> {
                    if (button == 0 && hit.action() != null) hit.action().run();
                }
                case SLIDER -> {
                    if (button == 0) {
                        drag = Drag.SLIDER;
                        dragSlider = hit.slider();
                        dragSliderX = hit.x();
                        dragSliderW = hit.w();
                        applySlider(mx);
                    }
                }
                case VIEWPORT -> {
                    if (!island(mx, my)) pressViewport(click, mx, my, button);
                }
                default -> {
                }
            }
            return true;
        }
        if (wasFocused) commitName();
        return super.mouseClicked(click, doubled);
    }

    private void pressViewport(Click click, float mx, float my, int button) {
        if (working == null || working.isImported()) return;
        pressX = click.x();
        pressY = click.y();
        pressMoved = false;
        if (button == 0) {
            Target target = computeTarget(mx, my);
            if (target == null) return;
            if (tool == Tool.PICKER || tool == Tool.GRIP) {
                applyTool(target);
                return;
            }
            pushUndo();
            stroking = true;
            strokeCells.clear();
            strokeAxis = target.axis();
            strokeCoord = strokeAxis == 0 ? target.x() : strokeAxis == 1 ? target.y() : target.z();
            drag = Drag.PAINT;
            applyTool(target);
        } else if (button == 1) {
            drag = hasShiftDown() ? Drag.PAN : Drag.ORBIT;
        } else if (button == 2) {
            Tool previous = tool;
            tool = Tool.PICKER;
            applyTool(computeTarget(mx, my));
            tool = previous;
        }
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        float mx = virtualX(click.x());
        float my = virtualY(click.y());
        if (Math.abs(click.x() - pressX) + Math.abs(click.y() - pressY) > 3.0) pressMoved = true;
        float factor = 1.0F / (scale * openScale());
        switch (drag) {
            case SLIDER -> applySlider(mx);
            case PAINT -> applyTool(computeTarget(mx, my));
            case ORBIT -> {
                if (pressMoved) {
                    yaw -= (float) deltaX * factor * 0.5F;
                    pitch = MathHelper.clamp(pitch + (float) deltaY * factor * 0.5F, -89.0F, 89.0F);
                }
            }
            case PAN -> {
                float amount = distance / focal;
                float moveX = (float) -deltaX * factor * amount;
                float moveY = (float) deltaY * factor * amount;
                targetX = MathHelper.clamp(targetX + rightX * moveX + upX * moveY, -16.0F, VoxelMesh.SIZE_X + 16.0F);
                targetY = MathHelper.clamp(targetY + rightY * moveX + upY * moveY, -16.0F, VoxelMesh.SIZE_Y + 16.0F);
                targetZ = MathHelper.clamp(targetZ + rightZ * moveX + upZ * moveY, -16.0F, VoxelMesh.SIZE_Z + 16.0F);
            }
            default -> {
                return super.mouseDragged(click, deltaX, deltaY);
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if ((drag == Drag.ORBIT || drag == Drag.PAN) && !pressMoved && click.buttonInfo().button() == 1) {
            float mx = virtualX(click.x());
            float my = virtualY(click.y());
            Tool previous = tool;
            tool = Tool.ERASER;
            Target target = computeTarget(mx, my);
            if (target != null) {
                pushUndo();
                applyTool(target);
            }
            tool = previous;
        }
        drag = Drag.NONE;
        dragSlider = null;
        stroking = false;
        strokeCells.clear();
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        float mx = virtualX(mouseX);
        float my = virtualY(mouseY);
        int direction = verticalAmount > 0 ? 1 : verticalAmount < 0 ? -1 : 0;
        if (direction == 0) return false;
        if (inside(mx, my, listRect[0], listRect[1], listRect[2], listRect[3])) {
            listScroll -= direction;
            return true;
        }
        if (inside(mx, my, vpX, vpY, vpW, vpH)) {
            if (layerMode && hasControlDown()) {
                moveLayer(direction);
                return true;
            }
            distance = MathHelper.clamp(distance * (direction > 0 ? 0.88F : 1.14F), 12.0F, 400.0F);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        boolean ctrl = (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
        if (nameFocused) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!nameBuffer.isEmpty()) nameBuffer = nameBuffer.substring(0, nameBuffer.offsetByCodePoints(nameBuffer.length(), -1));
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_TAB) {
                nameFocused = false;
                commitName();
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                nameFocused = false;
                nameBuffer = working == null ? "" : working.name;
                return true;
            }
            if (ctrl && key == GLFW.GLFW_KEY_V) {
                insertName(mc.keyboard.getClipboard());
                return true;
            }
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_S) {
            save();
            return true;
        }
        if (ctrl && (key == GLFW.GLFW_KEY_Y || (key == GLFW.GLFW_KEY_Z && shift))) {
            redo();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_Z) {
            undo();
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_B -> tool = Tool.BRUSH;
            case GLFW.GLFW_KEY_E -> tool = Tool.ERASER;
            case GLFW.GLFW_KEY_P -> tool = Tool.PAINT;
            case GLFW.GLFW_KEY_I -> tool = Tool.PICKER;
            case GLFW.GLFW_KEY_G -> tool = Tool.GRIP;
            case GLFW.GLFW_KEY_M -> mirror = !mirror;
            case GLFW.GLFW_KEY_L -> layerMode = !layerMode;
            case GLFW.GLFW_KEY_LEFT_BRACKET -> moveLayer(-1);
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> moveLayer(1);
            case GLFW.GLFW_KEY_1 -> brushSize = 1;
            case GLFW.GLFW_KEY_2 -> brushSize = 2;
            case GLFW.GLFW_KEY_3 -> brushSize = 3;
            default -> {
                return super.keyPressed(input);
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (nameFocused) {
            insertName(input.asString());
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public void onFilesDropped(List<Path> paths) {
        importFiles(paths);
    }

    @Override
    public void close() {
        if (closedAt != 0L) return;
        if (nameFocused) commitName();
        autosave();
        closedAt = System.currentTimeMillis();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void insertName(String value) {
        if (value == null) return;
        StringBuilder builder = new StringBuilder(nameBuffer);
        value.codePoints().forEach(codePoint -> {
            if (builder.length() >= 28) return;
            if (Character.isLetterOrDigit(codePoint) || " -_.,!()#'".indexOf(codePoint) >= 0) builder.appendCodePoint(codePoint);
        });
        nameBuffer = builder.toString();
    }

    private void commitName() {
        if (working == null) return;
        String value = nameBuffer.strip();
        if (value.isEmpty() || value.equals(working.name)) {
            nameBuffer = working.name;
            return;
        }
        working.name = value;
        save();
    }

    private void switchType(UserCosmeticType next) {
        if (next == type) return;
        autosave();
        type = next;
        listScroll = 0;
        List<UserCosmetic> models = models();
        open(models.isEmpty() ? null : models.getFirst());
    }

    private void openModel(UserCosmetic model) {
        if (originalName != null && model.name.equalsIgnoreCase(originalName)) return;
        autosave();
        open(repository.get(model.name));
    }

    private void open(UserCosmetic model) {
        working = model == null ? null : model.copy();
        originalName = model == null ? null : model.name;
        nameBuffer = model == null ? "" : model.name;
        if (working != null && !working.isImported() && !working.isVoxel()) working.voxels = new int[0];
        grid = working == null || working.isImported() ? new int[grid.length] : VoxelMesh.toGrid(working.voxels);
        geometryDirty = true;
        rebuildFaces();
        dirty = false;
        nameFocused = false;
        undo.clear();
        redo.clear();
        drag = Drag.NONE;
        stroking = false;
        deleteArmedAt = 0L;
        clearArmedAt = 0L;
        setView(35.0F, 24.0F);
        resetTarget();
    }

    private void createModel(int template) {
        autosave();
        UserCosmeticType modelType = VoxelTemplates.type(template, type);
        String base = template == 0 ? modelType.getTitle() : VoxelTemplates.NAMES[template];
        UserCosmetic model = new UserCosmetic(repository.uniqueName(base, null), modelType);
        model.voxels = VoxelTemplates.create(template);
        String saved = repository.save(model, null);
        refreshCosmetics();
        type = modelType;
        open(repository.get(saved));
        ensureVisible();
        if (template == 0) layerMode = true;
        setStatus(MenuKit.tr("Создано", "Created"), false);
    }

    private void clearModel() {
        if (working == null || working.isImported()) return;
        long now = System.currentTimeMillis();
        if (now - clearArmedAt > 2500L) {
            clearArmedAt = now;
            return;
        }
        clearArmedAt = 0L;
        pushUndo();
        Arrays.fill(grid, 0);
        geometryDirty = true;
        dirty = true;
        rebuildFaces();
    }

    private void deleteModel() {
        if (working == null) return;
        long now = System.currentTimeMillis();
        if (now - deleteArmedAt > 2500L) {
            deleteArmedAt = now;
            return;
        }
        deleteArmedAt = 0L;
        if (originalName != null) repository.remove(originalName);
        refreshCosmetics();
        dirty = false;
        List<UserCosmetic> models = models();
        open(models.isEmpty() ? null : models.getFirst());
        setStatus(MenuKit.tr("Удалено", "Deleted"), false);
    }

    private void save() {
        if (working == null) return;
        if (!working.isImported()) working.voxels = VoxelMesh.fromGrid(grid);
        if (working.name.isBlank()) working.name = type.getTitle();
        Cosmetics cosmetics = Cosmetics.getInstance();
        boolean worn = cosmetics != null && originalName != null && isWorn(cosmetics, working.type, UserCosmeticRepository.PREFIX + originalName);
        String saved = repository.save(working, originalName);
        working.name = saved;
        originalName = saved;
        nameBuffer = saved;
        dirty = false;
        refreshCosmetics();
        if (worn) cosmetics.applyUserModel(repository.get(saved));
        setStatus(MenuKit.tr("Сохранено", "Saved"), false);
    }

    private void autosave() {
        if (dirty && working != null) save();
    }

    private void apply() {
        if (working == null) return;
        if (!working.isImported() && voxelCount == 0) {
            setStatus(MenuKit.tr("Модель пустая", "Model is empty"), true);
            return;
        }
        save();
        Cosmetics cosmetics = Cosmetics.getInstance();
        if (cosmetics != null) cosmetics.applyUserModel(repository.get(originalName));
        setStatus(MenuKit.tr("Надето: ", "Equipped: ") + working.name, false);
    }

    private void changeScale(float delta) {
        if (working == null) return;
        working.scale = Math.round(MathHelper.clamp(working.scale + delta, 0.1F, 4.0F) * 10.0F) / 10.0F;
        save();
    }

    private void resetGrip() {
        if (working == null || working.grip == null) return;
        working.grip = null;
        dirty = true;
        setStatus(MenuKit.tr("Хват: авто", "Grip: auto"), false);
    }

    private void pushUndo() {
        undo.push(snapshot());
        while (undo.size() > UNDO_LIMIT) undo.removeLast();
        redo.clear();
    }

    private int[] snapshot() {
        int[] copy = Arrays.copyOf(grid, grid.length + 3);
        int[] grip = working.grip;
        copy[grid.length] = grip == null ? -1 : grip[0];
        copy[grid.length + 1] = grip == null ? -1 : grip[1];
        copy[grid.length + 2] = grip == null ? -1 : grip[2];
        return copy;
    }

    private void restore(int[] snapshot) {
        System.arraycopy(snapshot, 0, grid, 0, grid.length);
        int gx = snapshot[grid.length];
        working.grip = gx < 0 ? null : new int[]{gx, snapshot[grid.length + 1], snapshot[grid.length + 2]};
        geometryDirty = true;
        dirty = true;
        rebuildFaces();
    }

    private void undo() {
        if (working == null || working.isImported() || undo.isEmpty()) return;
        redo.push(snapshot());
        restore(undo.pop());
    }

    private void redo() {
        if (working == null || working.isImported() || redo.isEmpty()) return;
        undo.push(snapshot());
        restore(redo.pop());
    }

    private void moveLayer(int delta) {
        int axis = layerAxis();
        int max = (axis == 0 ? VoxelMesh.SIZE_X : axis == 1 ? VoxelMesh.SIZE_Y : VoxelMesh.SIZE_Z) - 1;
        layer[axis] = MathHelper.clamp(layer[axis] + delta, 0, max);
        layerMode = true;
    }

    private void setView(float viewYaw, float viewPitch) {
        yaw = viewYaw;
        pitch = viewPitch;
        distance = 120.0F;
    }

    private void resetTarget() {
        targetX = VoxelMesh.SIZE_X / 2.0F;
        targetY = 26.0F;
        targetZ = VoxelMesh.SIZE_Z / 2.0F;
        if (working == null || working.isImported() || voxelCount == 0) return;
        int minX = VoxelMesh.SIZE_X, minY = VoxelMesh.SIZE_Y, minZ = VoxelMesh.SIZE_Z, maxX = 0, maxY = 0, maxZ = 0;
        for (int y = 0; y < VoxelMesh.SIZE_Y; y++) {
            for (int z = 0; z < VoxelMesh.SIZE_Z; z++) {
                for (int x = 0; x < VoxelMesh.SIZE_X; x++) {
                    if (grid[VoxelMesh.index(x, y, z)] == 0) continue;
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    minZ = Math.min(minZ, z);
                    maxX = Math.max(maxX, x + 1);
                    maxY = Math.max(maxY, y + 1);
                    maxZ = Math.max(maxZ, z + 1);
                }
            }
        }
        targetX = (minX + maxX) / 2.0F;
        targetY = (minY + maxY) / 2.0F;
        targetZ = (minZ + maxZ) / 2.0F;
        distance = MathHelper.clamp(Math.max(maxY - minY, maxX - minX) * 1.9F + 30.0F, 40.0F, 200.0F);
    }

    private void setColor(int value) {
        color = value | 0xFF000000;
        float[] hsb = Color.RGBtoHSB(color >> 16 & 255, color >> 8 & 255, color & 255, null);
        hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
        if (tool == Tool.PICKER && drag == Drag.NONE) tool = Tool.BRUSH;
    }

    private void updateColorFromHsb() {
        color = Color.HSBtoRGB(hue, saturation, brightness) | 0xFF000000;
    }

    private void applySlider(float mx) {
        if (dragSlider == null || dragSliderW <= 0.0F) return;
        dragSlider.accept(MathHelper.clamp((mx - dragSliderX) / dragSliderW, 0.0F, 1.0F));
    }

    private void chooseFile() {
        if (picking) return;
        picking = true;
        Thread thread = new Thread(() -> {
            String result = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(2);
                filters.put(stack.UTF8("*.bbmodel"));
                filters.put(stack.UTF8("*.json"));
                filters.flip();
                result = TinyFileDialogs.tinyfd_openFileDialog(MenuKit.tr("Выбери модель Blockbench", "Choose a Blockbench model"), null, filters,
                        "Blockbench (*.bbmodel, *.json)", true);
            } catch (Throwable throwable) {
                LoggerUtil.error("Unable to open file dialog", throwable);
            } finally {
                picking = false;
            }
            if (result == null || result.isBlank()) return;
            List<Path> paths = Arrays.stream(result.split("\\|")).filter(path -> !path.isBlank()).map(Path::of).toList();
            mc.execute(() -> importFiles(paths));
        }, "Recoin cosmetic picker");
        thread.setDaemon(true);
        thread.start();
    }

    private void importFiles(List<Path> paths) {
        UserCosmetic last = null;
        String error = null;
        for (Path path : paths) {
            if (!ImportedModelLoader.isSupported(path)) {
                if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
                    error = path.getFileName() + MenuKit.tr(": нужен .bbmodel или .json", ": requires .bbmodel or .json");
                }
                continue;
            }
            try {
                last = repository.importModel(path, type);
            } catch (Exception exception) {
                error = path.getFileName() + ": " + (exception.getMessage() == null ? MenuKit.tr("ошибка", "error") : exception.getMessage());
                LoggerUtil.error("Unable to import cosmetic " + path, exception);
            }
        }
        if (last != null) {
            autosave();
            refreshCosmetics();
            open(last);
            ensureVisible();
        }
        if (error != null) setStatus(error, true);
        else if (last != null) setStatus(MenuKit.tr("Загружено: ", "Loaded: ") + last.name, false);
    }

    private void ensureVisible() {
        List<UserCosmetic> models = models();
        for (int i = 0; i < models.size(); i++) {
            if (models.get(i).name.equalsIgnoreCase(originalName)) {
                if (i < listScroll) listScroll = i;
                if (i >= listScroll + SHELF_SLOTS) listScroll = i - SHELF_SLOTS + 1;
                return;
            }
        }
    }

    private List<UserCosmetic> models() {
        List<UserCosmetic> result = new ArrayList<>();
        for (UserCosmetic model : repository.list(type)) {
            if (model.isImported() || model.isVoxel() || model.cubes.isEmpty()) result.add(model);
        }
        return result;
    }

    private static boolean isWorn(Cosmetics cosmetics, UserCosmeticType modelType, String value) {
        return switch (modelType) {
            case SWORD -> value.equals(cosmetics.getSwordModel().getSelected());
            case MACE -> value.equals(cosmetics.getMaceModel().getSelected());
            case TOTEM -> value.equals(cosmetics.getTotemModel().getSelected());
            case PLAYER -> value.equals(cosmetics.getCustomModel().getSelected());
        };
    }

    private void refreshCosmetics() {
        Cosmetics cosmetics = Cosmetics.getInstance();
        if (cosmetics != null) cosmetics.refreshUserModels();
    }

    private void setStatus(String value, boolean error) {
        status = value;
        statusError = error;
        statusAt = System.currentTimeMillis();
    }

    private boolean hasControlDown() {
        return InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_CONTROL);
    }

    private boolean hasShiftDown() {
        return InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    private float virtualWidth() {
        return width / scale;
    }

    private float virtualHeight() {
        return height / scale;
    }

    private float virtualX(double x) {
        float transform = scale * openScale();
        return (float) ((x - width / 2.0) / transform + virtualWidth() / 2.0);
    }

    private float virtualY(double y) {
        float transform = scale * openScale();
        return (float) ((y - height / 2.0) / transform + virtualHeight() / 2.0);
    }

    private float openScale() {
        return 1.0F;
    }

    private void drawPanel(MatrixStack matrix, float x, float y, float w, float h) {
        boolean oldHud = Render2DUtil.isHudDecorationActive();
        boolean oldGui = Render2DUtil.isGuiDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setGuiDecorationActive(true);
        try {
            blur.setLiveMode(true);
            blur.setColorlessMode(true);
            blur.setStyledBlurRadius(48.0F);
            blur.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(12.0F * scale).softness(5.0F).thickness(0.0F).quality(50)
                    .outlineColor(0x00000000).color(0xF0000000).build());
        } finally {
            blur.resetStyledBlurRadius();
            blur.setColorlessMode(false);
            blur.setLiveMode(false);
            Render2DUtil.setHudDecorationActive(oldHud);
            Render2DUtil.setGuiDecorationActive(oldGui);
        }
        rect(matrix, x, y, w, h, 12.0F, ru.recoin.implement.screens.menu.MenuStyle.surface());
        outline(matrix, x, y, w, h, 12.0F, 0.7F, ru.recoin.implement.screens.menu.MenuStyle.border());
    }

    private void rect(MatrixStack matrix, float x, float y, float w, float h, float round, int fill) {
        boolean queued = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setQueuedShapeActive(false);
        try {
            rectangle.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(round).softness(0.25F).quality(18).color(fill).build());
        } finally {
            Render2DUtil.setQueuedShapeActive(queued);
        }
    }

    private void outline(MatrixStack matrix, float x, float y, float w, float h, float round, float thickness, int outlineColor) {
        boolean queued = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setQueuedShapeActive(false);
        try {
            rectangle.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(round).softness(0.7F).thickness(thickness).quality(28)
                    .outlineColor(outlineColor).color(0x00000000).build());
        } finally {
            Render2DUtil.setQueuedShapeActive(queued);
        }
    }

    private static FontRenderer font(int size) {
        return Fonts.getMenuSize(size, Fonts.Type.INTER_SEMI);
    }

    private static float textY(float y, float h, int size) {
        return y + (h - size * 0.55F) / 2.0F;
    }

    private static int shade(int value, float light) {
        int red = Math.min(255, Math.round((value >> 16 & 255) * light));
        int green = Math.min(255, Math.round((value >> 8 & 255) * light));
        int blue = Math.min(255, Math.round((value & 255) * light));
        return (value & 0xFF000000) | red << 16 | green << 8 | blue;
    }

    private static String format(float value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    private static String ellipsis(String value, FontRenderer font, float maxWidth) {
        if (font.getStringWidth(value) <= maxWidth) return value;
        String result = value;
        while (result.length() > 1 && font.getStringWidth(result + "…") > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result + "…";
    }

    private static String ellipsisStart(String value, FontRenderer font, float maxWidth) {
        if (font.getStringWidth(value) <= maxWidth) return value;
        String result = value;
        while (result.length() > 1 && font.getStringWidth("…" + result) > maxWidth) {
            result = result.substring(1);
        }
        return "…" + result;
    }

    private static void setRect(float[] rect, float x, float y, float w, float h) {
        rect[0] = x;
        rect[1] = y;
        rect[2] = w;
        rect[3] = h;
    }

    private static boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx <= x + w && my <= y + h;
    }

    private enum Tool {
        BRUSH("Кисть", "Brush"),
        ERASER("Ластик", "Eraser"),
        PAINT("Краска", "Paint"),
        PICKER("Пипетка", "Picker"),
        GRIP("Хват", "Grip");

        private final String titleRu;
        private final String titleEn;

        Tool(String titleRu, String titleEn) {
            this.titleRu = titleRu;
            this.titleEn = titleEn;
        }

        String title() {
            return MenuKit.tr(titleRu, titleEn);
        }
    }

    private enum Kind {
        BUTTON, TEXT, SLIDER, VIEWPORT
    }

    private enum Drag {
        NONE, PAINT, ORBIT, PAN, SLIDER
    }

    private record Target(int x, int y, int z, int axis, int side) {
    }

    private record Hit(float x, float y, float w, float h, Kind kind, Runnable action, Consumer<Float> slider) {
        boolean contains(float px, float py) {
            return px >= x && py >= y && px <= x + w && py <= y + h;
        }
    }

    private record MeshElement(Matrix3x2f matrix, float[] points, int[] colors, int quads, ScreenRect bounds,
                               ScreenRect scissorArea) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            for (int quad = 0; quad < quads; quad++) {
                int quadColor = Render2DUtil.applyRenderAlpha(colors[quad]);
                int offset = quad * 8;
                consumer.vertex(matrix, points[offset], points[offset + 1]).color(quadColor);
                consumer.vertex(matrix, points[offset + 2], points[offset + 3]).color(quadColor);
                consumer.vertex(matrix, points[offset + 4], points[offset + 5]).color(quadColor);
                consumer.vertex(matrix, points[offset + 6], points[offset + 7]).color(quadColor);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }
    }
}
