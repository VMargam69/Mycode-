package com.example.patchforge.svg

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser

/**
 * Lightweight, 100% offline Android Canvas rasterizer for [SvgDocument].
 * Powers live preview in SVG Studio AND direct `.svg` file import inside the App Icon Generator.
 */
object SvgBitmapRenderer {

    private data class DrawStyle(
        val fillColor: Int? = Color.BLACK,
        val strokeColor: Int? = null,
        val strokeWidth: Float = 1f,
        val opacity: Float = 1f,
        val fillOpacity: Float = 1f,
        val strokeOpacity: Float = 1f
    )

    fun renderToBitmap(doc: SvgDocument, targetPx: Int = 512): Bitmap {
        val safePx = targetPx.coerceIn(64, 1024)
        val out = Bitmap.createBitmap(safePx, safePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val vbW = doc.viewBoxWidth.coerceAtLeast(1f)
        val vbH = doc.viewBoxHeight.coerceAtLeast(1f)
        val scale = minOf(safePx / vbW, safePx / vbH)
        val dx = (safePx - vbW * scale) / 2f
        val dy = (safePx - vbH * scale) / 2f

        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        canvas.translate(-doc.viewBoxMinX, -doc.viewBoxMinY)

        val rootStyle = resolveStyle(doc.root.attributes, DrawStyle())
        doc.root.children.forEach { child ->
            drawNode(canvas, child, rootStyle)
        }
        canvas.restore()
        return out
    }

    private fun drawNode(canvas: Canvas, node: SvgNode, parentStyle: DrawStyle) {
        val style = resolveStyle(node.attributes, parentStyle)
        when (node.tagName) {
            "g" -> {
                canvas.save()
                applySimpleTransform(canvas, node.attributes["transform"])
                node.children.forEach { drawNode(canvas, it, style) }
                canvas.restore()
            }
            "path" -> {
                val d = node.attributes["d"]?.trim().orEmpty()
                if (d.isNotEmpty()) {
                    val path = runCatching { PathParser.createPathFromPathData(d) }.getOrNull() ?: return
                    if (node.attributes["fill-rule"].equals("evenodd", ignoreCase = true)) {
                        path.fillType = Path.FillType.EVEN_ODD
                    }
                    paintPath(canvas, path, style)
                }
            }
            "circle" -> {
                val cx = SvgToVectorConverter.parseFloatLen(node.attributes["cx"]) ?: 0f
                val cy = SvgToVectorConverter.parseFloatLen(node.attributes["cy"]) ?: 0f
                val r = SvgToVectorConverter.parseFloatLen(node.attributes["r"]) ?: 0f
                if (r > 0f) {
                    val path = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
                    paintPath(canvas, path, style)
                }
            }
            "rect" -> {
                val x = SvgToVectorConverter.parseFloatLen(node.attributes["x"]) ?: 0f
                val y = SvgToVectorConverter.parseFloatLen(node.attributes["y"]) ?: 0f
                val w = SvgToVectorConverter.parseFloatLen(node.attributes["width"]) ?: 0f
                val h = SvgToVectorConverter.parseFloatLen(node.attributes["height"]) ?: 0f
                val rx = SvgToVectorConverter.parseFloatLen(node.attributes["rx"])
                    ?: SvgToVectorConverter.parseFloatLen(node.attributes["ry"]) ?: 0f
                val ry = SvgToVectorConverter.parseFloatLen(node.attributes["ry"]) ?: rx
                if (w > 0f && h > 0f) {
                    val path = Path().apply {
                        addRoundRect(RectF(x, y, x + w, y + h), rx, ry, Path.Direction.CW)
                    }
                    paintPath(canvas, path, style)
                }
            }
        }
    }

    private fun paintPath(canvas: Canvas, path: Path, style: DrawStyle) {
        style.fillColor?.let { colorInt ->
            val alpha = (style.opacity * style.fillOpacity * 255f).toInt().coerceIn(0, 255)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.FILL
                color = colorInt
                this.alpha = ((Color.alpha(colorInt) * alpha) / 255).coerceIn(0, 255)
            }
            canvas.drawPath(path, paint)
        }
        style.strokeColor?.let { colorInt ->
            val alpha = (style.opacity * style.strokeOpacity * 255f).toInt().coerceIn(0, 255)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                color = colorInt
                strokeWidth = style.strokeWidth.coerceAtLeast(0.25f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                this.alpha = ((Color.alpha(colorInt) * alpha) / 255).coerceIn(0, 255)
            }
            canvas.drawPath(path, paint)
        }
    }

    private fun resolveStyle(attrs: Map<String, String>, parent: DrawStyle): DrawStyle {
        val inline = SvgToVectorConverter.parseInlineStyle(attrs["style"])
        fun attr(k: String): String? = attrs[k]?.trim()?.ifEmpty { null } ?: inline[k]?.trim()?.ifEmpty { null }

        val rawFill = attr("fill")
        val fillColor = when {
            rawFill == null -> parent.fillColor
            rawFill.equals("none", ignoreCase = true) -> null
            else -> parseColorOrNull(rawFill) ?: parent.fillColor
        }

        val rawStroke = attr("stroke")
        val strokeColor = when {
            rawStroke == null -> parent.strokeColor
            rawStroke.equals("none", ignoreCase = true) -> null
            else -> parseColorOrNull(rawStroke) ?: parent.strokeColor
        }

        val strokeWidth = attr("stroke-width")?.let(SvgToVectorConverter::parseFloatLen) ?: parent.strokeWidth
        val opacity = (attr("opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f) * parent.opacity
        val fillOp = (attr("fill-opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f) * parent.fillOpacity
        val strokeOp = (attr("stroke-opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f) * parent.strokeOpacity

        return DrawStyle(
            fillColor = fillColor,
            strokeColor = strokeColor,
            strokeWidth = strokeWidth,
            opacity = opacity.coerceIn(0f, 1f),
            fillOpacity = fillOp.coerceIn(0f, 1f),
            strokeOpacity = strokeOp.coerceIn(0f, 1f)
        )
    }

    private fun applySimpleTransform(canvas: Canvas, transform: String?) {
        if (transform.isNullOrBlank()) return
        Regex("""translate\(\s*([+-]?\d*\.?\d+)(?:[\s,]+([+-]?\d*\.?\d+))?\s*\)""").find(transform)?.let { m ->
            canvas.translate(m.groupValues[1].toFloatOrNull() ?: 0f, m.groupValues[2].toFloatOrNull() ?: 0f)
        }
        Regex("""scale\(\s*([+-]?\d*\.?\d+)(?:[\s,]+([+-]?\d*\.?\d+))?\s*\)""").find(transform)?.let { m ->
            val sx = m.groupValues[1].toFloatOrNull() ?: 1f
            val sy = m.groupValues[2].toFloatOrNull() ?: sx
            canvas.scale(sx, sy)
        }
        Regex("""rotate\(\s*([+-]?\d*\.?\d+)(?:[\s,]+([+-]?\d*\.?\d+)[\s,]+([+-]?\d*\.?\d+))?\s*\)""").find(transform)?.let { m ->
            val deg = m.groupValues[1].toFloatOrNull() ?: 0f
            val px = m.groupValues[2].toFloatOrNull() ?: 0f
            val py = m.groupValues[3].toFloatOrNull() ?: 0f
            canvas.rotate(deg, px, py)
        }
    }

    private fun parseColorOrNull(raw: String): Int? {
        val norm = SvgToVectorConverter.normalizeSvgColor(raw) ?: return null
        return runCatching { Color.parseColor(norm) }.getOrNull()
    }
}
