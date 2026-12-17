package ru.recoin.implement.features.modules.render.custommodels;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.implement.features.modules.render.cosmetics.Cosmetics;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class FiguraPlayerModelRenderer {
    private static final float DEG = (float) Math.PI / 180;
    private static final Map<String, Asset> ASSETS = new HashMap<>();
    private static final Set<String> FAILED = new HashSet<>();

    private FiguraPlayerModelRenderer() {
    }

    static boolean render(String name, PlayerEntityModel vanilla, PlayerEntityRenderState state,
                          MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, int color) {
        Asset asset = asset(name);
        if (asset == null) return false;
        Frame frame = pose(asset.model, vanilla, state);
        if (asset.frames.size() >= 128 && !asset.frames.containsKey(state.id)) {
            asset.frames.remove(asset.frames.keySet().iterator().next());
        }
        asset.frames.put(state.id, frame);
        RenderLayer[] layers = asset.layers();
        matrices.push();
        vanilla.getRootPart().applyTransform(matrices);
        baseTransform(matrices);
        for (int texture = 0; texture < layers.length; texture++) {
            int index = texture;
            queue.submitCustom(matrices, layers[index], (entry, consumer) -> emit(asset.model, frame, entry, consumer, index, light, overlay, color));
        }
        matrices.pop();
        return true;
    }

    static boolean setArmAngle(String name, PlayerEntityRenderState state, Arm arm, MatrixStack matrices) {
        Asset asset = asset(name);
        if (asset == null) return false;
        Frame frame = asset.frames.get(state.id);
        if (frame == null) return false;
        String target = arm == Arm.LEFT ? "LeftArm" : "RightArm";
        String hand = arm == Arm.LEFT ? "LeftItemPivot" : "RightItemPivot";
        int armIndex = -1, handIndex = -1;
        for (int index = 0; index < asset.model.nodes.size(); index++) {
            FiguraModel.Node node = asset.model.nodes.get(index);
            if (!frame.visible[index]) continue;
            if (node.part().equals(target)) armIndex = index;
            if (node.part().equals(hand)) handIndex = index;
        }
        int selected = handIndex >= 0 ? handIndex : armIndex;
        if (selected < 0) return false;
        matrices.multiplyPositionMatrix(frame.root);
        baseTransform(matrices);
        matrices.multiplyPositionMatrix(frame.transforms[selected]);
        Vector3f pivot = asset.model.nodes.get(selected).pivot();
        matrices.translate(pivot.x, pivot.y, pivot.z);
        matrices.scale(-16, -16, 16);
        if (handIndex >= 0) {
            matrices.translate(arm == Arm.LEFT ? -0.0625F : 0.0625F, -0.625F, 0.125F);
        }
        return true;
    }

    private static Asset asset(String name) {
        String id = switch (name) {
            case Cosmetics.PETER -> "peter-griffin";
            case Cosmetics.ARIA -> "aria";
            default -> null;
        };
        if (id == null || FAILED.contains(id)) return null;
        Asset existing = ASSETS.get(id);
        if (existing != null) return existing;
        try {
            Asset loaded = new Asset(FiguraModel.load(id));
            ASSETS.put(id, loaded);
            return loaded;
        } catch (IOException | RuntimeException exception) {
            FAILED.add(id);
            LoggerUtil.error("Unable to load Figura player model " + id, exception);
            return null;
        }
    }

    private static void baseTransform(MatrixStack matrices) {
        matrices.translate(0, 1.5F, 0);
        matrices.scale(-0.0625F, -0.0625F, 0.0625F);
    }

    private static Frame pose(FiguraModel model, PlayerEntityModel vanilla, PlayerEntityRenderState state) {
        int count = model.nodes.size();
        Matrix4f[] transforms = new Matrix4f[count];
        Matrix3f[] normals = new Matrix3f[count];
        boolean[] visible = new boolean[count];
        float[] times = animationTimes(model, state);
        Vector3f rotation = new Vector3f(), position = new Vector3f(), scale = new Vector3f();
        boolean aria = model.id.equals("aria");
        boolean peterOverride = model.id.equals("peter-griffin") && times.length > 2 && times[2] >= 0;
        for (int index = 0; index < count; index++) {
            FiguraModel.Node node = model.nodes.get(index);
            Matrix4f matrix = node.parent() < 0 ? new Matrix4f() : new Matrix4f(transforms[node.parent()]);
            visible[index] = node.visible() && (node.parent() < 0 || visible[node.parent()]);
            rotation.set(node.rotation());
            position.zero();
            scale.set(1);
            ModelPart part = vanillaPart(vanilla, node.part());
            if (part != null && !peterOverride) {
                float strength = aria && node.part().endsWith("Arm") ? 0.7F : aria && node.part().endsWith("Leg") ? 0.8F : 1;
                rotation.add(-part.pitch / DEG * strength, -part.yaw / DEG, part.roll / DEG);
                Vector3f offset = vanillaOrigin(node.part());
                position.add(-(part.originX - offset.x), -(part.originY - offset.y), part.originZ - offset.z);
            }
            if (aria) animateAria(node, rotation, position, vanilla, state);
            for (FiguraModel.Channel channel : node.channels()) {
                if (channel.animation() >= times.length || times[channel.animation()] < 0) continue;
                Vector3f value = channel.sample(times[channel.animation()]);
                switch (channel.type()) {
                    case "rot", "grot" -> rotation.add(value);
                    case "pos" -> position.add(value);
                    case "scl" -> scale.mul(value);
                    default -> { }
                }
            }
            Vector3f pivot = node.pivot();
            matrix.translate(pivot.x + position.x, pivot.y + position.y, pivot.z + position.z);
            if (node.mesh()) matrix.rotateXYZ(rotation.x * DEG, rotation.y * DEG, rotation.z * DEG);
            else matrix.rotateZYX(rotation.z * DEG, rotation.y * DEG, rotation.x * DEG);
            matrix.scale(scale).translate(-pivot.x, -pivot.y, -pivot.z);
            transforms[index] = matrix;
            normals[index] = matrix.normal(new Matrix3f());
        }
        MatrixStack root = new MatrixStack();
        vanilla.getRootPart().applyTransform(root);
        return new Frame(transforms, normals, visible, new Matrix4f(root.peek().getPositionMatrix()));
    }

    private static void animateAria(FiguraModel.Node node, Vector3f rotation, Vector3f position,
                                    PlayerEntityModel vanilla, PlayerEntityRenderState state) {
        float seconds = state.age / 20;
        if (node.name().equals("head")) rotation.add(-vanilla.head.pitch / DEG * 0.8F, -vanilla.head.yaw / DEG * 0.8F, vanilla.head.roll / DEG);
        if (node.name().equals("body") && node.part().isEmpty()) rotation.add(-vanilla.head.pitch / DEG * 0.2F, -vanilla.head.yaw / DEG * 0.2F, 0);
        if (node.name().equals("whole")) position.y += (float) Math.sin(Math.abs(vanilla.rightLeg.pitch) * 0.82F) * 1.5F;
        if (node.name().equals("iris") || node.name().equals("iris2")) position.add(-vanilla.head.yaw * 0.45F, -vanilla.head.pitch * 0.55F, 0);
        if (node.name().contains("hair") || node.name().equals("bh1") || node.name().equals("bh2")) {
            rotation.x += (float) Math.sin(seconds * 2.2F + node.pivot().y) * (1.5F + Math.abs(vanilla.rightLeg.pitch) * 2);
            rotation.z += (float) Math.sin(seconds * 1.6F + node.pivot().x) * 1.2F;
        }
        if (node.name().equals("w1")) rotation.y += vanilla.rightLeg.pitch / DEG * 0.2F;
        if (node.name().equals("w2")) rotation.y -= vanilla.rightLeg.pitch / DEG * 0.2F;
    }

    private static float[] animationTimes(FiguraModel model, PlayerEntityRenderState state) {
        float[] times = new float[model.animations.size()];
        java.util.Arrays.fill(times, -1);
        float seconds = state.age / 20;
        if (model.id.equals("peter-griffin")) {
            String pose = Cosmetics.getInstance().getPeterPose().getSelected();
            times[0] = 0;
            if (state.isInSneakingPose) times[1] = 0;
            if (pose.equals("Смерть")) times[2] = 0;
            if (pose.equals("Танец")) times[3] = seconds % 0.5F;
        } else if (model.id.equals("aria")) {
            float[] speeds = {0.3F, 0.15F, 0.3F, 0.2F};
            for (int index = 0; index < speeds.length; index++) {
                float length = model.animations.get(index).length();
                if (length > 0) times[index] = seconds * speeds[index] % length;
            }
            float blink = (seconds + Math.floorMod(state.id, 31) * 0.17F) % 7;
            if (blink < model.animations.get(4).length()) times[4] = blink;
        }
        return times;
    }

    private static ModelPart vanillaPart(PlayerEntityModel model, String part) {
        return switch (part) {
            case "Head" -> model.head;
            case "Body" -> model.body;
            case "LeftArm" -> model.leftArm;
            case "RightArm" -> model.rightArm;
            case "LeftLeg" -> model.leftLeg;
            case "RightLeg" -> model.rightLeg;
            default -> null;
        };
    }

    private static Vector3f vanillaOrigin(String part) {
        return switch (part) {
            case "LeftArm" -> new Vector3f(5, 2, 0);
            case "RightArm" -> new Vector3f(-5, 2, 0);
            case "LeftLeg" -> new Vector3f(1.9F, 12, 0);
            case "RightLeg" -> new Vector3f(-1.9F, 12, 0);
            default -> new Vector3f();
        };
    }

    private static void emit(FiguraModel model, Frame frame, MatrixStack.Entry entry, VertexConsumer consumer,
                             int texture, int light, int overlay, int color) {
        Vector3f position = new Vector3f();
        Vector3f normal = new Vector3f();
        for (int index = 0; index < model.nodes.size(); index++) {
            if (!frame.visible[index]) continue;
            float[][] geometry = model.nodes.get(index).geometry();
            for (int layer = 0; layer < geometry.length; layer++) {
                if (texture >= 0 && texture != layer) continue;
                float[] data = geometry[layer];
                for (int quad = 0; quad < data.length; quad += FiguraModel.STRIDE) {
                    normal.set(data[quad + 20], data[quad + 21], data[quad + 22]);
                    frame.normals[index].transform(normal).normalize();
                    for (int vertex = 0; vertex < 4; vertex++) {
                        int offset = quad + vertex * 5;
                        position.set(data[offset], data[offset + 1], data[offset + 2]);
                        frame.transforms[index].transformPosition(position);
                        consumer.vertex(entry, position.x, position.y, position.z).color(color)
                                .texture(data[offset + 3], data[offset + 4]).overlay(overlay).light(light)
                                .normal(entry, normal.x, normal.y, normal.z);
                    }
                }
            }
        }
    }

    private record Frame(Matrix4f[] transforms, Matrix3f[] normals, boolean[] visible, Matrix4f root) { }

    private static final class Asset {
        final FiguraModel model;
        final Map<Integer, Frame> frames = new HashMap<>();
        private RenderLayer[] layers;

        Asset(FiguraModel model) {
            this.model = model;
        }

        RenderLayer[] layers() {
            if (layers != null) return layers;
            layers = new RenderLayer[model.textures.size()];
            for (int index = 0; index < layers.length; index++) {
                Identifier texture = Identifier.of("recoin", "figura/" + model.id + "/" + index);
                try {
                    NativeImage image = NativeImage.read(model.textures.get(index).png());
                    MinecraftClient.getInstance().getTextureManager().registerTexture(texture,
                            new NativeImageBackedTexture(() -> "Recoin Figura " + model.id, image));
                } catch (IOException exception) {
                    throw new IllegalStateException("Invalid Figura texture " + texture, exception);
                }
                layers[index] = RenderLayers.entityTranslucent(texture);
            }
            return layers;
        }
    }
}
