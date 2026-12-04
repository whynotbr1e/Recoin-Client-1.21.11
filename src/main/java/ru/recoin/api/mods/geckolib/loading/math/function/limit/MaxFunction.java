package ru.recoin.api.mods.geckolib.loading.math.function.limit;
import ru.recoin.api.mods.geckolib.animation.state.ControllerState;
import ru.recoin.api.mods.geckolib.loading.math.MathValue;
import ru.recoin.api.mods.geckolib.loading.math.function.MathFunction;

public final class MaxFunction
extends MathFunction {
    private final MathValue valueA;
    private final MathValue valueB;

    public MaxFunction(MathValue ... mathValueArray) {
        super(mathValueArray);
        this.valueA = mathValueArray[0];
        this.valueB = mathValueArray[1];
    }

    @Override
    public String getName() {
        return "math.max";
    }

    @Override
    public double compute(ControllerState controllerState) {
        return Math.max(this.valueA.get(controllerState), this.valueB.get(controllerState));
    }

    @Override
    public MathValue[] getArgs() {
        return new MathValue[]{this.valueA, this.valueB};
    }

    @Override
    public int getMinArgs() {
        return 2;
    }
}

