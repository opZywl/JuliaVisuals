<div align="center">
<img src="docs/assets/julia-banner.svg" alt="Julia: a pixel art sword lights up the project name, next to a slime with a ring of light" width="100%">
<h3>Visual effects and customization for Minecraft 1.8.9.</h3>
<p>Animated skies, 3D weapons, wings, trails and a HUD of your own. Only your screen changes.</p>

<a href="https://github.com/opZywl/JuliaVisuals/actions/workflows/build.yml?query=branch%3Amain"><img src="https://img.shields.io/github/actions/workflow/status/opZywl/JuliaVisuals/build.yml?branch=main&label=build&color=a78bfa&style=flat-square&labelColor=0b0e17" alt="Build"></a>
<img src="https://img.shields.io/badge/Minecraft-1.8.9-a78bfa?style=flat-square&labelColor=0b0e17" alt="Minecraft 1.8.9">
<img src="https://img.shields.io/badge/Forge-11.15.1.2318-a78bfa?style=flat-square&labelColor=0b0e17" alt="Forge 11.15.1.2318">
<img src="https://img.shields.io/badge/Kotlin-2.4.21-a78bfa?style=flat-square&labelColor=0b0e17" alt="Kotlin 2.4.21">

Website: <a href="https://lucas-lima.xyz">lucas-lima.xyz</a><br>
Latest version: <a href="https://github.com/opZywl/JuliaVisuals/releases/latest">Releases</a><br>
Discord: <a href="https://discord.gg/3XRFGeqEYD">discord.gg/3XRFGeqEYD</a><br>
Leia em <a href="README.pt-BR.md">português</a><br>
</div>

## Demo
<p align="center">
<img src="docs/assets/demo.webp" alt="The sky, the weapon in hand and the menu of Julia changing in a Minecraft 1.8.9 world" width="100%">
</p>

<p align="center"><sub>Recorded in the game with the mod, in a singleplayer world. The cursor was drawn over the video to show the clicks.</sub></p>

| Menu | Weapons | HUD |
|:---:|:---:|:---:|
| <img src="docs/assets/menu.webp" alt="Dynamic Skies page, with a card for each sky and a live preview" width="290"> | <img src="docs/assets/weapons.webp" alt="Weapons page, with the cards and the settings of a 3D weapon" width="290"> | <img src="docs/assets/hud.webp" alt="Crosshair, hotbar, scoreboard, chat and dynamic island restyled by Julia" width="290"> |

## The idea
Julia changes how Minecraft 1.8.9 looks, not how it plays. The sky, the item in your hand, the trail you leave behind and the whole HUD get styles you can pick from a card and then adjust with sliders, most of them with a live preview in the menu.

It works like a set of independent sections. Turn on only the ones you like: a clean crosshair and nothing else, or a black hole over your base.

## What you can change
<table>
<tr><th width="33%">Skies</th><th width="33%">Weapons</th><th width="33%">Movement</th></tr>
<tr>
<td align="center"><img src="docs/assets/clip-skies.webp" alt="Several animated skies, one after the other" width="260"></td>
<td align="center"><img src="docs/assets/clip-weapons.webp" alt="Several 3D weapons in the player's hand, one after the other" width="260"></td>
<td align="center"><img src="docs/assets/clip-movement.webp" alt="A glowing trail follows the player, and rings open where they land" width="260"></td>
</tr>
<tr>
<td valign="top">35 animated skies, from liquid marble to code rain, or a picture of yours.</td>
<td valign="top">36 weapons, smooth or as 3D pixel art, with inspects and dual wield. You can also import your own.</td>
<td valign="top">24 trails behind you and 24 effects where you land or jump.</td>
</tr>
<tr><th>Block outline</th><th>Arrows and pearls</th><th>Music</th></tr>
<tr>
<td align="center"><img src="docs/assets/clip-outline.webp" alt="The crosshair passes over six blocks, and each one lights up with another outline" width="260"></td>
<td align="center"><img src="docs/assets/clip-shots.webp" alt="An arrow, a potion, a snowball and a pearl fly off, each with another trail behind it" width="260"></td>
<td align="center"><img src="docs/assets/clip-music.webp" alt="The island at the top of the screen opens into a card when the song changes" width="260"></td>
</tr>
<tr>
<td valign="top">24 looks for the block you aim at, from neon to dripping honey. The outline also shows how far you are when you break it.</td>
<td valign="top">20 of the trails also follow what you shoot and throw: arrows, pearls, snowballs, eggs, potions and the fishing hook.</td>
<td valign="top">The island shows what Spotify is playing, with the cover and bars that follow the sound. No login: it reads the media controls of Windows 10 and 11.</td>
</tr>
</table>

<p align="center">
<img src="docs/assets/clip-cosmetics.webp" alt="The Cosmetics page of the menu: wings, glasses, halos and capes picked from cards, on a player seen in the live preview" width="100%">
</p>

31 wings, 15 glasses, 14 halos and 13 capes for your own player. They move with you: the wings spread when you fly and fold when you sneak, and the glasses slide down your nose.

| Section | What it does |
|---|---|
| Dynamic Skies | Animated skies that replace the vanilla one |
| Weapons | 3D weapons in place of swords, bows or any item. Imports `.obj`, `.bbmodel`, `.json` and `.vox` |
| Cosmetics | Animated wings, glasses, halos and capes on your own player. Only you see them |
| Trails | Ribbons, comets, footprints and other trails that follow you and what you shoot or throw |
| Landing Impact | An effect on the ground where you land or jump |
| Hit Effect | 24 effects on the players you hit |
| Kill Effects | 24 effects when you defeat a player, played on a copy of their body |
| Target Aura | 20 decorative effects around the player you are aiming at |
| Ambience | Wind, snow, fireflies, petals, aurora and 7 more styles in the air around you |
| Glow | A glow around your held item or bare hand |
| Particles | Color, amount and look of the crit and sharpness particles, with your own images if you want |
| Motion Blur | Fading trails, camera blur or both |
| Block Outline | Light around the block you aim at, in place of the thin black line |
| WaterMark | A dynamic island with FPS, ping, time, the song playing on Spotify and more |
| UI | Crosshair, scoreboard, tab list, chat, nametags and hotbar |
| Misc | Skins, saturation, fullbright, the time and weather you see, and other small options |

## Getting started

### In your own Minecraft
1. Install [Forge 1.8.9](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.8.9.html).
2. Download the `.jar` from [Releases](https://github.com/opZywl/JuliaVisuals/releases/latest) or from [lucas-lima.xyz](https://lucas-lima.xyz/archives/julia-visuals).
3. Put the `.jar` in the `mods` folder. Updating? Delete the previous Julia `.jar` first.
4. Open the game, join a world and press **Right Shift**, or type `/zywl`.

Cosmetics, Block Outline, the music in the island and the trails on arrows are newer than release b2. Until the next release, take the latest build on [lucas-lima.xyz](https://lucas-lima.xyz/archives/julia-visuals) to have them.

A new install starts with only the WaterMark on. Open a section and flip its switch to turn it on.

Only your game needs the mod. The server doesn't.

### On Lunar Client
The same `.jar` runs on Lunar Client 1.8.9, loaded by [ZAVZ](https://github.com/opZywl/Zavz). There the menu key is **Right Control**, because Lunar already uses Right Shift. See the [step by step](docs/INSTALLING.md#with-zavz).

### On OneClient
The same `.jar` runs on OneClient 1.8.9, which loads Forge 1.8.9 mods through ForgeCompat from its QoL bundle. There the menu key is **Right Control**, because OneConfig already uses Right Shift. Keep the QoL bundle (ForgeCompat) on in the instance. See the [step by step](docs/INSTALLING.md#with-oneclient).

### Build it yourself
You need Windows with [Git](https://git-scm.com/download/win), [Python 3](https://www.python.org/downloads/) and [JDK 21](https://adoptium.net/temurin/releases/?version=21) (17 also works).

```bat
git clone https://github.com/opZywl/JuliaVisuals.git
cd JuliaVisuals
.\build.cmd
```

`build.cmd` checks your setup, runs the tests, builds the mod into `build\libs` and copies it to `%USERPROFILE%\.zywl\visuals\release.jar`, where ZAVZ finds it. The first run downloads Minecraft and Java 8 and takes a few minutes. Use `.\build.cmd --no-install` to skip the copy.

### Finding your way in the menu
- **Search:** `Ctrl+Shift+F` looks for a setting in every section at once.
- **Presets:** save the whole setup, or copy it as a code and send it to a friend.
- **Move HUD:** drag each element to where you want it.

## How it works
```mermaid
flowchart TD
  A[Julia .jar] -- mods folder --> B[Forge 1.8.9]
  A -- ZAVZ --> C[Lunar Client 1.8.9]
  B --> D[16 sections<br>in Kotlin]
  C --> D
  D --> E[GLSL shaders<br>skies, glow, glass, blur]
  D --> F[Menu and HUD]
  D --> G[Your settings<br>.zywl/visuals]
```

- **One file:** Forge and Lunar Client load the same `.jar`, with the Kotlin library already inside.
- **Client only:** the mod draws on your screen. It opens no internet connection and sends nothing of its own to the server.
- **Shaders:** the skies, the glow, the block outline, the glass panels and the motion blur run on the graphics card, in 144 GLSL files.
- **Your settings:** everything is saved in `%USERPROFILE%\.zywl\visuals`, outside the game folder. A new file is written completely before it replaces the old one, so a crash doesn't erase your setup.

## Development
The mod is written in Kotlin and compiled to Java 8. The project uses [Unimined](https://github.com/unimined/unimined) with Gradle 8.14.5 and MCP stable 20. Gradle runs on JDK 17 or 21 and downloads the game's Java 8 by itself. The [workspace guide](docs/WORKSPACE.md) has the details.

| Command | What it does |
|---|---|
| `.\build.cmd` | Checks, tests, builds and installs the mod |
| `.\gradlew.bat clean build` | Unit tests, the `.jar` and its verification, as in the CI |
| `.\gradlew.bat test` | Only the unit tests |
| `python tools/smoke/run_smoke.py --help` | Tests that open the real game in a separate folder |

```
build.cmd                              checks, builds and installs everything
src/main/kotlin/xyz/zywl/visuals/      the mod
src/main/resources/assets/julia/       shaders, sounds and weapons
src/zavz/                              entry point used by ZAVZ
src/test/                              unit tests
tools/smoke/                           tests that run inside the game
docs/                                  installing, workspace and contributing
```

To publish a version, update `mod_version` in `gradle.properties` and push the tag with the same name. The workflow builds, tests and creates the release with its SHA-256.

## Troubleshooting
- **The menu doesn't open:** the key is Right Shift on Forge and Right Control on Lunar Client. You can always type `/zywl`, and change the key in Options > Controls.
- **Nothing changed after updating:** close the game before replacing the `.jar`. A running game keeps the old one.
- **It is loaded twice:** use the `mods` folder or ZAVZ, never both.
- **An effect doesn't show up:** check the switch at the top of its section. With OptiFine shaders on, some effects may not appear.
- **The build stops with `AccessDeniedException`:** Windows blocked the downloaded Java 8. Install a JDK 8 in `%USERPROFILE%\.jdks` and run it again.

## Contributing
Bugs and ideas are welcome in the [issues](https://github.com/opZywl/JuliaVisuals/issues). To send code, start with [how to contribute](docs/NOTECONTRIBUTIONS.md). There are also some [fun facts](docs/FUNFACTS.md).

## License
Copyright © 2026 Lucas Lima (Zywl). **All rights reserved.**

You can download the official builds, play for free, and record or stream your game. You cannot publish, sell or reuse Julia, or any part of it, without written permission. Read the full [license](LICENSE).

The few parts made by others, such as the Kotlin library, keep their own licenses: see the [third-party notices](THIRD_PARTY_NOTICES.md).

Julia is not an official Minecraft product and is not associated with Mojang, Microsoft or Lunar Client.

<p align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/julia-dark.gif">
  <img src="docs/assets/julia.gif" alt="Julia logo changing between eight lettering styles" width="160" height="80">
</picture><br>
<sub>Created by <a href="https://lucas-lima.xyz">Lucas Lima (Zywl)</a> · <a href="https://github.com/opZywl">@opZywl</a></sub>
</p>
