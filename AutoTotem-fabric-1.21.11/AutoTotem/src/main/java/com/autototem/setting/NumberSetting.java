package com.autototem.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Locale;

public final class NumberSetting extends Setting<Double> {
    public final double min;
    public final double max;
    public final double step;
    private final String suffix;

    public NumberSetting(String name, String description, double defaultValue,
                         double min, double max, double step, String suffix) {
        super(name, description, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;
        this.suffix = suffix;
        this.value = sanitize(defaultValue);
    }

    @Override
    protected Double sanitize(Double v) {
        double s = v;
        if (step > 0) {
            s = Math.round(s / step) * step;
        }
        s = Math.max(min, Math.min(max, s));
        return Math.round(s * 1_000_000d) / 1_000_000d;
    }

    public double number() {
        return value;
    }

    public int intValue() {
        return (int) Math.round(value);
    }

    public float percent() {
        if (max <= min) return 0f;
        return (float) ((value - min) / (max - min));
    }

    public String display() {
        String n = step >= 1
                ? Integer.toString((int) Math.round(value))
                : String.format(Locale.ROOT, "%.1f", value);
        return n + suffix;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement element) {
        set(element.getAsDouble());
    }
}
