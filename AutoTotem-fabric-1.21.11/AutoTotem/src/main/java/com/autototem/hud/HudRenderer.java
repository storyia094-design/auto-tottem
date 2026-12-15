package com.autototem.hud;

import com.autototem.gui.ClickGuiScreen;
import com.autototem.gui.Draw;
import com.autototem.gui.Theme;
import com.autototem.module.ModuleManager;
import com.autototem.module.impl.AutoTotemModule;
import com.autototem.module.impl.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/** Draws the always-visible status overlay (ON/OFF, state and totem count). */
public final class HudRenderer {
    private HudRenderer() {}

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        if (mc.currentScreen instanceof ClickGuiScreen) return;

        HudModule hud = ModuleManager.get(HudModule.class);
        if (!hud.isEnabled()) return;
        AutoTotemModule module = ModuleManager.get(AutoTotemModule.class);

        String name = "Auto Totem";
        String state = module.statusText();
        int stateColor = module.statusColor();
        boolean count = hud.showCount();
        boolean bg = hud.background();

        int pad = 7;
        int w = Math.max(112, Draw.width(name) + Draw.width(state) + pad * 2 + 24);
        int h = count ? 36 : 22;

        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        int x;
        int y;
        switch (hud.position()) {
            case "Top Right" -> { x = sw - w - 6; y = 6; }
            case "Bottom Left" -> { x = 6; y = sh - h - 6; }
            case "Bottom Right" -> { x = sw - w - 6; y = sh - h - 6; }
            default -> { x = 6; y = 6; }
        }

        if (bg) {
            Draw.rrectBordered(ctx, x, y, w, h, 6, 0xE60F0B18, 0xFF3A2D63);
            Draw.rrect(ctx, x + 1, y + 5, 2, h - 10, 1, Theme.GOLD);
        }

        int tx = x + pad + 10;
        Draw.rrect(ctx, x + pad, y + 8, 6, 6, 3, stateColor);
        Draw.textShadow(ctx, name, tx, y + 7, Theme.TEXT);
        Draw.textShadow(ctx, state, x + w - pad - Draw.width(state), y + 7, stateColor);

        if (count) {
            int totems = AutoTotemModule.countTotems(mc.player);
            Draw.textShadow(ctx, "Totems", tx, y + 21, Theme.TEXT_DIM);
            String n = Integer.toString(totems);
            Draw.textShadow(ctx, n, x + w - pad - Draw.width(n), y + 21, totems > 0 ? Theme.GOLD : Theme.RED);
        }
    }
}
