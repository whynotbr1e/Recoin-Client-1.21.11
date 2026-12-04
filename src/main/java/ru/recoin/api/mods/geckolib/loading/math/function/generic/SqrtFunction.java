package ru.recoin.api.mods.geckolib.loading.math.function.generic;
import ru.recoin.api.mods.geckolib.animation.state.ControllerState;
import ru.recoin.api.mods.geckolib.loading.math.MathValue;
import ru.recoin.api.mods.geckolib.loading.math.function.MathFunction;

public final class SqrtFunction
extends MathFunction {
    private final MathValue value;

    public SqrtFunction(MathValue ... mathValueArray) {
        super(mathValueArray);
        this.value = mathValueArray[0];
    }

    @Override
    public String getName() {
        return "math.sqrt";
    }

    @Override
    public double compute(ControllerState controllerState) {
        return Math.sqrt(this.value.get(controllerState));
    }

    @Override
    public MathValue[] getArgs() {
        return new MathValue[]{this.value};
    }

    @Override
    public int getMinArgs() {
        return 1;
    }
}

