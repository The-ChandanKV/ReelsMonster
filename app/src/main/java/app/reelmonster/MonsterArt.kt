package app.reelmonster

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.withSave

/** Shared local illustration for the Compose dashboard and the overlay window. */
class MonsterArt {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val box = RectF()
    private val ink = 0xFF30204C.toInt()
    private val white = 0xFFFFF7FD.toInt()
    private val blush = 0xFFFF9BBA.toInt()

    fun draw(canvas: Canvas, x: Float, y: Float, size: Float, stage: Stage) = canvas.withSave {
        canvas.translate(x, y)
        canvas.scale(size / 120f, size / 120f)

        fun oval(l: Float, t: Float, r: Float, b: Float, color: Int) {
            paint.color = color
            box.set(l, t, r, b)
            canvas.drawOval(box, paint)
        }

        fun shape(color: Int, draw: Path.() -> Unit) {
            path.reset()
            path.draw()
            path.close()
            paint.color = color
            canvas.drawPath(path, paint)
        }

        val growth = stage.ordinal * 2.2f
        oval(20f, 103f, 100f, 112f, 0x43301C55)
        oval(29f - growth, 89f, 52f, 107f, ink)
        oval(68f, 89f, 91f + growth, 107f, ink)
        shape(stage.color) {
            moveTo(22f, 49f)
            quadTo(14f, 17f - growth, 24f, 15f - growth)
            quadTo(34f, 14f, 47f, 39f)
        }
        shape(stage.color) {
            moveTo(98f, 49f)
            quadTo(106f, 17f - growth, 96f, 15f - growth)
            quadTo(86f, 14f, 73f, 39f)
        }
        shape(0xFFFFC8DB.toInt()) {
            moveTo(25f, 37f)
            quadTo(17f, 15f - growth, 33f, 30f)
            lineTo(39f, 42f)
        }
        shape(0xFFFFC8DB.toInt()) {
            moveTo(95f, 37f)
            quadTo(103f, 15f - growth, 87f, 30f)
            lineTo(81f, 42f)
        }
        if (stage.ordinal >= 2) {
            shape(stage.color) {
                moveTo(42f, 38f)
                quadTo(49f, 16f, 55f, 27f)
                quadTo(67f, 7f, 70f, 27f)
                quadTo(82f, 21f, 75f, 40f)
            }
        }
        oval(17f - growth, 31f - growth, 103f + growth, 101f + growth / 4, stage.color)
        oval(34f, 76f, 86f, 99f, 0x40FFFFFF)
        oval(21f - growth / 2, 67f, 37f, 76f, blush)
        oval(83f, 67f, 99f + growth / 2, 76f, blush)

        if (stage == Stage.OVERFED) {
            shape(ink) { moveTo(31f, 62f); quadTo(42f, 49f, 54f, 62f); quadTo(43f, 56f, 31f, 62f) }
            shape(ink) { moveTo(66f, 62f); quadTo(78f, 49f, 89f, 62f); quadTo(77f, 56f, 66f, 62f) }
            oval(53f, 72f, 67f, 84f, ink)
        } else {
            oval(32f, 46f, 58f, 70f, white)
            oval(62f, 46f, 88f, 70f, white)
            val glance = if (stage == Stage.HUNGRY) 3f else 0f
            oval(42f + glance, 53f, 54f + glance, 67f, ink)
            oval(66f + glance, 53f, 78f + glance, 67f, ink)
            oval(45f + glance, 54f, 49f + glance, 58f, white)
            oval(69f + glance, 54f, 73f + glance, 58f, white)
            val opening = if (stage == Stage.HUNGRY || stage == Stage.GIANT) 7f else 0f
            shape(ink) {
                moveTo(44f, 73f)
                quadTo(60f, 79f, 76f, 73f)
                quadTo(60f, 98f + opening, 44f, 73f)
            }
            shape(white) { moveTo(53f, 76f); lineTo(60f, 77f); quadTo(56f, 86f, 53f, 76f) }
        }
    }
}
