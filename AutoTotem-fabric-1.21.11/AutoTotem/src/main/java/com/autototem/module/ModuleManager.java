package com.autototem.module;

import com.autototem.module.impl.AutoTotemModule;
import com.autototem.module.impl.HudModule;
import com.autototem.module.impl.InterfaceModule;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();

    private ModuleManager() {}

    public static void init() {
        if (!MODULES.isEmpty()) return;
        MODULES.add(new AutoTotemModule());
        MODULES.add(new HudModule());
        MODULES.add(new InterfaceModule());
    }

    public static List<Module> all() {
        return Collections.unmodifiableList(MODULES);
    }

    public static <T extends Module> T get(Class<T> type) {
        for (Module m : MODULES) {
            if (type.isInstance(m)) return type.cast(m);
        }
        throw new IllegalStateException("Module not registered: " + type.getSimpleName());
    }

    public static InterfaceModule ui() {
        return get(InterfaceModule.class);
    }

    public static void tick(MinecraftClient client) {
        for (Module m : MODULES) {
            if (m.isEnabled()) {
                try {
                    m.onTick(client);
                } catch (RuntimeException e) {
                    com.autototem.AutoTotemMod.LOGGER.error("Module {} failed during tick", m.name, e);
                }
            }
        }
    }
}
