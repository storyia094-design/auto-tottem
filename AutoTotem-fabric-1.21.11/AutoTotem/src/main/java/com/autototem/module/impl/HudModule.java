package com.autototem.module.impl;

import com.autototem.module.Category;
import com.autototem.module.Module;
import com.autototem.setting.BooleanSetting;
import com.autototem.setting.ModeSetting;

/** In-game status overlay. Rendering lives in {@link com.autototem.hud.HudRenderer}. */
public final class HudModule extends Module {
    private final ModeSetting position = add(new ModeSetting(
            "Position", "Corner of the screen used by the status overlay.",
            "Top Left", "Top Left", "Top Right", "Bottom Left", "Bottom Right"));
    private final BooleanSetting showCount = add(new BooleanSetting(
            "Totem count", "Show how many totems you are carrying.", true));
    private final BooleanSetting background = add(new BooleanSetting(
            "Background", "Draw a rounded panel behind the overlay.", true));

    public HudModule() {
        super("hud", "Status HUD", "Shows the Auto Totem state on your screen.",
                Category.VISUAL, true, true);
    }

    public String position() {
        return position.get();
    }

    public boolean showCount() {
        return showCount.on();
    }

    public boolean background() {
        return background.on();
    }
}
