package ru.recoin.common.util.render.effects;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.mixins.EntityRenderManagerAccessor;
import ru.recoin.mixins.LivingEntityRendererAccessor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

final class KillEffectModel {
    static final float VOXEL_SIZE = 0.085F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private final List<Layer> layers;

    private KillEffectModel(List<Layer> layers) {
        this.layers = layers;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static KillEffectModel capture(MinecraftClient client, LivingEntity entity, KillEffectStyle style, long seed) {
        if (!(client.getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer renderer)) return null;
        LivingEntityRenderState state = (LivingEntityRenderState) renderer.createRenderState();
        renderer.updateRenderState(entity, state, client.getRenderTickCounter().getTickProgress(false));
        state.deathTime = 0.0F;
        var model = renderer.getModel();
        model.setAngles(state);
        MatrixStack stack = new MatrixStack();
        var offset = renderer.getPositionOffset(state);
        stack.translate(offset.x, offset.y, offset.z);
        stack.scale(state.baseScale, state.baseScale, state.baseScale);
        var transforms = (LivingEntityRendererAccessor) renderer;
        transforms.recoin$setupTransforms(state, stack, state.bodyYaw, state.baseScale);
        stack.scale(-1.0F, -1.0F, 1.0F);
        transforms.recoin$scale(state, stack);
        stack.translate(0.0F, -1.501F, 0.0F);
        List<Surface> body = surfaces(model.getRootPart(), stack);
        if (body.isEmpty()) return null;
        List<Layer> layers = new ArrayList<>();
        layers.add(layer(renderer.getTexture(state), body, style, seed, WHITE));
        if (state instanceof BipedEntityRenderState biped) {
            for (Object feature : renderer.features) {
                if (!(feature instanceof ArmorFeatureRenderer armor)) continue;
                var loader = ((EntityRenderManagerAccessor) client.getEntityRenderDispatcher()).recoin$getEquipmentModelLoader();
                for (EquipmentSlot slot : ARMOR_SLOTS) {
                    var item = entity.getEquippedStack(slot);
                    var equippable = item.get(DataComponentTypes.EQUIPPABLE);
                    if (equippable == null || !ArmorFeatureRenderer.hasModel(equippable, slot)) continue;
                    var type = armor.usesInnerModel(slot) ? EquipmentModel.LayerType.HUMANOID_LEGGINGS : EquipmentModel.LayerType.HUMANOID;
                    var equipment = loader.get(equippable.assetId().orElseThrow()).getLayers(type);
                    if (equipment.isEmpty()) continue;
                    var armorModel = armor.getModel(biped, slot);
                    armorModel.setAngles(biped);
                    List<Surface> armorSurfaces = surfaces(armorModel.getRootPart(), stack);
                    if (armorSurfaces.isEmpty()) continue;
                    for (EquipmentModel.Layer part : equipment) {
                        int tint = part.dyeable().map(dye -> DyedColorComponent.getColor(item, dye.colorWhenUndyed().orElse(0)))
                                .orElse(WHITE);
                        if (tint != 0) {
                            layers.add(layer(part.getFullTextureId(type), armorSurfaces, style, seed, tint));
                        }
                    }
                }
                break;
            }
        }
        return new KillEffectModel(List.copyOf(layers));
    }

    private static List<Surface> surfaces(ModelPart root, MatrixStack stack) {
        List<Surface> surfaces = new ArrayList<>();
        root.forEachCuboid(stack, (entry, path, index, cuboid) -> {
            ModelPart part = root;
            for (String name : path.split("/")) {
                if (name.isEmpty()) continue;
                if (!part.visible || !part.hasChild(name)) return;
                part = part.getChild(name);
            }
            if (!part.visible || part.hidden) return;
            Matrix4f matrix = entry.getPositionMatrix();
            Vector3f pivot = matrix.transformPosition((cuboid.minX + cuboid.maxX) / 32.0F,
                    (cuboid.minY + cuboid.maxY) / 32.0F, (cuboid.minZ + cuboid.maxZ) / 32.0F, new Vector3f());
            for (ModelPart.Quad side : cuboid.sides) {
                if (side == null) continue;
                Point[] points = new Point[4];
                for (int i = 0; i < points.length; i++) {
                    ModelPart.Vertex vertex = side.vertices()[i];
                    Vector3f position = matrix.transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), new Vector3f());
                    points[i] = new Point(position, vertex.u(), vertex.v());
                }
                surfaces.add(new Surface(points, pivot));
            }
        });
        return surfaces;
    }

    List<Layer> layers() {
        return layers;
    }

    private static Layer layer(Identifier texture, List<Surface> surfaces, KillEffectStyle style, long seed, int tint) {
        KillEffectMesh form = switch (style) {
            case SEVER -> null;
            case SHAHED -> makePose(surfaces, tint);
            default -> makeForm(surfaces, style, new Random(seed), tint);
        };
        return new Layer(texture, surfaces, tint, form);
    }

    private static KillEffectMesh makePose(List<Surface> surfaces, int tint) {
        KillEffectMesh mesh = new KillEffectMesh();
        for (Surface surface : surfaces) {
            KillEffectMesh.quad((u, v) -> {
                Point point = surface.at(u, v);
                vertex(mesh, point.position, point.u, point.v, surface.pivot, 0, 0, 0, 0, null, tint);
            });
        }
        return mesh;
    }

    static KillEffectMesh sever(Layer layer, float age, long seed) {
        KillEffectMesh mesh = new KillEffectMesh();
        for (Surface surface : layer.surfaces) {
            Vector3f pivot = surface.pivot;
            float side = pivot.x >= 0.0F ? 1.0F : -1.0F;
            float separation = 0.8F + 0.4F * (float) Math.sin(pivot.y * 16.0F + (seed & 255));
            Matrix4f pose = new Matrix4f().translation(pivot.x + side * age * separation,
                    Math.max(0.05F, pivot.y + 1.4F * age - 4.8F * age * age), pivot.z + age * 0.3F)
                    .rotateZ(side * age * 4.5F).rotateY(age * separation).translate(-pivot.x, -pivot.y, -pivot.z);
            KillEffectMesh.quad((u, v) -> {
                Point point = surface.at(u, v);
                Vector3f p = pose.transformPosition(point.position, new Vector3f());
                vertex(mesh, p, point.u, point.v, pivot, 0, 0, 0, 0, null, layer.tint);
            });
        }
        return mesh;
    }

    private static KillEffectMesh makeForm(List<Surface> surfaces, KillEffectStyle style, Random random, int tint) {
        KillEffectMesh mesh = new KillEffectMesh();
        boolean ice = style == KillEffectStyle.FREEZE;
        boolean fire = style == KillEffectStyle.BURN;
        for (Surface surface : surfaces) {
            float cell = ice ? 0.22F : VOXEL_SIZE;
            int columns = Math.clamp((int) Math.ceil(surface.at(0, 0).position.distance(surface.at(1, 0).position) / cell), 1, 24);
            int rows = Math.clamp((int) Math.ceil(surface.at(0, 0).position.distance(surface.at(0, 1).position) / cell), 1, 24);
            for (int i = 0; i < columns; i++) {
                for (int j = 0; j < rows; j++) {
                    float u = (float) i / columns;
                    float v = (float) j / rows;
                    Point center = surface.at(u + 0.5F / columns, v + 0.5F / rows);
                    float r = random.nextFloat();
                    if (ice) {
                        iceCell(mesh, surface, columns, rows, u, v, center.position, r, tint);
                        continue;
                    }
                    KillEffectMesh.quad((x, y) -> {
                        Point point = surface.at(u + (float) x / columns, v + (float) y / rows);
                        vertex(mesh, point.position, point.u, point.v, center.position, r, 0, 0, 0, null, tint);
                    });
                    if (fire) {
                        KillEffectMesh.box(new Vector3f(), new Vector3f(1), (face, origin, right, up, depth) ->
                                KillEffectMesh.quad((x, y) -> vertex(mesh,
                                        corner(origin, right, up, depth, x, y), center.u, center.v,
                                        center.position, r, 1, 0, 0, null, tint)));
                        if (r < 0.24F) {
                            KillEffectMesh.quad((x, y) -> vertex(mesh, new Vector3f(2 * x - 1, y, 0), x, y,
                                    center.position, r * 4.0F, 3, 0.26F + r * 1.9F, 0, null, tint));
                        }
                    }
                }
            }
        }
        return mesh;
    }

    private static void iceCell(KillEffectMesh mesh, Surface surface, int columns, int rows,
                                float u, float v, Vector3f pivot, float seed, int tint) {
        Point a = surface.at(u, v);
        Point b = surface.at(u + 1.0F / columns, v);
        Point c = surface.at(u + 1.0F / columns, v + 1.0F / rows);
        Point d = surface.at(u, v + 1.0F / rows);
        iceTriangle(mesh, a, b, c, pivot, seed, tint);
        iceTriangle(mesh, a, c, d, pivot, seed, tint);
        if (seed > 0.87F) {
            Vector3f normal = new Vector3f(b.position).sub(a.position).cross(new Vector3f(d.position).sub(a.position));
            if (normal.lengthSquared() < 1.0E-8F) return;
            Vector3f tip = normal.normalize().mul(0.09F + (seed - 0.87F) * 1.9F).add(pivot);
            Point[] corners = {a, b, c, d};
            for (int i = 0; i < corners.length; i++) {
                Vector3f left = new Vector3f(pivot).lerp(corners[i].position, 0.7F);
                Vector3f right = new Vector3f(pivot).lerp(corners[(i + 1) % corners.length].position, 0.7F);
                vertex(mesh, left, 0, 0, pivot, seed, 2, 0.22F, 1, new Vector3f(1, 0, 0));
                vertex(mesh, right, 0, 1, pivot, seed, 2, 0.22F, 1, new Vector3f(0, 1, 0));
                vertex(mesh, tip, 1, 0, pivot, seed, 2, 0.22F, 1, new Vector3f(0, 0, 1));
            }
        }
    }

    private static void iceTriangle(KillEffectMesh mesh, Point a, Point b, Point c, Vector3f pivot, float seed, int tint) {
        vertex(mesh, a.position, a.u, a.v, pivot, seed, 0, 0.22F, seed, new Vector3f(1, 0, 0), tint);
        vertex(mesh, b.position, b.u, b.v, pivot, seed, 0, 0.22F, seed, new Vector3f(0, 1, 0), tint);
        vertex(mesh, c.position, c.u, c.v, pivot, seed, 0, 0.22F, seed, new Vector3f(0, 0, 1), tint);
    }

    static Vector3f corner(Vector3f center, Vector3f right, Vector3f up, Vector3f depth, int x, int y) {
        return new Vector3f(center).add(depth).fma(2 * x - 1, right).fma(2 * y - 1, up);
    }

    static void vertex(KillEffectMesh mesh, Vector3f p, float u, float v, Vector3f pivot,
                       float seed, float kind, float size, float extra, Vector3f edge) {
        vertex(mesh, p, u, v, pivot, seed, kind, size, extra, edge, WHITE);
    }

    private static void vertex(KillEffectMesh mesh, Vector3f p, float u, float v, Vector3f pivot,
                               float seed, float kind, float size, float extra, Vector3f edge, int tint) {
        float r = KillEffectRenderer.red(tint);
        float g = KillEffectRenderer.green(tint);
        float b = KillEffectRenderer.blue(tint);
        if (edge == null) {
            mesh.vertex(p.x, p.y, p.z, u, v, pivot.x, pivot.y, pivot.z, seed, kind, size, extra, r, g, b);
        } else {
            mesh.vertex(p.x, p.y, p.z, u, v, pivot.x, pivot.y, pivot.z, seed, kind, size, extra,
                    edge.x, edge.y, edge.z, r, g, b);
        }
    }

    record Layer(Identifier texture, List<Surface> surfaces, int tint, KillEffectMesh form) { }

    private record Surface(Point[] points, Vector3f pivot) {
        Point at(float u, float v) {
            return points[0].lerp(points[1], u).lerp(points[3].lerp(points[2], u), v);
        }
    }

    private record Point(Vector3f position, float u, float v) {
        Point lerp(Point other, float k) {
            return new Point(new Vector3f(position).lerp(other.position, k), u + (other.u - u) * k, v + (other.v - v) * k);
        }
    }
}
