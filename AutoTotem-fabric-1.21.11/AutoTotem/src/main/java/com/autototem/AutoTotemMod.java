package com.autototem;

import com.autototem.config.ConfigManager;
import com.autototem.gui.ClickGuiScreen;
import com.autototem.hud.HudRenderer;
import com.autototem.module.ModuleManager;
import com.autototem.module.impl.AutoTotemModule;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AutoTotemMod implements ClientModInitializer {
    public static final String MOD_ID = "autototem";
    public static final Logger LOGGER = LoggerFactory.getLogger("AutoTotem");

    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));

    public static KeyBinding openGuiKey;
    public static KeyBinding toggleKey;

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        ConfigManager.load();

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autototem.open_gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autototem.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
        HudRenderCallback.EVENT.register(HudRenderer::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ConfigManager.save());

        LOGGER.info("Auto Totem loaded. Press the menu key (default: Right Shift) in-game.");
    }

    private void onTick(MinecraftClient client) {
        while (openGuiKey.wasPressed()) {
            if (client.world != null && client.currentScreen == null) {
                client.setScreen(new ClickGuiScreen());
            }
        }

        while (toggleKey.wasPressed()) {
            AutoTotemModule module = ModuleManager.get(AutoTotemModule.class);
            module.toggle();
            ConfigManager.save();
            if (client.player != null) {
                Text state = Text.literal(module.isEnabled() ? "ON" : "OFF")
                        .formatted(module.isEnabled() ? Formatting.GREEN : Formatting.RED, Formatting.BOLD);
                client.player.sendMessage(Text.literal("Auto Totem: ").formatted(Formatting.GOLD).append(state), true);
            }
        }

        ModuleManager.tick(client);
    }
}
