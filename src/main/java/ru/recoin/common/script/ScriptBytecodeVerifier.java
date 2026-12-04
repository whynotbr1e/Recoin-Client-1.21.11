package ru.recoin.common.script;

import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ScriptBytecodeVerifier {
    private static final int ASM = Opcodes.ASM9;
    private final Set<String> own;
    private final Set<String> problems = new LinkedHashSet<>();

    private ScriptBytecodeVerifier(Set<String> own) {
        this.own = own;
    }

    public static List<String> verify(String name, byte[] bytes, Set<String> own) {
        ScriptBytecodeVerifier verifier = new ScriptBytecodeVerifier(own);
        try {
            new ClassReader(bytes).accept(verifier.new Classes(), ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        } catch (Throwable e) {
            verifier.problems.add("байткод не разбирается: " + e.getClass().getSimpleName());
        }
        List<String> result = new ArrayList<>();
        for (String problem : verifier.problems) {
            result.add(name + ": " + problem);
            if (result.size() >= 8) break;
        }
        return result;
    }

    private boolean own(String internal) {
        return own.contains(internal.replace('/', '.'));
    }

    private void descriptor(String descriptor) {
        if (descriptor == null || descriptor.isEmpty()) return;
        if (descriptor.charAt(0) != '(') {
            type(descriptor);
            return;
        }
        Type method = Type.getMethodType(descriptor);
        for (Type argument : method.getArgumentTypes()) type(argument.getDescriptor());
        type(method.getReturnType().getDescriptor());
    }

    private void type(String value) {
        if (value == null) return;
        if (value.startsWith("(")) {
            descriptor(value);
            return;
        }
        String name = value;
        while (name.startsWith("[")) name = name.substring(1);
        if (name.startsWith("L") && name.endsWith(";")) name = name.substring(1, name.length() - 1);
        if (name.isEmpty() || name.length() == 1 || own(name)) return;
        if (!ScriptAccessPolicy.allowed(name)) problems.add("запрещённый класс " + ScriptAccessPolicy.readable(name));
    }

    private void member(String owner, String name, String descriptor) {
        descriptor(descriptor);
        if (owner == null || own(owner)) return;
        if (owner.startsWith("[")) {
            type(owner);
            return;
        }
        if (!ScriptAccessPolicy.allowed(owner, name)) {
            problems.add("запрещённый вызов " + ScriptAccessPolicy.readable(owner) + "." + name);
        }
    }

    private void bootstrap(Handle handle) {
        if (handle != null && !ScriptAccessPolicy.bootstrap(handle.getOwner())) {
            problems.add("запрещённый bootstrap " + ScriptAccessPolicy.readable(handle.getOwner()));
        }
    }

    private void constant(Object value) {
        if (value instanceof Type type) {
            if (type.getSort() == Type.METHOD) descriptor(type.getDescriptor());
            else type(type.getDescriptor());
        } else if (value instanceof Handle handle) {
            member(handle.getOwner(), handle.getName(), handle.getDesc());
        } else if (value instanceof ConstantDynamic dynamic) {
            descriptor(dynamic.getDescriptor());
            bootstrap(dynamic.getBootstrapMethod());
            for (int i = 0; i < dynamic.getBootstrapMethodArgumentCount(); i++) constant(dynamic.getBootstrapMethodArgument(i));
        }
    }

    private AnnotationVisitor annotation(String descriptor) {
        type(descriptor);
        return new Annotations();
    }

    private final class Annotations extends AnnotationVisitor {
        Annotations() {
            super(ASM);
        }

        @Override
        public void visit(String name, Object value) {
            if (!(value instanceof String)) constant(value);
        }

        @Override
        public void visitEnum(String name, String descriptor, String value) {
            type(descriptor);
        }

        @Override
        public AnnotationVisitor visitAnnotation(String name, String descriptor) {
            return annotation(descriptor);
        }

        @Override
        public AnnotationVisitor visitArray(String name) {
            return new Annotations();
        }
    }

    private final class Classes extends ClassVisitor {
        Classes() {
            super(ASM);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            type(superName);
            if (interfaces != null) for (String face : interfaces) type(face);
        }

        @Override
        public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
            return annotation(descriptor);
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            descriptor(descriptor);
            constant(value);
            return new FieldVisitor(ASM) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotation, boolean visible) {
                    return annotation(annotation);
                }
            };
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            descriptor(descriptor);
            if (exceptions != null) for (String exception : exceptions) type(exception);
            return new Methods();
        }
    }

    private final class Methods extends MethodVisitor {
        Methods() {
            super(ASM);
        }

        @Override
        public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
            return annotation(descriptor);
        }

        @Override
        public AnnotationVisitor visitParameterAnnotation(int parameter, String descriptor, boolean visible) {
            return annotation(descriptor);
        }

        @Override
        public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
            member(owner, name, descriptor);
        }

        @Override
        public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
            member(owner, name, descriptor);
        }

        @Override
        public void visitTypeInsn(int opcode, String type) {
            type(type);
        }

        @Override
        public void visitMultiANewArrayInsn(String descriptor, int dimensions) {
            descriptor(descriptor);
        }

        @Override
        public void visitInvokeDynamicInsn(String name, String descriptor, Handle handle, Object... arguments) {
            descriptor(descriptor);
            bootstrap(handle);
            for (Object argument : arguments) constant(argument);
        }

        @Override
        public void visitLdcInsn(Object value) {
            constant(value);
        }

        @Override
        public void visitTryCatchBlock(Label start, Label end, Label handler, String type) {
            type(type);
        }
    }
}
