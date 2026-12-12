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

data class AppIconTransformConfig(
    val backgroundHex: String = "#0F172A",
    val imageScale: Float = 1.0f,        // 0.50f..1.50f
    val paddingFraction: Float = 0.12f,  // 0.00f..0.35f
    val offsetXFraction: Float = 0.0f,   // -0.25f..+0.25f
    val offsetYFraction: Float = 0.0f    // -0.25f..+0.25f
)

data class GeneratedIconsReport(
    val generatedRelativePaths: List<String>,
    val xmlTextMutations: Map<String, String> = emptyMap(),
    val densityCount: Int
)

/**
 * 1-Tap Offline Android App Icon Generator (100% local file / gallery — zero online store).
 * Renders all 5 standard mipmap densities (`mdpi` 48px through `xxxhdpi` 192px) with
 * precision Scale (50–150%), Padding (0–35%), and Offset X/Y (-25..+25%),
 * plus 432px adaptive foreground PNG, background color XML, and `mipmap-anydpi-v26` XMLs.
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
        foregroundScale: Float = 0.72f
    ): GeneratedIconsReport = generateAdaptiveIcons(
        sourceBitmap = sourceBitmap,
        workspaceDir = workspaceDir,
        config = AppIconTransformConfig(
            backgroundHex = backgroundHex,
            imageScale = (foregroundScale / 0.72f).coerceIn(0.50f, 1.50f),
            paddingFraction = ((1f - foregroundScale).coerceIn(0f, 0.35f)) * 0.5f
        )
    )

    suspend fun generateAdaptiveIcons(
        sourceBitmap: Bitmap,
        workspaceDir: File,
        config: AppIconTransformConfig
    ): GeneratedIconsReport = withContext(Dispatchers.Default) {
        val safeHex = normalizeHexColor(config.backgroundHex)
        val bgColorInt = runCatching { Color.parseColor(safeHex) }.getOrDefault(0xFF0F172A.toInt())
        val created = ArrayList<String>()

        val squareSource = centerCropSquare(sourceBitmap)

        // 1. Generate 5 legacy mipmap densities (square + round)
        for ((folder, px) in DENSITIES) {
            val sqBitmap = renderComposedIcon(squareSource, px, bgColorInt, config, circular = false)
            val sqRel = "app/src/main/res/$folder/ic_launcher.png"
            writePngAtomic(workspaceDir, sqRel, sqBitmap)
            sqBitmap.recycle()
            created.add(sqRel)

            val rdBitmap = renderComposedIcon(squareSource, px, bgColorInt, config, circular = true)
            val rdRel = "app/src/main/res/$folder/ic_launcher_round.png"
            writePngAtomic(workspaceDir, rdRel, rdBitmap)
            rdBitmap.recycle()
            created.add(rdRel)
        }

        // 2. Adaptive foreground PNG (432x432 transparent canvas with safe-zone + user transforms)
        val fgBitmap = renderAdaptiveForeground(squareSource, 432, config)
        val fgRel = "app/src/main/res/drawable/ic_launcher_foreground.png"
        writePngAtomic(workspaceDir, fgRel, fgBitmap)
        fgBitmap.recycle()
        created.add(fgRel)

        if (squareSource !== sourceBitmap) {
            squareSource.recycle()
        }

        // 3. Adaptive background color XML + mipmap-anydpi-v26 XML definitions
        val bgXmlRel = "app/src/main/res/values/ic_launcher_background.xml"
        val bgXml = """
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">$safeHex</color>
</resources>
""".trimIndent() + "\n"

        val adaptiveXml = """
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
""".trimIndent() + "\n"

        val launcherXmlRel = "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"
        val launcherRoundXmlRel = "app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml"

        val xmlMutations = linkedMapOf(
            bgXmlRel to bgXml,
            launcherXmlRel to adaptiveXml,
            launcherRoundXmlRel to adaptiveXml
        )
        xmlMutations.forEach { (rel, xml) ->
            ZipWorkspaceManager.writeFileAtomic(workspaceDir, rel, xml)
            created.add(rel)
        }

        GeneratedIconsReport(
            generatedRelativePaths = created,
            xmlTextMutations = xmlMutations,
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

    private fun computeDestinationRect(sizePx: Int, config: AppIconTransformConfig, safeZoneFactor: Float): RectF {
        val padFrac = config.paddingFraction.coerceIn(0f, 0.35f)
        val scale = config.imageScale.coerceIn(0.50f, 1.50f)
        val offX = config.offsetXFraction.coerceIn(-0.25f, 0.25f) * sizePx
        val offY = config.offsetYFraction.coerceIn(-0.25f, 0.25f) * sizePx

        val baseSide = sizePx * (1f - 2f * padFrac).coerceAtLeast(0.20f) * safeZoneFactor
        val finalSide = baseSide * scale
        val cx = sizePx / 2f + offX
        val cy = sizePx / 2f + offY
        return RectF(cx - finalSide / 2f, cy - finalSide / 2f, cx + finalSide / 2f, cy + finalSide / 2f)
    }

    private fun renderComposedIcon(
        squareSource: Bitmap,
        sizePx: Int,
        bgColor: Int,
        config: AppIconTransformConfig,
        circular: Boolean
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val bgLayer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val bgCanvas = Canvas(bgLayer)
        bgCanvas.drawColor(bgColor)
        val dstRect = computeDestinationRect(sizePx, config, safeZoneFactor = 1.0f)
        bgCanvas.drawBitmap(squareSource, Rect(0, 0, squareSource.width, squareSource.height), dstRect, paint)

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (circular) {
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, maskPaint)
        } else {
            val radius = sizePx * 0.22f
            canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, maskPaint)
        }
        maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bgLayer, 0f, 0f, maskPaint)
        bgLayer.recycle()
        return out
    }

    private fun renderAdaptiveForeground(
        squareSource: Bitmap,
        sizePx: Int,
        config: AppIconTransformConfig
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val dst = computeDestinationRect(sizePx, config, safeZoneFactor = 0.66f)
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
