package recoin.proguardtest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.class_442;
import net.minecraft.class_437;
import net.minecraft.class_11909;
import net.minecraft.class_11910;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class RecoinSmoke implements ClientModInitializer {
    public static volatile long frames;
    private int ticks;
    private int stableTicks;
    private long firstFrame;
    private boolean opened;
    private boolean finished;
    private boolean roomOpened;
    private long menuFrames;

    @Override
    public void onInitializeClient() {
        if (Boolean.getBoolean("recoin.audit")) {
            RecoinAudit.install();
            return;
        }
        String expected = System.getProperty("recoin.smoke.expectedScreen");
        String expectedRoom = System.getProperty("recoin.smoke.expectedRoom");
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (finished) return;
            ticks++;
            if (client.method_18506() != null) return;
            if (!opened) {
                opened = true;
                client.method_1507(new class_442());
                return;
            }
            String actual = client.field_1755 == null ? "null" : client.field_1755.getClass().getName();
            if (!actual.equals(roomOpened ? expectedRoom : expected)) {
                stableTicks = 0;
                return;
            }
            if (stableTicks++ == 0) firstFrame = frames;
            if (stableTicks < 60 || frames - firstFrame < 30) return;
            try {
                if (!roomOpened) {
                    menuFrames = frames - firstFrame;
                    verifyGuiDrag();
                    verifyCrystalAuraLifecycle();
                    verifyNativeInterop();
                    verifyCrystalTween();
                    verifyMacroJson();
                    verifyBotProfileJson();
                    var constructor = Class.forName(expectedRoom).getDeclaredConstructor(class_437.class);
                    constructor.setAccessible(true);
                    client.method_1507((class_437) constructor.newInstance(client.field_1755));
                    roomOpened = true;
                    stableTicks = 0;
                    return;
                }
                String result = "{\"status\":\"passed\",\"screen\":\"" + expected
                        + "\",\"roomScreen\":\"" + actual + "\",\"menuRenderedFrames\":" + menuFrames
                        + ",\"roomTestPassed\":true"
                        + ",\"guiDragTestPassed\":true"
                        + ",\"crystalAuraLifecycleTestPassed\":true,\"crystalAuraTestScope\":\"without-world\""
                        + ",\"jnaInteropTestPassed\":true,\"crystalTweenTestPassed\":true"
                        + ",\"macroJsonTestPassed\":true"
                        + ",\"botProfileJsonTestPassed\":true"
                        + ",\"runId\":\"" + System.getProperty("recoin.smoke.runId")
                        + "\",\"stableTicks\":" + stableTicks + ",\"renderedFrames\":" + (frames - firstFrame) + "}";
                Files.writeString(Path.of("smoke-result.json"), result, StandardCharsets.UTF_8);
                System.out.println("RECOIN_PROGUARD_SMOKE_PASSED " + result);
                finished = true;
                client.method_1490();
            } catch (Exception exception) {
                throw new IllegalStateException("Cannot write smoke-test result", exception);
            }
        });
    }

    private static void verifyGuiDrag() throws Exception {
        Class<?> menuType = Class.forName(System.getProperty("recoin.smoke.expectedClientMenu"));
        Class<?> searchType = Class.forName(System.getProperty("recoin.smoke.expectedSearch"));
        class_437 menu = (class_437) menuType.getDeclaredConstructor().newInstance();
        java.lang.reflect.Method drag = java.util.Arrays.stream(searchType.getSuperclass().getDeclaredMethods())
                .filter(method -> method.getReturnType() == boolean.class && java.util.Arrays.equals(method.getParameterTypes(),
                        new Class<?>[]{double.class, double.class, int.class, double.class, double.class}))
                .findFirst().orElseThrow();
        String name = "recoin/proguardtest/fault/DragBomb";
        String parent = searchType.getName().replace('.', '/');
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, name, null, parent, null);
        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, parent, "<init>", "()V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(0, 0);
        constructor.visitEnd();
        MethodVisitor callback = writer.visitMethod(Opcodes.ACC_PUBLIC, drag.getName(), "(DDIDD)Z", null, null);
        callback.visitCode();
        callback.visitTypeInsn(Opcodes.NEW, "java/lang/UnsatisfiedLinkError");
        callback.visitInsn(Opcodes.DUP);
        callback.visitLdcInsn("No-op SearchComponent drag callback was invoked");
        callback.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/UnsatisfiedLinkError", "<init>", "(Ljava/lang/String;)V", false);
        callback.visitInsn(Opcodes.ATHROW);
        callback.visitMaxs(0, 0);
        callback.visitEnd();
        writer.visitEnd();
        byte[] bytes = writer.toByteArray();
        class FaultLoader extends ClassLoader {
            FaultLoader() { super(searchType.getClassLoader()); }
            Class<?> define() { return defineClass(name.replace('/', '.'), bytes, 0, bytes.length); }
        }
        Object bomb = new FaultLoader().define().getDeclaredConstructor().newInstance();
        java.lang.reflect.Field components = java.util.Arrays.stream(menuType.getDeclaredFields())
                .filter(field -> field.getType() == java.util.List.class).findFirst().orElseThrow();
        components.setAccessible(true);
        @SuppressWarnings("unchecked")
        var list = (java.util.List<Object>) components.get(menu);
        int index = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).getClass() == searchType) index = i;
        if (index < 0) throw new IllegalStateException("Search component not found");
        list.set(index, bomb);
        menu.method_25403(new class_11909(100.0D, 100.0D, new class_11910(0, 0)), 4.0D, 3.0D);
    }

    private static void verifyMacroJson() throws Exception {
        Class<?> type = Class.forName(System.getProperty("recoin.smoke.expectedMacro"));
        Class<?> gsonType = Class.forName("com.google.gson.Gson");
        Object gson = gsonType.getDeclaredConstructor().newInstance();
        var read = gsonType.getMethod("fromJson", String.class, Class.class);
        Object macro = read.invoke(gson, "{\"name\":\"smoke\",\"message\":\"/help\",\"key\":71}", type);
        if (!"smoke".equals(type.getMethod("name").invoke(macro))
                || !"/help".equals(type.getMethod("message").invoke(macro))
                || (int) type.getMethod("key").invoke(macro) != 71) {
            throw new IllegalStateException("Macro JSON lost data");
        }
        String json = (String) gsonType.getMethod("toJson", Object.class).invoke(gson, macro);
        if (!json.contains("\"name\":\"smoke\"") || !json.contains("\"message\":\"/help\"") || !json.contains("\"key\":71")) {
            throw new IllegalStateException("Macro JSON field names changed: " + json);
        }
    }

    private static void verifyBotProfileJson() throws Exception {
        Class<?> type = Class.forName(System.getProperty("recoin.smoke.expectedBotProfile"));
        Class<?> gsonType = Class.forName("com.google.gson.Gson");
        Object gson = gsonType.getDeclaredConstructor().newInstance();
        var read = gsonType.getMethod("fromJson", String.class, Class.class);
        String json = "{\"name\":\"SmokeBot\",\"address\":\"127.0.0.1:25565\",\"password\":\"\",\"command\":\"/help\",\"autoLogin\":false,\"autoReconnect\":true,\"notifications\":true,\"modules\":{\"AutoWarden\":{\"enabled\":false}}}";
        Object profile = read.invoke(gson, json, type);
        if (!"SmokeBot".equals(type.getField("name").get(profile))
                || !"127.0.0.1:25565".equals(type.getField("address").get(profile))
                || !(boolean) type.getField("autoReconnect").get(profile)
                || !((java.util.Map<?, ?>) type.getField("modules").get(profile)).containsKey("AutoWarden")) {
            throw new IllegalStateException("Bot profile JSON lost data");
        }
        String saved = (String) gsonType.getMethod("toJson", Object.class).invoke(gson, profile);
        for (String key : new String[]{"name","address","password","command","autoLogin","autoReconnect","notifications","modules"}) {
            if (!saved.contains("\"" + key + "\":")) throw new IllegalStateException("Bot profile JSON field renamed: " + key);
        }
    }

    private static void verifyNativeInterop() throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) throw new IllegalStateException("Windows smoke test required");
        Class<?> api = Class.forName("ru.recoin.api.mods.zakoopt.cpu.CorePin$Kernel32");
        Class<?> jna = Class.forName("com.sun.jna.Native");
        Object library = jna.getMethod("load", String.class, Class.class).invoke(null, "kernel32", api);
        var processor = api.getDeclaredMethod("GetCurrentProcessorNumber");
        processor.setAccessible(true);
        if ((int) processor.invoke(library) < 0) throw new IllegalStateException("Invalid processor number");
    }

    private static void verifyCrystalTween() throws Exception {
        Class<?> type = Class.forName(System.getProperty("recoin.smoke.expectedTween"));
        var constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        Object tween = constructor.newInstance();
        var force = java.util.Arrays.stream(type.getDeclaredMethods())
                .filter(method -> method.getReturnType() == void.class
                        && java.util.Arrays.equals(method.getParameterTypes(), new Class<?>[]{double.class}))
                .findFirst().orElseThrow();
        force.setAccessible(true);
        var values = java.util.Arrays.stream(type.getDeclaredMethods())
                .filter(method -> method.getReturnType() == double.class && method.getParameterCount() == 0)
                .toList();
        if (values.size() != 2) throw new IllegalStateException("Tween value/target getters not found");
        for (var value : values) value.setAccessible(true);
        for (int i = 0; i < 100_000; i++) {
            double target = (i & 1) == 0 ? 0.0D : 1.0D;
            force.invoke(tween, target);
            for (var value : values) {
                if ((double) value.invoke(tween) != target) throw new IllegalStateException("Tween force lost its target");
            }
        }
        var animate = java.util.Arrays.stream(type.getDeclaredMethods())
                .filter(method -> java.util.Arrays.equals(method.getParameterTypes(), new Class<?>[]{double.class,double.class,Runnable.class}))
                .findFirst().orElseThrow();
        var update = java.util.Arrays.stream(type.getDeclaredMethods())
                .filter(method -> method.getReturnType() == void.class && method.getParameterCount() == 0)
                .findFirst().orElseThrow();
        animate.setAccessible(true); update.setAccessible(true);
        var finishes = new java.util.concurrent.atomic.AtomicInteger();
        animate.invoke(tween,0.5D,1.0E-9D,(Runnable)finishes::incrementAndGet);
        update.invoke(tween); update.invoke(tween);
        if (finishes.get() != 1) throw new IllegalStateException("Tween completion callback did not run exactly once");
        animate.invoke(tween,0.0D,1.0E-9D,(Runnable)finishes::incrementAndGet);
        force.invoke(tween,1.0D); update.invoke(tween);
        if (finishes.get() != 1) throw new IllegalStateException("Tween force did not cancel its completion callback");
    }

    private static void verifyCrystalAuraLifecycle() throws Exception {
        Class<?> type = Class.forName(System.getProperty("recoin.smoke.expectedCrystalAura"));
        var getter = java.util.Arrays.stream(type.getDeclaredMethods())
                .filter(method -> java.lang.reflect.Modifier.isStatic(method.getModifiers())
                        && method.getParameterCount() == 0 && method.getReturnType() == type)
                .findFirst().orElseThrow();
        getter.setAccessible(true);
        Object module = getter.invoke(null);
        if (module == null) throw new IllegalStateException("CrystalAura is not registered");
        var state = type.getMethod(System.getProperty("recoin.smoke.moduleState"));
        var toggle = type.getMethod(System.getProperty("recoin.smoke.moduleToggle"), boolean.class);
        var activate = type.getMethod(System.getProperty("recoin.smoke.moduleActivate"));
        var deactivate = type.getMethod(System.getProperty("recoin.smoke.moduleDeactivate"));
        boolean initial = (boolean) state.invoke(module);
        try {
            toggle.invoke(module, true);
            activate.invoke(module);
            if (!(boolean) state.invoke(module)) throw new IllegalStateException("CrystalAura did not enable");
        } finally {
            deactivate.invoke(module);
            toggle.invoke(module, initial);
        }
    }
}
