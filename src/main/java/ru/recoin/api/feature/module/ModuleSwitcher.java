package ru.recoin.api.feature.module;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.Formatting;
import ru.recoin.api.feature.module.exception.ModuleException;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.event.EventHandler;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.common.QuickLogger;
import ru.recoin.implement.features.modules.combat.AutoSwap;

import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ModuleSwitcher implements QuickLogger, QuickImports {
    List<Module> modules;

    public ModuleSwitcher(List<Module> modules, EventManager eventManager) {
        this.modules = modules;
        eventManager.register(this);
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        for (Module module : modules) {
            if (module instanceof AutoSwap autoSwap) {
                autoSwap.onVortexKey(event);
            }
            if (event.isKeyDown(module.getKey()) || event.isKeyReleased(module.getKey())) {
                try {
                    handleModuleState(module, event.action());
                } catch (Exception e) {
                    handleException(module.getName(), e);
                }
            }
        }
    }

    private void handleModuleState(Module module, int action) {
        if (module.getType() == 1 && action == 1) {
            module.switchState();
            return;
        }
        if (module.getType() == 0) {
            if (action == 1) {
                module.setState(true);
            } else if (action == 0) {
                module.setState(false);
            }
        }
    }

    private void handleException(String moduleName, Exception e) {
        if (e instanceof ModuleException) {
            logDirect("[" + moduleName + "] " + Formatting.RED + e.getMessage());
        } else {
            LoggerUtil.error("Error in module " + moduleName + ": " + e.getMessage(), e);
        }
    }
}
