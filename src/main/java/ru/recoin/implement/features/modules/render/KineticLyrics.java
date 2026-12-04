package ru.recoin.implement.features.modules.render;

import dev.redstones.mediaplayerinfo.MediaInfo;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.font.WorldFontRenderer;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.draggables.MediaLyrics;
import ru.recoin.implement.features.draggables.MediaPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class KineticLyrics extends Module {
    private static final double MIN_GROUND_CLEARANCE = 1.0D;
    private static final int MAX_CLIMB_BLOCKS = 8;
    private static final long SNAP_MS = 1000L;
    private static final double CORRECTION_MS = 700.0D;
    private static final double CATCH_DOWN_MS = 200.0D;
    private static final long LATE_JOIN_MS = 600L;
    private static final float TEXT_SIZE = 1.0F;
    private static final double WALL_MARGIN = 0.35D;
    private static final int MAX_PAIR_LENGTH = 11;
    private static final int MAX_CHUNKS = 14;
    private static final float VIEW_FILL = 0.7F;
    private static final float CENTER_GAP_DEGREES = 6.0F;
    private static final long FADE_IN_MS = 220L;
    private static final long HOLD_MS = 1700L;
    private static final long FADE_OUT_MS = 800L;
    private static final double RISE_PER_SECOND = 0.12D;

    private final ValueSetting distance = new ValueSetting("Дистанция", "На каком расстоянии от игрока появляются слова")
            .setValue(7.0F).range(2.0F, 24.0F).step(0.5F);
    private final ValueSetting height = new ValueSetting("Высота", "Смещение слов по высоте относительно глаз")
            .setValue(0.3F).range(-1.0F, 3.0F).step(0.1F);
    private final ValueSetting size = new ValueSetting("Размер", "Размер текста")
            .setValue(0.8F).range(0.3F, 2.0F).step(0.05F);

    private final ValueSetting syncOffset = new ValueSetting("Сдвиг текста", "Сдвиг в миллисекундах: больше — слова раньше, меньше — позже")
            .setValue(0.0F).range(-2000.0F, 2000.0F).step(50.0F);

    private final WorldFontRenderer font = new WorldFontRenderer(Fonts.Type.INTER_BOLD);
    private double clock;
    private long clockAt;
    private final MediaLyrics lyrics = new MediaLyrics();
    private final List<Chunk> chunks = new ArrayList<>();
    private String track = "";
    private int shownLine = -1;
    private int nextWord;
    private boolean nextOnLeft;

    public KineticLyrics() {
        super("KineticLyrics", "Kinetic Lyrics", ModuleCategory.RENDER);
        setup(distance, height, size, syncOffset);
    }

    public static KineticLyrics getInstance() {
        return Instance.get(KineticLyrics.class);
    }

    @Override
    public void deactivate() {
        chunks.clear();
        shownLine = -1;
        nextWord = 0;
        track = "";
        super.deactivate();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || mc.gameRenderer == null) return;
        MediaPlayer player = MediaPlayer.getInstance();
        if (player == null) return;
        long now = System.currentTimeMillis();
        MediaInfo media = player.currentMedia();
        if (media != null && media.getPlaying()) {
            update(media, smoothPosition(player.positionMs(), now) + syncOffset.getInt(), now);
        } else {
            clockAt = 0L;
        }
        chunks.removeIf(chunk -> now - chunk.spawnedAt >= FADE_IN_MS + HOLD_MS + FADE_OUT_MS);
        if (chunks.isEmpty()) return;

        VertexConsumerProvider.Immediate buffers = mc.getBufferBuilders().getEntityVertexConsumers();
        MatrixStack matrices = event.getStack();
        for (Chunk chunk : chunks) draw(matrices, buffers, chunk, now);
        buffers.draw();
    }

    private long smoothPosition(long target, long now) {
        if (clockAt == 0L || Math.abs(target - clock - (now - clockAt)) > SNAP_MS) {
            clock = target;
        } else {
            long elapsed = now - clockAt;
            double predicted = clock + elapsed;
            double speed = target < predicted ? CATCH_DOWN_MS : CORRECTION_MS;
            double correction = (target - predicted) * (1.0D - Math.exp(-elapsed / speed));
            clock = Math.max(clock, predicted + correction);
        }
        clockAt = now;
        return Math.round(clock);
    }

    private void update(MediaInfo media, long position, long now) {
        String key = media.getTitle() + '\n' + media.getArtist();
        if (!key.equals(track)) {
            track = key;
            shownLine = -1;
            nextWord = 0;
            clockAt = 0L;
            chunks.clear();
        }
        lyrics.request(media.getTitle(), media.getArtist(), media.getDuration());
        List<MediaLyrics.Line> lines = lyrics.lines();
        if (!lines.isEmpty() && !lines.getFirst().timed()) return;
        int index = lines.isEmpty() ? -1 : lyrics.index(position);
        boolean newLine = index != shownLine;
        if (newLine) {
            shownLine = index;
            nextWord = 0;
        }
        if (index < 0) return;

        MediaLyrics.Line line = lines.get(index);
        String[] words = line.words();
        long end = index + 1 < lines.size() ? lines.get(index + 1).time() : line.time() + 5000L;
        float progress = MediaPlayer.wordProgress(line, position, end);
        if (newLine && position - line.time() > LATE_JOIN_MS) nextWord = Math.min((int) progress, words.length);
        while (nextWord < words.length) {
            int count = chunkSize(words, nextWord);
            if (progress < nextWord + (count - 1) * 0.5F) break;
            StringBuilder text = new StringBuilder(words[nextWord]);
            if (count == 2) text.append(' ').append(words[nextWord + 1]);
            if (chunks.size() >= MAX_CHUNKS) chunks.removeFirst();
            Vec3d point = spawnPoint();
            chunks.add(new Chunk(text.toString(), point, facing(point), now));
            nextWord += count;
        }
    }

    private static int chunkSize(String[] words, int start) {
        if (start + 1 >= words.length) return 1;
        return words[start].length() + words[start + 1].length() <= MAX_PAIR_LENGTH ? 2 : 1;
    }

    private Vec3d spawnPoint() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Camera camera = mc.gameRenderer.getCamera();
        double halfVertical = Math.toRadians(mc.options.getFov().getValue() / 2.0D);
        double aspect = mc.getWindow().getFramebufferWidth() / (double) Math.max(1, mc.getWindow().getFramebufferHeight());
        float halfHorizontalDegrees = (float) Math.toDegrees(Math.atan(Math.tan(halfVertical) * aspect));
        float halfVerticalDegrees = (float) Math.toDegrees(halfVertical);

        float side = random.nextFloat(CENTER_GAP_DEGREES, Math.max(CENTER_GAP_DEGREES + 1.0F, halfHorizontalDegrees * VIEW_FILL)) * (nextOnLeft ? -1.0F : 1.0F);
        nextOnLeft = !nextOnLeft;
        float rise = random.nextFloat(-1.0F, 1.0F) * halfVerticalDegrees * VIEW_FILL;
        Vec3d direction = Vec3d.fromPolar(camera.getPitch() + rise, camera.getYaw() + side);
        double range = distance.getValue() * random.nextDouble(1.5D, 2.1D);
        Vec3d origin = camera.getCameraPos();
        Vec3d point = origin.add(direction.multiply(range)).add(0.0D, height.getValue(), 0.0D);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(origin, point, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS) {
            Vec3d toHit = hit.getPos().subtract(origin);
            double reachable = Math.max(0.8D, toHit.length() - WALL_MARGIN);
            point = origin.add(toHit.normalize().multiply(reachable));
        }
        return aboveGround(point);
    }

    private Vec3d aboveGround(Vec3d point) {
        BlockPos.Mutable probe = new BlockPos.Mutable();
        int x = MathHelper.floor(point.x);
        int z = MathHelper.floor(point.z);
        int y = MathHelper.floor(point.y);
        for (int climbed = 0; climbed < MAX_CLIMB_BLOCKS && solidTop(probe, x, y, z) > Double.NEGATIVE_INFINITY; climbed++) y++;
        double ground = Double.NEGATIVE_INFINITY;
        for (int below = y; below >= y - 2 && ground == Double.NEGATIVE_INFINITY; below--) ground = solidTop(probe, x, below, z);
        return point.y < ground + MIN_GROUND_CLEARANCE ? new Vec3d(point.x, ground + MIN_GROUND_CLEARANCE, point.z) : point;
    }

    private double solidTop(BlockPos.Mutable probe, int x, int y, int z) {
        probe.set(x, y, z);
        VoxelShape shape = mc.world.getBlockState(probe).getCollisionShape(mc.world, probe);
        return shape.isEmpty() ? Double.NEGATIVE_INFINITY : y + shape.getMax(Direction.Axis.Y);
    }

    private Quaternionf facing(Vec3d point) {
        Vec3d look = point.subtract(mc.gameRenderer.getCamera().getCameraPos());
        float yaw = (float) Math.atan2(-look.x, look.z);
        float pitch = (float) -Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z));
        return new Quaternionf().rotationYXZ((float) Math.PI - yaw, -pitch, 0.0F);
    }

    private void draw(MatrixStack matrices, VertexConsumerProvider buffers, Chunk chunk, long now) {
        long age = now - chunk.spawnedAt;
        float appear = MathHelper.clamp(age / (float) FADE_IN_MS, 0.0F, 1.0F);
        float fadeOut = 1.0F - MathHelper.clamp((age - FADE_IN_MS - HOLD_MS) / (float) FADE_OUT_MS, 0.0F, 1.0F);
        float alpha = appear * fadeOut;
        if (alpha <= 0.03F) return;

        Vec3d world = chunk.point.add(0.0D, age / 1000.0D * RISE_PER_SECOND, 0.0D);
        Vec3d relative = world.subtract(mc.gameRenderer.getCamera().getCameraPos());
        float pop = 0.7F + 0.3F * (1.0F - (1.0F - appear) * (1.0F - appear));
        float textSize = TEXT_SIZE * size.getValue() * pop;
        float settle = MathHelper.clamp((age - FADE_IN_MS) / 500.0F, 0.0F, 1.0F);
        int color = ColorUtil.multAlpha(mix(ColorUtil.getClientColor(), 0xFFFFFFFF, settle), alpha);
        int shadow = ColorUtil.multAlpha(0xFF000000, alpha * 0.55F);
        float x = -font.width(chunk.text, textSize) / 2.0F;
        float y = -textSize / 2.0F;
        float shadowOffset = textSize * 0.045F;

        matrices.push();
        matrices.translate(relative.x, relative.y, relative.z);
        matrices.multiply(chunk.rotation);
        matrices.scale(1.0F, -1.0F, 1.0F);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        font.draw(matrix, buffers, chunk.text, x + shadowOffset, y + shadowOffset, -0.01F, textSize, shadow, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        font.draw(matrix, buffers, chunk.text, x, y, 0.0F, textSize, color, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        matrices.pop();
    }

    private static int mix(int from, int to, float t) {
        float k = MathHelper.clamp(t, 0.0F, 1.0F);
        int a = Math.round(MathHelper.lerp(k, from >>> 24, to >>> 24));
        int r = Math.round(MathHelper.lerp(k, from >> 16 & 0xFF, to >> 16 & 0xFF));
        int g = Math.round(MathHelper.lerp(k, from >> 8 & 0xFF, to >> 8 & 0xFF));
        int b = Math.round(MathHelper.lerp(k, from & 0xFF, to & 0xFF));
        return a << 24 | r << 16 | g << 8 | b;
    }

    private record Chunk(String text, Vec3d point, Quaternionf rotation, long spawnedAt) {
    }
}
