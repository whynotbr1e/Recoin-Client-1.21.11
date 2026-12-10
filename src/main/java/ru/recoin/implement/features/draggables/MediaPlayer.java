package ru.recoin.implement.features.draggables;

import dev.redstones.mediaplayerinfo.MediaInfo;
import ru.recoin.implement.features.modules.render.KineticLyrics;
import dev.redstones.mediaplayerinfo.MediaPlayerInfoKt;
import dev.redstones.mediaplayerinfo.IMediaSession;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import java.util.List;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.render.Hud;

import org.lwjgl.BufferUtils;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.awt.image.BufferedImage;

public class MediaPlayer extends AbstractDraggable {
    private static final float CONTROL_SIZE = 4.5F;
    private static final float PLAY_SIZE = 5.0F;
    private static final float PAD_X = 6.0F;
    private static final float PAD_Y = 4.0F;
    private static final float COVER = 14.0F;
    private static final int PANEL_WIDTH = 116;
    private static final int PANEL_HEIGHT = 36;
    private static final float CONTROL_GAP = 7.5F;
    private static final int LYRIC_ROWS = 4;
    private static final float LYRIC_LINE = 7.5F;
    private static final float LYRICS_HEIGHT = LYRIC_ROWS * LYRIC_LINE + 4.0F;
    private static final long LYRICS_LEAD_MS = 250L;
    private static final String DEFAULT_TITLE = "\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0442\u0440\u0435\u043a\u0430";
    private static final String DEFAULT_ARTIST = "\u0410\u0440\u0442\u0438\u0441\u0442";

    public static MediaPlayer getInstance() {
        return Instance.getDraggable(MediaPlayer.class);
    }

    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
    private static final long CONTROL_REPLY_TIMEOUT_MS = 30_000L;
    private static final long TIMELINE_SYNC_MS = 100L;
    private static final long MEDIA_REPLY_WAIT_MS = 1_500L;
    private static final long ARTWORK_REPLY_WAIT_MS = 2_000L;
    private static final long ARTWORK_RETRY_MS = 2_000L;
    private static final MediaInfo NO_MEDIA =new MediaInfo(DEFAULT_TITLE, DEFAULT_ARTIST, new byte[0], 0, 0, false);

    protected volatile MediaInfo mediaInfo = NO_MEDIA;
    protected volatile Identifier artwork;
    protected volatile boolean artworkReady;
    private volatile int artworkColor;
    protected boolean mainMenuMode;
    private final MediaLyrics lyrics = new MediaLyrics();
    private String lyricTrack = "";
    private float lyricScroll;
    private float lyricFocus;
    private float lyricOffset;
    private long lyricFrameAt;
    private int lyricCurrent = -1;
    private final StopWatch lastMedia = new StopWatch();
    private volatile int lastArtworkHash;
    private volatile long artworkGeneration;
    private int emptyArtworkTicks;
    private final StopWatch lastNativeCall = new StopWatch();
    private float widthDuration;
    private volatile IMediaSession session;
    private volatile long anchorPositionMs;
    private volatile long anchorTimeMs = System.currentTimeMillis();
    private volatile boolean anchorPlaying;
    private volatile long seekHoldUntilMs;
    private volatile long playHoldUntilMs;
    private volatile long fastPollUntilMs;
    private Process controlProcess;
    private java.io.BufferedWriter controlInput;
    private final java.util.concurrent.BlockingQueue<String> controlOutput = new java.util.concurrent.LinkedBlockingQueue<>();
    private final java.util.Map<String, Long> controlRequests = new java.util.HashMap<>();
    private final java.util.Map<String, String> controlReplies = new java.util.HashMap<>();
    private String windowsArtworkKey = "";
    private byte[] windowsArtwork = new byte[0];
    private long windowsArtworkRetryAt;
    private volatile long exactTimelineAtMs;
    private long lastRawPosition = -1L;
    private String lastTrackKey = "";
    private boolean seeking;
    private float seekProgress;
    private float barX;
    private float barWidth;
    private float barY;
    private float seekAnimation;
    private long seekAnimationTime;
    private volatile int nativeFailCount;
    private volatile boolean nativeDisabled;
    private final java.util.concurrent.atomic.AtomicBoolean nativeRequestPending = new java.util.concurrent.atomic.AtomicBoolean();

    private final java.util.concurrent.ExecutorService executorService = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Recoin-MediaPlayer");
        thread.setDaemon(true);
        thread.setUncaughtExceptionHandler((t, e) -> {
            nativeFailCount++;
            if (nativeFailCount >= 3) {
                nativeDisabled = true;
            }
        });
        return thread;
    });

    public MediaPlayer() {
        super("Media Player", 10, 400, 116, 36, true, 0.60F);
    }

    @Override
    public boolean visible() {
        return !lastMedia.finished(2000) || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    public MediaInfo currentMedia() {
        MediaInfo media = mediaInfo;
        return media == NO_MEDIA || DEFAULT_TITLE.equals(media.getTitle()) ? null : media;
    }

    public long positionMs() {
        return currentPositionMs();
    }

    @Override
    public void tick() {
        if (nativeDisabled) return;
        if (!lastNativeCall.finished(System.currentTimeMillis() < fastPollUntilMs ? 100 : 500) || !nativeRequestPending.compareAndSet(false, true)) return;
        KineticLyrics kineticLyrics = KineticLyrics.getInstance();
        if (kineticLyrics != null && kineticLyrics.isState()
                || Hud.getInstance() != null && Hud.getInstance().isState()
                && Hud.getInstance().interfaceSettings.isSelected("Media Player")) {
            lastNativeCall.reset();
            executorService.submit(() -> {
                try {
                    java.util.List<IMediaSession> sessions = WINDOWS ? queryWindowsSessions()
                            : MediaPlayerInfoKt.getSystemMediaPlayerInfo().getMediaSessions();
                    if (sessions == null) return;
                    MediaInfo fallback = null;
                    IMediaSession fallbackSession = null;
                    for (IMediaSession candidate : sessions) {
                        MediaInfo info = candidate.getMedia();
                        if (info == null || (info.getTitle().isBlank() && info.getArtist().isBlank())) continue;
                        if (fallback == null) {
                            fallback = info;
                            fallbackSession = candidate;
                        }
                        if (info.getPlaying()) {
                            fallback = info;
                            fallbackSession = candidate;
                            break;
                        }
                    }
                    if (fallback != null) {
                        session = fallbackSession;
                        warmUpControlProcess();
                        MediaInfo current = mediaInfo;
                        if (System.currentTimeMillis() < playHoldUntilMs && fallback.getPlaying() != current.getPlaying()
                                && fallback.getTitle().equals(current.getTitle())) {
                            fallback = new MediaInfo(fallback.getTitle(), fallback.getArtist(), fallback.getArtworkPng(),
                                    fallback.getPosition(), fallback.getDuration(), current.getPlaying());
                        }
                        updateTimeline(fallback);
                        applyExactTimeline(fallback);
                        mediaInfo = fallback;
                        updateArtwork(fallback);
                        lastMedia.reset();
                    } else if (session != null) {
                        clearMedia();
                    }
                    nativeFailCount = 0;
                } catch (Throwable ignored) {
                    nativeFailCount++;
                    if (nativeFailCount >= 10) {
                        nativeDisabled = true;
                    }
                } finally {
                    nativeRequestPending.set(false);
                }
            });
        } else {
            if (controlProcess != null) executorService.submit(this::stopControlProcess);
            nativeRequestPending.set(false);
        }
    }

    @Override
    public void drawDraggable(DrawContext context) {
        int height = PANEL_HEIGHT + (Hud.getInstance().mediaPlayerLyrics.isValue() ? (int) LYRICS_HEIGHT : 0);
        setWidth(PANEL_WIDTH);
        setHeight(height);
        MediaInfo displayedMedia = mediaInfo;
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        ScissorManager scissor = Main.getInstance().getScissorManager();
        FontRenderer title = HudKit.font(12);
        FontRenderer artist = HudKit.font(9);
        FontRenderer time = HudKit.font(9);

        float x = getX();
        float y = getY();
        HudKit.panel(matrix, x, y, PANEL_WIDTH, height, 0);
        if (Hud.getInstance().mediaPlayerLyrics.isValue() && artworkReady && artworkColor != 0) {
            int glow = artworkColor & 0x00FFFFFF;
            float glowRadius = Hud.getInstance().resolveHudRadius(Math.max(0.0F, HudKit.RADIUS - 1.0F), PANEL_WIDTH - 2.0F, LYRICS_HEIGHT - 1.0F);
            rectangle.render(ShapeProperties.create(matrix, x + 1.0F, y + PANEL_HEIGHT, PANEL_WIDTH - 2.0F, LYRICS_HEIGHT - 1.0F)
                    .round(0.0F, glowRadius, 0.0F, glowRadius)
                    .color(glow, glow | 0x50000000, glow, glow | 0x50000000).build());
        }

        float coverX = x + PAD_X;
        float coverY = y + PAD_Y;
        if (artworkReady && artwork != null) {
            Render2DUtil.drawRoundedTexture(context, artwork, coverX, coverY, COVER, 2.5F, -1);
        } else {
            HudKit.rect(matrix, coverX, coverY, COVER, COVER, 2.5F, HudKit.SLOT);
            FontRenderer note = HudStyle.icons(13);
            float noteWidth = note.getStringBounds(HudStyle.GLYPH_MUSIC).width();
            HudIconRail.drawText(matrix, note, HudStyle.GLYPH_MUSIC, coverX + (COVER - noteWidth) / 2.0F,
                    coverY, COVER, HudKit.MUTED);
        }

        float right = x + PANEL_WIDTH - PAD_X;
        HudKit.iconRight(context, HudKit.VOLUME, right, coverY + 7.0F, HudKit.HEADER_ICON, HudKit.accent());
        float infoX = coverX + COVER + 4.0F;
        float textWidth = right - 5.0F - 4.0F - infoX;
        float titleTop = coverY + (COVER - (HudKit.lineHeight(12) + 1.0F + HudKit.lineHeight(9))) * 0.5F;
        scissor.push(matrix.peek().getPositionMatrix(), infoX, y, textWidth, PANEL_HEIGHT);
        title.drawStringWithScroll(matrix, displayedMedia.getTitle(), infoX,
                HudStyle.textY(title, "Ag", titleTop, HudKit.lineHeight(12)), textWidth, HudKit.TEXT);
        artist.drawStringWithScroll(matrix, displayedMedia.getArtist(), infoX,
                HudStyle.textY(artist, "Ag", titleTop + HudKit.lineHeight(12) + 1.0F, HudKit.lineHeight(9)),
                textWidth, HudKit.MUTED);
        scissor.pop();

        int duration = (int) displayedMedia.getDuration();
        if (seeking) {
            if (!PlayerIntersectionUtil.isChat(mc.currentScreen)) {
                seeking = false;
            } else {
                double scaledMouseX = mc.mouse.getX() * mc.getWindow().getScaledWidth() / Math.max(1, mc.getWindow().getWidth());
                seekProgress = seekProgressAt(localX(scaledMouseX));
            }
        }
        float progress = duration <= 0 ? 0.0F : seeking ? seekProgress
                : MathHelper.clamp(currentPositionMs() / (duration * 1000.0F), 0.0F, 1.0F);
        int position = Math.round(progress * duration);

        barX = coverX;
        barWidth = right - coverX;
        barY = coverY + COVER + 2.5F;
        float targetWidth = progress * barWidth;
        widthDuration = seeking || Math.abs(targetWidth - widthDuration) < barWidth * 0.02F ? targetWidth
                : MathHelper.clamp(MathUtil.interpolateSmooth(2.5, widthDuration, targetWidth), 0, barWidth);
        HudKit.rect(matrix, barX, barY, barWidth, 1.0F, 0.5F, HudKit.TRACK);
        if (widthDuration > 0.0F) HudKit.rect(matrix, barX, barY, widthDuration, 1.0F, 0.5F, HudKit.accent());

        float rowTop = getControlsY();
        HudStyle.text(matrix, time, StringUtil.getDuration(position), coverX, rowTop, 7.0F, HudKit.MUTED);
        String durationText = StringUtil.getDuration(duration);
        HudStyle.text(matrix, time, durationText, right - HudKit.width(time, durationText), rowTop, 7.0F, HudKit.MUTED);

        HudKit.icon(context, HudKit.REWIND, prevX(), rowTop + 1.25F, CONTROL_SIZE, HudKit.accent());
        HudKit.icon(context, displayedMedia.getPlaying() ? HudKit.PAUSE : HudKit.PLAY, playX(), rowTop + 1.0F,
                PLAY_SIZE, HudKit.accent());
        HudKit.icon(context, HudKit.FORWARD, nextX(), rowTop + 1.25F, CONTROL_SIZE, HudKit.accent());
        if (Hud.getInstance().mediaPlayerLyrics.isValue()) drawLyrics(matrix, scissor, displayedMedia, coverX, y + PANEL_HEIGHT - 1.0F, right - coverX);
    }

    private void drawLyrics(MatrixStack matrix, ScissorManager scissor, MediaInfo media, float left, float top, float width) {
        FontRenderer font = HudKit.font(9);
        if (media == NO_MEDIA || DEFAULT_TITLE.equals(media.getTitle())) {
            HudStyle.text(matrix, font, "Нет трека", left, top, LYRIC_LINE, HudKit.MUTED);
            return;
        }
        lyrics.request(media.getTitle(), media.getArtist(), media.getDuration());
        List<MediaLyrics.Line> lines = lyrics.lines();
        if (lines.isEmpty()) {
            HudStyle.text(matrix, font, lyrics.loading() ? "Загрузка текста..." : "Текст не найден", left, top, LYRIC_LINE, HudKit.MUTED);
            return;
        }
        long position = currentPositionMs() + LYRICS_LEAD_MS - Long.parseLong(Hud.getInstance().mediaPlayerLyricsDelay.getSelected());
        int current = lyrics.index(position);
        int first = MathHelper.clamp(current - 1, 0, Math.max(0, lines.size() - LYRIC_ROWS));
        long now = System.nanoTime();
        float delta = lyricFrameAt == 0L ? 0.0F : MathHelper.clamp((now - lyricFrameAt) / 1.0E9F, 0.0F, 0.1F);
        lyricFrameAt = now;
        String track = media.getTitle() + '\n' + media.getArtist();
        if (!track.equals(lyricTrack)) {
            lyricTrack = track;
            lyricScroll = first;
            lyricFocus = current;
            lyricOffset = 0.0F;
        }
        if (current != lyricCurrent) {
            lyricCurrent = current;
            lyricOffset = 0.0F;
        }
        float ease = 1.0F - (float) Math.exp(-delta * 14.0F);
        lyricScroll += (first - lyricScroll) * ease;
        lyricFocus += (current - lyricFocus) * ease;

        float space = font.getStringWidth(" ");
        float bottom = top + LYRIC_ROWS * LYRIC_LINE;
        scissor.push(matrix.peek().getPositionMatrix(), left, top, width, LYRICS_HEIGHT);
        int start = Math.max(0, (int) Math.floor(lyricScroll));
        for (int index = start; index <= start + LYRIC_ROWS && index < lines.size(); index++) {
            MediaLyrics.Line line = lines.get(index);
            String[] words = line.words();
            float rowTop = top + (index - lyricScroll) * LYRIC_LINE;
            float visibility = MathHelper.clamp(1.0F - Math.max(top - rowTop, rowTop + LYRIC_LINE - bottom) / LYRIC_LINE, 0.0F, 1.0F);
            if (visibility <= 0.0F) continue;
            float focus = MathHelper.clamp(1.0F - Math.abs(index - lyricFocus), 0.0F, 1.0F);
            int muted = ColorUtil.multAlpha(HudKit.MUTED, index < current ? 0.55F : 0.85F);
            int color = ColorUtil.multAlpha(mix(muted, HudKit.accent(), focus), visibility);
            float cursor = left;
            if (index == current) {
                long end = index + 1 < lines.size() ? lines.get(index + 1).time() : line.time() + 5000L;
                float progress = wordProgress(line, position, end);
                int word = Math.min((int) progress, words.length - 1);
                float lineWidth = -space;
                float wordCenter = 0.0F;
                for (int i = 0; i < words.length; i++) {
                    float wordWidth = HudKit.width(font, words[i]);
                    if (i == word) wordCenter = lineWidth + space + wordWidth * MathHelper.clamp(progress - word, 0.0F, 1.0F);
                    lineWidth += space + wordWidth;
                }
                float target = MathHelper.clamp(wordCenter - width * 0.5F, 0.0F, Math.max(0.0F, lineWidth - width));
                lyricOffset += (target - lyricOffset) * ease;
                cursor -= lyricOffset;
            }
            for (int i = 0; i < words.length; i++) {
                cursor += HudStyle.text(matrix, font, words[i], cursor, rowTop, LYRIC_LINE, color) + space;
            }
        }
        scissor.pop();
    }

    public static float wordProgress(MediaLyrics.Line line, long position, long end) {
        String[] words = line.words();
        int chars = 0;
        for (String word : words) chars += word.length() + 1;
        long lineLength = Math.max(1L, end - line.time());
        long span = Math.min(Math.round(lineLength * 0.9D), Math.max(900L, chars * 120L));
        float progress = MathHelper.clamp((position - line.time()) / (float) span, 0.0F, 1.0F) * chars;
        int passed = 0;
        for (int i = 0; i < words.length; i++) {
            int length = words[i].length() + 1;
            if (progress < passed + length) return i + (progress - passed) / length;
            passed += length;
        }
        return words.length;
    }

    private static int mix(int from, int to, float t) {
        float k = MathHelper.clamp(t, 0.0F, 1.0F);
        int a = Math.round(MathHelper.lerp(k, from >>> 24, to >>> 24));
        int r = Math.round(MathHelper.lerp(k, from >> 16 & 0xFF, to >> 16 & 0xFF));
        int g = Math.round(MathHelper.lerp(k, from >> 8 & 0xFF, to >> 8 & 0xFF));
        int b = Math.round(MathHelper.lerp(k, from & 0xFF, to & 0xFF));
        return a << 24 | r << 16 | g << 8 | b;
    }

    private void updateTimeline(MediaInfo info) {
        long now = System.currentTimeMillis();
        String key = info.getTitle() + '\u0000' + info.getArtist();
        long raw = info.getPosition();
        boolean trackChanged = !key.equals(lastTrackKey);
        if (trackChanged) {
            emptyArtworkTicks = 2;
            clearArtwork();
        }
        if (trackChanged || raw != lastRawPosition) {
            long drift = currentPositionMs() - raw * 1000L;
            boolean outOfSecond = drift < -150L || drift > 1150L;
            if (trackChanged || outOfSecond && now >= seekHoldUntilMs && now - exactTimelineAtMs > 3000L) {
                anchorPositionMs = raw * 1000L;
                anchorTimeMs = now;
            }
        } else if (info.getPlaying() != anchorPlaying) {
            anchorPositionMs = currentPositionMs();
            anchorTimeMs = now;
        }
        anchorPlaying = info.getPlaying();
        lastRawPosition = raw;
        lastTrackKey = key;
    }

    protected long currentPositionMs() {
        long position = anchorPositionMs + (anchorPlaying ? System.currentTimeMillis() - anchorTimeMs : 0L);
        return MathHelper.clamp(position, 0L, Math.max(0L, mediaInfo.getDuration() * 1000L));
    }

    private float seekProgressAt(double localMouseX) {
        return barWidth <= 0.0F ? 0.0F : MathHelper.clamp((float) ((localMouseX - barX) / barWidth), 0.0F, 1.0F);
    }

    private boolean isSeekBarHovered(double localMouseX, double localMouseY) {
        return barWidth > 0.0F && localMouseX >= barX - 2.0F && localMouseX <= barX + barWidth + 2.0F
                && localMouseY >= barY - 2.0F && localMouseY <= barY + 3.0F;
    }

    private double localX(double mouseX) {
        float scale = getRenderedScale();
        double center = getX() + getWidth() / 2.0;
        return center + (mouseX - center) / scale;
    }

    private double localY(double mouseY) {
        float scale = getRenderedScale();
        double center = getY() + getHeight() / 2.0;
        return center + (mouseY - center) / scale;
    }

    private void updateArtwork(MediaInfo info) {
        byte[] artworkPng = info.getArtworkPng();
        if (artworkPng != null && artworkPng.length > 0) {
            emptyArtworkTicks = 0;
            int artworkHash = Arrays.hashCode(artworkPng);
            if (artworkHash != lastArtworkHash || !artworkReady) {
                registerArtwork(Identifier.of("recoin", "dynamic/media_" + Integer.toUnsignedString(artworkHash, 16)), artworkPng, artworkHash);
            }
            return;
        }

        BufferedImage image = info.getArtwork();
        if (image != null && image.getWidth() > 1 && image.getHeight() > 1) {
            emptyArtworkTicks = 0;
            int artworkHash = getArtworkHash(image, info);
            if (artworkHash != lastArtworkHash || !artworkReady) {
                registerArtwork(Identifier.of("recoin", "dynamic/media_" + Integer.toUnsignedString(artworkHash, 16)), image, artworkHash);
            }
            return;
        }

        if (++emptyArtworkTicks > 2 && artworkReady) clearArtwork();
    }

    private void clearArtwork() {
        long generation = ++artworkGeneration;
        lastArtworkHash = 0;
        artworkReady = false;
        artworkColor = 0;
        mc.execute(() -> {
            if (generation != artworkGeneration) return;
            if (artwork != null) mc.getTextureManager().destroyTexture(artwork);
            artwork = null;
        });
    }

    private boolean registerArtwork(Identifier id, BufferedImage image, int artworkHash) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!ImageIO.write(image, "png", output)) return false;
            return registerArtwork(id, output.toByteArray(), artworkHash);
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean registerArtwork(Identifier id, byte[] bytes, int artworkHash) {
        try {
            BufferedImage decoded = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            int color = extractArtworkColor(decoded);
            byte[] encoded = bytes;
            if (decoded != null && decoded.getWidth() > 1 && decoded.getHeight() > 1) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                if (ImageIO.write(decoded, "png", output)) {
                    encoded = output.toByteArray();
                }
            }

            ByteBuffer data = BufferUtils.createByteBuffer(encoded.length).put(encoded);
            data.flip();
            NativeImage nativeImage = NativeImage.read(data);
            long generation = ++artworkGeneration;
            mc.execute(() -> {
                if (generation != artworkGeneration) {
                    nativeImage.close();
                    return;
                }
                NativeImageBackedTexture texture = null;
                try {
                    texture = new NativeImageBackedTexture(() -> "recoin_media_artwork", nativeImage);
                    Identifier previous = artwork;
                    mc.getTextureManager().registerTexture(id, texture);
                    artwork = id;
                    lastArtworkHash = artworkHash;
                    artworkColor = color;
                    artworkReady = true;
                    if (previous != null && !previous.equals(id)) mc.getTextureManager().destroyTexture(previous);
                } catch (Exception ignored) {
                    if (texture != null) {
                        try {
                            texture.close();
                        } catch (Exception ignoredClose) {
                        }
                    } else {
                        try {
                            nativeImage.close();
                        } catch (Exception ignoredClose) {
                        }
                    }
                }
            });
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static int extractArtworkColor(BufferedImage image) {
        if (image == null) return 0;
        double red = 0.0D, green = 0.0D, blue = 0.0D, total = 0.0D;
        int stepX = Math.max(1, image.getWidth() / 16);
        int stepY = Math.max(1, image.getHeight() / 16);
        for (int y = 0; y < image.getHeight(); y += stepY) {
            for (int x = 0; x < image.getWidth(); x += stepX) {
                int pixel = image.getRGB(x, y);
                int r = pixel >> 16 & 0xFF;
                int g = pixel >> 8 & 0xFF;
                int b = pixel & 0xFF;
                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                double weight = (pixel >>> 24) / 255.0D * (0.15D + (max - min) / 255.0D) * (0.25D + max / 255.0D);
                red += r * weight;
                green += g * weight;
                blue += b * weight;
                total += weight;
            }
        }
        if (total == 0.0D) return 0;
        return 0xFF000000 | (int) Math.round(red / total) << 16
                | (int) Math.round(green / total) << 8 | (int) Math.round(blue / total);
    }

    private int getArtworkHash(BufferedImage image, MediaInfo info) {
        int hash = 31 * image.getWidth() + image.getHeight();
        int stepX = Math.max(1, image.getWidth() / 8);
        int stepY = Math.max(1, image.getHeight() / 8);
        for (int y = 0; y < image.getHeight(); y += stepY) {
            for (int x = 0; x < image.getWidth(); x += stepX) {
                hash = 31 * hash + image.getRGB(x, y);
            }
        }
        hash = 31 * hash + info.getTitle().hashCode();
        hash = 31 * hash + info.getArtist().hashCode();
        return hash;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isHovered(mouseX, mouseY) && handleControls(localX(mouseX), localY(mouseY))) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void clearMedia() {
        session = null;
        seeking = false;
        mediaInfo = NO_MEDIA;
        anchorPositionMs = 0L;
        anchorTimeMs = System.currentTimeMillis();
        anchorPlaying = false;
        lastRawPosition = -1L;
        lastTrackKey = "";
        windowsArtworkKey = "";
        windowsArtwork = new byte[0];
        windowsArtworkRetryAt = 0L;
        emptyArtworkTicks = 0;
        clearArtwork();
    }

    private boolean handleControls(double mouseX, double mouseY) {
        if (session == null) return false;
        float controlsY = getControlsY();
        if (isControlHovered(mouseX, mouseY, prevX() - 2.0F, controlsY - 1.0F, CONTROL_SIZE + 4.0F)) {
            if (currentPositionMs() > 3000L) {
                anchorPositionMs = 0L;
                anchorTimeMs = System.currentTimeMillis();
                seekHoldUntilMs = anchorTimeMs + 1500L;
            }
            mediaAction("MediaPreviousTrack");
            return true;
        }
        if (isControlHovered(mouseX, mouseY, playX() - 1.0F, controlsY - 1.0F, PLAY_SIZE + 2.0F)) {
            togglePlayingLocally();
            mediaAction("MediaPlayPause");
            return true;
        }
        if (isControlHovered(mouseX, mouseY, nextX() - 2.0F, controlsY - 1.0F, CONTROL_SIZE + 4.0F)) {
            mediaAction("MediaNextTrack");
            return true;
        }
        if (mediaInfo.getDuration() > 0 && isSeekBarHovered(mouseX, mouseY)) {
            seeking = true;
            seekProgress = seekProgressAt(mouseX);
            return true;
        }
        return false;
    }

    private void togglePlayingLocally() {
        MediaInfo info = mediaInfo;
        anchorPositionMs = currentPositionMs();
        anchorTimeMs = System.currentTimeMillis();
        anchorPlaying = !info.getPlaying();
        playHoldUntilMs = anchorTimeMs + 1500L;
        mediaInfo = new MediaInfo(info.getTitle(), info.getArtist(), info.getArtworkPng(), info.getPosition(),
                info.getDuration(), !info.getPlaying());
    }

    private void finishSeek() {
        seeking = false;
        long duration = mediaInfo.getDuration();
        if (duration <= 0) return;
        long now = System.currentTimeMillis();
        long target = Math.round(seekProgress * duration * 1000.0);
        anchorPositionMs = target;
        anchorTimeMs = now;
        seekHoldUntilMs = now + 3000L;
        executorService.submit(() -> {
            if (sendControl(Long.toString(target * 10_000L))) fastPollUntilMs = System.currentTimeMillis() + 2000L;
        });
    }

    private boolean sendControl(String command) {
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                ensureControlProcess();
                controlInput.write(command);
                controlInput.newLine();
                controlInput.flush();
                return true;
            } catch (Throwable ignored) {
                stopControlProcess();
            }
        }
        return false;
    }

    private long[] queryTimeline() {
        if (controlProcess == null || !controlProcess.isAlive()) return null;
        String line = requestControl("t", 400L);
        if (line == null) return null;
        try {
            String[] parts = line.trim().split("[|]");
            if (parts.length != 4) return null;
            long[] values = new long[4];
            for (int i = 0; i < 4; i++) values[i] = Long.parseLong(parts[i]);
            return values;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String requestControl(String tag, long waitMs) {
        String cachedReply = controlReplies.remove(tag);
        if (cachedReply != null) return cachedReply;
        long now = System.currentTimeMillis();
        Long sentAt = controlRequests.get(tag);
        if (sentAt == null || now - sentAt > CONTROL_REPLY_TIMEOUT_MS) {
            if (!sendControl(tag)) return null;
            controlRequests.put(tag, now);
        }
        long deadline = now + waitMs;
        try {
            while (true) {
                long remaining = deadline - System.currentTimeMillis();
                String line = remaining > 0L
                        ? controlOutput.poll(remaining, java.util.concurrent.TimeUnit.MILLISECONDS) : controlOutput.poll();
                if (line == null) return null;
                int separator = line.indexOf(':');
                if (separator <= 0) continue;
                String replyTag = line.substring(0, separator);
                controlRequests.remove(replyTag);
                String reply = line.substring(separator + 1);
                if (replyTag.equals(tag)) return reply;
                if (replyTag.equals("m") || replyTag.equals("a") || replyTag.equals("t")) {
                    controlReplies.put(replyTag, reply);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private List<IMediaSession> queryWindowsSessions() {
        String line = requestControl("m", MEDIA_REPLY_WAIT_MS);
        if (line == null) return null;
        String reply = line.trim();
        if (reply.equals("none")) return List.of();
        String[] parts = reply.split("[|]", -1);
        if (parts.length != 6) return null;
        try {
            String title = decodeControlText(parts[0]);
            String artist = decodeControlText(parts[1]);
            String owner = decodeControlText(parts[2]);
            MediaInfo info = new MediaInfo(title, artist, windowsArtwork(owner + '\u0000' + title + '\u0000' + artist),
                    Long.parseLong(parts[3]) / 1000L, Long.parseLong(parts[4]) / 1000L, parts[5].equals("4"));
            return List.of(new ControlSession(info, owner));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private byte[] windowsArtwork(String key) {
        if (!key.equals(windowsArtworkKey)) {
            windowsArtworkKey = key;
            windowsArtwork = new byte[0];
            windowsArtworkRetryAt = 0L;
        }
        long now = System.currentTimeMillis();
        if (now < windowsArtworkRetryAt) return windowsArtwork;
        windowsArtworkRetryAt = now + ARTWORK_RETRY_MS;
        String reply = requestControl("a", ARTWORK_REPLY_WAIT_MS);
        if (reply != null && !reply.isBlank() && !reply.trim().equals("none")) {
            try {
                String[] parts = reply.trim().split("[|]", -1);
                if (parts.length != 4) return windowsArtwork;
                String receivedKey = decodeControlText(parts[0]) + '\u0000' + decodeControlText(parts[1]) + '\u0000' + decodeControlText(parts[2]);
                if (!key.equals(receivedKey)) {
                    windowsArtworkRetryAt = 0L;
                    return windowsArtwork;
                }
                byte[] bytes = java.util.Base64.getDecoder().decode(parts[3]);
                BufferedImage image = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
                if (image != null && image.getWidth() > 1 && image.getHeight() > 1) windowsArtwork = bytes;
            } catch (java.io.IOException | IllegalArgumentException ignored) {
            }
        }
        return windowsArtwork;
    }

    private static String decodeControlText(String value) {
        return new String(java.util.Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private final class ControlSession implements IMediaSession {
        private final MediaInfo media;
        private final String owner;

        private ControlSession(MediaInfo media, String owner) {
            this.media = media;
            this.owner = owner;
        }

        @Override
        public String getOwner() {
            return owner;
        }

        @Override
        public MediaInfo getMedia() {
            return media;
        }

        @Override
        public void play() {
            sendControl("play");
        }

        @Override
        public void pause() {
            sendControl("pause");
        }

        @Override
        public void playPause() {
            sendControl("toggle");
        }

        @Override
        public void stop() {
            sendControl("stop");
        }

        @Override
        public void next() {
            sendControl("next");
        }

        @Override
        public void previous() {
            sendControl("prev");
        }
    }

    private void applyExactTimeline(MediaInfo info) {
        long[] timeline = queryTimeline();
        if (timeline == null || info.getDuration() <= 0 || Math.abs(timeline[3] / 1000L - info.getDuration()) > 1L) return;
        long now = System.currentTimeMillis();
        exactTimelineAtMs = now;
        if (now < seekHoldUntilMs) return;
        long position = timeline[0] + (timeline[2] == 4L ? Math.max(0L, now - timeline[1]) : 0L);
        if (Math.abs(position - currentPositionMs()) > TIMELINE_SYNC_MS) {
            anchorPositionMs = position;
            anchorTimeMs = now;
        }
    }

    private void ensureControlProcess() throws java.io.IOException {
        if (controlProcess != null && controlProcess.isAlive()) return;
        String script =
                "Add-Type -AssemblyName System.Runtime.WindowsRuntime;" + "\n" +
                "Add-Type -AssemblyName System.Drawing;" + "\n" +
                "$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0];" + "\n" +
                "function Await($op, [Type]$type) { $task = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $task.Wait(-1) | Out-Null; $task.Result }" + "\n" +
                "function B64([string]$text) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes([string]$text)) }" + "\n" +
                "[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime] | Out-Null;" + "\n" +
                "[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime] | Out-Null;" + "\n" +
                "[Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime] | Out-Null;" + "\n" +
                "$randomAccessType = [Windows.Storage.Streams.IRandomAccessStream,Windows.Storage.Streams,ContentType=WindowsRuntime];" + "\n" +
                "[Windows.Storage.Streams.DataReader,Windows.Storage.Streams,ContentType=WindowsRuntime] | Out-Null;" + "\n" +
                "$manager = $null; $nextManagerTry = [DateTime]::MinValue; $selected = $null; $props = $null;" + "\n" +
                "function Manager { if ($script:manager -eq $null -and [DateTime]::Now -ge $script:nextManagerTry) {" + "\n" +
                "    $script:nextManagerTry = [DateTime]::Now.AddSeconds(30);" + "\n" +
                "    $script:manager = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]) };" + "\n" +
                "  $script:manager }" + "\n" +
                "while (($line = [Console]::In.ReadLine()) -ne $null) {" + "\n" +
                "  try {" + "\n" +
                "    if ($line -eq 'm') {" + "\n" +
                "      $selected = $null; $props = $null; $current = Manager;" + "\n" +
                "      if ($current -ne $null) { foreach ($candidate in $current.GetSessions()) {" + "\n" +
                "        $media = Await ($candidate.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]);" + "\n" +
                "        if ($media -eq $null -or (-not $media.Title -and -not $media.Artist)) { continue }" + "\n" +
                "        $playing = [int]$candidate.GetPlaybackInfo().PlaybackStatus -eq 4;" + "\n" +
                "        if ($selected -eq $null -or $playing) { $selected = $candidate; $props = $media }" + "\n" +
                "        if ($playing) { break }" + "\n" +
                "      } }" + "\n" +
                "      if ($selected -eq $null) { [Console]::Out.WriteLine('m:none') } else {" + "\n" +
                "        $timeline = $selected.GetTimelineProperties(); $playback = $selected.GetPlaybackInfo();" + "\n" +
                "        [Console]::Out.WriteLine('m:' + (B64 $props.Title) + '|' + (B64 $props.Artist) + '|' + (B64 $selected.SourceAppUserModelId) + '|' + [string][long]$timeline.Position.TotalMilliseconds + '|' + [string][long]$timeline.EndTime.TotalMilliseconds + '|' + [string][int]$playback.PlaybackStatus) }" + "\n" +
                "    } elseif ($line -eq 'a') {" + "\n" +
                "      $props = if ($selected -ne $null) { Await ($selected.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]) } else { $null };" + "\n" +
                "      if ($props -eq $null -or $props.Thumbnail -eq $null) { [Console]::Out.WriteLine('a:none') } else {" + "\n" +
                "        $stream = Await ($props.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType]);" + "\n" +
                "        $reader = $null; $source = $null; $image = $null; $target = $null;" + "\n" +
                "        try {" + "\n" +
                "          $size = [uint32]$randomAccessType.GetProperty('Size').GetValue($stream);" + "\n" +
                "          $artInput = $randomAccessType.GetMethod('GetInputStreamAt').Invoke($stream, @([UInt64]0));" + "\n" +
                "          $reader = [Windows.Storage.Streams.DataReader]::new($artInput);" + "\n" +
                "          Await ($reader.LoadAsync($size)) ([uint32]) | Out-Null;" + "\n" +
                "          $bytes = New-Object byte[] $size; $reader.ReadBytes($bytes);" + "\n" +
                "          $source = New-Object IO.MemoryStream(,$bytes); $image = [Drawing.Image]::FromStream($source); $target = New-Object IO.MemoryStream;" + "\n" +
                "          $image.Save($target, [Drawing.Imaging.ImageFormat]::Png);" + "\n" +
                "          [Console]::Out.WriteLine('a:' + (B64 $selected.SourceAppUserModelId) + '|' + (B64 $props.Title) + '|' + (B64 $props.Artist) + '|' + [Convert]::ToBase64String($target.ToArray()))" + "\n" +
                "        } finally {" + "\n" +
                "          if ($image -ne $null) { $image.Dispose() }; if ($target -ne $null) { $target.Dispose() }; if ($source -ne $null) { $source.Dispose() };" + "\n" +
                "          if ($reader -ne $null) { $reader.Dispose() }; [IDisposable].GetMethod('Dispose').Invoke($stream, @());" + "\n" +
                "        } }" + "\n" +
                "    } elseif ($line -eq 't') {" + "\n" +
                "      if ($selected -eq $null) { [Console]::Out.WriteLine('t:none') } else {" + "\n" +
                "        $timeline = $selected.GetTimelineProperties(); $playback = $selected.GetPlaybackInfo();" + "\n" +
                "        [Console]::Out.WriteLine('t:' + [string][long]$timeline.Position.TotalMilliseconds + '|' + [string][long]$timeline.LastUpdatedTime.ToUnixTimeMilliseconds() + '|' + [string][int]$playback.PlaybackStatus + '|' + [string][long]$timeline.EndTime.TotalMilliseconds) }" + "\n" +
                "    } elseif ($selected -ne $null) {" + "\n" +
                "      switch ($line) {" + "\n" +
                "        'toggle' { Await ($selected.TryTogglePlayPauseAsync()) ([bool]) | Out-Null }" + "\n" +
                "        'play' { Await ($selected.TryPlayAsync()) ([bool]) | Out-Null }" + "\n" +
                "        'pause' { Await ($selected.TryPauseAsync()) ([bool]) | Out-Null }" + "\n" +
                "        'stop' { Await ($selected.TryStopAsync()) ([bool]) | Out-Null }" + "\n" +
                "        'next' { Await ($selected.TrySkipNextAsync()) ([bool]) | Out-Null }" + "\n" +
                "        'prev' { Await ($selected.TrySkipPreviousAsync()) ([bool]) | Out-Null }" + "\n" +
                "        default { Await ($selected.TryChangePlaybackPositionAsync([long]$line)) ([bool]) | Out-Null }" + "\n" +
                "      }" + "\n" +
                "    }" + "\n" +
                "  } catch { if ($line -eq 'm' -or $line -eq 'a' -or $line -eq 't') { [Console]::Out.WriteLine($line + ':none') } }" + "\n" +
                "  [Console]::Out.Flush()" + "\n" +
                "}";
        Process process = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", script)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        controlRequests.clear();
        controlReplies.clear();
        controlOutput.clear();
        controlProcess = process;
        controlInput = new java.io.BufferedWriter(new java.io.OutputStreamWriter(process.getOutputStream(),
                StandardCharsets.UTF_8));
        java.util.concurrent.BlockingQueue<String> output = controlOutput;
        Thread reader = new Thread(() -> {
            try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(
                    process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) output.offer(line);
            } catch (java.io.IOException ignored) {
            }
        }, "Recoin-MediaControl");
        reader.setDaemon(true);
        reader.start();
    }

    private void stopControlProcess() {
        if (controlProcess != null) controlProcess.destroy();
        controlProcess = null;
        controlInput = null;
    }

    private void warmUpControlProcess() {
        if (controlProcess != null && controlProcess.isAlive()) return;
        try {
            ensureControlProcess();
        } catch (Throwable ignored) {
            stopControlProcess();
        }
    }

    private void mediaAction(String key) {
        IMediaSession current = session;
        executorService.submit(() -> {
            if (current != null) {
                try {
                    switch (key) {
                        case "MediaPlayPause" -> current.playPause();
                        case "MediaNextTrack" -> current.next();
                        default -> current.previous();
                    }
                    fastPollUntilMs = System.currentTimeMillis() + 3000L;
                    return;
                } catch (Throwable ignored) {
                }
            }
            sendMediaKey(key);
        });
    }

    protected void sendMediaKey(String key) {
        executorService.submit(() -> {
            try {
                String script =
                        "$code = @'" + "\n" +
                        "using System; using System.Runtime.InteropServices;" + "\n" +
                        "public class MK { [DllImport(\"user32.dll\")] public static extern void keybd_event(byte k, byte s, uint f, UIntPtr e); }" + "\n" +
                        "'@;" + "\n" +
                        "Add-Type -TypeDefinition $code -Language CSharp;" + "\n" +
                        (key.equals("MediaPlayPause") ? "$k = 0xB3;" :
                         key.equals("MediaNextTrack") ? "$k = 0xB0;" :
                         "$k = 0xB1;") + "\n" +
                        "[MK]::keybd_event($k, 0, 0, [UIntPtr]::Zero);" + "\n" +
                        "[MK]::keybd_event($k, 0, 2, [UIntPtr]::Zero);";
                new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", script)
                        .redirectErrorStream(true).start().waitFor(3, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Throwable ignored) {}
        });
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (seeking && button == 0) {
            seekProgress = seekProgressAt(localX(mouseX));
            finishSeek();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private float playX() {
        return getX() + PANEL_WIDTH / 2.0F - PLAY_SIZE / 2.0F;
    }

    private float prevX() {
        return playX() - CONTROL_GAP - CONTROL_SIZE;
    }

    private float nextX() {
        return playX() + PLAY_SIZE + CONTROL_GAP;
    }

    private float getControlsY() {
        return getY() + PAD_Y + COVER + 2.5F + 1.0F + 2.5F;
    }

    private boolean isControlHovered(double mouseX, double mouseY, float x, float y, float size) {
        return mouseX >= x && mouseX <= x + size && mouseY >= y && mouseY <= y + size;
    }
}
