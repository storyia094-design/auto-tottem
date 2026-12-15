package com.autototem.gui;

import com.autototem.AutoTotemMod;
import com.autototem.config.ConfigManager;
import com.autototem.module.Category;
import com.autototem.module.Module;
import com.autototem.module.ModuleManager;
import com.autototem.module.impl.AutoTotemModule;
import com.autototem.module.impl.InterfaceModule;
import com.autototem.setting.BooleanSetting;
import com.autototem.setting.ModeSetting;
import com.autototem.setting.NumberSetting;
import com.autototem.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Modern dark click GUI: category sidebar, searchable module list and a settings panel.
 * Everything is drawn immediate-mode; clickable regions are collected while rendering.
 */
public final class ClickGuiScreen extends Screen {
    private static final int HEADER_H = 46;
    private static final int SIDEBAR_W = 112;
    private static final int CARD_H = 40;
    private static final int CARD_GAP = 6;

    @FunctionalInterface
    private interface Click {
        void run(int button, double mouseX);
    }

    private record Hit(int x, int y, int w, int h, int[] clip, Click click) {}

    private final List<Hit> hits = new ArrayList<>();

    // state
    private Category filter = null;
    private String search = "";
    private Module selected;
    private boolean closing;
    private boolean finished;
    private float openAnim = 0f;
    private long lastNanos = System.nanoTime();

    private float listScroll, listScrollTarget, listMax;
    private float setScroll, setScrollTarget, setMax;

    private NumberSetting draggedSlider;
    private int dragTrackX, dragTrackW;

    private final float[] catHover = new float[3];
    private final float[] catActive = new float[3];

    // per-frame values
    private float alphaMul = 1f;
    private float dt = 0.016f;
    private float k = 1f;
    private int mx, my;
    private String info = "";
    private int x0, y0, winW, winH, listX, listW, setX, setW;

    public ClickGuiScreen() {
        super(Text.literal("Auto Totem"));
        this.selected = ModuleManager.get(AutoTotemModule.class);
        this.catActive[0] = 1f;
    }

    // ------------------------------------------------------------------ helpers

    private int a(int color) {
        return Draw.alpha(color, alphaMul);
    }

    private boolean in(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean inClip(int[] c) {
        return c == null || (mx >= c[0] && mx < c[2] && my >= c[1] && my < c[3]);
    }

    private void hit(int x, int y, int w, int h, int[] clip, Click click) {
        hits.add(new Hit(x, y, w, h, clip, click));
    }

    private void layout() {
        winW = Math.max(420, Math.min(640, width - 24));
        winH = Math.max(250, Math.min(400, height - 24));
        x0 = (width - winW) / 2;
        y0 = (height - winH) / 2 + Math.round((1f - openAnim) * 18f);
        listX = x0 + SIDEBAR_W;
        listW = Math.round((winW - SIDEBAR_W) * 0.44f);
        setX = listX + listW;
        setW = x0 + winW - setX;
    }

    private List<Module> filtered() {
        String q = search.trim().toLowerCase(Locale.ROOT);
        List<Module> out = new ArrayList<>();
        for (Module m : ModuleManager.all()) {
            if (filter != null && m.category != filter) continue;
            if (!q.isEmpty() && !matches(m, q)) continue;
            out.add(m);
        }
        return out;
    }

    private static boolean matches(Module m, String q) {
        if (m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        for (Setting<?> s : m.settings()) {
            if (s.name.toLowerCase(Locale.ROOT).contains(q)) return true;
        }
        return false;
    }

    private void toggleModule(Module m) {
        if (!m.isTogglable()) return;
        m.toggle();
        ConfigManager.save();
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        mx = mouseX;
        my = mouseY;
        long now = System.nanoTime();
        dt = Math.min(0.1f, (now - lastNanos) / 1_000_000_000f);
        lastNanos = now;

        InterfaceModule ui = ModuleManager.ui();
        k = ui.animations() ? ui.animSpeed() : 1000f;

        openAnim = Anim.approach(openAnim, closing ? 0f : 1f, dt, 16f * k);
        if (closing && openAnim <= 0.02f) {
            finished = true;
            return;
        }
        alphaMul = openAnim;

        for (Module m : ModuleManager.all()) {
            float t = m.isEnabled() ? 1f : 0f;
            m.toggleAnim = m.toggleAnim < 0 ? t : Anim.approach(m.toggleAnim, t, dt, 14f * k);
        }

        hits.clear();
        info = "";
        layout();

        if (ui.dim()) {
            int dimA = Math.round(0x90 * alphaMul);
            int bottomA = Math.min(255, dimA + 0x20);
            ctx.fillGradient(0, 0, width, height, (dimA << 24) | 0x050308, (bottomA << 24) | 0x1E0B3A);
        }

        Draw.shadow(ctx, x0, y0, winW, winH, 10, alphaMul);
        Draw.rrectBordered(ctx, x0, y0, winW, winH, 10,
                Draw.alpha(Theme.PANEL, ui.opacity() * alphaMul), a(Theme.BORDER));

        drawHeader(ctx);
        drawSidebar(ctx);
        ctx.fill(x0 + SIDEBAR_W, y0 + HEADER_H + 8, x0 + SIDEBAR_W + 1, y0 + winH - 10, a(Theme.BORDER));
        drawList(ctx);
        drawSettings(ctx);
    }

    private void drawHeader(DrawContext ctx) {
        // logo badge
        Draw.rrect(ctx, x0 + 14, y0 + 11, 24, 24, 7, a(Theme.PURPLE_DARK));
        Draw.rrect(ctx, x0 + 15, y0 + 12, 22, 22, 6, a(Theme.PURPLE));
        Draw.textCentered(ctx, "T", x0 + 26, y0 + 19, a(Theme.GOLD));

        // title
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x0 + 46, y0 + 11);
        ctx.getMatrices().scale(1.3f, 1.3f);
        Draw.text(ctx, "AUTO", 0, 0, a(Theme.GOLD));
        Draw.text(ctx, "TOTEM", Draw.width("AUTO "), 0, a(Theme.PURPLE_SOFT));
        ctx.getMatrices().popMatrix();
        int titleW = Math.round(Draw.width("AUTO TOTEM") * 1.3f);
        Draw.text(ctx, "v1.0", x0 + 46 + titleW + 6, y0 + 14, a(Theme.TEXT_DIM));
        Draw.text(ctx, "PvP utility", x0 + 46, y0 + 28, a(Theme.TEXT_DIM));

        // search box
        int sw = Math.max(120, Math.min(190, Math.round(winW * 0.3f)));
        int sx = x0 + winW - 14 - sw;
        int sy = y0 + 11;
        boolean active = !search.isEmpty();
        Draw.rrectBordered(ctx, sx, sy, sw, 24, 7, a(Theme.CARD), a(active ? Theme.PURPLE : Theme.BORDER));
        int textW = sw - 20;
        if (search.isEmpty()) {
            Draw.text(ctx, "Search modules...", sx + 10, sy + 8, a(Theme.TEXT_DIM));
        } else {
            String shown = Draw.font().trimToWidth(search, textW, true);
            Draw.text(ctx, shown, sx + 10, sy + 8, a(Theme.TEXT));
        }
        if ((System.currentTimeMillis() / 500) % 2 == 0) {
            String shown = search.isEmpty() ? "" : Draw.font().trimToWidth(search, textW, true);
            int cx = sx + 10 + Draw.width(shown);
            ctx.fill(cx, sy + 6, cx + 1, sy + 18, a(Theme.GOLD));
        }

        // accent line
        Draw.hGradient(ctx, x0 + 12, y0 + HEADER_H - 1, winW - 24, 1, a(Theme.PURPLE), a(Theme.GOLD));
    }

    private void drawSidebar(DrawContext ctx) {
        String[] labels = {"All", "Combat", "Visual"};
        Category[] cats = {null, Category.COMBAT, Category.VISUAL};
        int ix = x0 + 10;
        int iw = SIDEBAR_W - 20;
        int ih = 24;

        Draw.text(ctx, "CATEGORIES", ix + 2, y0 + HEADER_H + 10, a(Theme.TEXT_DIM));

        for (int i = 0; i < cats.length; i++) {
            Category cat = cats[i];
            int iy = y0 + HEADER_H + 26 + i * 30;
            boolean hover = in(ix, iy, iw, ih);
            boolean active = filter == cat;
            catHover[i] = Anim.approach(catHover[i], hover ? 1f : 0f, dt, 18f * k);
            catActive[i] = Anim.approach(catActive[i], active ? 1f : 0f, dt, 14f * k);

            if (catHover[i] > 0.01f) {
                Draw.rrect(ctx, ix, iy, iw, ih, 6, a(Draw.alpha(Theme.CARD_HOVER, catHover[i])));
            }
            if (catActive[i] > 0.01f) {
                Draw.rrect(ctx, ix, iy, iw, ih, 6, a(Draw.alpha(Theme.PURPLE, 0.28f * catActive[i])));
                Draw.rrect(ctx, ix, iy + 5, 3, ih - 10, 1, a(Draw.alpha(Theme.GOLD, catActive[i])));
            }
            float glow = Math.max(catActive[i], catHover[i]);
            Draw.text(ctx, labels[i], ix + 12, iy + 8, a(Draw.lerp(Theme.TEXT_DIM, Theme.TEXT, glow)));

            int count = 0;
            for (Module m : ModuleManager.all()) if (cat == null || m.category == cat) count++;
            Draw.textRight(ctx, Integer.toString(count), ix + iw - 8, iy + 8, a(Theme.TEXT_DIM));

            final Category target = cat;
            hit(ix, iy, iw, ih, null, (btn, mxv) -> {
                filter = target;
                listScrollTarget = 0;
            });
        }

        String key = AutoTotemMod.openGuiKey != null
                ? AutoTotemMod.openGuiKey.getBoundKeyLocalizedText().getString()
                : "Right Shift";
        int fy = y0 + winH - 44;
        Draw.text(ctx, "Close menu", ix + 2, fy, a(Theme.TEXT_DIM));
        Draw.text(ctx, key, ix + 2, fy + 11, a(Theme.GOLD));
        Draw.text(ctx, "Just type to search", ix + 2, fy + 24, a(Theme.TEXT_DIM));
    }

    private void drawSwitch(DrawContext ctx, int x, int y, float anim) {
        int w = 28, h = 14;
        Draw.rrect(ctx, x, y, w, h, 7, a(Draw.lerp(0xFF3A3354, Theme.PURPLE, anim)));
        float knobX = x + 2 + (w - h) * anim;
        Draw.rrect(ctx, knobX, y + 2, 10, 10, 5, a(Draw.lerp(0xFFB9B2D0, Theme.GOLD, anim)));
    }

    // ------------------------------------------------------------------ module list

    private void drawList(DrawContext ctx) {
        List<Module> mods = filtered();
        Draw.text(ctx, "MODULES", listX + 14, y0 + HEADER_H + 10, a(Theme.TEXT_DIM));

        int clipTop = y0 + HEADER_H + 24;
        int clipBottom = y0 + winH - 28;
        int viewH = clipBottom - clipTop;
        int contentH = mods.size() * (CARD_H + CARD_GAP);
        listMax = Math.max(0, contentH - viewH);
        listScrollTarget = Anim.clamp(listScrollTarget, 0, listMax);
        listScroll = Anim.approach(listScroll, listScrollTarget, dt, 18f * k);

        int[] clip = {listX, clipTop, listX + listW, clipBottom};
        int cx = listX + 10;
        int cw = listW - 20 - (listMax > 0 ? 4 : 0);

        ctx.enableScissor(clip[0], clip[1], clip[2], clip[3]);
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            int cy = clipTop + 2 + i * (CARD_H + CARD_GAP) - Math.round(listScroll);
            if (cy + CARD_H < clipTop || cy > clipBottom) continue;

            boolean hover = inClip(clip) && in(cx, cy, cw, CARD_H);
            m.hoverAnim = Anim.approach(m.hoverAnim, hover ? 1f : 0f, dt, 18f * k);
            boolean isSelected = m == selected;

            int fill = Draw.lerp(Theme.CARD, Theme.CARD_HOVER, m.hoverAnim);
            int border = isSelected ? Theme.PURPLE : Draw.lerp(Theme.BORDER, Theme.PURPLE_DARK, m.hoverAnim);
            Draw.rrectBordered(ctx, cx, cy, cw, CARD_H, 7, a(fill), a(border));

            int nameColor = Draw.lerp(Theme.TEXT, Theme.GOLD, Math.max(0f, m.toggleAnim));
            Draw.text(ctx, m.name, cx + 10, cy + 9, a(nameColor));
            int descW = cw - 20 - 36;
            Draw.text(ctx, Draw.font().trimToWidth(m.description, descW), cx + 10, cy + 23, a(Theme.TEXT_DIM));

            if (m.isTogglable()) {
                int swx = cx + cw - 38;
                int swy = cy + (CARD_H - 14) / 2;
                drawSwitch(ctx, swx, swy, Math.max(0f, m.toggleAnim));
                hit(cx, cy, cw, CARD_H, clip, (btn, mxv) -> {
                    if (btn == 1) {
                        toggleModule(m);
                    } else {
                        selected = m;
                        setScrollTarget = 0;
                        setScroll = 0;
                    }
                });
                hit(swx - 4, swy - 4, 36, 22, clip, (btn, mxv) -> toggleModule(m));
            } else {
                Draw.textRight(ctx, "CONFIG", cx + cw - 10, cy + 16, a(Theme.PURPLE_SOFT));
                hit(cx, cy, cw, CARD_H, clip, (btn, mxv) -> {
                    selected = m;
                    setScrollTarget = 0;
                    setScroll = 0;
                });
            }
        }
        ctx.disableScissor();

        if (mods.isEmpty()) {
            Draw.textCentered(ctx, "No modules found", listX + listW / 2, clipTop + 24, a(Theme.TEXT_DIM));
        }

        if (listMax > 0) {
            float ratio = viewH / (float) contentH;
            int barH = Math.max(16, Math.round(viewH * ratio));
            int barY = clipTop + Math.round((viewH - barH) * (listScroll / listMax));
            Draw.rrect(ctx, listX + listW - 8, barY, 3, barH, 1, a(Theme.PURPLE_DARK));
        }

        int enabled = 0, total = 0;
        for (Module m : ModuleManager.all()) {
            if (!m.isTogglable()) continue;
            total++;
            if (m.isEnabled()) enabled++;
        }
        Draw.text(ctx, enabled + " of " + total + " modules enabled", listX + 14, y0 + winH - 20,
                a(enabled > 0 ? Theme.GOLD : Theme.TEXT_DIM));
    }

    // ------------------------------------------------------------------ settings panel

    private void drawSettings(DrawContext ctx) {
        int spx = setX + 4;
        int spy = y0 + HEADER_H + 8;
        int spw = setW - 12;
        int sph = winH - HEADER_H - 16;
        Draw.rrectBordered(ctx, spx, spy, spw, sph, 8, a(Theme.PANEL_LIGHT), a(Theme.BORDER));

        Module m = selected;
        if (m == null) {
            Draw.textCentered(ctx, "Select a module", spx + spw / 2, spy + sph / 2, a(Theme.TEXT_DIM));
            return;
        }

        int pad = 12;
        int ix = spx + pad;
        int iw = spw - pad * 2;

        // title
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(ix, spy + 10);
        ctx.getMatrices().scale(1.25f, 1.25f);
        Draw.text(ctx, m.name, 0, 0, a(Theme.TEXT));
        ctx.getMatrices().popMatrix();

        // status pill
        String pillText;
        int pillColor;
        if (!m.isTogglable()) {
            pillText = "ALWAYS ON";
            pillColor = Theme.GOLD;
        } else if (m.isEnabled()) {
            pillText = "ENABLED";
            pillColor = Theme.GREEN;
        } else {
            pillText = "DISABLED";
            pillColor = Theme.RED;
        }
        int pw = Draw.width(pillText) + 22;
        int px = ix + iw - pw;
        int py = spy + 10;
        Draw.rrect(ctx, px, py, pw, 14, 7, a(Draw.alpha(pillColor, 0.18f)));
        Draw.rrect(ctx, px + 6, py + 4, 6, 6, 3, a(pillColor));
        Draw.text(ctx, pillText, px + 16, py + 3, a(pillColor));

        // description
        Draw.text(ctx, Draw.font().trimToWidth(m.description, iw), ix, spy + 28, a(Theme.TEXT_DIM));

        // big toggle button
        int captionY;
        if (m.isTogglable()) {
            int by = spy + 44;
            float t = Math.max(0f, m.toggleAnim);
            Draw.rrectBordered(ctx, ix, by, iw, 22, 7,
                    a(Draw.lerp(Theme.CARD, Theme.PURPLE_DARK, t)),
                    a(Draw.lerp(Theme.BORDER, Theme.GOLD, t)));
            String label = m.isEnabled() ? "ENABLED" : "DISABLED";
            Draw.textCentered(ctx, label, ix + iw / 2, by + 7, a(Draw.lerp(Theme.TEXT_DIM, Theme.GOLD, t)));
            hit(ix, by, iw, 22, null, (btn, mxv) -> toggleModule(m));
            captionY = by + 22 + 10;
        } else {
            captionY = spy + 50;
        }

        // caption + reset
        Draw.text(ctx, "SETTINGS", ix, captionY, a(Theme.TEXT_DIM));
        int resetW = Draw.width("Reset");
        int resetX = ix + iw - resetW;
        boolean resetHover = in(resetX - 4, captionY - 3, resetW + 8, 14);
        Draw.text(ctx, "Reset", resetX, captionY, a(resetHover ? Theme.GOLD : Theme.PURPLE_SOFT));
        hit(resetX - 4, captionY - 3, resetW + 8, 14, null, (btn, mxv) -> {
            m.resetSettings();
            ConfigManager.save();
        });

        // scrollable settings list
        int clipTop = captionY + 14;
        int clipBottom = spy + sph - 36;
        int viewH = clipBottom - clipTop;
        int[] clip = {spx, clipTop, spx + spw, clipBottom};

        int contentH = 0;
        for (Setting<?> s : m.settings()) {
            if (s.isVisible()) contentH += rowHeight(s);
        }
        setMax = Math.max(0, contentH - viewH);
        setScrollTarget = Anim.clamp(setScrollTarget, 0, setMax);
        setScroll = Anim.approach(setScroll, setScrollTarget, dt, 18f * k);

        int rx = spx + 8;
        int rw = spw - 16 - (setMax > 0 ? 6 : 0);
        int ry = clipTop + 2 - Math.round(setScroll);

        ctx.enableScissor(clip[0], clip[1], clip[2], clip[3]);
        for (Setting<?> s : m.settings()) {
            if (!s.isVisible()) continue;
            int rowH = rowHeight(s);
            if (ry + rowH >= clipTop && ry <= clipBottom) {
                drawSettingRow(ctx, s, rx, ry, rw, rowH, clip);
            }
            ry += rowH;
        }
        ctx.disableScissor();

        if (setMax > 0) {
            float ratio = viewH / (float) contentH;
            int barH = Math.max(16, Math.round(viewH * ratio));
            int barY = clipTop + Math.round((viewH - barH) * (setScroll / setMax));
            Draw.rrect(ctx, spx + spw - 8, barY, 3, barH, 1, a(Theme.PURPLE_DARK));
        }

        // info bar
        ctx.fill(spx + 10, clipBottom + 3, spx + spw - 10, clipBottom + 4, a(Theme.BORDER));
        String text = info.isEmpty() ? "Hover a setting for details. Right-click a module to toggle it." : info;
        List<OrderedText> lines = Draw.font().wrapLines(StringVisitable.plain(text), spw - 24);
        int ly = clipBottom + 9;
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            ctx.drawText(Draw.font(), lines.get(i), ix, ly + i * 10, a(Theme.TEXT_DIM), false);
        }
    }

    private static int rowHeight(Setting<?> s) {
        return s instanceof NumberSetting ? 38 : 28;
    }

    private void drawSettingRow(DrawContext ctx, Setting<?> s, int rx, int ry, int rw, int rowH, int[] clip) {
        int boxH = rowH - 4;
        boolean hover = inClip(clip) && in(rx, ry, rw, boxH);
        s.hoverAnim = Anim.approach(s.hoverAnim, hover ? 1f : 0f, dt, 20f * k);
        if (hover) info = s.description;
        int fill = Draw.lerp(Theme.CARD, Theme.CARD_HOVER, s.hoverAnim);
        Draw.rrect(ctx, rx, ry, rw, boxH, 6, a(fill));
        Draw.text(ctx, s.name, rx + 10, ry + (s instanceof NumberSetting ? 6 : 8), a(Theme.TEXT));

        if (s instanceof BooleanSetting bs) {
            float target = bs.on() ? 1f : 0f;
            s.valueAnim = s.valueAnim < 0 ? target : Anim.approach(s.valueAnim, target, dt, 16f * k);
            drawSwitch(ctx, rx + rw - 38, ry + (boxH - 14) / 2, s.valueAnim);
            hit(rx, ry, rw, boxH, clip, (btn, mxv) -> {
                bs.toggle();
                ConfigManager.save();
            });
        } else if (s instanceof ModeSetting ms) {
            String value = ms.get();
            int pillW = Draw.width(value) + 30;
            int pillX = rx + rw - pillW - 8;
            Draw.rrect(ctx, pillX, ry + 4, pillW, 16, 8, a(0xFF2A2342));
            Draw.text(ctx, "<", pillX + 7, ry + 8, a(Theme.GOLD));
            Draw.text(ctx, ">", pillX + pillW - 7 - Draw.width(">"), ry + 8, a(Theme.GOLD));
            Draw.textCentered(ctx, value, pillX + pillW / 2, ry + 8, a(Theme.TEXT));
            hit(rx, ry, rw, boxH, clip, (btn, mxv) -> {
                ms.cycle(btn == 1 ? -1 : 1);
                ConfigManager.save();
            });
        } else if (s instanceof NumberSetting ns) {
            Draw.textRight(ctx, ns.display(), rx + rw - 10, ry + 6, a(Theme.GOLD));
            int tx = rx + 10;
            int tw = rw - 20;
            int ty = ry + 22;
            float target = ns.percent();
            s.valueAnim = s.valueAnim < 0 ? target : Anim.approach(s.valueAnim, target, dt, 24f * k);
            int fillW = Math.round(tw * s.valueAnim);
            Draw.rrect(ctx, tx, ty, tw, 4, 2, a(0xFF2E2745));
            if (fillW > 0) Draw.rrect(ctx, tx, ty, Math.max(4, fillW), 4, 2, a(Theme.PURPLE));
            Draw.rrect(ctx, tx + fillW - 5, ty - 3, 10, 10, 5, a(Theme.GOLD));
            hit(rx, ry + 14, rw, 20, clip, (btn, mxv) -> {
                if (btn == 0) {
                    draggedSlider = ns;
                    dragTrackX = tx;
                    dragTrackW = tw;
                    updateSlider(mxv);
                }
            });
        }
    }

    private void updateSlider(double mouseX) {
        if (draggedSlider == null || dragTrackW <= 0) return;
        double pct = Math.max(0.0, Math.min(1.0, (mouseX - dragTrackX) / (double) dragTrackW));
        draggedSlider.set(draggedSlider.min + pct * (draggedSlider.max - draggedSlider.min));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        if (closing) return true;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            boolean inside = mouseX >= h.x() && mouseX < h.x() + h.w() && mouseY >= h.y() && mouseY < h.y() + h.h();
            if (!inside) continue;
            int[] c = h.clip();
            if (c != null && !(mouseX >= c[0] && mouseX < c[2] && mouseY >= c[1] && mouseY < c[3])) continue;
            h.click().run(button, mouseX);
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (draggedSlider != null) {
            updateSlider(click.x());
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (draggedSlider != null) {
            draggedSlider = null;
            ConfigManager.save();
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        float step = (float) (verticalAmount * 24.0);
        if (mouseX >= listX && mouseX < listX + listW) {
            listScrollTarget = Anim.clamp(listScrollTarget - step, 0, listMax);
        } else if (mouseX >= setX) {
            setScrollTarget = Anim.clamp(setScrollTarget - step, 0, setMax);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (!search.isEmpty()) {
                search = "";
            } else {
                close();
            }
            return true;
        }
        if (AutoTotemMod.openGuiKey != null && AutoTotemMod.openGuiKey.matchesKey(input)) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!search.isEmpty()) {
                search = input.hasCtrl() ? "" : search.substring(0, search.length() - 1);
                listScrollTarget = 0;
            }
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (input.isValidChar() && search.length() < 24) {
            search += input.asString();
            listScrollTarget = 0;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ lifecycle

    /** Starts the close animation; the screen is removed once it has faded out. */
    @Override
    public void close() {
        closing = true;
    }

    @Override
    public void tick() {
        if (finished) {
            MinecraftClient.getInstance().setScreen(null);
        }
    }

    @Override
    public void removed() {
        ConfigManager.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
