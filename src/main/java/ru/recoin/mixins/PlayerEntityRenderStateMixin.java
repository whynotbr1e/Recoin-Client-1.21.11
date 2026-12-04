package ru.recoin.mixins;

import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.recoin.api.accessor.ICustomPlayerModelState;
import ru.recoin.api.accessor.IPitBikeRiderState;
import ru.recoin.api.accessor.IWaveyCapeState;
import ru.recoin.common.util.render.WaveyCapeRenderer;

@Mixin(PlayerEntityRenderState.class)
public class PlayerEntityRenderStateMixin implements ICustomPlayerModelState, IPitBikeRiderState, IWaveyCapeState {
    @Unique private WaveyCapeRenderer.Simulation recoin$capeSimulation;
    @Unique private boolean recoin$bikeRider;
    @Unique private float recoin$bikePitch;
    @Unique private float recoin$bikeLean;
    @Unique private float recoin$bikeSteering;
    @Unique private float recoin$bikeSuspension;

    @Override
    public void recoin$setBikePose(boolean riding, float pitch, float lean, float steering, float suspension) {
        recoin$bikeRider = riding;
        recoin$bikePitch = pitch;
        recoin$bikeLean = lean;
        recoin$bikeSteering = steering;
        recoin$bikeSuspension = suspension;
    }

    @Override public boolean recoin$isBikeRider() { return recoin$bikeRider; }
    @Override public float recoin$getBikePitch() { return recoin$bikePitch; }
    @Override public float recoin$getBikeLean() { return recoin$bikeLean; }
    @Override public float recoin$getBikeSteering() { return recoin$bikeSteering; }
    @Override public float recoin$getBikeSuspension() { return recoin$bikeSuspension; }
    @Unique
    private boolean recoin$hasCustomModel;
    @Unique
    private String recoin$customModel = "";

    @Override
    public WaveyCapeRenderer.Simulation recoin$getCapeSimulation() {
        return recoin$capeSimulation;
    }

    @Override
    public void recoin$setCapeSimulation(WaveyCapeRenderer.Simulation simulation) {
        recoin$capeSimulation = simulation;
    }

    @Override
    public boolean recoin$hasCustomModel() {
        return recoin$hasCustomModel;
    }

    @Override
    public String recoin$getCustomModel() {
        return recoin$customModel;
    }

    @Override
    public void recoin$setCustomModel(boolean enabled, String model) {
        recoin$hasCustomModel = enabled;
        recoin$customModel = model == null ? "" : model;
    }
}
