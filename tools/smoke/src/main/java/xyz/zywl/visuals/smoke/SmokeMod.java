/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.smoke;

import java.io.File;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod(modid = "visualssmoke", name = "Julia Smoke", version = "1",
     acceptedMinecraftVersions = "[1.8.9]", clientSideOnly = true, acceptableRemoteVersions = "*")
public class SmokeMod {
    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        File out = new File(System.getProperty("smoke.out", "smoke"));
        Driver driver = new Driver(out, System.getProperty("smoke.mode", "mods"), System.getProperty("smoke.scenario", "full"));
        ForgeTicks ticks = new ForgeTicks(driver);
        FMLCommonHandler.instance().bus().register(ticks);
        MinecraftForge.EVENT_BUS.register(ticks);
    }

    public static final class ForgeTicks {
        private final Driver driver;

        ForgeTicks(Driver driver) {
            this.driver = driver;
        }

        @SubscribeEvent
        public void tick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                this.driver.tick();
            }
        }

        @SubscribeEvent
        public void render(TickEvent.RenderTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                this.driver.takePendingShot();
            }
        }
    }
}
