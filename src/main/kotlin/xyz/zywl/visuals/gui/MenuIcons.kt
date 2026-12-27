/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

object MenuIcons {
    @JvmStatic
    fun section(id: String?, cx: Float, cy: Float, s: Float, c: Int) {
        val r = s / 2.0f
        val t = Math.max(0.9f, s * 0.1f)
        when (id) {
            "target_aura" -> {
                Ui.arc(cx, cy, r * 0.62f, t, 0.0f, 360.0f, false, c)
                Ui.circle(cx, cy, r * 0.2f, c)
                Ui.line(cx, cy - r, cx, cy - r * 0.78f, t, true, c)
                Ui.line(cx, cy + r * 0.78f, cx, cy + r, t, true, c)
                Ui.line(cx - r, cy, cx - r * 0.78f, cy, t, true, c)
                Ui.line(cx + r * 0.78f, cy, cx + r, cy, t, true, c)
            }
            "hit_effect" -> {
                for (i in 0 until 8) {
                    val a = i.toDouble() * Math.PI / 4.0 + 0.39269908169872414
                    val inner = r * 0.32f
                    val out = if (i % 2 == 0) r else r * 0.68f
                    Ui.line(cx + Math.cos(a).toFloat() * inner, cy + Math.sin(a).toFloat() * inner, cx + Math.cos(a).toFloat() * out, cy + Math.sin(a).toFloat() * out, t, true, c)
                }
                Ui.circle(cx, cy, r * 0.16f, c)
            }
            "kill_effects" -> {
                Ui.arc(cx, cy - r * 0.12f, r * 0.62f, t, 0.0f, 360.0f, false, c)
                Ui.circle(cx - r * 0.25f, cy - r * 0.12f, r * 0.15f, c)
                Ui.circle(cx + r * 0.25f, cy - r * 0.12f, r * 0.15f, c)
                Ui.line(cx - r * 0.3f, cy + r * 0.5f, cx - r * 0.3f, cy + r * 0.9f, t, true, c)
                Ui.line(cx, cy + r * 0.52f, cx, cy + r * 0.9f, t, true, c)
                Ui.line(cx + r * 0.3f, cy + r * 0.5f, cx + r * 0.3f, cy + r * 0.9f, t, true, c)
            }
            "landing_impact" -> {
                Ui.line(cx, cy - r, cx, cy + r * 0.25f, t, true, c)
                Ui.line(cx, cy + r * 0.3f, cx - r * 0.38f, cy - r * 0.08f, t, true, c)
                Ui.line(cx, cy + r * 0.3f, cx + r * 0.38f, cy - r * 0.08f, t, true, c)
                Ui.line(cx - r, cy + r * 0.82f, cx + r, cy + r * 0.82f, t, true, c)
            }
            "trails" -> {
                Ui.arc(cx + r * 0.45f, cy + r * 0.45f, r * 1.05f, t, 270.0f, 90.0f, true, c)
                Ui.arc(cx + r * 0.45f, cy + r * 0.45f, r * 0.6f, t * 0.85f, 285.0f, 70.0f, true, c)
                Ui.circle(cx + r * 0.45f, cy - r * 0.6f, r * 0.26f, c)
            }
            "particles" -> {
                sparkle(cx - r * 0.3f, cy + r * 0.2f, r * 0.62f, t, c)
                sparkle(cx + r * 0.5f, cy - r * 0.45f, r * 0.38f, t * 0.85f, c)
                sparkle(cx + r * 0.55f, cy + r * 0.6f, r * 0.26f, t * 0.8f, c)
            }
            "weapons" -> {
                Ui.line(cx - r * 0.55f, cy + r * 0.55f, cx + r * 0.9f, cy - r * 0.9f, t * 1.15f, true, c)
                Ui.line(cx - r * 0.75f, cy + r * 0.05f, cx - r * 0.05f, cy + r * 0.75f, t, true, c)
                Ui.circle(cx - r * 0.8f, cy + r * 0.8f, r * 0.17f, c)
            }
            "glow" -> {
                Ui.circle(cx, cy, r * 0.36f, c)
                for (i in 0 until 8) {
                    val a = i.toDouble() * Math.PI / 4.0
                    Ui.line(cx + Math.cos(a).toFloat() * r * 0.6f, cy + Math.sin(a).toFloat() * r * 0.6f, cx + Math.cos(a).toFloat() * r * 0.92f, cy + Math.sin(a).toFloat() * r * 0.92f, t, true, c)
                }
            }
            "ambience" -> {
                val ys = floatArrayOf(-0.5f, 0.05f, 0.6f)
                val ends = floatArrayOf(0.55f, 0.85f, 0.35f)
                for (i in 0 until 3) {
                    val y = cy + r * ys[i]
                    val end = cx + r * ends[i]
                    Ui.line(cx - r, y, end, y, t, true, c)
                    Ui.arc(end, y - r * 0.2f, r * 0.2f, t, 90.0f, 180.0f, true, c)
                }
            }
            "dynamic_skies" -> {
                Ui.arc(cx - r * 0.12f, cy + r * 0.05f, r * 0.62f, t * 1.9f, 180.0f, 230.0f, true, c)
                sparkle(cx + r * 0.55f, cy - r * 0.55f, r * 0.32f, t * 0.8f, c)
            }
            "motion_blur" -> {
                Ui.circle(cx + r * 0.45f, cy, r * 0.42f, c)
                Ui.line(cx - r, cy - r * 0.42f, cx - r * 0.1f, cy - r * 0.42f, t, true, c)
                Ui.line(cx - r * 0.7f, cy, cx - r * 0.1f, cy, t, true, c)
                Ui.line(cx - r, cy + r * 0.42f, cx - r * 0.1f, cy + r * 0.42f, t, true, c)
            }
            "watermark" -> {
                Ui.outline(cx - r, cy - r * 0.42f, s, r * 0.84f, r * 0.42f, t, c)
                Ui.circle(cx - r * 0.5f, cy, r * 0.16f, c)
                Ui.line(cx - r * 0.15f, cy, cx + r * 0.55f, cy, t, true, c)
            }
            "ui" -> {
                Ui.outline(cx - r, cy - r * 0.75f, s, r * 1.5f, r * 0.25f, t, c)
                Ui.line(cx, cy - r * 0.35f, cx, cy + r * 0.05f, t * 0.9f, true, c)
                Ui.line(cx - r * 0.2f, cy - r * 0.15f, cx + r * 0.2f, cy - r * 0.15f, t * 0.9f, true, c)
                Ui.line(cx - r * 0.55f, cy + r * 0.42f, cx + r * 0.55f, cy + r * 0.42f, t, true, c)
            }
            "misc" -> {
                val ys = floatArrayOf(-0.55f, 0.0f, 0.55f)
                val knobs = floatArrayOf(-0.35f, 0.4f, -0.05f)
                for (i in 0 until 3) {
                    val y = cy + r * ys[i]
                    Ui.line(cx - r, y, cx + r, y, t, true, c)
                    Ui.circle(cx + r * knobs[i], y, t * 1.7f, c)
                }
            }
            "cosmetics" -> {
                for (side in intArrayOf(1, -1)) {
                    val last = WING.size / 2 - 1
                    for (i in 0 until last) {
                        Ui.line(
                            cx + side * r * WING[i * 2], cy + r * WING[i * 2 + 1],
                            cx + side * r * WING[i * 2 + 2], cy + r * WING[i * 2 + 3], t, true, c,
                        )
                    }
                }
            }
            "block_outline" -> {
                for (i in 0 until CUBE.size / 4) {
                    Ui.line(cx + r * CUBE[i * 4], cy + r * CUBE[i * 4 + 1], cx + r * CUBE[i * 4 + 2], cy + r * CUBE[i * 4 + 3], t, true, c)
                }
            }
            else -> {
                Ui.circle(cx, cy, r * 0.45f, c)
            }
        }
    }

    private val WING = floatArrayOf(
        0.14f, 0.62f, 0.14f, 0.1f, 0.3f, -0.3f, 0.6f, -0.62f, 1.0f, -0.78f, 0.98f, -0.4f, 0.72f, -0.12f,
        0.76f, 0.14f, 0.46f, 0.32f, 0.42f, 0.56f, 0.14f, 0.62f,
    )

    private val CUBE = floatArrayOf(
        0.0f, -1.0f, 0.86f, -0.5f, 0.86f, -0.5f, 0.86f, 0.5f, 0.86f, 0.5f, 0.0f, 1.0f,
        0.0f, 1.0f, -0.86f, 0.5f, -0.86f, 0.5f, -0.86f, -0.5f, -0.86f, -0.5f, 0.0f, -1.0f,
        -0.86f, -0.5f, 0.0f, 0.0f, 0.86f, -0.5f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f,
    )

    private fun sparkle(cx: Float, cy: Float, r: Float, t: Float, c: Int) {
        Ui.line(cx, cy - r, cx, cy + r, t, true, c)
        Ui.line(cx - r, cy, cx + r, cy, t, true, c)
        Ui.circle(cx, cy, t * 0.9f, c)
    }

    @JvmStatic
    fun search(cx: Float, cy: Float, s: Float, c: Int) {
        val r = s * 0.3f
        val t = Math.max(0.9f, s * 0.11f)
        val ox = cx - s * 0.08f
        val oy = cy - s * 0.08f
        Ui.outline(ox - r, oy - r, r * 2.0f, r * 2.0f, r, t, c)
        val k = 0.7071f
        Ui.line(ox + r * k + t * 0.3f, oy + r * k + t * 0.3f, cx + s * 0.42f, cy + s * 0.42f, t * 1.15f, true, c)
    }

    @JvmStatic
    fun sections(cx: Float, cy: Float, s: Float, c: Int) {
        val t = Math.max(0.9f, s * 0.11f)
        val x = cx - s / 2.0f
        for (i in -1..1) {
            val y = cy + i.toFloat() * s * 0.32f
            Ui.circle(x + t, y, t * 0.95f, c)
            Ui.line(x + s * 0.3f, y, x + s, y, t, true, c)
        }
    }

    @JvmStatic
    fun reset(cx: Float, cy: Float, r: Float, c: Int) {
        val t = Math.max(0.8f, r * 0.26f)
        Ui.arc(cx, cy, r, t, 70.0f, 310.0f, true, c)
        val end = Math.toRadians(20.0)
        val ex = cx + Math.sin(end).toFloat() * r
        val ey = cy - Math.cos(end).toFloat() * r
        val dir = Math.atan2(Math.sin(end), Math.cos(end))
        for (k in -1..1 step 2) {
            val a = dir + Math.PI + k.toDouble() * Math.toRadians(40.0)
            Ui.line(ex, ey, ex + Math.cos(a).toFloat() * r * 0.75f, ey + Math.sin(a).toFloat() * r * 0.75f, t, true, c)
        }
    }

    @JvmStatic
    fun jump(cx: Float, cy: Float, c: Int) {
        for (i in 0..6) {
            val t = i.toFloat() / 6.0f
            Ui.circle(cx - 3.2f + t * 6.4f, cy + 3.2f - t * 6.4f, 0.7f, c)
        }
        for (i in 1..4) {
            val t = i.toFloat() * 0.9f
            Ui.circle(cx + 3.2f - t, cy - 3.2f, 0.7f, c)
            Ui.circle(cx + 3.2f, cy - 3.2f + t, 0.7f, c)
        }
    }

    @JvmStatic
    fun back(cx: Float, cy: Float, s: Float, c: Int) {
        val r = s / 2.0f
        val t = Math.max(0.8f, s * 0.12f)
        Ui.line(cx - r, cy, cx + r, cy, t, true, c)
        Ui.line(cx - r, cy, cx - r * 0.35f, cy - r * 0.62f, t, true, c)
        Ui.line(cx - r, cy, cx - r * 0.35f, cy + r * 0.62f, t, true, c)
    }

    @JvmStatic
    fun chevron(cx: Float, cy: Float, size: Float, t: Float, c: Int) {
        val angle = t.toDouble() * Math.PI / 2.0
        val dx = Math.cos(angle)
        val dy = Math.sin(angle)
        val th = Math.max(0.9f, size * 0.42f)
        val tipX = (cx.toDouble() + dx * size.toDouble() * 0.5).toFloat()
        val tipY = (cy.toDouble() + dy * size.toDouble() * 0.5).toFloat()
        for (s in -1..1 step 2) {
            val ex = (cx.toDouble() - dx * size.toDouble() * 0.5 - dy * size.toDouble() * s.toDouble()).toFloat()
            val ey = (cy.toDouble() - dy * size.toDouble() * 0.5 + dx * size.toDouble() * s.toDouble()).toFloat()
            Ui.line(tipX, tipY, ex, ey, th, true, c)
        }
    }

    @JvmStatic
    fun move(cx: Float, cy: Float, s: Float, c: Int) {
        val r = s / 2.0f
        val t = Math.max(0.8f, s * 0.11f)
        val h = r * 0.34f
        Ui.line(cx - r, cy, cx + r, cy, t, true, c)
        Ui.line(cx, cy - r, cx, cy + r, t, true, c)
        for (k in -1..1 step 2) {
            val ex = cx + k.toFloat() * r
            val ey = cy + k.toFloat() * r
            Ui.line(ex, cy, ex - k.toFloat() * h, cy - h, t, true, c)
            Ui.line(ex, cy, ex - k.toFloat() * h, cy + h, t, true, c)
            Ui.line(cx, ey, cx - h, ey - k.toFloat() * h, t, true, c)
            Ui.line(cx, ey, cx + h, ey - k.toFloat() * h, t, true, c)
        }
    }

    @JvmStatic
    fun play(cx: Float, cy: Float, s: Float, c: Int) {
        val steps = 8
        val w = s * 0.85f
        val x0 = cx - w * 0.4f
        val step = w / steps.toFloat()
        for (i in 0 until steps) {
            val h = s / 2.0f * (1.0f - i.toFloat() / steps.toFloat())
            Ui.rect(x0 + i.toFloat() * step, cy - h, step + 0.05f, h * 2.0f, c)
        }
    }
}
