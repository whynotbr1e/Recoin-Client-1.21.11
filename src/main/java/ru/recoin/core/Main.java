package ru.recoin.core;

import com.adl.nativeprotect.Native;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.file.exception.FileProcessingException;
import ru.recoin.api.repository.box.BoxESPRepository;
import ru.recoin.api.repository.rct.RCTRepository;
import ru.recoin.api.repository.way.WayRepository;
import ru.recoin.api.system.discord.DiscordManager;
import ru.recoin.api.feature.draggable.DraggableRepository;
import ru.recoin.api.file.*;
import ru.recoin.api.repository.macro.MacroRepository;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.feature.module.ModuleProvider;
import ru.recoin.api.feature.module.ModuleRepository;
import ru.recoin.api.feature.module.ModuleSwitcher;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.common.recording.GameRecording;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.render.ChinaHatFeatureRenderer;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.core.client.ClientInfo;
import ru.recoin.core.client.ClientInfoProvider;
import ru.recoin.core.listener.ListenerRepository;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.commands.CommandDispatcher;
import ru.recoin.implement.features.commands.manager.CommandRepository;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackPerpetrator;
import ru.recoin.implement.features.modules.movement.pitbike.PitBikeRegistry;
import ru.recoin.implement.features.modules.movement.pitbike.PitBikeRenderer;
import ru.recoin.implement.screens.menu.MenuScreen;

import java.io.File;
import java.lang.reflect.Method;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Main implements ModInitializer {

    static {
        ru.recoin.common.util.logger.RecoinFileLogger.install();
    }

    @Getter
    static Main instance;
    private static final boolean IRIS_LOADED = FabricLoader.getInstance().isModLoaded("iris");
    private static boolean irisApiInitialized;
    private static Object irisApi;
    private static Method irisPackInUse;
    EventManager eventManager = new EventManager();
    ModuleRepository moduleRepository;
    ModuleSwitcher moduleSwitcher;
    CommandRepository commandRepository;
    CommandDispatcher commandDispatcher;
    BoxESPRepository boxESPRepository = new BoxESPRepository(eventManager);
    MacroRepository macroRepository = new MacroRepository(eventManager);
    WayRepository wayRepository = new WayRepository(eventManager);
    RCTRepository RCTRepository = new RCTRepository(eventManager);
    WorldRenderContext shaderPackRenderContext;
    WorldRenderContext deferredRenderContext;
    ModuleProvider moduleProvider;
    DraggableRepository draggableRepository;
    DiscordManager discordManager;
    FileRepository fileRepository;
    FileController fileController;
    ScissorManager scissorManager = new ScissorManager();
    ClientInfoProvider clientInfoProvider;
    ListenerRepository listenerRepository;
    AttackPerpetrator attackPerpetrator = new AttackPerpetrator();
    boolean initialized;

    @Override
    public void onInitialize() {
        instance = this;

        PitBikeRegistry.initialize();
        EntityRendererRegistry.register(PitBikeRegistry.TYPE, PitBikeRenderer::new);

        initClientInfoProvider();
        initModules();
        initDraggable();
        initFileManager();
        initCommands();
        initListeners();
        initScripts();
        initRenderCallbacks();
        initDiscordRPC();
        SoundManager.init();
        MenuScreen.INSTANCE.initialize();
        ru.recoin.common.site.SiteService.INSTANCE.start(this);
        new ru.recoin.api.mods.geckolib.GeckoLib().onInitialize();
        new ru.recoin.api.mods.geckolib.GeckoLibClient().onInitializeClient();

        initialized = true;
    }

    private void initDraggable() {
        draggableRepository = new DraggableRepository();
        draggableRepository.setup();
    }
    @Native
    private void initModules() {
        moduleRepository = new ModuleRepository();
        moduleRepository.setup();
        moduleProvider = new ModuleProvider(moduleRepository.modules());
        moduleSwitcher = new ModuleSwitcher(moduleRepository.modules(), eventManager);
    }
    private void initCommands() {
        commandRepository = new CommandRepository();
        commandDispatcher = new CommandDispatcher(eventManager);
        new ru.recoin.implement.features.commands.navigation.NavCommandDispatcher(eventManager);
    }


    private void initDiscordRPC() {
        discordManager = new DiscordManager();
        discordManager.init();
    }

    @Native
    private void initClientInfoProvider() {
        File clientDirectory = new File(MinecraftClient.getInstance().runDirectory, "recoin");
        File filesDirectory = new File(clientDirectory, "files");
        File moduleFilesDirectory = new File(filesDirectory, "config");
        clientInfoProvider = new ClientInfo("RECOIN", ru.recoin.core.client.UserProfile.getUsername(),
                ru.recoin.core.client.UserProfile.getRole(), clientDirectory, filesDirectory, moduleFilesDirectory);
    }

    @Native
    private void initFileManager() {
        DirectoryCreator directoryCreator = new DirectoryCreator();
        directoryCreator.createDirectories(clientInfoProvider.clientDir(), clientInfoProvider.filesDir(), clientInfoProvider.configsDir());
        fileRepository = new FileRepository();
        fileRepository.setup(this);
        fileController = new FileController(fileRepository.getClientFiles(), clientInfoProvider.filesDir(), clientInfoProvider.configsDir());
        try {
            fileController.loadFiles();
        } catch (FileProcessingException e) {
            LoggerUtil.error("Error occurred while loading files: " + e.getMessage() + " " + e.getCause());
        }
    }


    private void initListeners() {
        listenerRepository = new ListenerRepository();
        listenerRepository.setup();
        ClientLifecycleEvents.CLIENT_STOPPING.register(GameRecording.INSTANCE::shutdown);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                ru.recoin.common.util.entity.PlayerInventoryUtil.clearSearchCache());
    }

    private void initScripts() {
        try {
            ru.recoin.common.script.ScriptRuntime.INSTANCE.init();
        } catch (Throwable e) {
            LoggerUtil.error("Failed to start scripts: " + e);
        }
    }

    private void initRenderCallbacks() {
        ru.recoin.common.util.item.EnchantHighlight.register();
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
            if (!ru.recoin.common.util.bot.BotViewRenderer.isRendering()) {
                ru.recoin.implement.features.modules.render.Atmosphere.captureTerrainDepth();
            }
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
            if (ru.recoin.common.util.bot.BotViewRenderer.isRendering()) return;
            if (isShaderPackActive()) {
                renderFogBlur();
            } else {
                deferredRenderContext = context;
            }
        });
        WorldRenderEvents.END_MAIN.register(context -> {
            if (ru.recoin.common.util.bot.BotViewRenderer.isRendering()) return;
            if (isShaderPackActive()) {
                shaderPackRenderContext = context;
            }
        });
    }

    private static boolean isShaderPackActive() {
        if (!IRIS_LOADED) {
            return false;
        }
        if (!irisApiInitialized) {
            irisApiInitialized = true;
            try {
                Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                irisApi = apiClass.getMethod("getInstance").invoke(null);
                irisPackInUse = apiClass.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException ignored) {
                return false;
            }
        }
        if (irisPackInUse == null) return false;
        try {
            return (Boolean) irisPackInUse.invoke(irisApi);
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private void renderWorldFeatures(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        MatrixStack matrices = context.matrices();
        if (matrices == null) return;
        float tickProgress = client.getRenderTickCounter().getTickProgress(false);
        float cachedFov = ru.recoin.common.util.render.LegacyRenderSystem.getLastFov();
        float fov = cachedFov > 0.0F ? cachedFov : client.options.getFov().getValue().floatValue();
        Render3DUtil.setLastProjMat(client.gameRenderer.getBasicProjectionMatrix(fov));
        Render3DUtil.setLastWorldSpaceMatrix(matrices.peek());
        ChinaHatFeatureRenderer.renderPending();
        WorldRenderEvent event = new WorldRenderEvent(matrices, tickProgress);
        EventManager.callEvent(event);
        Render3DUtil.onWorldRender(event);
    }

    public void renderDeferredWorldFeatures() {
        WorldRenderContext context = deferredRenderContext;
        if (context == null) return;
        deferredRenderContext = null;
        renderFogBlur();
        renderWorldFeatures(context);
    }

    private void renderFogBlur() {
        MinecraftClient client = MinecraftClient.getInstance();
        ru.recoin.implement.features.modules.render.WorldTweaks tweaks = ru.recoin.implement.features.modules.render.WorldTweaks.getInstance();
        if (tweaks != null && tweaks.fogBlurEnabled() && client.gameRenderer != null) {
            float fov = ru.recoin.common.util.render.LegacyRenderSystem.getLastFov();
            if (fov <= 0.0F) fov = client.options.getFov().getValue().floatValue();
            tweaks.renderFogBlur(client.gameRenderer.getBasicProjectionMatrix(fov));
        }
    }

    public void renderWorldFeaturesAfterShaderPack() {
        renderDeferredWorldFeatures();
        WorldRenderContext context = shaderPackRenderContext;
        if (context == null) return;
        shaderPackRenderContext = null;
        renderWorldFeatures(context);
    }
}
