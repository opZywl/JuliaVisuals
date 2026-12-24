/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.scoreboard.ScorePlayerTeam

object PlayerFilter {
    private const val COLOR_CODES = "0123456789abcdef"
    private val PALETTE = intArrayOf(0, 170, 43520, 43690, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF)

    @JvmStatic
    fun isNpc(p: EntityPlayer): Boolean {
        val id = p.uniqueID
        return id != null && id.version() == 2
    }

    @JvmStatic
    fun isTeammate(mc: Minecraft, other: EntityPlayer?): Boolean {
        if (mc.thePlayer == null) {
            return false
        }
        if (mc.thePlayer.isOnSameTeam(other)) {
            return true
        }
        val mine = nameColor(mc.thePlayer)
        return mine != '\u0000' && mine == nameColor(other)
    }

    @JvmStatic
    fun teamColor(p: EntityPlayer): Int {
        val team = p.team as? ScorePlayerTeam ?: return 0
        val format = team.chatFormat
        if (format != null && format.isColor && format.colorIndex >= 0 && format.colorIndex < PALETTE.size) {
            return 0xFF000000.toInt() or PALETTE[format.colorIndex]
        }
        val prefix = team.colorPrefix ?: return 0
        var color = 0
        for (i in 0 until prefix.length - 1) {
            if (prefix[i] == '\u00a7') {
                val code = prefix[i + 1].lowercaseChar()
                if (code in COLOR_CODES) {
                    color = code.code
                } else if (code == 'r') {
                    color = 0
                }
            }
        }
        return if (color == 0) 0 else 0xFF000000.toInt() or PALETTE[COLOR_CODES.indexOf(color.toChar())]
    }

    private fun nameColor(p: EntityPlayer?): Char {
        val formatted = p!!.displayName.formattedText
        val nameStart = formatted.indexOf(p.name)
        val limit = if (nameStart < 0) formatted.length else nameStart
        var color = '\u0000'
        for (i in 0 until limit - 1) {
            if (formatted[i] == '\u00a7') {
                val code = formatted[i + 1].lowercaseChar()
                if (code in COLOR_CODES) {
                    color = code
                } else if (code == 'r') {
                    color = '\u0000'
                }
            }
        }
        return color
    }
}
