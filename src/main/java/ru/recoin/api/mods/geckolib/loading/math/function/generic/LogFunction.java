package ru.recoin.api.mods.geckolib.loading.math.function.generic;
import ru.recoin.api.mods.geckolib.animation.state.ControllerState;
import ru.recoin.api.mods.geckolib.loading.math.MathValue;
import ru.recoin.api.mods.geckolib.loading.math.function.MathFunction;

public final class LogFunction
extends MathFunction {
    private final MathValue value;

    public LogFunction(MathValue ... mathValueArray) {
        super(mathValueArray);
        this.value = mathValueArray[0];
    }

    @Override
    public String getName() {
        return "math.ln";
    }

    @Override
    public double compute(ControllerState controllerState) {
        return Math.log((float)this.value.get(controllerState));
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

