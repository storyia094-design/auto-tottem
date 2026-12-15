package com.autototem.gui;

public final class Anim {
    private Anim() {}

    /** Frame-rate independent exponential approach towards a target. */
    public static float approach(float current, float target, float dt, float speed) {
        float t = 1f - (float) Math.exp(-speed * dt);
        float result = current + (target - current) * t;
        return Math.abs(target - result) < 0.001f ? target : result;
    }

    public static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
