package ru.recoin.common.util.render;

import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;

public final class MatrixStackCompat {
    private static final ThreadLocal<MatrixStack> REUSABLE_STACK = ThreadLocal.withInitial(MatrixStack::new);

    private MatrixStackCompat() {
    }

    public static MatrixStack from(Object source) {
        if (source instanceof MatrixStack stack) {
            return stack;
        }
        MatrixStack stack = REUSABLE_STACK.get();
        if (source instanceof Matrix3x2fc matrix) {
            stack.peek().getPositionMatrix().set(
                    matrix.m00(), matrix.m01(), 0.0F, 0.0F,
                    matrix.m10(), matrix.m11(), 0.0F, 0.0F,
                    0.0F, 0.0F, 1.0F, 0.0F,
                    matrix.m20(), matrix.m21(), 0.0F, 1.0F
            );
        }
        return stack;
    }
}
