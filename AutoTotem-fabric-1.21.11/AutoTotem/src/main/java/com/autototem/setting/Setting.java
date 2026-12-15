package com.autototem.setting;

import com.google.gson.JsonElement;

import java.util.function.BooleanSupplier;

/** Base class for every configurable value of a module. */
public abstract class Setting<T> {
    public final String name;
    public final String description;

    protected T value;
    protected final T defaultValue;
    private BooleanSupplier visibility = () -> true;

    /** UI animation state, owned by the click GUI (-1 = not initialised yet). */
    public float hoverAnim = 0f;
    public float valueAnim = -1f;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public T get() {
        return value;
    }

    public void set(T newValue) {
        this.value = sanitize(newValue);
    }

    protected T sanitize(T newValue) {
        return newValue;
    }

    public void reset() {
        this.value = defaultValue;
    }

    public boolean isVisible() {
        return visibility.getAsBoolean();
    }

    public void visibleWhen(BooleanSupplier condition) {
        this.visibility = condition;
    }

    public abstract JsonElement toJson();

    public abstract void fromJson(JsonElement element);
}
