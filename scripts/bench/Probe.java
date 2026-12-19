package ru.recoin.api.mods.zakoopt.bench;

import com.sun.jna.Library;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import ru.recoin.implement.screens.menu.MenuScreen;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.render.TargetESP;
import ru.recoin.api.feature.module.Module;
import ru.recoin.core.Main;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.LongByReference;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import ru.recoin.implement.features.modules.render.EntityESP;
import ru.recoin.implement.features.modules.render.Hud;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Compiled only by the standalone benchmark. Never runs in a normal client. */
public final class Probe {
    public interface Kernel extends Library {
        Pointer GetCurrentProcess();
        boolean GetProcessAffinityMask(Pointer process, LongByReference current, LongByReference system);
        boolean SetProcessAffinityMask(Pointer process, long mask);
    }

    private static final com.sun.management.OperatingSystemMXBean OS =
            ManagementFactory.getPlatformMXBean(com.sun.management.OperatingSystemMXBean.class);
    private static final int CPUS = OS.getAvailableProcessors();
    private static final double[] TIMES = new double[100_000];
    private static final boolean EXTENDED = Boolean.getBoolean("recoin.extendedBench");
    private static final boolean WEAK = Boolean.getBoolean("recoin.weakBench");
    private static final boolean WARM = Boolean.getBoolean("recoin.warmBench");
    private static final String[] CASES = WARM
            ? new String[]{"chat", "warm1", "warm2", "warm3", "tagsChat", "repeat2", "repeat3", "tags", "tagsChat60"}
            : WEAK
            ? new String[]{"chat", "tagsChat", "repeat2", "repeat3", "tags", "tagsChat60"}
            : EXTENDED
            ? new String[]{"standing", "fullChat", "clickGui", "searchAura", "options", "aura", "auraEsp", "visual25", "reload"}
            : new String[]{"idle", "chat", "tagsChat", "tagsChat60", "tags", "tagsChat4"};
    private static final String PLATFORM = "fill 13 265 -11 15 265 -9 minecraft:barrier";
    private static final String CAMERA = "tp @a 14.5 266 -9.5 0 35";
    private static int phase = -3, count;
    private static long start, first, last, cpu, affinity;
    private static boolean captured;
    private static Kernel kernel;

    private static void commands(MinecraftClient client, List<String> commands) {
        var server = client.getServer();
        server.execute(() -> {
            var source = server.getCommandSource().withSilent();
            for (String command : commands) server.getCommandManager().parseAndExecute(source, command);
        });
    }

    private static void restrictCpu() {
        kernel = Native.load("kernel32", Kernel.class);
        var current = new LongByReference();
        Pointer process = kernel.GetCurrentProcess();
        if (!kernel.GetProcessAffinityMask(process, current, new LongByReference())) throw new IllegalStateException("Affinity");
        affinity = current.getValue();
        long mask = affinity;
        while (Long.bitCount(mask) > 4) mask ^= Long.highestOneBit(mask);
        if (!kernel.SetProcessAffinityMask(process, mask)) throw new IllegalStateException("Affinity");
        System.out.println("PROBE AFFINITY " + mask);
    }

    public static void frame() {
        var client = MinecraftClient.getInstance();
        long now = System.nanoTime();
        if (phase == -3) {
            if (client.getOverlay() != null || client.currentScreen == null) return;
            if (start == 0) start = now;
            if (now - start < 3_000_000_000L) return;
            if (!Files.isRegularFile(Path.of("stand.flag"))) throw new IllegalStateException("Missing stand.flag");
            if (WEAK) {
                if (CPUS != 4) throw new IllegalStateException("Expected 4 logical processors");
                restrictCpu();
            }
            phase++;
            client.options.pauseOnLostFocus = false;
            String name = "test" + System.currentTimeMillis();
            client.createIntegratedServerLoader().createAndStart(name, BenchWorld.settings(name),
                    new GeneratorOptions(7L, false, false), registry -> registry.getOrThrow(RegistryKeys.WORLD_PRESET)
                            .getOrThrow(WorldPresets.DEFAULT).value().createDimensionsRegistryHolder(), client.currentScreen);
            return;
        }
        if (phase >= CASES.length || client.player == null || client.getServer() == null) return;
        if (phase == -2) {
            if (client.currentScreen != null) return;
            commands(client, List.of("gamemode creative @a", "time set 18000", "gamerule advance_time false",
                    "gamerule spawn_mobs false", "weather clear", "tp @a 14.5 95 -9.5 180 35"));
            start = now;
            phase++;
            return;
        }
        if (phase == -1) {
            if (now - start < 18_000_000_000L) return;
            commands(client, List.of("fill 13 94 -11 15 94 -9 minecraft:barrier", "tp @a 14.5 95 -9.5 180 35"));
            EntityESP.getInstance().setState(false);
            Hud.getInstance().setState(EXTENDED);
            if (WEAK) openHud(client);
            if (EXTENDED) {
                commands(client, List.of("fill 11 94 -15 17 94 -10 minecraft:stone", "tp @a 14.5 95 -9.5 180 8",
                        "summon minecraft:zombie 14.5 95 -12 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[bench]}",
                        "attribute @e[tag=bench,limit=1] minecraft:max_health base set 1024",
                        "attribute @e[tag=bench,limit=1] minecraft:knockback_resistance base set 1",
                        "data merge entity @e[tag=bench,limit=1] {Health:1024f}"));
                Hud hud = Hud.getInstance();
                hud.interfaceSettings.setSelected(new ArrayList<>(hud.interfaceSettings.getList()));
            }
            client.options.getMaxFps().setValue(260);
            start = now;
            phase++;
            return;
        }
        client.getInactivityFpsLimiter().onInput();
        if (EXTENDED) {
            if (phase == 7 && now - start < 3_000_000_000L) worst = Math.max(worst, now - previous);
            previous = now;
            if (phase == 8 && now >= nextReload) {
                client.worldRenderer.reload();
                nextReload = now + 2_000_000_000L;
                System.out.println("PROBE RELOAD " + System.currentTimeMillis());
            }
        }
        if (now - start < (EXTENDED ? 3_000_000_000L : 5_000_000_000L)) return;
        if (!captured) {
            captured = true;
            ScreenshotRecorder.saveScreenshot(client.runDirectory, CASES[phase] + "-" + System.currentTimeMillis()
                    + ".png", client.getFramebuffer(), 1, ignored -> {});
        }
        if (now - start < (EXTENDED ? 5_000_000_000L : 8_000_000_000L)) return;
        boolean chat = (WEAK || phase != 0) && phase != (WARM ? 7 : 4);
        boolean crowd = phase >= (WARM ? 4 : WEAK ? 1 : 2);
        if (EXTENDED) {
            if ((phase == 5 || phase == 6) && Aura.getInstance().getTarget() != null) targeted++;
        } else if (client.player.getBlockY() != (crowd ? 266 : 95)
                || (chat ? !(client.currentScreen instanceof ChatScreen) : client.currentScreen != null)
                || (crowd && client.world.getRegularEntityCount() < 200)) {
            throw new IllegalStateException("Invalid scene " + CASES[phase]);
        }
        if (first == 0) {
            System.out.printf("PROBE FLAGS active=%s fence=%s models=%s%n",
                    ru.recoin.api.mods.zakoopt.feature.Features.active,
                    ru.recoin.api.mods.zakoopt.gl.FrameFence.enabled(),
                    ru.recoin.api.mods.zakoopt.entity.ParallelModels.enabled());
            System.out.printf("PROBE START %d %d %s %dx%d focused=%s%n", phase, System.currentTimeMillis(),
                    CASES[phase], client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight(),
                    client.isWindowFocused());
            cpu = OS.getProcessCpuTime();
            last = first = System.nanoTime();
            return;
        }
        TIMES[count++] = (now - last) * 1e-6;
        last = now;
        if (now - first < 12_000_000_000L) return;
        double cpuMs = (OS.getProcessCpuTime() - cpu) * 1e-6;
        double ms = (now - first) * 1e-6;
        long finished = System.currentTimeMillis();
        if (WARM) {
            double elapsed = 0;
            for (int i = 0; i < count; i++) {
                elapsed += TIMES[i];
                if (TIMES[i] > (phase == 8 ? 20 : 1000.0 / 60)) {
                    System.out.printf(Locale.ROOT, "PROBE STALL %s end=%d ms=%.3f%n", CASES[phase],
                            finished - Math.round(ms - elapsed), TIMES[i]);
                }
            }
        }
        Arrays.sort(TIMES, 0, count);
        System.out.printf(Locale.ROOT, "PROBE END %d %d fps %.2f p99 %.3f cpu %.2f cpuMs %.3f entities %d%n",
                phase, finished, count * 1000 / ms, TIMES[(int)(count * .99)],
                cpuMs * 100 / ms / CPUS, cpuMs / count, client.world.getRegularEntityCount());
        int slow = 0;
        while (slow < count && TIMES[count - slow - 1] > 1000.0 / 60) slow++;
        System.out.printf(Locale.ROOT, "PROBE TAIL %s frames=%d over16=%d p999=%.3f max=%.3f%n",
                CASES[phase], count, slow, TIMES[(int)(count * .999)], TIMES[count - 1]);
        first = count = 0;
        captured = false;
        start = now;
        if (EXTENDED) {
            System.out.printf("PROBE CHECK %s targetFrames=%d screen=%s search=%s worstNs=%d%n", CASES[phase], targeted,
                    client.currentScreen == null ? "game" : client.currentScreen.getClass().getSimpleName(),
                    MenuScreen.INSTANCE.getSearchComponent().getText(), worst);
            targeted = 0;
            advance(client, ++phase);
            return;
        }
        ++phase;
        if (WARM && phase <= 3) return;
        int step = WARM ? phase - 3 : phase;
        if (WEAK && (step == 2 || step == 3)) return;
        switch (WEAK && step == 1 ? 2 : step) {
            case 1 -> openHud(client);
            case 2 -> {
                var esp = EntityESP.getInstance();
                esp.entityType.selected("Player", "Naked Player", "Mob", "Animal", "Villager", "Item", "TNT");
                esp.setState(true);
                commands(client, List.of(PLATFORM, CAMERA));
                for (int level = 0; level < 3; level++) {
                    var scene = Scene.level(level).stream().filter(c -> c.startsWith("fill ") || c.startsWith("summon "))
                            .limit(89).toList();
                    commands(client, scene);
                }
            }
            case 3 -> client.options.getMaxFps().setValue(60);
            case 4 -> {
                client.options.getMaxFps().setValue(260);
                client.setScreen(null);
            }
            case 5 -> {
                if (WEAK) client.options.getMaxFps().setValue(60);
                else restrictCpu();
                client.setScreen(new ChatScreen("", false));
            }
            case 6 -> {
                kernel.SetProcessAffinityMask(kernel.GetCurrentProcess(), affinity);
                client.setScreen(null);
                client.scheduleStop();
            }
        }
    }
    private static void openHud(MinecraftClient client) {
        var hud = Hud.getInstance();
        hud.interfaceSettings.setSelected(new ArrayList<>(hud.interfaceSettings.getList()));
        hud.setState(true);
        client.setScreen(new ChatScreen("", false));
    }

    private static long nextReload, previous, worst;
    private static int targeted;
    private static final List<Module> visuals = new ArrayList<>();
    private static void advance(MinecraftClient client, int scene) {
        switch (scene) {
            case 1 -> client.setScreen(new ChatScreen("", false));
            case 2 -> {
                client.setScreen(null);
                MenuScreen.INSTANCE.openGui();
            }
            case 3 -> {
                var menu = MenuScreen.INSTANCE;
                menu.keyPressed(new KeyInput(70, 0, 2));
                for (char c : "aura".toCharArray()) menu.charTyped(new CharInput(c, 0));
            }
            case 4 -> {
                MenuScreen.INSTANCE.getSearchComponent().reset();
                client.setScreen(new OptionsScreen(null, client.options));
            }
            case 5 -> {
                client.setScreen(null);
                var aura = Aura.getInstance();
                aura.getTargetType().selected("Mobs");
                aura.getAttackSetting().selected();
                aura.setState(true);
            }
            case 6 -> TargetESP.getInstance().setState(true);
            case 7 -> {
                Aura.getInstance().setState(false);
                TargetESP.getInstance().setState(false);
                var names = List.of("Hud","ProjectilePrediction","BlockOverlay","JumpCircle","FootCubes",
                        "ShulkerPreview","Trails","Particles","Fireflies","FullBright","CameraTweaks",
                        "SwingAnimations","Animations","ViewModel","EntityESP","SkeletonESP","ChinaHat",
                        "ItemPhysics","LineGlyphs","Saturation","HitBubble","HitEffect","HitColor","Arrows","CrossHair");
                for (Module mod : Main.getInstance().getModuleProvider().getModules()) {
                    if (names.contains(mod.getClass().getSimpleName())) visuals.add(mod);
                }
                EntityESP.getInstance().entityType.selected("Player","Mob","Item","TNT");
                previous = System.nanoTime();
                visuals.forEach(mod -> mod.setState(true));
                System.out.println("PROBE VISUALS " + visuals.stream().filter(Module::isState).count());
            }
            case 8 -> visuals.forEach(mod -> mod.setState(mod instanceof Hud));
            case 9 -> client.scheduleStop();
        }
    }
}
