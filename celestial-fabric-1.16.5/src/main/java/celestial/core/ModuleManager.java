package celestial.core;

import celestial.modules.combat.AntiBot;
import celestial.modules.combat.AttackAura;
import celestial.modules.combat.AutoTotem;
import celestial.modules.combat.TriggerBot;
import celestial.modules.combat.Velocity;
import celestial.modules.misc.MiscModules;
import celestial.modules.movement.MovementModules;
import celestial.modules.player.PlayerModules;
import celestial.modules.render.ArrayListHud;
import celestial.modules.render.Crosshair;
import celestial.modules.render.Hud;
import celestial.modules.render.Notifications;
import celestial.modules.render.RenderModules;
import celestial.modules.render.StructureTimer;
import celestial.modules.render.TimeChanger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();
    private final Map<Class<? extends Module>, Module> byClass = new HashMap<>();

    public ModuleManager() {
        // Combat
        register(new AttackAura());
        register(new AntiBot());
        register(new AutoTotem());
        register(new TriggerBot());
        register(new Velocity());

        // Movement
        register(new MovementModules.AutoSprint());
        register(new MovementModules.NoSlow());
        register(new MovementModules.Strafe());
        register(new MovementModules.Speed());
        register(new MovementModules.Flight());
        register(new MovementModules.Spider());
        register(new MovementModules.Timer());
        register(new MovementModules.WaterSpeed());
        register(new MovementModules.SuperFirework());
        register(new MovementModules.BlocksLift());

        // Render
        register(new Hud());
        register(new ArrayListHud());
        register(new Notifications());
        register(new Crosshair());
        register(new TimeChanger());
        register(new StructureTimer());
        register(new RenderModules.ChinaHat());
        register(new RenderModules.JumpCircles());
        register(new RenderModules.Trails());
        register(new RenderModules.SwingAnimations());
        register(new RenderModules.NoRender());
        register(new RenderModules.Esp2D());
        register(new RenderModules.BlockEsp());
        register(new RenderModules.ShulkerPreview());
        register(new RenderModules.ItemsOverlay());
        register(new RenderModules.ItemPhysics());
        register(new RenderModules.Pointers());

        // Player
        register(new PlayerModules.AutoRespawn());
        register(new PlayerModules.AutoTool());
        register(new PlayerModules.NoPush());
        register(new PlayerModules.NoDelay());
        register(new PlayerModules.FastBreak());
        register(new PlayerModules.ChestStealer());
        register(new PlayerModules.GuiMove());
        register(new PlayerModules.StreamerMode());
        register(new PlayerModules.AutoExp());
        register(new PlayerModules.AutoLeave());
        register(new PlayerModules.AutoReconnect());
        register(new PlayerModules.AutoUse());
        register(new PlayerModules.Blink());
        register(new PlayerModules.FreeCamera());
        register(new PlayerModules.GhostHand());
        register(new PlayerModules.ItemsDelay());
        register(new PlayerModules.NoClip());
        register(new PlayerModules.NoInteract());
        register(new PlayerModules.Nuker());
        register(new PlayerModules.ProjectileHelper());

        // Util / Misc
        register(new MiscModules.DeathCoords());
        register(new MiscModules.ClickFriend());
        register(new MiscModules.ClickPearl());
        register(new MiscModules.ItemScroller());
        register(new MiscModules.MinecraftOptimizer());
        register(new MiscModules.ChatHelper());
        register(new MiscModules.AutoAuth());
        register(new MiscModules.AntiAfk());
        register(new MiscModules.ElytraSwap());
        register(new MiscModules.FtHelper());
        register(new MiscModules.RwHelper());
        register(new MiscModules.HwHelper());
        register(new MiscModules.EventParser());
        register(new MiscModules.TotemTracker());
        register(new MiscModules.PotionTracker());
        register(new MiscModules.UseTracker());
        register(new MiscModules.LeaveTracker());
        register(new MiscModules.TpsSync());
        register(new MiscModules.NoServerRots());
        register(new MiscModules.SrpSpoofer());
        register(new MiscModules.AutoAccept());
        register(new MiscModules.AutoFish());
        register(new MiscModules.BaseFinder());
        register(new MiscModules.XRay());
        register(new MiscModules.AntiShuffler());
        register(new MiscModules.AutoBuy());
        register(new MiscModules.AutoDuel());
        register(new MiscModules.ClanUpgrader());
        register(new MiscModules.CreeperFarm());
        register(new MiscModules.FarmBuilder());
        register(new MiscModules.GriefJoiner());
    }

    private void register(Module module) {
        modules.add(module);
        byClass.put(module.getClass(), module);
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(Class<T> clazz) {
        return (T) byClass.get(clazz);
    }

    public List<Module> getAll() {
        return Collections.unmodifiableList(modules);
    }
}
