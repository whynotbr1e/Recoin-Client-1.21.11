package ru.recoin.common.script.adapter;

import hex.script.api.Particles;
import hex.script.api.Sounds;
import hex.script.api.event.SoundEvent;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.particle.TintedParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import ru.recoin.common.script.ScriptRuntime;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ScriptEffects {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Object MISSING = new Object();
    private final Map<String, Object> sounds = new ConcurrentHashMap<>();
    private final Map<String, Object> particles = new ConcurrentHashMap<>();
    private final SoundEvent soundEvent = new SoundEvent();
    private final Sounds soundsApi = new Sounds(this::play, this::stop, this::names);
    private final Particles particlesApi = new Particles(this::spawn);
    private String[] names;
    private boolean listening;

    public Sounds sounds() {
        listen();
        return soundsApi;
    }

    public Particles particles() {
        listen();
        return particlesApi;
    }

    public void listen() {
        if (listening) return;
        SoundManager manager = mc.getSoundManager();
        if (manager == null) return;
        manager.registerListener(this::heard);
        listening = true;
    }

    private void heard(SoundInstance instance, WeightedSoundSet set, float range) {
        if (instance == null || !ScriptRuntime.INSTANCE.events().listening(SoundEvent.class)) return;
        Identifier id = instance.getId();
        SoundCategory category = instance.getCategory();
        soundEvent.set(id == null ? "" : id.toString(), category == null ? "" : category.getName(), instance.getVolume(), instance.getPitch(),
                instance.getX(), instance.getY(), instance.getZ());
        ScriptRuntime.INSTANCE.events().fire(soundEvent, false);
    }

    private String[] names() {
        if (names == null) {
            Set<Identifier> ids = Registries.SOUND_EVENT.getIds();
            String[] result = new String[ids.size()];
            int index = 0;
            for (Identifier id : ids) result[index++] = id.toString();
            Arrays.sort(result);
            names = result;
        }
        return names.clone();
    }

    private boolean play(String id, double x, double y, double z, float volume, float pitch, boolean positioned) {
        net.minecraft.sound.SoundEvent sound = sound(id);
        if (sound == null) return false;
        float clampedVolume = clamp(volume, 1.0F, 0.0F, 16.0F);
        float clampedPitch = clamp(pitch, 1.0F, 0.5F, 2.0F);
        if (!positioned) {
            return main(() -> mc.getSoundManager().play(PositionedSoundInstance.ui(sound, clampedPitch, clampedVolume)));
        }
        if (mc.world == null || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return false;
        return main(() -> {
            ClientWorld world = mc.world;
            if (world != null) world.playSoundClient(x, y, z, sound, SoundCategory.MASTER, clampedVolume, clampedPitch, false);
        });
    }

    private boolean stop(String id) {
        SoundManager manager = mc.getSoundManager();
        if (manager == null) return false;
        if (id == null) return main(manager::stopAll);
        net.minecraft.sound.SoundEvent sound = sound(id);
        return sound != null && main(() -> manager.stopSounds(sound.id(), null));
    }

    private boolean spawn(String id, int kind, int color, int second, float scale, String extra, double x, double y, double z,
                          double dx, double dy, double dz, int count, double spread) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Double.isFinite(dx) || !Double.isFinite(dy)
                || !Double.isFinite(dz) || !Double.isFinite(spread) || !Float.isFinite(scale)) return false;
        ParticleEffect effect = effect(id, kind, color, second, scale, extra);
        if (effect == null || mc.world == null) return false;
        int amount = MathHelper.clamp(count, 1, 512);
        double radius = Math.max(0.0, spread);
        return main(() -> {
            ClientWorld world = mc.world;
            if (world == null) return;
            Random random = world.getRandom();
            for (int i = 0; i < amount; i++) {
                if (radius <= 0.0) world.addParticleClient(effect, x, y, z, dx, dy, dz);
                else world.addParticleClient(effect, x + random.nextGaussian() * radius, y + random.nextGaussian() * radius,
                        z + random.nextGaussian() * radius, dx, dy, dz);
            }
        });
    }

    private ParticleEffect effect(String id, int kind, int color, int second, float scale, String extra) {
        return switch (kind) {
            case 1 -> new DustParticleEffect(color, Math.max(0.01F, scale));
            case 2 -> new DustColorTransitionParticleEffect(color, second, Math.max(0.01F, scale));
            case 3 -> colored(id, color);
            case 4 -> block(id, extra);
            case 5 -> item(id, extra);
            default -> simple(id);
        };
    }

    @SuppressWarnings("unchecked")
    private ParticleEffect colored(String id, int color) {
        ParticleType<?> type = type(id);
        if (type != ParticleTypes.ENTITY_EFFECT && type != ParticleTypes.TINTED_LEAVES && type != ParticleTypes.FLASH) return null;
        return TintedParticleEffect.create((ParticleType<TintedParticleEffect>) type, color);
    }

    private ParticleEffect simple(String id) {
        if (id == null || id.isEmpty()) return null;
        Object cached = particles.get(id);
        if (cached != null) return cached instanceof ParticleEffect effect ? effect : null;
        ParticleType<?> type = type(id);
        SimpleParticleType simple = type instanceof SimpleParticleType value ? value : null;
        remember(particles, id, simple);
        return simple;
    }

    @SuppressWarnings("unchecked")
    private ParticleEffect item(String id, String item) {
        ParticleType<?> type = type(id);
        if (type != ParticleTypes.ITEM) return null;
        ItemStack stack = ScriptItems.byId(item);
        return stack.isEmpty() ? null : new ItemStackParticleEffect((ParticleType<ItemStackParticleEffect>) type, stack);
    }

    @SuppressWarnings("unchecked")
    private ParticleEffect block(String id, String block) {
        ParticleType<?> type = type(id);
        if (type != ParticleTypes.BLOCK && type != ParticleTypes.BLOCK_MARKER && type != ParticleTypes.FALLING_DUST
                && type != ParticleTypes.DUST_PILLAR && type != ParticleTypes.BLOCK_CRUMBLE) return null;
        Identifier identifier = block != null && !block.isEmpty() ? Identifier.tryParse(block.indexOf(':') < 0 ? "minecraft:" + block : block) : null;
        Block value = identifier == null ? null : Registries.BLOCK.getOptionalValue(identifier).orElse(null);
        return value == null ? null : new BlockStateParticleEffect((ParticleType<BlockStateParticleEffect>) type, value.getDefaultState());
    }

    private ParticleType<?> type(String id) {
        if (id == null || id.isEmpty()) return null;
        Identifier identifier = Identifier.tryParse(id.indexOf(':') < 0 ? "minecraft:" + id : id);
        return identifier == null ? null : Registries.PARTICLE_TYPE.getOptionalValue(identifier).orElse(null);
    }

    private net.minecraft.sound.SoundEvent sound(String id) {
        if (id == null || id.isEmpty()) return null;
        Object cached = sounds.get(id);
        if (cached != null) return cached instanceof net.minecraft.sound.SoundEvent event ? event : null;
        Identifier identifier = Identifier.tryParse(id);
        net.minecraft.sound.SoundEvent event = identifier == null ? null : Registries.SOUND_EVENT.getOptionalValue(identifier).orElse(null);
        remember(sounds, id, event);
        return event;
    }

    private static float clamp(float value, float fallback, float min, float max) {
        return Float.isFinite(value) ? MathHelper.clamp(value, min, max) : fallback;
    }

    private static boolean main(Runnable action) {
        if (mc.isOnThread()) action.run();
        else mc.execute(action);
        return true;
    }

    private static void remember(Map<String, Object> cache, String key, Object value) {
        if (cache.size() >= 256) cache.clear();
        cache.put(key, value == null ? MISSING : value);
    }
}
