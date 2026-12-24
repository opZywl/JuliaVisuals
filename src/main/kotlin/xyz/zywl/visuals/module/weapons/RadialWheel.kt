/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.core.Core

class RadialWheel private constructor(private val wheel: WeaponWheel) {
    fun tick() {
        wheel.tick()
    }

    fun drawBackdrop() {
        if (wheel.showing() && !wheel.inMenu) {
            wheel.renderer.drawBackdropHud()
        }
    }

    fun drawHud() {
        if (wheel.showing() && !wheel.inMenu) {
            wheel.renderer.drawHud()
        }
    }

    fun showing(): Boolean = wheel.showing()

    fun isOpen(): Boolean = wheel.isOpen()

    fun cancel() {
        wheel.cancel(false)
    }

    fun keyForTest(down: Boolean?) {
        wheel.testKey = down
    }

    fun scrollForTest(dir: Int) {
        wheel.scroll(dir)
    }

    fun describeForTest(): String = wheel.describe()

    fun litForTest(): Int = wheel.selected

    companion object {
        @JvmStatic
        fun create(content: WheelContent): RadialWheel? {
            val module = Core.instance!!.modules.get("weapons") as? WeaponsModule ?: return null
            return RadialWheel(WeaponWheel(module.wheelSettings, content))
        }
    }
}
