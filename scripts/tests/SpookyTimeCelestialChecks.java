package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.ClassWriter;
import jdk.internal.org.objectweb.asm.Opcodes;
import jdk.internal.org.objectweb.asm.tree.*;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Random;
import java.util.Set;
import java.util.jar.JarFile;

/** Compares the port against executable methods extracted from the original obfuscated jar. */
public final class SpookyTimeCelestialChecks implements Opcodes {
    private static final String PACKAGE = "ru/recoin/implement/features/modules/combat/killaura/rotation/angle/";
    private static int comparisons;

    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(Path.of(args[0]).toFile())) {
            Class<?> reference = extractRotation(jar);
            Object original = reference.getConstructor().newInstance();
            Field cooldown = reference.getField("cooldown");
            Field attackSpeed = reference.getField("attackSpeed");
            Method factor = method(reference, "id_while");
            Method yaw = method(reference, "id_class", float.class, float.class, float.class);
            Method pitch = method(reference, "id_break", float.class, float.class, float.class);
            Object[] state = (Object[]) reference.getField("id_byte").get(original);
            Field randomField = Class.forName("java.lang.Math$RandomNumberGeneratorHolder").getDeclaredField("randomNumberGenerator");
            randomField.setAccessible(true);
            Random mathRandom = (Random) randomField.get(null);
            double[] speeds = {0.1D, 1.0D, 1.5999999D, 1.6D, 1.6000001D, 1.9999999D, 2.0D, 2.4D, 4.0D, 4.4D, 4.8D, 100.0D};
            for (double speed : speeds) {
                attackSpeed.setDouble(null, speed);
                for (int step = 0; step <= 100; step++) {
                    float progress = step / 100.0F;
                    cooldown.setFloat(null, progress);
                    same((float) factor.invoke(original), SpookyTimeCelestialMath.factor(progress, speed), "cooldown curve");
                }
            }
            Random inputs = new Random(0xCE1E571AL);
            SpookyTimeCelestialMath port = new SpookyTimeCelestialMath();
            boolean previousTarget = false;
            for (int tick = 0; tick < 10000; tick++) {
                boolean hasTarget = tick % 13 != 0 && tick % 17 != 0;
                if (tick % 211 == 0) {
                    port.reset();
                    state[1] = 1.0F;
                    state[2] = state[5] = state[6] = false;
                    previousTarget = false;
                }
                if (hasTarget && !previousTarget) {
                    state[1] = 0.0F;
                    state[5] = state[6] = false;
                }
                previousTarget = hasTarget;
                if ((float) state[1] < 1.0F) state[1] = Math.min((float) state[1] + 0.35F, 1.0F);
                port.beginTick(hasTarget);
                if (!hasTarget) continue;
                float currentYaw = inputs.nextFloat() * 4000.0F - 2000.0F;
                float targetYaw = inputs.nextFloat() * 720.0F - 360.0F;
                float currentPitch = inputs.nextFloat() * 180.0F - 90.0F;
                float targetPitch = inputs.nextFloat() * 180.0F - 90.0F;
                float progress = inputs.nextFloat();
                double speed = speeds[tick % speeds.length];
                cooldown.setFloat(null, progress);
                attackSpeed.setDouble(null, speed);
                long seed = inputs.nextLong();
                mathRandom.setSeed(seed);
                float expectedYaw = (float) yaw.invoke(original, currentYaw, targetYaw, 1.0F);
                float expectedPitch = (float) pitch.invoke(original, currentPitch, targetPitch, 1.0F);
                mathRandom.setSeed(seed);
                same(expectedYaw, port.yaw(currentYaw, targetYaw, progress, speed), "yaw tick " + tick);
                same(expectedPitch, port.pitch(currentPitch, targetPitch, progress, speed), "pitch tick " + tick);
            }

            Class<?> quantizer = extractQuantizer(jar);
            Object originalQuantizer = quantizer.getConstructor().newInstance();
            Method quantize = method(quantizer, "id_class", float.class, float.class);
            for (int sample = 0; sample < 20000; sample++) {
                float from = inputs.nextFloat() * 20000.0F - 10000.0F;
                float to = from + inputs.nextFloat() * 720.0F - 360.0F;
                same((float) quantize.invoke(originalQuantizer, from, to), SpookyTimeCelestialMath.quantize(from, to), "mouse quantization");
            }
            System.out.println("Celestial original bytecode: " + comparisons + " bit-exact comparisons passed");
        }
    }

    private static Class<?> extractRotation(JarFile jar) throws Exception {
        ClassNode source = read(jar, "celestial/rrCs_1");
        source.methods.removeIf(method -> !Set.of("id_class(FFF)F", "id_break(FFF)F", "id_while()F", "id_instanceof()V",
                "id_goto()V", "id_try()V", "id_synchronized()V", "id_public()V").contains(method.name + method.desc));
        String oldName = source.name;
        String newName = PACKAGE + "OriginalSpookyRotation";
        rename(source, oldName, newName);
        source.fields.add(new FieldNode(ACC_PUBLIC | ACC_STATIC, "cooldown", "F", null, null));
        source.fields.add(new FieldNode(ACC_PUBLIC | ACC_STATIC, "attackSpeed", "D", null, null));
        for (MethodNode method : source.methods) {
            if (method.name.equals("id_while")) {
                // Only replace the two Minecraft reads. Keep every numeric instruction from the jar.
                AbstractInsnNode end = method.instructions.getFirst();
                while (!(end instanceof VarInsnNode variable && variable.getOpcode() == DSTORE && variable.var == 2)) end = end.getNext();
                AbstractInsnNode next = end.getNext();
                while (method.instructions.getFirst() != next) method.instructions.remove(method.instructions.getFirst());
                InsnList inputs = new InsnList();
                inputs.add(new FieldInsnNode(GETSTATIC, newName, "cooldown", "F"));
                inputs.add(new VarInsnNode(FSTORE, 1));
                inputs.add(new FieldInsnNode(GETSTATIC, newName, "attackSpeed", "D"));
                inputs.add(new VarInsnNode(DSTORE, 2));
                method.instructions.insert(inputs);
            }
            for (AbstractInsnNode instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && call.owner.equals("celestial/rfU_2")) {
                    call.owner = PACKAGE + "SpookyTimeCelestialMath";
                    call.name = "wrapDegrees";
                }
            }
        }
        constructor(source, true);
        initializer(source, "id_goto", "id_try", "id_synchronized", "id_public");
        return define(source);
    }

    private static Class<?> extractQuantizer(JarFile jar) throws Exception {
        ClassNode source = read(jar, "celestial/rrTC");
        source.methods.removeIf(method -> !Set.of("id_class(FF)F", "id_class(D)F", "id_class(F)D", "id_byte()D",
                "id_extends()V", "id_native()V").contains(method.name + method.desc));
        rename(source, source.name, PACKAGE + "OriginalSpookyQuantizer");
        for (MethodNode method : source.methods) {
            if (method.name.equals("id_byte")) {
                // This is the constant returned by rrCE.id_byte(), the strategy installed by rrCs_1.
                method.instructions.clear();
                method.tryCatchBlocks.clear();
                method.instructions.add(new LdcInsnNode(0.12676056D));
                method.instructions.add(new InsnNode(DRETURN));
            }
        }
        constructor(source, false);
        initializer(source, "id_extends", "id_native");
        return define(source);
    }

    private static ClassNode read(JarFile jar, String name) throws Exception {
        try (var stream = jar.getInputStream(jar.getJarEntry(name + ".class"))) {
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    private static void rename(ClassNode source, String oldName, String newName) {
        source.name = newName;
        source.superName = "java/lang/Object";
        source.access = ACC_PUBLIC | ACC_SUPER;
        source.interfaces.clear();
        source.innerClasses.clear();
        source.nestHostClass = null;
        source.nestMembers = null;
        for (MethodNode method : source.methods) {
            for (AbstractInsnNode instruction : method.instructions) {
                if (instruction instanceof FieldInsnNode field && field.owner.equals(oldName)) field.owner = newName;
                if (instruction instanceof MethodInsnNode call && call.owner.equals(oldName)) call.owner = newName;
            }
        }
    }

    private static void constructor(ClassNode source, boolean initializeState) {
        MethodNode init = new MethodNode(ACC_PUBLIC, "<init>", "()V", null, null);
        init.instructions.add(new VarInsnNode(ALOAD, 0));
        init.instructions.add(new MethodInsnNode(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false));
        if (initializeState) {
            init.instructions.add(new VarInsnNode(ALOAD, 0));
            init.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, source.name, "id_instanceof", "()V", false));
        }
        init.instructions.add(new InsnNode(RETURN));
        source.methods.add(init);
    }

    private static void initializer(ClassNode source, String... names) {
        MethodNode init = new MethodNode(ACC_STATIC, "<clinit>", "()V", null, null);
        for (String name : names) init.instructions.add(new MethodInsnNode(INVOKESTATIC, source.name, name, "()V", false));
        init.instructions.add(new InsnNode(RETURN));
        source.methods.add(init);
    }

    private static Class<?> define(ClassNode source) throws Exception {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        source.accept(writer);
        return MethodHandles.lookup().defineClass(writer.toByteArray());
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws Exception {
        Method result = type.getDeclaredMethod(name, parameters);
        result.setAccessible(true);
        return result;
    }

    private static void same(float expected, float actual, String label) {
        comparisons++;
        if (Float.floatToIntBits(expected) != Float.floatToIntBits(actual)) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
