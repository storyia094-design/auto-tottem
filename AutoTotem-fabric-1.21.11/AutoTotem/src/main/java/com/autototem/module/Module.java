package com.autototem.module;

import com.autototem.setting.Setting;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class Module {
    public final String id;
    public final String name;
    public final String description;
    public final Category category;

    private final boolean togglable;
    private boolean enabled;
    private final List<Setting<?>> settings = new ArrayList<>();

    /** UI animation state, owned by the click GUI (-1 = not initialised yet). */
    public float hoverAnim = 0f;
    public float toggleAnim = -1f;

    protected Module(String id, String name, String description, Category category,
                     boolean togglable, boolean enabledByDefault) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.togglable = togglable;
        this.enabled = togglable && enabledByDefault;
    }

    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    public List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    public boolean isTogglable() {
        return togglable;
    }

    /** Non-togglable modules (pure configuration) are always considered enabled. */
    public boolean isEnabled() {
        return !togglable || enabled;
    }

    public void setEnabled(boolean value) {
        if (!togglable || value == enabled) return;
        enabled = value;
        if (value) onEnable(); else onDisable();
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    /** Used by the config loader; always fires the matching callback. */
    public void loadEnabled(boolean value) {
        if (!togglable) return;
        enabled = value;
        if (value) onEnable(); else onDisable();
    }

    public void resetSettings() {
        for (Setting<?> s : settings) s.reset();
    }

    protected void onEnable() {}

    protected void onDisable() {}

    public void onTick(MinecraftClient client) {}
}
