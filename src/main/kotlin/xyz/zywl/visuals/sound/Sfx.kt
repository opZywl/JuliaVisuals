/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.sound

enum class Sfx(private val file: String, private val optional: Boolean = false) {
    GUI_OPEN("gui_open"),
    GUI_CLOSE("gui_close"),
    SECTION("section"),
    CLICK("click"),
    TOGGLE_ON("toggle_on"),
    TOGGLE_OFF("toggle_off"),
    SELECT("select"),
    SLIDER_TICK("slider_tick"),
    SLIDER_RELEASE("slider_release"),
    DROPDOWN("dropdown"),
    SUCCESS("success"),
    ERROR("error"),
    CONFIRM("confirm"),
    EMPTY("empty"),
    HOVER("hover"),
    KEY("key"),
    KEY_UP("key_up", true),
    NOTIFY("notify"),
    DISCORD_DM("discord_dm"),
    DISCORD_MENTION("discord_mention"),
    VOICE_JOIN("voice_join"),
    VOICE_LEAVE("voice_leave"),
    KILL("kill"),
    WHOOSH("whoosh");

    fun file(): String = file

    fun isOptional(): Boolean = optional
}
