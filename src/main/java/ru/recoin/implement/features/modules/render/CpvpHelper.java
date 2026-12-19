package ru.recoin.implement.features.modules.render;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class CpvpHelper extends Module {
    private static final Identifier ARROW = Identifier.of("recoin", "textures/gui/arrow_default.png");
    private static final int ARROW_TEXTURE_SIZE = 807;
    private static final int ROW_HEIGHT = 15;
    private static final int PANEL_COLOR = 0xBB151823;
    private static final int TEXT_COLOR = 0xFFF5F6FA;
    private static final int COUNT_COLOR = 0xFFFFD778;
    private static final ItemStack TOTEM = Items.TOTEM_OF_UNDYING.getDefaultStack();

    private static final String[] POP_LABELS = new String[128];
    static {
        for (int i = 0; i < POP_LABELS.length; i++) POP_LABELS[i] = "×" + i;
    }

    private final Map<UUID, Integer> pops = new HashMap<>();

    public CpvpHelper() {
        super("CPVPHelper", "CPVP Helper", ModuleCategory.RENDER);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || !(event.getPacket() instanceof EntityStatusS2CPacket status)
                || status.getStatus() != 35 && status.getStatus() != 3) return;
        var world = mc.world;
        if (world == null) return;
        mc.execute(() -> {
            if (!isState() || mc.world != world || !(status.getEntity(world) instanceof PlayerEntity player)
                    || player == mc.player) return;
            if (status.getStatus() == 35) pops.merge(player.getUuid(), 1, Integer::sum);
            else pops.remove(player.getUuid());
        });
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        pops.clear();
    }

    @Override
    public void deactivate() {
        pops.clear();
        super.deactivate();
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
        DrawContext context = event.getDrawContext();
        int width = mc.getWindow().getScaledWidth();
        int height = mc.getWindow().getScaledHeight();
        drawOpponents(context, width, height);
        if (mc.options.getPerspective() == Perspective.FIRST_PERSON) drawOwnTotems(context, width, height);
        drawDonutHost(context, width);
    }

    private final ArrayList<PlayerEntity> opponents = new ArrayList<>();
    private double[] distances = new double[0];

    private void drawOpponents(DrawContext context, int width, int height) {
        int top = 24;
        int left = 7;
        int panelWidth = Math.min(146, width / 2 - 16);
        int limit = (height - top - 55) / ROW_HEIGHT;
        if (limit <= 0 || panelWidth < 56) return;
        if (distances.length < limit) distances = new double[limit];
        opponents.clear();
        int totalOpponents = 0;
        // Only keep visible rows. Equal distances retain encounter order.
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.isAlive() || player.isSpectator() || FriendUtils.isFriend(player)) continue;
            totalOpponents++;
            double distance = player.squaredDistanceTo(mc.player);
            int lo = 0, hi = opponents.size();
            if (hi == limit) {
                if (Double.compare(distance, distances[hi - 1]) >= 0) continue;
                opponents.remove(--hi);
            }
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (Double.compare(distance, distances[mid]) < 0) hi = mid;
                else lo = mid + 1;
            }
            System.arraycopy(distances, lo, distances, lo + 1, opponents.size() - lo);
            distances[lo] = distance;
            opponents.add(lo, player);
        }
        int rows = opponents.size();
        boolean overflow = totalOpponents > rows;
        if (rows == 0) return;
        context.fill(left, top, left + panelWidth, top + (rows + (overflow ? 1 : 0)) * ROW_HEIGHT, PANEL_COLOR);
        for (int i = 0; i < rows; i++) {
            PlayerEntity player = opponents.get(i);
            int y = top + i * ROW_HEIGHT;
            drawArrow(context, left + 8, y + 7, Arrows.getRotations(player) - mc.player.getYaw());
            int popped = pops.getOrDefault(player.getUuid(), 0);
            String total = popped >= 0 && popped < POP_LABELS.length ? POP_LABELS[popped] : "×" + popped;
            int countX = left + panelWidth - 5 - mc.textRenderer.getWidth(total);
            int nameX = left + 17;
            String name = mc.textRenderer.trimToWidth(player.getGameProfile().name(), Math.max(0, countX - nameX - 5));
            context.drawTextWithShadow(mc.textRenderer, name, nameX, y + 3, TEXT_COLOR);
            context.drawTextWithShadow(mc.textRenderer, total, countX, y + 3, COUNT_COLOR);
        }
        opponents.clear();
        if (overflow) {
            context.drawTextWithShadow(mc.textRenderer, "+" + (totalOpponents - rows), left + 5,
                    top + rows * ROW_HEIGHT + 3, TEXT_COLOR);
        }
    }

    private void drawArrow(DrawContext context, int x, int y, float yaw) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.rotateAbout(yaw * MathHelper.RADIANS_PER_DEGREE, x, y);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, ARROW, x - 5, y - 5, 0.0F, 0.0F, 10, 10,
                ARROW_TEXTURE_SIZE, ARROW_TEXTURE_SIZE, ARROW_TEXTURE_SIZE, ARROW_TEXTURE_SIZE, ColorUtil.getClientColor());
        matrices.popMatrix();
    }

    private void drawOwnTotems(DrawContext context, int width, int height) {
        var inventory = mc.player.getInventory();
        int count = countTotems(mc.player.getOffHandStack());
        for (int slot = 0; slot < 36; slot++) count += countTotems(inventory.getStack(slot));

        String amount = Integer.toString(count);
        int x = width / 2 + 11;
        int y = height / 2 - 9;
        context.fill(x, y, x + 23 + mc.textRenderer.getWidth(amount), y + 18, PANEL_COLOR);
        context.drawItem(TOTEM, x + 1, y + 1);
        context.drawTextWithShadow(mc.textRenderer, amount, x + 18, y + 5, count == 0 ? 0xFFFF7474 : COUNT_COLOR);
    }

    private static int countTotems(ItemStack stack) {
        return stack.isOf(Items.TOTEM_OF_UNDYING) ? stack.getCount() : 0;
    }

    private void drawDonutHost(DrawContext context, int width) {
        var handler = mc.getNetworkHandler();
        if (handler == null || handler.getServerInfo() == null) return;
        String host = ServerAddress.parse(handler.getServerInfo().address).getAddress();
        String domain = host.toLowerCase(Locale.ROOT);
        if (domain.endsWith(".")) domain = domain.substring(0, domain.length() - 1);
        if (!domain.equals("donutsmp.net") && !domain.endsWith(".donutsmp.net")) return;
        if (handler.getConnection().getAddress() instanceof InetSocketAddress endpoint) {
            host = endpoint.getHostString();
        }
        String label = mc.textRenderer.trimToWidth("Хост DonutSMP  " + host, Math.max(0, width - 24));
        int x = width - mc.textRenderer.getWidth(label) - 12;
        context.fill(x - 4, 6, width - 7, 21, PANEL_COLOR);
        context.drawTextWithShadow(mc.textRenderer, label, x, 10, TEXT_COLOR);
    }
}
