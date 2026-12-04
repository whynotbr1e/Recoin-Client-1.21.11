package ru.recoin.api.mods.geckolib.loading.math.value;
import java.util.Set;
import ru.recoin.api.mods.geckolib.animation.state.ControllerState;
import ru.recoin.api.mods.geckolib.loading.math.MathValue;
import ru.recoin.api.mods.geckolib.loading.math.value.Constant;
import ru.recoin.api.mods.geckolib.loading.math.value.Variable;

public record Negative(MathValue value) implements MathValue
{
    @Override
    public String toString() {
        if (this.value instanceof Constant) {
            return "-" + String.valueOf(this.value);
        }
        return "-(" + String.valueOf(this.value) + ")";
    }

    @Override
    public double get(ControllerState controllerState) {
        return -this.value.get(controllerState);
    }

    @Override
    public Set<Variable> getUsedVariables() {
        return this.value.getUsedVariables();
    }

    @Override
    public boolean isMutable() {
        return this.value.isMutable();
    }
}

