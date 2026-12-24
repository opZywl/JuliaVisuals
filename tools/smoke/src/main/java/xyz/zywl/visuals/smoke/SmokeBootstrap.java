/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.smoke;

import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import xyz.zywl.visuals.bootstrap.ZavzBootstrap;
import xyz.zywl.visuals.core.SmokeEvents;
import xyz.zywl.visuals.hook.Bridge;

public final class SmokeBootstrap {
    private SmokeBootstrap() {
    }

    private static void enterWorldFirst() throws InterruptedException {
        final Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(new Runnable() {
            @Override
            public void run() {
                WorldSettings settings = new WorldSettings(4815162342L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT);
                settings.enableCommands();
                mc.launchIntegratedServer("smoke-first", "smoke-first", settings);
            }
        });
        for (int i = 0; i < 1200; i++) {
            Thread.sleep(50L);
            if (mc.thePlayer != null && mc.theWorld != null && mc.currentScreen == null && mc.thePlayer.ticksExisted > 60) {
                return;
            }
        }
    }

    public static void start() throws Exception {
        if ("inworld".equals(System.getProperty("smoke.variant"))) {
            SmokeBootstrap.enterWorldFirst();
        }
        ZavzBootstrap.start();
        File out = new File(System.getProperty("smoke.out", "smoke"));
        final Driver driver = new Driver(out, "lunar", System.getProperty("smoke.scenario", "full"));
        Bridge.attach(new SmokeEvents(new Runnable() {
            @Override
            public void run() {
                driver.tick();
            }
        }, new Runnable() {
            @Override
            public void run() {
                driver.takePendingShot();
            }
        }));
    }
}
