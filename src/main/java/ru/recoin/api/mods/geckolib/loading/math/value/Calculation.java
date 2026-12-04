package ru.recoin.api.mods.geckolib.loading.math.value;

import java.util.Set;
import ru.recoin.api.mods.geckolib.animation.state.ControllerState;
import ru.recoin.api.mods.geckolib.loading.math.MathValue;
import ru.recoin.api.mods.geckolib.loading.math.Operator;

public record Calculation(Operator operator, MathValue a, MathValue b) implements MathValue {
    @Override
    public double get(ControllerState state) {
  return operator.apply(a.get(state), b.get(state));
    }

    @Override
    public Set<Variable> getUsedVariables() {
        return MathValue.collectUsedVariables(a, b);
    }
}