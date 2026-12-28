# Julia
![Minecraft](https://img.shields.io/badge/game-Minecraft-brightgreen)  
Client-side visual effects and customization for Minecraft 1.8.9, on Lunar Client, OneClient and Minecraft Forge.

Website: [lucas-lima.xyz](https://lucas-lima.xyz)  
Latest [github-actions](https://github.com/opZywl/JuliaVisuals/actions/workflows/build.yml?query=event%3Apush)  
Discord: [discord.gg/3XRFGeqEYD](https://discord.gg/3XRFGeqEYD)

## How To Install Julia?
Download the Julia JAR from the [latest release](https://github.com/opZywl/JuliaVisuals/releases/latest) or from [lucas-lima.xyz](https://lucas-lima.xyz/archives/julia-visuals).

Julia runs on Lunar Client 1.8.9, on OneClient 1.8.9 and on Minecraft 1.8.9 with Forge 11.15.1.2318. The same JAR works for every way of loading it. Use only one way at a time.

### With Forge
- **Step 1:** Install Java 8 [here](https://www.java.com/en/download/) (Skip if you have Java 8)
- **Step 2:** Install Forge 1.8.9 [here](https://maven.minecraftforge.net/net/minecraftforge/forge/1.8.9-11.15.1.2318-1.8.9/forge-1.8.9-11.15.1.2318-1.8.9-installer.jar) (Skip if you have Forge)
- **Step 3:** Start Forge and then close it
- **Step 4:** Put the Julia JAR in the mods folder in your Minecraft directory (%appdata%\.minecraft\mods, or if you are using the official launcher, click the installations tab then click the folder icon next to forge.)
- **Step 5:** Start the game

### With ZAVZ
[ZAVZ](https://github.com/opZywl/Zavz) is the owner's injector. It loads Julia into Lunar Client 1.8.9 and into Minecraft 1.8.9 with Forge.
- **Step 1:** Open Lunar Client 1.8.9, or Minecraft 1.8.9 with Forge
- **Step 2:** In ZAVZ, click **JAR**, select **Julia**, choose the file, then click **Save selection**
- **Step 3:** Click **Start**, then **Detect**, select the game, then **Inject**

ZAVZ copies the file to `%USERPROFILE%\.zywl\visuals\release.jar`, and creates that folder on any PC. If a JAR is already in one of the usual places (your mods folder, Desktop or Downloads), ZAVZ finds it by itself.

Restart the game before switching projects or updating the JAR, because a running game keeps the file in use. If the JAR is already in your mods folder, Julia is already running and ZAVZ will say so.

### With OneClient
[OneClient](https://polyfrost.org/) runs Minecraft 1.8.9 on Ornithe, with Fabric mods. Its QoL bundle includes ForgeCompat, which loads Forge 1.8.9 mods, and Julia runs there as a Forge mod.
- **Step 1:** Open OneClient and use a 1.8.9 instance (the default one works)
- **Step 2:** In the **Mods** tab of the instance, keep the QoL bundle on. ForgeCompat comes from it and Julia needs it
- **Step 3:** Drag the Julia JAR onto the OneClient window, or use **Add from file** in the instance's **Mods** tab. You can also copy it to the `mods` folder of the instance. Updating? Delete the previous Julia JAR first (filter the Mods tab by **Local** to find it)
- **Step 4:** Start the game, join a world and press **Right Control**, or type `/zywl`

Do not install Forge or ZAVZ there. OneClient also brings other HUD and chat mods: if one of them replaces the chat, tab list or HUD class, Julia leaves that part to it and the rest keeps working. On OneClient the sky and cloud colour tint of Atmosphere (and the cloud tint of Dynamic Skies) does not show, because ForgeCompat has no Forge hook there; the fog tint and the rest keep working.

## Opening the menu
Press the menu key or type `/zywl` or `/julia`. The default key is Right Shift, or Right Control on Lunar Client, OneClient and with FDPClient, which already use Right Shift. You can change the key in Options, Controls.

A new install starts with only the WaterMark on. Turn sections on from the menu.

## Where Julia saves things
Everything Julia saves goes to `%USERPROFILE%\.zywl\visuals`: `settings.json`, your key bindings, presets, weapons, skins, particles and GUI check reports. Log lines go to the game's own log.

Settings from earlier versions (`config/julia.json` and its folder in the game's config directory) are imported once automatically and are never deleted.
