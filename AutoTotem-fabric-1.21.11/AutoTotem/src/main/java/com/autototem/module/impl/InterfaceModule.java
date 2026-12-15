package com.autototem.module.impl;

import com.autototem.module.Category;
import com.autototem.module.Module;
import com.autototem.setting.BooleanSetting;
import com.autototem.setting.NumberSetting;

/** Pure configuration module: customises the click GUI itself. */
public final class InterfaceModule extends Module {
    private final BooleanSetting animations = add(new BooleanSetting(
            "Animations", "Smooth open, close and hover transitions in the menu.", true));
    private final NumberSetting animSpeed = add(new NumberSetting(
            "Animation speed", "How fast menu animations play.", 1.0, 0.5, 2.0, 0.1, "x"));
    private final BooleanSetting dim = add(new BooleanSetting(
            "Dim background", "Darken the game view while the menu is open.", true));
    private final NumberSetting opacity = add(new NumberSetting(
            "Panel opacity", "Opacity of the main window.", 96, 60, 100, 1, "%"));

    public InterfaceModule() {
        super("interface", "Interface", "Customise the look and feel of this menu.",
                Category.VISUAL, false, true);
    }

    public boolean animations() {
        return animations.on();
    }

    public float animSpeed() {
        return (float) animSpeed.number();
    }

    public boolean dim() {
        return dim.on();
    }

    public float opacity() {
        return (float) (opacity.number() / 100.0);
    }
}
