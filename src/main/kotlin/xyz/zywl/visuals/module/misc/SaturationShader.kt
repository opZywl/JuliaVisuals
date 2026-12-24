/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import xyz.zywl.visuals.render.post.PostFrame
import xyz.zywl.visuals.render.post.PostProgram

internal object SaturationShader {
    private const val GRADE = "misc/saturation_grade.fsh"
    private const val DOWNSCALE = "misc/saturation_downscale.fsh"
    private var grade: PostProgram? = null
    private var downscale: PostProgram? = null
    private var uGradeSize = 0
    private var uGradeValues = 0
    private var uGradeDither = 0
    private var uDownSize = 0
    private var uDownTexel = 0

    private fun link() {
        if (grade == null) {
            grade = PostProgram.linkFile("saturation", GRADE, "uScene")
            uGradeSize = grade!!.uniform("uSize")
            uGradeValues = grade!!.uniform("uGrade")
            uGradeDither = grade!!.uniform("uDither")
            downscale = PostProgram.linkFile("saturation preview", DOWNSCALE, "uScene")
            uDownSize = downscale!!.uniform("uSize")
            uDownTexel = downscale!!.uniform("uTexel")
        }
    }

    @JvmStatic
    fun grade(source: Int, w: Int, h: Int, saturation: Float, contrast: Float, vibrance: Float, amount: Float, dither: Boolean) {
        link()
        grade!!.use()
        PostProgram.set(uGradeSize, w.toFloat(), h.toFloat())
        PostProgram.set(uGradeValues, saturation, contrast, vibrance, amount)
        PostProgram.set(uGradeDither, if (dither) 1.0f else 0.0f)
        PostFrame.bind(0, source)
        PostFrame.quad()
    }

    // Retain srcW and srcH for existing callers; the shader uses the output dimensions.
    @JvmStatic
    fun downscale(source: Int, srcW: Int, srcH: Int, w: Int, h: Int) {
        link()
        downscale!!.use()
        PostProgram.set(uDownSize, w.toFloat(), h.toFloat())
        PostProgram.set(uDownTexel, 0.25f / w.toFloat(), 0.25f / h.toFloat())
        PostFrame.bind(0, source)
        PostFrame.quad()
    }
}
