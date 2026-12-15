package com.autototem.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Small 2D drawing toolkit on top of DrawContext (anti-aliased rounded rectangles, gradients, text). */
public final class Draw {
    private Draw() {}

    public static TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    /** Multiplies the alpha channel of an ARGB colour. */
    public static int alpha(int color, float mul) {
        float m = Math.max(0f, Math.min(1f, mul));
        int a = Math.round(((color >>> 24) & 0xFF) * m);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static int lerp(int c1, int c2, float t) {
        float f = Math.max(0f, Math.min(1f, t));
        int a = mix((c1 >>> 24) & 0xFF, (c2 >>> 24) & 0xFF, f);
        int r = mix((c1 >>> 16) & 0xFF, (c2 >>> 16) & 0xFF, f);
        int g = mix((c1 >>> 8) & 0xFF, (c2 >>> 8) & 0xFF, f);
        int b = mix(c1 & 0xFF, c2 & 0xFF, f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }

    public static void rrect(DrawContext c, float fx, float fy, float fw, float fh, float radius, int color) {
        if ((color >>> 24) == 0) return;
        int x = Math.round(fx), y = Math.round(fy);
        int w = Math.round(fw), h = Math.round(fh);
        if (w <= 0 || h <= 0) return;

        int r = Math.min((int) Math.ceil(radius), Math.min(w, h) / 2);
        if (r <= 0) {
            c.fill(x, y, x + w, y + h, color);
            return;
        }

        c.fill(x, y + r, x + w, y + h - r, color);
        for (int row = 0; row < r; row++) {
            float dy = r - row - 0.5f;
            float dx = (float) Math.sqrt(Math.max(0f, r * r - dy * dy));
            float inset = r - dx;
            int full = (int) Math.ceil(inset);
            float coverage = full - inset;
            int top = y + row;
            int bottom = y + h - 1 - row;

            c.fill(x + full, top, x + w - full, top + 1, color);
            c.fill(x + full, bottom, x + w - full, bottom + 1, color);

            if (coverage > 0.03f && full > 0) {
                int edge = alpha(color, coverage);
                c.fill(x + full - 1, top, x + full, top + 1, edge);
                c.fill(x + w - full, top, x + w - full + 1, top + 1, edge);
                c.fill(x + full - 1, bottom, x + full, bottom + 1, edge);
                c.fill(x + w - full, bottom, x + w - full + 1, bottom + 1, edge);
            }
        }
    }

    public static void rrectBordered(DrawContext c, float x, float y, float w, float h, float r, int fill, int border) {
        rrect(c, x, y, w, h, r, border);
        rrect(c, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    public static void shadow(DrawContext c, float x, float y, float w, float h, float r, float strength) {
        int layers = 8;
        for (int i = layers; i >= 1; i--) {
            rrect(c, x - i, y - i + 3, w + i * 2, h + i * 2, r + i, alpha(0x0C000000, strength));
        }
    }

    public static void hGradient(DrawContext c, int x, int y, int w, int h, int left, int right) {
        int step = 4;
        for (int i = 0; i < w; i += step) {
            float t = (i + step / 2f) / w;
            c.fill(x + i, y, x + Math.min(i + step, w), y + h, lerp(left, right, t));
        }
    }

    public static int width(String s) {
        return font().getWidth(s);
    }

    public static void text(DrawContext c, String s, int x, int y, int color) {
        if ((color >>> 24) < 8) return; // vanilla treats near-zero alpha as opaque
        c.drawText(font(), s, x, y, color, false);
    }

    public static void textShadow(DrawContext c, String s, int x, int y, int color) {
        if ((color >>> 24) < 8) return;
        c.drawText(font(), s, x, y, color, true);
    }

    public static void textCentered(DrawContext c, String s, int cx, int y, int color) {
        text(c, s, cx - width(s) / 2, y, color);
    }

    public static void textRight(DrawContext c, String s, int rightX, int y, int color) {
        text(c, s, rightX - width(s), y, color);
    }
}
