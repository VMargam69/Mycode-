package com.example.patchforge.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import com.example.patchforge.workspace.ZipWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class IconMaskShape(val label: String) {
    CIRCLE("Circle"),
    SQUIRCLE("Squircle"),
    SQUARE("Rounded Square")
}

data class GeneratedIconsReport(
    val generatedRelativePaths: List<String>,
    val densityCount: Int
)

/**
 * 1-Tap Offline Android App Icon Generator.
 * Renders all 5 standard mipmap densities (`mdpi` 48px through `xxxhdpi` 192px),
 * a 432px safe-zone adaptive foreground PNG, background color resource, and
 * `mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml` directly into `app/src/main/res/`.
 */
object AppIconGenerator {

    private val DENSITIES = listOf(
        "mipmap-mdpi" to 48,
        "mipmap-hdpi" to 72,
        "mipmap-xhdpi" to 96,
        "mipmap-xxhdpi" to 144,
        "mipmap-xxxhdpi" to 192
    )

    suspend fun generateAdaptiveIcons(
        sourceBitmap: Bitmap,
        workspaceDir: File,
        backgroundHex: String = "#0F172A",
        foregroundScale: Float = 0.68f
    ): GeneratedIconsReport = withContext(Dispatchers.Default) {
        val safeHex = normalizeHexColor(backgroundHex)
        val bgColorInt = runCatching { Color.parseColor(safeHex) }.getOrDefault(0xFF0F172A.toInt())
        val created = ArrayList<String>()

        // 1. Center-crop source into square
        val squareSource = centerCropSquare(sourceBitmap)

        // 2. Generate 5 legacy mipmap densities (square + round)
        for ((folder, px) in DENSITIES) {
            val sqBitmap = renderComposedIcon(squareSource, px, bgColorInt, foregroundScale, circular = false)
            val sqRel = "app/src/main/res/$folder/ic_launcher.png"
            writePngAtomic(workspaceDir, sqRel, sqBitmap)
            sqBitmap.recycle()
            created.add(sqRel)

            val rdBitmap = renderComposedIcon(squareSource, px, bgColorInt, foregroundScale, circular = true)
            val rdRel = "app/src/main/res/$folder/ic_launcher_round.png"
            writePngAtomic(workspaceDir, rdRel, rdBitmap)
            rdBitmap.recycle()
            created.add(rdRel)
        }

        // 3. Adaptive foreground PNG (432x432 transparent canvas with centered safe-zone icon)
        val fgBitmap = renderAdaptiveForeground(squareSource, 432, foregroundScale)
        val fgRel = "app/src/main/res/drawable/ic_launcher_foreground.png"
        writePngAtomic(workspaceDir, fgRel, fgBitmap)
        fgBitmap.recycle()
        created.add(fgRel)

        if (squareSource !== sourceBitmap) {
            squareSource.recycle()
        }

        // 4. Adaptive background color XML + mipmap-anydpi-v26 XML definitions
        val bgXmlRel = "app/src/main/res/values/ic_launcher_background.xml"
        val bgXml = """
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">$safeHex</color>
</resources>
""".trimIndent() + "\n"
        ZipWorkspaceManager.writeFileAtomic(workspaceDir, bgXmlRel, bgXml)
        created.add(bgXmlRel)

        val adaptiveXml = """
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
""".trimIndent() + "\n"

        val launcherXmlRel = "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"
        val launcherRoundXmlRel = "app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml"
        ZipWorkspaceManager.writeFileAtomic(workspaceDir, launcherXmlRel, adaptiveXml)
        ZipWorkspaceManager.writeFileAtomic(workspaceDir, launcherRoundXmlRel, adaptiveXml)
        created.add(launcherXmlRel)
        created.add(launcherRoundXmlRel)

        GeneratedIconsReport(
            generatedRelativePaths = created,
            densityCount = DENSITIES.size
        )
    }

    fun normalizeHexColor(input: String): String {
        val clean = input.trim().removePrefix("#")
        return if (clean.length == 6 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            "#${clean.uppercase()}"
        } else {
            "#0F172A"
        }
    }

    private fun centerCropSquare(src: Bitmap): Bitmap {
        val side = minOf(src.width, src.height).coerceAtLeast(1)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        return Bitmap.createBitmap(src, x, y, side, side)
    }

    private fun renderComposedIcon(
        squareSource: Bitmap,
        sizePx: Int,
        bgColor: Int,
        scale: Float,
        circular: Boolean
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val bgLayer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val bgCanvas = Canvas(bgLayer)
        bgCanvas.drawColor(bgColor)
        val clampedScale = scale.coerceIn(0.45f, 1.0f)
        val inset = ((1f - clampedScale) * sizePx) / 2f
        val dstRect = RectF(inset, inset, sizePx - inset, sizePx - inset)
        bgCanvas.drawBitmap(squareSource, Rect(0, 0, squareSource.width, squareSource.height), dstRect, paint)

        if (circular) {
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, maskPaint)
            maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(bgLayer, 0f, 0f, maskPaint)
        } else {
            val radius = sizePx * 0.22f
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, maskPaint)
            maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(bgLayer, 0f, 0f, maskPaint)
        }
        bgLayer.recycle()
        return out
    }

    private fun renderAdaptiveForeground(
        squareSource: Bitmap,
        sizePx: Int,
        scale: Float
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val safeScale = (scale * 0.66f).coerceIn(0.35f, 0.72f)
        val inset = ((1f - safeScale) * sizePx) / 2f
        val dst = RectF(inset, inset, sizePx - inset, sizePx - inset)
        canvas.drawBitmap(squareSource, Rect(0, 0, squareSource.width, squareSource.height), dst, paint)
        return out
    }

    private fun writePngAtomic(workspaceDir: File, relativePath: String, bitmap: Bitmap) {
        val target = ZipWorkspaceManager.validateZipEntryDestination(workspaceDir, relativePath)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, ".${target.name}.tmp")
        FileOutputStream(tmp).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        if (!tmp.renameTo(target)) {
            FileOutputStream(target).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            tmp.delete()
        }
    }
}
