package ru.recoin.implement.features.modules.movement.pitbike;

import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Identifier;
import ru.recoin.implement.features.modules.movement.PitBike;

public final class PitBikeRenderer extends EntityRenderer<PitBikeEntity, PitBikeRenderer.State> {
    private static final RenderLayer LAYER = RenderLayers.entityCutoutNoCull(
            Identifier.of("recoin", "textures/bike/albedo.png"));
    private static final RenderLayer GLASS = RenderLayers.entityTranslucent(
            Identifier.of("recoin", "textures/bike/albedo.png"));
    private static final float[] SIDES = {-1.0F, 1.0F};

    public PitBikeRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.75F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void updateRenderState(PitBikeEntity entity, State state, float tickProgress) {
        super.updateRenderState(entity, state, tickProgress);
        state.model = entity.model();
        state.doors = entity.doorProgress(tickProgress);
        state.bounce = entity.suspensionDance(tickProgress);
        state.yaw = entity.getLerpedYaw(tickProgress);
        state.wheelAngle = entity.getWheelPhase(tickProgress);
        state.wheelie = entity.getWheelieAngle(tickProgress);
        state.steering = entity.getSteeringAngle(tickProgress);
        state.lean = entity.getLeanAngle(tickProgress);
        state.parked = !entity.hasPassengers();
        state.terrainPitch = entity.getTerrainPitch(tickProgress);
        state.suspension = entity.getSuspension(tickProgress);
        MinecraftClient client = MinecraftClient.getInstance();
        PitBike module = PitBike.getInstance();
        state.cockpit = state.model.car() && client.player != null && client.getCameraEntity() == client.player
                && client.options.getPerspective().isFirstPerson() && client.player.getVehicle() == entity && !entity.onHood();
        state.handlebarHands = module != null && module.isHandlebarViewActive()
                && client.player != null && client.player.getVehicle() == entity && !client.player.isInvisible();
        state.skin = state.handlebarHands ? client.player.getSkin().body().texturePath() : null;
        state.rightSleeve = state.handlebarHands && client.player.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE);
        state.leftSleeve = state.handlebarHands && client.player.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE);
    }

    @Override
    protected float getShadowRadius(State state) {
        return state.model.car() ? 1.65F : super.getShadowRadius(state);
    }

    @Override
    public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        super.render(state, matrices, queue, camera);
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.yaw));
        if (state.model.car()) {
            var view = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
            double distance = view.squaredDistanceTo(state.x, state.y, state.z);
            CarMesh.Detail detail = distance > 144 ? CarMesh.Detail.FAR
                    : state.cockpit || distance > 12.25 ? CarMesh.Detail.MID : CarMesh.Detail.FULL;
            CarMesh mesh = CarMesh.of(state.model, detail);
            queue.submitCustom(matrices, LAYER, (entry, out) -> mesh.draw(entry, out, state, false));
            if (!state.cockpit) queue.submitCustom(matrices, GLASS, (entry, out) -> mesh.draw(entry, out, state, true));
            matrices.pop();
            return;
        }
        matrices.translate(0.0F, -state.suspension, 0.0F);
        matrices.translate(0.0F, 0.34F, -0.70F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-state.wheelie - state.terrainPitch));
        matrices.translate(0.0F, -0.34F, 0.70F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(state.parked ? 8.0F : state.lean));
        queue.submitCustom(matrices, LAYER, (entry, consumer) -> renderBike(entry, consumer, state));
        if (state.handlebarHands) renderHandlebarHands(state, matrices, queue);
        matrices.pop();
    }

    private static void renderHandlebarHands(State state, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || state.skin == null) return;
        PlayerEntityRenderer renderer = client.getEntityRenderDispatcher().getPlayerRenderer(client.player);
        matrices.push();
        matrices.translate(0, 1.04, 0.37);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.steering));
        matrices.translate(0, -1.04, -0.37);
        for (float side : SIDES) {
            matrices.push();
            matrices.translate(0, 1.64F, -0.44F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(120));
            if (side < 0) renderer.renderRightArm(matrices, queue, state.light, state.skin, state.rightSleeve);
            else renderer.renderLeftArm(matrices, queue, state.light, state.skin, state.leftSleeve);
            matrices.pop();
        }
        matrices.pop();
    }

    private static void renderBike(MatrixStack.Entry matrix, VertexConsumer consumer, State state) {
        PitBikeMesh mesh = PitBikeMesh.of(state.model);
        mesh.body().draw(matrix, consumer, state.light);
        if (state.parked) mesh.stand().draw(matrix, consumer, state.light);
        MatrixStack.Entry wheel = matrix.copy();
        wheel.translate(0, 0.34F, -0.70F);
        wheel.rotate(RotationAxis.POSITIVE_X.rotation(state.wheelAngle));
        mesh.rear().draw(wheel, consumer, state.light);

        MatrixStack.Entry steering = matrix.copy();
        steering.rotateAround(RotationAxis.POSITIVE_Y.rotationDegrees(-state.steering), 0, 1.04F, 0.37F);
        mesh.fork().draw(steering, consumer, state.light);
        // The entity tracks travel as angular displacement of the smaller rear wheel.
        steering.translate(0, 0.36F, 0.73F);
        steering.rotate(RotationAxis.POSITIVE_X.rotation(state.wheelAngle * (0.34F / 0.36F)));
        mesh.front().draw(steering, consumer, state.light);
    }

    public static final class State extends EntityRenderState {
        BikeModel model = BikeModel.YCF;
        float yaw, wheelAngle, wheelie, steering, lean, terrainPitch, suspension;
        float doors, bounce;
        boolean parked, cockpit;
        boolean handlebarHands, rightSleeve, leftSleeve;
        Identifier skin;
    }
}
