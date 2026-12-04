package ru.recoin.implement.features.modules.misc;

import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.EXTEfx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundExecutor;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.SoundSystem;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.mixins.SoundManagerAccessor;
import ru.recoin.mixins.SoundSystemAccessor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public final class BassBoost extends Module {
    private static volatile BassBoost instance;

    public final ValueSetting bass = new ValueSetting("Басы, дБ", "Усиление низких частот")
            .setValue(8.0F).range(1, 18).step(1.0F);

    private final Set<Integer> attachedSources = new HashSet<>();
    private final Set<Integer> knownSources = new HashSet<>();
    private int auxSlot = -1;
    private int effect = -1;
    private boolean failed;
    private boolean effectAttached;
    private int lastDb = -1;

    public BassBoost() {
        super("BassBoost", ModuleCategory.MISC);
        setup(bass);
        instance = this;
    }

    @Override
    public void activate() {
        executeOnSoundThread(() -> {
            BassBoost module = instance;
            if (module != null && module.isState()) {
                for (int pointer : new ArrayList<>(module.knownSources)) {
                    syncSource(pointer);
                }
            }
        });
    }

    @Override
    public void deactivate() {
        executeOnSoundThread(() -> {
            BassBoost module = instance;
            if (module != null) {
                module.detachAllSources();
            }
        });
    }

    public static void registerSource(int pointer) {
        BassBoost module = instance;
        if (module != null) {
            module.knownSources.add(pointer);
            syncSource(pointer);
        }
    }

    public static void syncSource(int pointer) {
        BassBoost module = instance;
        if (module == null) {
            return;
        }

        if (!module.isState() || module.failed) {
            module.detachSource(pointer);
            if (module.attachedSources.isEmpty()) {
                module.detachEffectFromSlot();
            }
            return;
        }

        try {
            if (module.auxSlot == -1) {
                module.initEfx();
            }
            if (module.auxSlot == -1 || module.failed) {
                return;
            }

            module.updateGain();
            module.attachEffectToSlot();
            if (!module.attachedSources.contains(pointer)) {
                AL10.alGetError();
                AL11.alSource3i(pointer, EXTEfx.AL_AUXILIARY_SEND_FILTER,
                        module.auxSlot, 0, EXTEfx.AL_FILTER_NULL);
                if (AL10.alGetError() != AL10.AL_NO_ERROR) {
                    throw new IllegalStateException("OpenAL rejected the BassBoost source send");
                }
                module.attachedSources.add(pointer);
            }
        } catch (Throwable ignored) {
            module.failed = true;
            module.attachedSources.remove(pointer);
        }
    }

    public static void releaseSource(int pointer) {
        BassBoost module = instance;
        if (module != null) {
            module.detachSource(pointer);
            module.knownSources.remove(pointer);
        }
    }

    public static void resetContext() {
        BassBoost module = instance;
        if (module != null) {
            module.auxSlot = -1;
            module.effect = -1;
            module.failed = false;
            module.lastDb = -1;
            module.effectAttached = false;
            module.attachedSources.clear();
            module.knownSources.clear();
        }
    }

    private void executeOnSoundThread(Runnable task) {
        try {
            SoundManager soundManager = MinecraftClient.getInstance().getSoundManager();
            SoundSystem soundSystem = ((SoundManagerAccessor) (Object) soundManager).recoin$getSoundSystem();
            SoundExecutor executor = ((SoundSystemAccessor) (Object) soundSystem).recoin$getTaskQueue();
            executor.send(task);
        } catch (Throwable ignored) {
        }
    }

    private void detachAllSources() {
        for (int pointer : new ArrayList<>(attachedSources)) {
            detachSource(pointer);
        }
        detachEffectFromSlot();
    }

    private void initEfx() {
        int newEffect = -1;
        int newSlot = -1;
        try {
            AL10.alGetError();
            newEffect = EXTEfx.alGenEffects();
            newSlot = EXTEfx.alGenAuxiliaryEffectSlots();
            if (newEffect == 0 || newSlot == 0) {
                throw new IllegalStateException("OpenAL EFX did not create an effect or auxiliary slot");
            }

            EXTEfx.alEffecti(newEffect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_EQUALIZER);
            EXTEfx.alEffectf(newEffect, EXTEfx.AL_EQUALIZER_MID1_GAIN, 0.126F);
            EXTEfx.alEffectf(newEffect, EXTEfx.AL_EQUALIZER_MID2_GAIN, 0.126F);
            EXTEfx.alEffectf(newEffect, EXTEfx.AL_EQUALIZER_HIGH_GAIN, 0.126F);
            EXTEfx.alEffectf(newEffect, EXTEfx.AL_EQUALIZER_LOW_GAIN, gainForDb(bass.getInt()));
            EXTEfx.alAuxiliaryEffectSloti(newSlot, EXTEfx.AL_EFFECTSLOT_EFFECT, newEffect);

            if (AL10.alGetError() != AL10.AL_NO_ERROR) {
                throw new IllegalStateException("OpenAL rejected the BassBoost equalizer");
            }

            effect = newEffect;
            auxSlot = newSlot;
            effectAttached = true;
            lastDb = bass.getInt();
        } catch (Throwable ignored) {
            failed = true;
            if (newSlot > 0) {
                try {
                    EXTEfx.alDeleteAuxiliaryEffectSlots(newSlot);
                } catch (Throwable ignoredDelete) {
                }
            }
            if (newEffect > 0) {
                try {
                    EXTEfx.alDeleteEffects(newEffect);
                } catch (Throwable ignoredDelete) {
                }
            }
        }
    }

    private void updateGain() {
        int currentDb = bass.getInt();
        if (currentDb == lastDb) {
            return;
        }

        AL10.alGetError();
        EXTEfx.alEffectf(effect, EXTEfx.AL_EQUALIZER_LOW_GAIN, gainForDb(currentDb));
        EXTEfx.alAuxiliaryEffectSloti(auxSlot, EXTEfx.AL_EFFECTSLOT_EFFECT, effect);
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            failed = true;
            return;
        }
        effectAttached = true;
        lastDb = currentDb;
    }

    private void attachEffectToSlot() {
        if (effectAttached || auxSlot == -1 || effect == -1) {
            return;
        }
        AL10.alGetError();
        EXTEfx.alAuxiliaryEffectSloti(auxSlot, EXTEfx.AL_EFFECTSLOT_EFFECT, effect);
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            failed = true;
            return;
        }
        effectAttached = true;
    }

    private static float gainForDb(int db) {
        return Math.max(0.126F, Math.min(7.943F, (float) Math.pow(10.0, db / 20.0) - 1.0F));
    }

    private void detachSource(int pointer) {
        if (!attachedSources.remove(pointer) || auxSlot == -1) {
            return;
        }
        try {
            AL11.alSource3i(pointer, EXTEfx.AL_AUXILIARY_SEND_FILTER,
                    EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
        } catch (Throwable ignored) {
        }
    }

    private void detachEffectFromSlot() {
        if (auxSlot == -1 || effect == -1 || !effectAttached) {
            return;
        }
        try {
            AL10.alGetError();
            EXTEfx.alAuxiliaryEffectSloti(auxSlot, EXTEfx.AL_EFFECTSLOT_EFFECT, EXTEfx.AL_EFFECT_NULL);
            if (AL10.alGetError() != AL10.AL_NO_ERROR) {
                failed = true;
                return;
            }
            effectAttached = false;
        } catch (Throwable ignored) {
            failed = true;
        }
    }
}
