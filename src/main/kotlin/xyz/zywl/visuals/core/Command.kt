/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import net.minecraft.command.CommandBase
import net.minecraft.command.ICommandSender
import xyz.zywl.visuals.gui.GuiCheck
import xyz.zywl.visuals.gui.GuiColors
import xyz.zywl.visuals.gui.UiProbe
import xyz.zywl.visuals.module.watermark.IslandCheck
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.setting.BooleanSetting
import java.util.Arrays
import java.util.Locale

class Command : CommandBase() {
    override fun getCommandName(): String = "zywl"

    override fun getCommandUsage(sender: ICommandSender?): String =
        "/zywl [movehud | dummy [remove|jump|run|kill [crit]] | weapon [reload|play <clip>|check] | gui [check [island]|overlay|colors]]"

    override fun getRequiredPermissionLevel(): Int = 0

    override fun canCommandSenderUseCommand(sender: ICommandSender?): Boolean = true

    override fun getCommandAliases(): List<String> = Arrays.asList("julia", "visuals")

    override fun processCommand(sender: ICommandSender?, args: Array<String>?) {
        if (Core.instance == null || !Core.instance!!.isRunning) {
            Core.chat("Julia is not running.")
            return
        }
        val mc = Minecraft.getMinecraft()
        if (args!!.isEmpty()) {
            Core.instance!!.openMenuNextTick()
            return
        }
        if ("movehud".equals(args[0], ignoreCase = true) || "hud".equals(args[0], ignoreCase = true)) {
            if (mc.theWorld != null) {
                Core.instance!!.openMoveHudNextTick()
            }
            return
        }
        if ("gui".equals(args[0], ignoreCase = true)) {
            val what = if (args.size > 1) args[1].lowercase(Locale.ROOT) else ""
            when {
                what == "check" && args.size > 2 && args[2].equals("island", ignoreCase = true) -> {
                    if (!IslandCheck.start("the menu was not checked", 0)) {
                        Core.chat("The island's check needs a world and the WaterMark on.")
                    }
                }
                what == "check" -> GuiCheck.request()
                what == "overlay" -> {
                    UiProbe.overlay = !UiProbe.overlay
                    Core.chat(if (UiProbe.overlay) "GUI overlay on: the menu outlines every control and text, overlapping ones in red." else "GUI overlay off.")
                }
                what == "colors" || what == "colours" -> GuiColors.request()
                else -> Core.chat("Usage: /zywl gui check [island] | overlay | colors")
            }
            return
        }
        if ("weapon".equals(args[0], ignoreCase = true) || "weapons".equals(args[0], ignoreCase = true)) {
            val m = Core.instance!!.modules.get("weapons")
            if (m is WeaponsModule) {
                Core.chat(m.command(Arrays.copyOfRange(args, 1, args.size)))
            }
            return
        }
        if (!"dummy".equals(args[0], ignoreCase = true)) {
            Core.chat("Usage: ${getCommandUsage(sender)}")
            return
        }
        val action = if (args.size > 1) args[1].lowercase(Locale.ROOT) else ""
        when (action) {
            "", "spawn" -> TestDummy.spawn(mc)
            "remove" -> TestDummy.remove(mc, true)
            "run" -> {
                if (TestDummy.runAround(mc, Long.MAX_VALUE, true)) {
                    Core.chat("The test dummy runs circles around you (sprinting, jumping now and then) to try Trails with All players, team colors, Fair play and Calm in combat; §f/zywl dummy remove§7 stops it.")
                }
            }
            "kill" -> {
                val crit = args.size > 2 && "crit".equals(args[2], ignoreCase = true)
                when {
                    !mc.isSingleplayer -> Core.chat("The test dummy only works in singleplayer (the menu's Test kill plays on a copy of you).")
                    TestDummy.isDead() -> Core.chat("The test dummy is already dead; it comes back in a moment.")
                    !Core.instance!!.killEffects!!.isEnabled -> Core.chat("Kill Effects is switched off.")
                    else -> Core.instance!!.killEffects!!.testKill(mc, crit)
                }
            }
            "jump" -> {
                val jumps = dummyJumpSetting()
                val on = !TestDummy.isJumping()
                if (jumps != null) {
                    jumps.set(on)
                } else {
                    TestDummy.setJumping(on)
                }
                Core.chat(if (on) "The test dummy now jumps every 2 seconds." else "The test dummy stopped jumping.")
            }
            else -> Core.chat("Usage: ${getCommandUsage(sender)}")
        }
    }

    companion object {
        @JvmStatic
        fun runTyped(text: String?): Boolean {
            val typed = if (text == null) "" else text.trim { it <= ' ' }
            val lower = typed.lowercase(Locale.ROOT)
            if (lower != "/zywl" && !lower.startsWith("/zywl ")
                && lower != "/julia" && !lower.startsWith("/julia ")
                && lower != "/visuals" && !lower.startsWith("/visuals ")
            ) {
                return false
            }
            val parts = typed.split(Regex(" +")).dropLastWhile { it.isEmpty() }.toTypedArray()
            try {
                Command().processCommand(Minecraft.getMinecraft().thePlayer, Arrays.copyOfRange(parts, 1, parts.size))
            } catch (failure: Exception) {
                Core.chat("That command failed: ${failure.message}")
            }
            return true
        }

        private fun dummyJumpSetting(): BooleanSetting? {
            val m = Core.instance!!.modules.get("landing_impact") ?: return null
            for (s in m.settings) {
                if (s is BooleanSetting && s.id == "dummyJumps") {
                    return s
                }
            }
            return null
        }
    }
}
