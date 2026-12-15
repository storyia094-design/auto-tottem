# Auto Totem (Fabric, Minecraft Java 1.21.11)

A client-side PvP utility with a modern dark click GUI (purple + gold).
It keeps a **Totem of Undying in your offhand** and manages your totem stock.

## Build

Requirements: **JDK 21** (Gradle 9.2.1) and an internet connection (Gradle downloads Minecraft, Yarn mappings and Fabric API).

```bash
# one-time: create the Gradle wrapper (needs a local Gradle install), or just open the folder in IntelliJ IDEA
gradle wrapper --gradle-version 9.2.1

./gradlew build          # Windows: gradlew.bat build
```

The mod jar is `build/libs/autototem-1.0.0.jar` (ignore the `-sources` jar).
Test in a dev client with `./gradlew runClient`.

## Install

1. Install Fabric Loader 0.18.1+ for Minecraft 1.21.11.
2. Put **Fabric API** and `autototem-1.0.0.jar` into `.minecraft/mods`.

If Gradle can't resolve `fabric_version`/`yarn_mappings`, copy the current values for 1.21.11 from https://fabricmc.net/develop into `gradle.properties`.

## Controls

| Key | Action |
|---|---|
| Right Shift | Open / close the menu (rebindable in Controls > Auto Totem) |
| *(unbound)* | Toggle Auto Totem (bind it in Controls) |
| Type in the menu | Search modules and settings |
| Click a module | Show its settings |
| Click its switch / right-click | Enable / disable |
| Right-click a mode setting | Cycle backwards |
| Esc | Clear search, then close |

## Modules

- **Auto Totem** (Combat) - default OFF.
  Trigger (Always / Low health), health threshold, delay, search hotbar / inventory,
  prefer hotbar, refill a hotbar slot with a spare totem (only into an empty slot),
  pause in menus, action-bar notifications.
- **Status HUD** (Visual) - overlay with ON/OFF, READY / ARMED / NO TOTEMS / PAUSED and totem count; corner and background are configurable.
- **Interface** (Visual) - animations on/off, animation speed, background dim, panel opacity.

Settings are saved to `config/autototem.json`.

## Notes

- It uses the same inventory swap packet as pressing F over a slot; it does nothing in creative/spectator or while a container is open.
- Many multiplayer servers prohibit automated inventory mods. Check the rules before using it online.
- Targets 1.21.11 with Yarn mappings (the last version that has them). 26.1+ uses Mojang names and different Loom, so it needs a port.
- `HudRenderCallback` is deprecated in newer Fabric API but still works on 1.21.11.

## Layout

```
src/main/java/com/autototem
  AutoTotemMod.java        entrypoint, key bindings, tick loop
  module/                  Module framework + AutoTotem, Status HUD, Interface
  setting/                 Boolean / Number / Mode settings
  config/ConfigManager     JSON persistence
  gui/                     ClickGuiScreen, Draw (rounded rects), Anim, Theme
  hud/HudRenderer          in-game overlay
```

## Build without installing anything (GitHub Actions)

1. Create a free GitHub account and a new repository, then upload the contents of this folder (including the `.github` folder).
2. Open the **Actions** tab, wait for "Build mod" to finish (about 3-5 minutes).
3. Open the finished run and download the **autototem-jar** artifact, unzip it and put `autototem-1.0.0.jar` in `.minecraft/mods` together with Fabric API.
