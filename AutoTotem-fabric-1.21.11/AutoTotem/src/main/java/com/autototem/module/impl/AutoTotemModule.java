package com.autototem.module.impl;

import com.autototem.gui.Theme;
import com.autototem.module.Category;
import com.autototem.module.Module;
import com.autototem.setting.BooleanSetting;
import com.autototem.setting.ModeSetting;
import com.autototem.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

/**
 * Keeps a Totem of Undying in the offhand.
 *
 * Slot ids used below refer to the player's own screen handler:
 * 0-8 crafting/armor, 9-35 main inventory, 36-44 hotbar, 45 offhand.
 * Inventory indices 0-8 are the hotbar, 9-35 the main inventory.
 */
public final class AutoTotemModule extends Module {
    public enum Status { DISABLED, EQUIPPED, ARMED, NO_TOTEMS, PAUSED }

    private static final int OFFHAND_BUTTON = 40; // vanilla "swap with offhand"

    private final ModeSetting trigger = add(new ModeSetting(
            "Trigger", "Always keeps a totem ready; Low health only equips when in danger.",
            "Always", "Always", "Low health"));
    private final NumberSetting health = add(new NumberSetting(
            "Health threshold", "Equip when health + absorption is at or below this (2 HP = 1 heart).",
            10, 1, 20, 1, " HP"));
    private final NumberSetting delay = add(new NumberSetting(
            "Delay", "Ticks to wait before equipping a totem (20 ticks = 1 second).",
            1, 0, 10, 1, " ticks"));
    private final BooleanSetting searchHotbar = add(new BooleanSetting(
            "Search hotbar", "Take totems from your hotbar.", true));
    private final BooleanSetting searchInventory = add(new BooleanSetting(
            "Search inventory", "Take totems from your main inventory.", true));
    private final BooleanSetting preferHotbar = add(new BooleanSetting(
            "Prefer hotbar", "Use hotbar totems first so inventory stock is kept as backup.", true));
    private final NumberSetting refillSlot = add(new NumberSetting(
            "Refill hotbar slot", "Keep a spare totem in this hotbar slot (0 = off). Only fills empty slots.",
            0, 0, 9, 1, ""));
    private final BooleanSetting pauseInScreens = add(new BooleanSetting(
            "Pause in menus", "Do nothing while any screen (inventory, chest, chat) is open.", true));
    private final BooleanSetting notify = add(new BooleanSetting(
            "Notifications", "Show an action-bar message when a totem is equipped.", false));

    private Status status = Status.ARMED;
    private boolean pending;
    private int wait;
    private int cooldown;

    public AutoTotemModule() {
        super("auto_totem", "Auto Totem", "Keeps a Totem of Undying in your offhand.",
                Category.COMBAT, true, false);
        health.visibleWhen(() -> trigger.is("Low health"));
    }

    public Status status() {
        return isEnabled() ? status : Status.DISABLED;
    }

    public String statusText() {
        return switch (status()) {
            case DISABLED -> "OFF";
            case EQUIPPED -> "READY";
            case ARMED -> "ARMED";
            case NO_TOTEMS -> "NO TOTEMS";
            case PAUSED -> "PAUSED";
        };
    }

    public int statusColor() {
        return switch (status()) {
            case DISABLED, NO_TOTEMS -> Theme.RED;
            case EQUIPPED -> Theme.GREEN;
            case ARMED -> Theme.GOLD;
            case PAUSED -> Theme.TEXT_DIM;
        };
    }

    @Override
    protected void onEnable() {
        status = Status.ARMED;
        resetState();
    }

    @Override
    protected void onDisable() {
        status = Status.DISABLED;
        resetState();
    }

    private void resetState() {
        pending = false;
        wait = 0;
        cooldown = 0;
    }

    @Override
    public void onTick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        ClientPlayerInteractionManager manager = mc.interactionManager;
        if (player == null || manager == null || mc.world == null) {
            status = Status.PAUSED;
            resetState();
            return;
        }
        if (player.isCreative() || player.isSpectator()
                || (pauseInScreens.on() && mc.currentScreen != null)
                || player.currentScreenHandler != player.playerScreenHandler) {
            status = Status.PAUSED;
            pending = false;
            return;
        }

        boolean offhandHasTotem = player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);

        if (cooldown > 0) {
            cooldown--;
            status = offhandHasTotem ? Status.EQUIPPED : Status.ARMED;
            return;
        }

        if (offhandHasTotem) {
            pending = false;
            status = Status.EQUIPPED;
            refillHotbar(player, manager);
            return;
        }

        if (!needsTotem(player)) {
            pending = false;
            status = Status.ARMED;
            return;
        }

        int slot = findTotemSlot(player);
        if (slot == -1) {
            pending = false;
            status = Status.NO_TOTEMS;
            return;
        }

        if (!pending) {
            pending = true;
            wait = delay.intValue();
        }
        if (wait > 0) {
            wait--;
            status = Status.ARMED;
            return;
        }

        manager.clickSlot(player.playerScreenHandler.syncId, slot, OFFHAND_BUTTON, SlotActionType.SWAP, player);
        pending = false;
        cooldown = Math.max(1, delay.intValue());
        status = Status.EQUIPPED;

        if (notify.on()) {
            player.sendMessage(Text.literal("Auto Totem: totem equipped (" + countTotems(player) + " total)"), true);
        }
    }

    private boolean needsTotem(ClientPlayerEntity player) {
        if (trigger.is("Always")) return true;
        return player.getHealth() + player.getAbsorptionAmount() <= health.number();
    }

    /** Returns a player-screen-handler slot id holding a totem, or -1. */
    private int findTotemSlot(ClientPlayerEntity player) {
        PlayerInventory inv = player.getInventory();
        int first;
        if (preferHotbar.on()) {
            first = scanHotbar(inv);
            return first != -1 ? first : scanMain(inv);
        }
        first = scanMain(inv);
        return first != -1 ? first : scanHotbar(inv);
    }

    private int scanHotbar(PlayerInventory inv) {
        if (!searchHotbar.on()) return -1;
        for (int i = 0; i < 9; i++) {
            if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return 36 + i;
        }
        return -1;
    }

    private int scanMain(PlayerInventory inv) {
        if (!searchInventory.on()) return -1;
        for (int i = 9; i < 36; i++) {
            if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return i;
        }
        return -1;
    }

    /** Moves a spare totem from the main inventory into an empty, user-chosen hotbar slot. */
    private void refillHotbar(ClientPlayerEntity player, ClientPlayerInteractionManager manager) {
        int target = refillSlot.intValue();
        if (target <= 0) return;
        int hotbarIndex = target - 1;
        PlayerInventory inv = player.getInventory();
        if (!inv.getStack(hotbarIndex).isEmpty()) return;
        for (int i = 9; i < 36; i++) {
            if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
                manager.clickSlot(player.playerScreenHandler.syncId, i, hotbarIndex, SlotActionType.SWAP, player);
                cooldown = Math.max(1, delay.intValue());
                return;
            }
        }
    }

    /** Totems in the main inventory, hotbar and offhand. */
    public static int countTotems(ClientPlayerEntity player) {
        PlayerInventory inv = player.getInventory();
        int count = 0;
        for (int i = 0; i < 36; i++) {
            if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) count += inv.getStack(i).getCount();
        }
        if (player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) count += player.getOffHandStack().getCount();
        return count;
    }
}
