package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BundleItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.InventorySlotRenderer;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.draggables.HudIconRail;
import ru.recoin.implement.events.container.HandledScreenEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ShulkerPreview extends Module {
    static Identifier TEXTURE = Identifier.of("recoin", "textures/gui/3x9.png");
    static it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap<Object, List<ItemStack>> CONTAINER_ITEMS = new it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap<>();
    transient Map<String, List<ItemStack>> bundleMemory = new LinkedHashMap<>();

    BooleanSetting inInventory = new BooleanSetting("In Inventory", "Показывать в инвентаре").setValue(true);
    BooleanSetting inWorld = new BooleanSetting("In World", "Показывать в мире").setValue(true);

    public ShulkerPreview() {
        super("ShulkerPreview", "Shulker Preview", ModuleCategory.RENDER);
        setup(inInventory, inWorld);
    }

    public static List<ItemStack> getContainerItems(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        if (isBundle(stack)) {
            BundleContentsComponent contents = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
            if (contents != null) {
                List<ItemStack> cached = CONTAINER_ITEMS.getAndMoveToLast(contents);
                if (cached != null) return cached;
            }
            List<ItemStack> items = new ArrayList<>(4);
            if (contents != null) contents.stream().limit(4).forEach(items::add);
            while (items.size() < 4) items.add(ItemStack.EMPTY);
            if (contents != null) cacheContainerItems(contents, items);
            return items;
        }
        if (!(stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof ShulkerBoxBlock)) {
            return null;
        }
        ContainerComponent container = stack.get(DataComponentTypes.CONTAINER);
        if (container != null) {
            List<ItemStack> cached = CONTAINER_ITEMS.getAndMoveToLast(container);
            if (cached != null) return cached;
            List<ItemStack> list = new ArrayList<>();
            container.stream().forEach(list::add);
            cacheContainerItems(container, list);
            return list;
        }
        return null;
    }

    private static void cacheContainerItems(Object component, List<ItemStack> items) {
        if (CONTAINER_ITEMS.size() >= 256) CONTAINER_ITEMS.removeFirst();
        CONTAINER_ITEMS.put(component, items);
    }

    private static boolean isBundle(ItemStack stack) {
        return stack.getItem() instanceof BundleItem || stack.contains(DataComponentTypes.BUNDLE_CONTENTS);
    }

    private static boolean isHidden(List<ItemStack> items) {
        boolean nonEmpty = false;
        for (ItemStack item : items) {
            if (item.isEmpty()) continue;
            nonEmpty = true;
            if (!item.isOf(Items.PAPER) || !item.getComponentChanges().isEmpty()) return false;
        }
        return nonEmpty;
    }

    private static String memoryKey(ItemStack stack, List<ItemStack> items) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        StringBuilder key = new StringBuilder(stack.getName().getString()).append('|').append(data);
        for (ItemStack item : items) key.append('|').append(item.getCount());
        return key.toString();
    }

    private List<ItemStack> previewItems(ItemStack stack) {
        List<ItemStack> items = getContainerItems(stack);
        if (items != null && isBundle(stack) && isHidden(items)) {
            return bundleMemory.getOrDefault(memoryKey(stack, items), items);
        }
        return items;
    }

    private void rememberBundle(ItemStack stack) {
        if (stack.isEmpty() || !isBundle(stack)) return;
        List<ItemStack> items = getContainerItems(stack);
        if (isHidden(items)) return;
        boolean empty = true;
        for (ItemStack item : items) if (!item.isEmpty()) { empty = false; break; }
        if (empty) return;
        String key = memoryKey(stack, items);
        List<ItemStack> remembered = bundleMemory.get(key);
        if (remembered != null && sameContents(remembered, items)) return;
        List<ItemStack> snapshot = new ArrayList<>(items.size());
        for (ItemStack item : items) snapshot.add(item.copy());
        bundleMemory.put(key, List.copyOf(snapshot));
        if (bundleMemory.size() > 256) bundleMemory.remove(bundleMemory.keySet().iterator().next());
    }

    private static boolean sameContents(List<ItemStack> remembered, List<ItemStack> items) {
        if (remembered.size() != items.size()) return false;
        for (int i = 0; i < items.size(); i++) {
            if (!ItemStack.areEqual(remembered.get(i), items.get(i))) return false;
        }
        return true;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) {
            bundleMemory.clear();
            return;
        }
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            rememberBundle(mc.player.getInventory().getStack(i));
        }
        for (var slot : mc.player.currentScreenHandler.slots) rememberBundle(slot.getStack());
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        CONTAINER_ITEMS.clear();
        bundleMemory.clear();
    }

    @Override
    public void deactivate() {
        bundleMemory.clear();
        CONTAINER_ITEMS.clear();
        super.deactivate();
    }

    @EventHandler
    public void onHandledScreen(HandledScreenEvent event) {
        if (!inInventory.isValue() || event.getSlotHover() == null || !event.getSlotHover().hasStack()) return;

        ItemStack stack = event.getSlotHover().getStack();
        if (isBundle(stack)) return;
        List<ItemStack> items = previewItems(stack);
        if (items == null || items.isEmpty()) return;

        float mouseX = event.getMouseX();
        float mouseY = event.getMouseY();
        float width = 175.0F;
        float height = 70.0F;

        float x = mouseX + 8;
        float y = mouseY - height - 16;
        if (x + width > mc.getWindow().getScaledWidth() - 4) {
            x = mouseX - width - 8;
        }
        if (y < 4) {
            y = mouseY + 16;
        }
        x = Math.max(4, Math.min(x, mc.getWindow().getScaledWidth() - width - 4));
        y = Math.max(4, Math.min(y, mc.getWindow().getScaledHeight() - height - 4));

        renderPreview(event.getDrawContext(), stack, items, x, y, 1.0F);
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (!inWorld.isValue() || mc.world == null || mc.player == null) return;

        for (ItemEntity itemEntity : RenderEntityIndex.of(mc.world).items) {
            if (mc.player.squaredDistanceTo(itemEntity) > 4096.0D) continue;
            ItemStack stack = itemEntity.getStack();
            boolean bundle = isBundle(stack);
            if (!bundle && !(stack.getItem() instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock)) continue;
            Vec3d pos = MathUtil.interpolate(itemEntity).add(0.0D, 0.85D, 0.0D);
            Vec3d screen = ProjectionUtil.worldSpaceToScreenSpace(pos);
            if (screen.z <= 0.0D) continue;

            List<ItemStack> items = previewItems(stack);
            if (items == null || items.isEmpty()) continue;
            float scale = bundle ? 1.0F : 0.45F;
            float width = (bundle ? 56.0F : 175.0F) * scale;
            float height = (bundle ? 17.0F : 70.0F) * scale;

            float x = (float) screen.x - (width * 0.5F);
            float y = (float) screen.y - height;
            if (bundle) {
                float pixelScale = (float) mc.getWindow().getScaleFactor();
                x = Math.round(x * pixelScale) / pixelScale;
                y = Math.round(y * pixelScale) / pixelScale;
            }

            renderPreview(event.getDrawContext(), stack, items, x, y, scale);
        }
    }

    public void renderPreview(DrawContext context, ItemStack containerStack, List<ItemStack> items, float x, float y, float scale) {
        if (items == null || items.isEmpty()) return;
        if (isBundle(containerStack)) {
            renderBundle(context, items, x, y, scale);
            return;
        }

        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(scale, scale);

        int tintColor = 0xFFFFFFFF;
        if (containerStack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof ShulkerBoxBlock shulker && shulker.getColor() != null) {
            tintColor = 0xFF000000 | shulker.getColor().getEntityColor();
        }

        context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                0,
                0,
                0.0F,
                0.0F,
                175,
                70,
                256,
                256,
                tintColor
        );

        for (int i = 0; i < Math.min(items.size(), 27); i++) {
            ItemStack item = items.get(i);
            if (item != null && !item.isEmpty()) {
                int slotX = 10 + ((i % 9) * 18);
                int slotY = 10 + ((i / 9) * 18);
                Render2DUtil.defaultDrawStack(context, item, slotX, slotY, false, true, 0.75F, 1.0F, 500);
            }
        }

        matrices.popMatrix();
    }

    private void renderBundle(DrawContext context, List<ItemStack> items, float x, float y, float scale) {
        var matrices = context.getMatrices();
        boolean previousHudContext = Render2DUtil.isHudDecorationActive();
        matrices.pushMatrix();
        try {
            Render2DUtil.setHudDecorationActive(true);
            matrices.translate(x, y);
            matrices.scale(scale, scale);
            var matrix = MatrixStackCompat.from(matrices);
            HudIconRail.drawPanel(matrix, blur, rectangle, 0, 0, 56.0F, 17.0F);
            boolean hidden = isHidden(items);
            for (int i = 0; i < 4; i++) {
                ItemStack item = i < items.size() ? items.get(i) : ItemStack.EMPTY;
                float slotX = 4.0F + i * 13.0F;
                matrix = MatrixStackCompat.from(matrices);
                InventorySlotRenderer.background(matrix, slotX, 4.0F);
                if (item.isEmpty()) {
                    InventorySlotRenderer.cross(matrix, slotX, 4.0F, 1.0F);
                } else if (hidden) {
                    context.drawText(mc.textRenderer, "?", (int) slotX + 2, 4, 0xFFFFFFFF, true);
                } else {
                    Render2DUtil.defaultDrawStack(context, item, slotX - 0.5F, 3.5F, false, true, 0.5F);
                }
            }
        } finally {
            Render2DUtil.setHudDecorationActive(previousHudContext);
            matrices.popMatrix();
        }
    }
}
