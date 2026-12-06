package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Fx3D;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

public final class CustomTargetESP extends TargetFx {
    private static final int MAX_EDGE = 1024;
    private static final int BACKGROUND_TOLERANCE = 30;
    private final Identifier photo;
    private final Identifier glowMask;

    private boolean picking;
    private String imagePath;
    private boolean removeBackground;
    private CompletableFuture<BufferedImage> pending;
    private float aspect = 1.0F;
    private boolean textureLoaded;
    private String axis = "Выкл";
    private float speed;
    private float glow;
    private Vec3d center = Vec3d.ZERO;
    private float targetHeight;
    private float rotation;
    private float fade;

    public CustomTargetESP() {
        this("target/custom_photo");
    }

    public CustomTargetESP(String texturePath) {
        photo = Identifier.of("recoin", texturePath);
        glowMask = Identifier.of("recoin", texturePath + "_glow");
    }

    public void chooseImage(Consumer<String> onChosen) {
        if (picking) return;
        picking = true;
        Thread.ofPlatform().daemon().name("Recoin target photo picker").start(() -> {
            String selected = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(3);
                filters.put(stack.UTF8("*.png")).put(stack.UTF8("*.jpg")).put(stack.UTF8("*.jpeg")).flip();
                selected = TinyFileDialogs.tinyfd_openFileDialog("Выбрать фотографию для Target ESP", null,
                        filters, "PNG, JPEG", false);
            } catch (RuntimeException | LinkageError error) {
                mc.execute(() -> showMessage("Не удалось открыть окно выбора файла."));
            } finally {
                String path = selected;
                mc.execute(() -> {
                    picking = false;
                    if (path != null) {
                        imagePath = null;
                        onChosen.accept(path);
                    }
                });
            }
        });
    }

    public void configure(String path, boolean removeBackground, String axis, float speed, float glow) {
        this.axis = axis;
        this.speed = speed;
        this.glow = glow;
        String file = path == null ? "" : path;
        if (!file.equals(imagePath) || this.removeBackground != removeBackground) {
            unloadImage();
            imagePath = file;
            this.removeBackground = removeBackground;
            if (!file.isBlank()) {
                pending = CompletableFuture.supplyAsync(() -> {
                    try {
                        return readImage(Path.of(file), removeBackground);
                    } catch (IOException exception) {
                        throw new CompletionException(exception);
                    }
                });
            }
        }
        if (pending != null && pending.isDone()) {
            try {
                upload(pending.join());
            } catch (RuntimeException exception) {
                showMessage("Не удалось загрузить фотографию. Проверь файл PNG или JPEG и выбери его снова.");
            } finally {
                pending = null;
            }
        }
    }

    public void unloadImage() {
        if (pending != null) {
            pending.cancel(false);
            pending = null;
        }
        if (textureLoaded) {
            mc.getTextureManager().destroyTexture(photo);
            mc.getTextureManager().destroyTexture(glowMask);
            textureLoaded = false;
        }
        imagePath = null;
    }

    private void upload(BufferedImage image) {
        registerTexture(photo, image, false);
        try {
            registerTexture(glowMask, image, true);
        } catch (RuntimeException | Error exception) {
            mc.getTextureManager().destroyTexture(photo);
            throw exception;
        }
        textureLoaded = true;
        aspect = (float) image.getWidth() / image.getHeight();
    }

    private void registerTexture(Identifier id, BufferedImage image, boolean mask) {
        int width = image.getWidth();
        int height = image.getHeight();
        NativeImage nativeImage = new NativeImage(width, height, false);
        NativeImageBackedTexture texture = null;
        try {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int argb = image.getRGB(x, y);
                    nativeImage.setColorArgb(x, y, mask ? argb | 0x00FFFFFF : argb);
                }
            }
            texture = new NativeImageBackedTexture(id::toString, nativeImage);
            mc.getTextureManager().registerTexture(id, texture);
        } catch (RuntimeException | Error exception) {
            if (texture == null) nativeImage.close();
            else texture.close();
            throw exception;
        }
    }

    private static BufferedImage readImage(Path file, boolean removeBackground) throws IOException {
        if (!Files.isRegularFile(file)) throw new IOException("Image file does not exist");
        try (ImageInputStream input = ImageIO.createImageInputStream(file.toFile())) {
            if (input == null) throw new IOException("Cannot open image");
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Unsupported image");
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("png") && !format.equalsIgnoreCase("jpeg")) {
                    throw new IOException("Expected PNG or JPEG");
                }
                reader.setInput(input, true, true);
                int edge = Math.max(reader.getWidth(0), reader.getHeight(0));
                int sampling = Math.ceilDiv(edge, MAX_EDGE);
                var params = reader.getDefaultReadParam();
                params.setSourceSubsampling(sampling, sampling, 0, 0);
                BufferedImage image = reader.read(0, params);
                return removeBackground ? removeEdgeBackground(image) : image;
            } finally {
                reader.dispose();
            }
        }
    }

    private static BufferedImage removeEdgeBackground(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        int[] corners = {pixels[0], pixels[width - 1], pixels[pixels.length - width], pixels[pixels.length - 1]};
        if ((corners[0] >>> 24) == 0 && (corners[1] >>> 24) == 0
                && (corners[2] >>> 24) == 0 && (corners[3] >>> 24) == 0) return image;
        int[] queue = new int[pixels.length];
        int end = 0;
        for (int x = 0; x < width; x++) {
            end = enqueue(x, pixels, corners, queue, end);
            end = enqueue(x + (height - 1) * width, pixels, corners, queue, end);
        }
        for (int y = 0; y < height; y++) {
            end = enqueue(y * width, pixels, corners, queue, end);
            end = enqueue(y * width + width - 1, pixels, corners, queue, end);
        }
        for (int head = 0; head < end; head++) {
            int index = queue[head];
            if (index % width > 0) end = enqueue(index - 1, pixels, corners, queue, end);
            if (index % width < width - 1) end = enqueue(index + 1, pixels, corners, queue, end);
            if (index >= width) end = enqueue(index - width, pixels, corners, queue, end);
            if (index < pixels.length - width) end = enqueue(index + width, pixels, corners, queue, end);
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    private static int enqueue(int index, int[] pixels, int[] corners, int[] queue, int end) {
        int pixel = pixels[index];
        if ((pixel >>> 24) == 0) return end;
        for (int corner : corners) {
            if ((corner >>> 24) < 128) continue;
            if (Math.abs((pixel >> 16 & 255) - (corner >> 16 & 255)) <= BACKGROUND_TOLERANCE
                    && Math.abs((pixel >> 8 & 255) - (corner >> 8 & 255)) <= BACKGROUND_TOLERANCE
                    && Math.abs((pixel & 255) - (corner & 255)) <= BACKGROUND_TOLERANCE) {
                pixels[index] = pixel & 0xFFFFFF;
                queue[end++] = index;
                break;
            }
        }
        return end;
    }

    private void showMessage(String message) {
        mc.inGameHud.getChatHud().addMessage(Text.literal("[Target ESP] " + message));
    }

    @Override
    protected void onAttach(LivingEntity target) {
        rotation = 0.0F;
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        this.center = center.add(0.0, height * 0.5F, 0.0);
        targetHeight = height;
        if (!"Выкл".equals(axis)) rotation = (rotation + dt * speed * MathHelper.TAU) % MathHelper.TAU;
    }

    @Override
    protected void onRelease() {
        fade = appear;
    }

    @Override
    protected boolean tickReleased(float dt) {
        fade -= dt * 3.0F;
        return fade > 0.0F;
    }

    @Override
    protected void render(MatrixStack matrices) {
        if (!textureLoaded) return;
        float alpha = attached == null ? fade : appear;
        float height = Math.min(targetHeight * 0.56F, targetHeight * 0.90F / aspect);
        float width = height * aspect;
        if (glow > 0.0F && Fx3D.begin(matrices, glowMask, true, false)) {
            try {
                float spread = Math.max(width, height) * (0.025F + glow * 0.035F);
                int color = ColorUtil.getClientColor();
                for (int i = 0; i < 8; i++) {
                    float angle = i * MathHelper.TAU / 8;
                    Matrix4f matrix = photoMatrix().translate(MathHelper.cos(angle) * spread,
                            MathHelper.sin(angle) * spread, 0.0F);
                    Fx3D.quad(matrix, width, height, 0.0F, 0.0F, 1.0F, 1.0F, color, alpha * glow * 0.10F);
                }
            } finally {
                Fx3D.end();
            }
        }
        if (Fx3D.begin(matrices, photo, false, false)) {
            try {
                Fx3D.quad(photoMatrix(), width, height, 0.0F, 0.0F, 1.0F, 1.0F, 0xFFFFFFFF, alpha);
            } finally {
                Fx3D.end();
            }
        }
    }

    private Matrix4f photoMatrix() {
        Matrix4f matrix = Fx3D.at(center.x, center.y, center.z)
                .rotate(mc.gameRenderer.getCamera().getRotation());
        return switch (axis) {
            case "X" -> matrix.rotateX(rotation);
            case "Y" -> matrix.rotateY(rotation);
            case "Z" -> matrix.rotateZ(rotation);
            default -> matrix;
        };
    }

    @Override
    protected void clear() {
        fade = 0.0F;
    }
}
