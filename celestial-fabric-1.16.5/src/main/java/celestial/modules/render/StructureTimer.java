package celestial.modules.render;

import celestial.CelestialClient;
import celestial.core.Category;
import celestial.core.Module;
import celestial.event.EventTarget;
import celestial.event.Events;
import celestial.render.Render2D;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.registry.Registry;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class StructureTimer extends Module {
    private final Map<Set<String>, Pattern> patterns = new HashMap<>();
    private final Set<String> materials = new HashSet<>();
    private final Map<BlockPos, String> changes = new HashMap<>();
    private final List<TimerEntry> active = new ArrayList<>();
    private ClientWorld world;

    public StructureTimer() {
        super("Structure Timer", "Отображает время действия трапок и пластов", Category.RENDER);
        loadPatterns();
    }

    private void loadPatterns() {
        try (InputStream src = StructureTimer.class.getResourceAsStream("/structure-patterns.tsv")) {
            if (src == null) return;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(src, StandardCharsets.UTF_8))) {
                String raw;
                while ((raw = br.readLine()) != null) {
                    if (raw.startsWith("\uFEFF")) raw = raw.substring(1);
                    if (raw.isEmpty() || raw.charAt(0) == '#') continue;
                    String[] fields = raw.split("\\|");
                    if (fields.length != 5) continue;
                    Set<String> blocks = new HashSet<>(Arrays.asList(fields[4].split(",")));
                    materials.addAll(blocks);
                    patterns.putIfAbsent(blocks, new Pattern(fields[0], fields[1],
                            Integer.parseInt(fields[2]), Integer.parseInt(fields[3])));
                }
            }
        } catch (Exception ignored) {
        }
    }

    public void observe(BlockPos pos, BlockState state) {
        if (!isEnabled()) return;
        switchWorld(mc.world);
        String id = Registry.BLOCK.getId(state.getBlock()).getPath();
        if (materials.contains(id)) {
            changes.put(pos.toImmutable(), id);
        }
    }

    @EventTarget
    public void onTick(Events.Tick event) {
        switchWorld(mc.world);
        if (world == null) {
            changes.clear();
            active.clear();
            return;
        }
        long now = System.nanoTime();
        active.removeIf(t -> t.deadline <= now);
        if (changes.size() >= 2) {
            Pattern match = patterns.get(new HashSet<>(changes.values()));
            if (match != null) {
                Box box = bounds(changes.keySet());
                boolean dup = false;
                for (TimerEntry t : active) {
                    if (t.box.equals(box) && t.pattern == match) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) {
                    int secs = (box.maxY - box.minY <= 2) ? match.smallSeconds : match.largeSeconds;
                    active.add(new TimerEntry(match, box, now + secs * 1_000_000_000L, secs));
                }
            }
        }
        changes.clear();
    }

    @EventTarget
    public void onRender3D(Events.Render3D event) {
        if (mc.options.hudHidden || active.isEmpty()) return;
        Camera camera = event.context.camera();
        MatrixStack matrices = event.matrices;
        VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
        long now = System.nanoTime();
        for (TimerEntry t : active) {
            Vec3d center = t.box.getCenter();
            if (center.squaredDistanceTo(camera.getPos()) > 96 * 96) continue;
            Vec3d pos = new Vec3d(center.x, t.box.maxY + 0.35, center.z).subtract(camera.getPos());
            matrices.push();
            matrices.translate(pos.x, pos.y, pos.z);
            matrices.multiply(camera.getRotation());
            matrices.scale(-0.025f, -0.025f, 0.025f);
            String label = t.pattern.name + " " + String.format(Locale.US, "%.1fs", Math.max(0.0, (t.deadline - now) / 1e9));
            float x = -mc.textRenderer.getWidth(label) * 0.5f;
            mc.textRenderer.draw(label, x, 0f, CelestialClient.INSTANCE.themeManager.primary(), false,
                    matrices.peek().getModel(), consumers, true, 0x99000000, LightmapTextureManager.pack(15, 15));
            matrices.pop();
        }
        consumers.draw();
    }

    @EventTarget
    public void onRender2D(Events.Render2D event) {
        if (active.isEmpty()) return;
        long now = System.nanoTime();
        float y = 58f;
        int p = CelestialClient.INSTANCE.themeManager.primary();
        for (TimerEntry t : active) {
            double rem = Math.max(0.0, (t.deadline - now) / 1e9);
            String txt = String.format(Locale.US, "%s (%s) • %.1fs", t.pattern.name, t.pattern.server, rem);
            float w = Render2D.textWidth(txt, 0.78f) + 12f;
            float x = (event.width - w) * 0.5f;
            Render2D.roundedRect(event.matrices, x, y, w, 15f, 4f, 0xD011141D);
            Render2D.textShadow(event.matrices, txt, x + 6, y + 4, p, 0.78f);
            y += 18f;
        }
    }

    private void switchWorld(ClientWorld current) {
        if (world == current) return;
        world = current;
        changes.clear();
        active.clear();
    }

    private static Box bounds(Set<BlockPos> positions) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : positions) {
            minX = Math.min(minX, p.getX());
            minY = Math.min(minY, p.getY());
            minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX());
            maxY = Math.max(maxY, p.getY());
            maxZ = Math.max(maxZ, p.getZ());
        }
        return new Box(minX, minY, minZ, maxX + 1.0, maxY + 1.0, maxZ + 1.0);
    }

    private static final class Pattern {
        final String server, name;
        final int smallSeconds, largeSeconds;

        Pattern(String server, String name, int smallSeconds, int largeSeconds) {
            this.server = server;
            this.name = name;
            this.smallSeconds = smallSeconds;
            this.largeSeconds = largeSeconds;
        }
    }

    private static final class TimerEntry {
        final Pattern pattern;
        final Box box;
        final long deadline;
        final int totalSeconds;

        TimerEntry(Pattern pattern, Box box, long deadline, int totalSeconds) {
            this.pattern = pattern;
            this.box = box;
            this.deadline = deadline;
            this.totalSeconds = totalSeconds;
        }
    }
}
