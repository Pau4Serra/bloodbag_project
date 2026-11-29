package cat.tecnocampus.bloodbag.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import cat.tecnocampus.bloodbag.R
import java.io.OutputStream
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun writeStoryImage(context: Context, invitation: SharedInvitation, output: OutputStream) {
    val day = invitation.campaign.startAt.toDate().toInstant().atZone(ZoneId.of("Europe/Madrid"))
    val month = day.format(DateTimeFormatter.ofPattern("LLLL", Locale.forLanguageTag("ca-ES")))
    val preposition = if (month.first() in "aeiou") "d’" else "de "
    val date = "${day.dayOfMonth} $preposition$month"
    val image = StoryImage.render(context, invitation.campaign.title, date)
    try {
        check(image.compress(Bitmap.CompressFormat.PNG, 100, output))
    } finally {
        image.recycle()
    }
}

/** One renderer for the Instagram attachment, saved image and visual regression previews. */
internal object StoryImage {
    private val gold = Color.rgb(245, 175, 3)
    private val ink = Color.rgb(31, 30, 33)
    private val muted = Color.rgb(98, 97, 102)
    private val paper = Color.rgb(247, 247, 245)

    fun render(context: Context, title: String, date: String): Bitmap {
        val image = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(image)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            fun fill(color: Int) { paint.color = color; paint.style = Paint.Style.FILL }
            fun text(value: String, x: Float, y: Float, width: Int, size: Float, color: Int = ink,
                     bold: Boolean = false, maxHeight: Int = Int.MAX_VALUE, minSize: Float = size,
                     lineSpacing: Float = 1.06f): Float {
                val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
                }
                fun layout(fontSize: Float): StaticLayout {
                    textPaint.textSize = fontSize
                    return StaticLayout.Builder.obtain(value, 0, value.length, textPaint, width)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                        .setLineSpacing(0f, lineSpacing).build()
                }
                var fontSize = size
                var block = layout(fontSize)
                while (block.height > maxHeight && fontSize > minSize) {
                    fontSize = (fontSize - 1f).coerceAtLeast(minSize)
                    block = layout(fontSize)
                }
                check(block.height <= maxHeight) { "Story text exceeds its reserved area" }
                canvas.save()
                canvas.translate(x, y)
                block.draw(canvas)
                canvas.restore()
                return y + block.height
            }
            fun logo(resource: Int, left: Int, top: Int, width: Int, height: Int) {
                val drawable = requireNotNull(context.getDrawable(resource))
                val scale = minOf(width.toFloat() / drawable.intrinsicWidth, height.toFloat() / drawable.intrinsicHeight)
                val scaledWidth = (drawable.intrinsicWidth * scale).toInt()
                val scaledHeight = (drawable.intrinsicHeight * scale).toInt()
                drawable.setBounds(left, top + (height - scaledHeight) / 2, left + scaledWidth, top + (height + scaledHeight) / 2)
                drawable.draw(canvas)
            }

            canvas.drawColor(paper)
            fill(gold)
            canvas.drawRect(0f, 0f, 1080f, 780f, paint)

            // Quiet geometric detail keeps the headline and the original brand marks legible.
            paint.color = Color.argb(35, 31, 30, 33)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawCircle(1125f, 455f, 280f, paint)
            canvas.drawCircle(1125f, 455f, 320f, paint)
            fill(Color.argb(90, 255, 255, 255))
            canvas.drawPath(Path().apply {
                moveTo(950f, 285f)
                cubicTo(929f, 318f, 891f, 351f, 891f, 386f)
                cubicTo(891f, 466f, 1009f, 466f, 1009f, 386f)
                cubicTo(1009f, 351f, 971f, 318f, 950f, 285f)
                close()
            }, paint)

            // Keep content below Instagram's top controls and above its reply controls.
            fill(Color.WHITE)
            canvas.drawRoundRect(RectF(72f, 191f, 184f, 303f), 26f, 26f, paint)
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(RectF(80f, 199f, 176f, 295f), 18f, 18f, Path.Direction.CW) })
            logo(R.drawable.ic_batega, 80, 199, 96, 96)
            canvas.restore()
            text("BLOODBAG", 210f, 222f, 650, 49f, bold = true)

            text("El campus\nque dona vida.", 72f, 395f, 936, 88f, bold = true, lineSpacing = .88f)
            text("Fem equip, donem vida.", 78f, 650f, 930, 39f)

            fill(Color.WHITE)
            canvas.drawRoundRect(RectF(72f, 850f, 1008f, 1130f), 30f, 30f, paint)
            fill(gold)
            canvas.drawRoundRect(RectF(108f, 886f, 116f, 915f), 4f, 4f, paint)
            text("PROPERA DONACIÓ", 136f, 886f, 790, 25f, color = muted, bold = true)
            text(title, 108f, 940f, 864, 46f, bold = true, maxHeight = 94, minSize = 23f)
            text(date, 108f, 1057f, 864, 34f, color = muted, maxHeight = 44, minSize = 28f)

            text("T’hi apuntes?", 78f, 1192f, 930, 38f, bold = true)
            // The full 936 × 360 area at x=72, y=1260 stays empty for the real link sticker.
            fill(Color.WHITE)
            canvas.drawRect(0f, 1630f, 1080f, 1920f, paint)
            logo(R.drawable.tecnocampus_upf_horizontal, 80, 1660, 920, 175)
            return image
        } catch (error: Throwable) {
            image.recycle()
            throw error
        }
    }
}
