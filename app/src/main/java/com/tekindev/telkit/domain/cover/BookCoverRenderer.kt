package com.tekindev.telkit.domain.cover

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object BookCoverRenderer {
    const val EXPORT_WIDTH = 1200
    const val EXPORT_HEIGHT = 1800

    fun renderBitmap(
        rawConfig: CoverDesignConfig,
        width: Int = EXPORT_WIDTH,
        height: Int = EXPORT_HEIGHT,
    ): Bitmap {
        val config = rawConfig.normalized()
        val palette = config.activePalette()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()
        val scale = w / EXPORT_WIDTH.toFloat()

        // 1. Background (photo if available, else gradient)
        val hasPhoto = !config.backgroundPhotoPath.isNullOrBlank() &&
            File(config.backgroundPhotoPath).exists()
        val usePhotoLayout = config.template == CoverTemplate.PHOTO_SCRIM || hasPhoto

        if (hasPhoto) {
            drawBackgroundPhoto(canvas, config.backgroundPhotoPath!!, width, height)
            drawPhotoScrim(canvas, w, h, config.scrimAlpha)
        } else {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w * 0.15f, h,
                    palette.backgroundTop,
                    palette.backgroundBottom,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w, h, bgPaint)
        }

        val textPrimary = if (hasPhoto) Color.WHITE else palette.textPrimary
        val textSecondary = if (hasPhoto) Color.argb(225, 240, 240, 244) else palette.textSecondary
        val accent = if (hasPhoto) Color.argb(240, 244, 212, 148) else palette.surfaceAccent

        // 2. Template decorations + typography
        when {
            usePhotoLayout && config.template == CoverTemplate.PHOTO_SCRIM -> {
                drawPhotoScrimTemplate(canvas, config, w, h, scale, textPrimary, textSecondary, accent)
            }
            config.template == CoverTemplate.CLASSIC_FRAME -> {
                drawClassicFrameTemplate(canvas, config, w, h, scale, textPrimary, textSecondary, accent)
            }
            config.template == CoverTemplate.MODERN_MINIMAL -> {
                drawModernMinimalTemplate(canvas, config, w, h, scale, textPrimary, textSecondary, accent)
            }
            config.template == CoverTemplate.NIGHT_FANTASY -> {
                drawNightFantasyTemplate(canvas, config, w, h, scale, textPrimary, textSecondary, accent)
            }
            config.template == CoverTemplate.SPLIT_BLOCK -> {
                drawSplitBlockTemplate(canvas, config, w, h, scale, palette, hasPhoto, textPrimary, textSecondary, accent)
            }
            config.template == CoverTemplate.MAGAZINE_EDITORIAL -> {
                drawEditorialTemplate(canvas, config, w, h, scale, textPrimary, textSecondary, accent)
            }
            else -> {
                drawPhotoScrimTemplate(canvas, config, w, h, scale, textPrimary, textSecondary, accent)
            }
        }

        return bitmap
    }

    fun saveCoverPng(
        context: Context,
        draftBookId: Long,
        config: CoverDesignConfig,
    ): File {
        val dir = File(context.filesDir, "draft_covers").apply { mkdirs() }
        val file = File(dir, "cover_${draftBookId}_${System.currentTimeMillis()}.png")
        val bitmap = renderBitmap(config, EXPORT_WIDTH, EXPORT_HEIGHT)
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    fun prepareShareableCoverPng(
        context: Context,
        config: CoverDesignConfig,
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "telkit-kapak.png")
        val bitmap = renderBitmap(config, EXPORT_WIDTH, EXPORT_HEIGHT)
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    fun copyPhotoToTemp(context: Context, uri: Uri): String? = runCatching {
        val outFile = File(context.cacheDir, "cover_source.img")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        } ?: return null
        if (outFile.length() > 0L) outFile.absolutePath else null
    }.getOrNull()

    private fun drawClassicFrameTemplate(
        canvas: Canvas,
        config: CoverDesignConfig,
        w: Float,
        h: Float,
        scale: Float,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
    ) {
        val strokeOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f * scale
            color = accent
            alpha = 210
        }
        val strokeInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * scale
            color = accent
            alpha = 140
        }
        val m1 = 68f * scale
        val m2 = 90f * scale
        canvas.drawRect(m1, m1, w - m1, h - m1, strokeOuter)
        canvas.drawRect(m2, m2, w - m2, h - m2, strokeInner)

        // Subtle genre tag top
        if (config.genreTag.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.genreTag.uppercase(java.util.Locale("tr", "TR")),
                paint = makeTextPaint(34f * scale, textSecondary, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD), letterSpacing = 0.22f),
                x = 150f * scale,
                y = 200f * scale,
                maxWidth = (w - 300f * scale).toInt(),
                align = Layout.Alignment.ALIGN_CENTER,
            )
        }

        // Emblem
        if (config.emblem != CoverEmblem.NONE) {
            drawEmblem(canvas, config.emblem, w / 2f, 430f * scale, 118f * scale, accent)
        }

        // Divider rule
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = 3f * scale
            alpha = 180
        }
        canvas.drawLine(w * 0.34f, 595f * scale, w * 0.66f, 595f * scale, rulePaint)

        // Title
        val titleSize = 112f * scale * config.titleScale
        val titleHeight = drawTextBlock(
            canvas = canvas,
            text = config.title,
            paint = makeTextPaint(titleSize, textPrimary, resolveTypeface(config.fontStyle, bold = true)),
            x = 145f * scale,
            y = 660f * scale,
            maxWidth = (w - 290f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.12f,
        )

        // Subtitle
        if (config.subtitle.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.subtitle,
                paint = makeTextPaint(44f * scale, textSecondary, resolveTypeface(config.fontStyle, bold = false)),
                x = 160f * scale,
                y = 660f * scale + titleHeight + 48f * scale,
                maxWidth = (w - 320f * scale).toInt(),
                align = Layout.Alignment.ALIGN_CENTER,
                lineSpacingMult = 1.25f,
            )
        }

        // Bottom rule + author
        canvas.drawLine(w * 0.38f, h - 320f * scale, w * 0.62f, h - 320f * scale, rulePaint)
        drawTextBlock(
            canvas = canvas,
            text = config.author,
            paint = makeTextPaint(52f * scale, textPrimary, resolveTypeface(config.fontStyle, bold = false), letterSpacing = 0.06f),
            x = 140f * scale,
            y = h - 275f * scale,
            maxWidth = (w - 280f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
        )
    }

    private fun drawModernMinimalTemplate(
        canvas: Canvas,
        config: CoverDesignConfig,
        w: Float,
        h: Float,
        scale: Float,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
    ) {
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRect(88f * scale, 130f * scale, 114f * scale, h - 130f * scale, barPaint)

        val contentX = 164f * scale
        val maxW = (w - 260f * scale).toInt()

        if (config.genreTag.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.genreTag.uppercase(java.util.Locale("tr", "TR")),
                paint = makeTextPaint(34f * scale, accent, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD), letterSpacing = 0.2f),
                x = contentX,
                y = 185f * scale,
                maxWidth = maxW,
                align = Layout.Alignment.ALIGN_NORMAL,
            )
        }

        val titleSize = 124f * scale * config.titleScale
        val titleHeight = drawTextBlock(
            canvas = canvas,
            text = config.title,
            paint = makeTextPaint(titleSize, textPrimary, resolveTypeface(config.fontStyle, bold = true)),
            x = contentX,
            y = 330f * scale,
            maxWidth = maxW,
            align = Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMult = 1.06f,
        )

        if (config.subtitle.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.subtitle,
                paint = makeTextPaint(46f * scale, textSecondary, Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)),
                x = contentX,
                y = 330f * scale + titleHeight + 48f * scale,
                maxWidth = maxW,
                align = Layout.Alignment.ALIGN_NORMAL,
                lineSpacingMult = 1.25f,
            )
        }

        if (config.emblem != CoverEmblem.NONE) {
            drawEmblem(canvas, config.emblem, w - 210f * scale, h - 410f * scale, 112f * scale, accent)
        }

        canvas.drawRect(contentX, h - 290f * scale, contentX + 160f * scale, h - 280f * scale, barPaint)
        drawTextBlock(
            canvas = canvas,
            text = config.author,
            paint = makeTextPaint(54f * scale, textPrimary, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
            x = contentX,
            y = h - 240f * scale,
            maxWidth = maxW,
            align = Layout.Alignment.ALIGN_NORMAL,
        )
    }

    private fun drawNightFantasyTemplate(
        canvas: Canvas,
        config: CoverDesignConfig,
        w: Float,
        h: Float,
        scale: Float,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
    ) {
        val rng = Random(config.title.hashCode())
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        repeat(42) {
            val sx = rng.nextFloat() * w
            val sy = rng.nextFloat() * h * 0.62f
            val sr = (1.8f + rng.nextFloat() * 4.5f) * scale
            starPaint.alpha = rng.nextInt(70, 220)
            canvas.drawCircle(sx, sy, sr, starPaint)
        }

        // Subtle arched frame
        val archPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f * scale
            color = accent
            alpha = 180
        }
        val archRect = RectF(105f * scale, 110f * scale, w - 105f * scale, h - 110f * scale)
        canvas.drawRoundRect(archRect, 480f * scale, 480f * scale, archPaint)

        if (config.emblem != CoverEmblem.NONE) {
            drawEmblem(canvas, config.emblem, w / 2f, 440f * scale, 150f * scale, accent)
        } else {
            drawEmblem(canvas, CoverEmblem.CRESCENT, w / 2f, 440f * scale, 145f * scale, accent)
        }

        val titleSize = 114f * scale * config.titleScale
        val titleHeight = drawTextBlock(
            canvas = canvas,
            text = config.title,
            paint = makeTextPaint(titleSize, textPrimary, resolveTypeface(config.fontStyle, bold = true)),
            x = 160f * scale,
            y = 710f * scale,
            maxWidth = (w - 320f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.12f,
        )

        if (config.subtitle.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.subtitle,
                paint = makeTextPaint(44f * scale, textSecondary, Typeface.create(Typeface.SERIF, Typeface.ITALIC)),
                x = 175f * scale,
                y = 710f * scale + titleHeight + 44f * scale,
                maxWidth = (w - 350f * scale).toInt(),
                align = Layout.Alignment.ALIGN_CENTER,
            )
        }

        if (config.genreTag.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.genreTag.uppercase(java.util.Locale("tr", "TR")),
                paint = makeTextPaint(32f * scale, accent, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD), letterSpacing = 0.24f),
                x = 160f * scale,
                y = h - 380f * scale,
                maxWidth = (w - 320f * scale).toInt(),
                align = Layout.Alignment.ALIGN_CENTER,
            )
        }

        drawTextBlock(
            canvas = canvas,
            text = config.author,
            paint = makeTextPaint(54f * scale, textPrimary, resolveTypeface(config.fontStyle, bold = false)),
            x = 160f * scale,
            y = h - 295f * scale,
            maxWidth = (w - 320f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
        )
    }

    private fun drawSplitBlockTemplate(
        canvas: Canvas,
        config: CoverDesignConfig,
        w: Float,
        h: Float,
        scale: Float,
        palette: CoverColorPreset,
        hasPhoto: Boolean,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
    ) {
        val splitY = h * 0.61f
        if (!hasPhoto) {
            val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            canvas.drawRect(0f, splitY, w, h, bottomPaint)
        } else {
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            canvas.drawRect(0f, splitY - 6f * scale, w, splitY + 6f * scale, barPaint)
        }

        val lowerText = if (hasPhoto) textPrimary else palette.backgroundBottom
        val lowerMuted = if (hasPhoto) textSecondary else Color.argb(215, Color.red(palette.backgroundBottom), Color.green(palette.backgroundBottom), Color.blue(palette.backgroundBottom))

        if (config.genreTag.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.genreTag.uppercase(java.util.Locale("tr", "TR")),
                paint = makeTextPaint(34f * scale, accent, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD), letterSpacing = 0.2f),
                x = 110f * scale,
                y = 140f * scale,
                maxWidth = (w - 220f * scale).toInt(),
                align = Layout.Alignment.ALIGN_NORMAL,
            )
        }

        val titleSize = 122f * scale * config.titleScale
        val titleHeight = drawTextBlock(
            canvas = canvas,
            text = config.title,
            paint = makeTextPaint(titleSize, textPrimary, resolveTypeface(config.fontStyle, bold = true)),
            x = 110f * scale,
            y = 260f * scale,
            maxWidth = (w - 220f * scale).toInt(),
            align = Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMult = 1.06f,
        )

        if (config.subtitle.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.subtitle,
                paint = makeTextPaint(44f * scale, textSecondary, resolveTypeface(config.fontStyle, bold = false)),
                x = 110f * scale,
                y = (260f * scale + titleHeight + 42f * scale).coerceAtMost(splitY - 120f * scale),
                maxWidth = (w - 220f * scale).toInt(),
                align = Layout.Alignment.ALIGN_NORMAL,
            )
        }

        if (config.emblem != CoverEmblem.NONE) {
            drawEmblem(canvas, config.emblem, w / 2f, splitY + 190f * scale, 132f * scale, lowerText)
        }

        drawTextBlock(
            canvas = canvas,
            text = config.author,
            paint = makeTextPaint(60f * scale, lowerText, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
            x = 110f * scale,
            y = h - 280f * scale,
            maxWidth = (w - 220f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
        )
        drawTextBlock(
            canvas = canvas,
            text = "TELKİT EDİSYON",
            paint = makeTextPaint(26f * scale, lowerMuted, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD), letterSpacing = 0.25f),
            x = 110f * scale,
            y = h - 180f * scale,
            maxWidth = (w - 220f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
        )
    }

    private fun drawEditorialTemplate(
        canvas: Canvas,
        config: CoverDesignConfig,
        w: Float,
        h: Float,
        scale: Float,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
    ) {
        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRect(0f, 0f, w, 148f * scale, bandPaint)

        val bandTextColor = if (isLightColor(accent)) 0xFF1A1714.toInt() else Color.WHITE
        val topLabel = config.genreTag.ifBlank { "EDEBİYAT & OKUMA" }.uppercase(java.util.Locale("tr", "TR"))
        drawTextBlock(
            canvas = canvas,
            text = topLabel,
            paint = makeTextPaint(34f * scale, bandTextColor, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD), letterSpacing = 0.24f),
            x = 80f * scale,
            y = 52f * scale,
            maxWidth = (w - 160f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
        )

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = 4f * scale
            alpha = 180
        }

        val titleSize = 118f * scale * config.titleScale
        val titleHeight = drawTextBlock(
            canvas = canvas,
            text = config.title,
            paint = makeTextPaint(titleSize, textPrimary, resolveTypeface(config.fontStyle, bold = true)),
            x = 110f * scale,
            y = 310f * scale,
            maxWidth = (w - 220f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.08f,
        )

        val midY = (310f * scale + titleHeight + 56f * scale).coerceAtMost(h * 0.62f)
        canvas.drawLine(140f * scale, midY, w - 140f * scale, midY, rulePaint)

        if (config.subtitle.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.subtitle,
                paint = makeTextPaint(46f * scale, textSecondary, Typeface.create(Typeface.SERIF, Typeface.ITALIC)),
                x = 130f * scale,
                y = midY + 42f * scale,
                maxWidth = (w - 260f * scale).toInt(),
                align = Layout.Alignment.ALIGN_CENTER,
                lineSpacingMult = 1.25f,
            )
        }

        if (config.emblem != CoverEmblem.NONE) {
            drawEmblem(canvas, config.emblem, w / 2f, h - 480f * scale, 128f * scale, accent)
        }

        canvas.drawLine(140f * scale, h - 290f * scale, w - 140f * scale, h - 290f * scale, rulePaint)
        drawTextBlock(
            canvas = canvas,
            text = config.author,
            paint = makeTextPaint(54f * scale, textPrimary, resolveTypeface(config.fontStyle, bold = false)),
            x = 110f * scale,
            y = h - 235f * scale,
            maxWidth = (w - 220f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
        )
    }

    private fun drawPhotoScrimTemplate(
        canvas: Canvas,
        config: CoverDesignConfig,
        w: Float,
        h: Float,
        scale: Float,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
    ) {
        if (config.genreTag.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.genreTag.uppercase(java.util.Locale("tr", "TR")),
                paint = makeTextPaint(34f * scale, accent, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD), letterSpacing = 0.22f),
                x = 110f * scale,
                y = 140f * scale,
                maxWidth = (w - 220f * scale).toInt(),
                align = Layout.Alignment.ALIGN_CENTER,
            )
        }

        if (config.emblem != CoverEmblem.NONE) {
            drawEmblem(canvas, config.emblem, w / 2f, h * 0.44f, 118f * scale, accent)
        }

        val titleSize = 114f * scale * config.titleScale
        val titleHeight = drawTextBlock(
            canvas = canvas,
            text = config.title,
            paint = makeTextPaint(titleSize, textPrimary, resolveTypeface(config.fontStyle, bold = true)),
            x = 110f * scale,
            y = h * 0.56f,
            maxWidth = (w - 220f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.1f,
        )

        if (config.subtitle.isNotBlank()) {
            drawTextBlock(
                canvas = canvas,
                text = config.subtitle,
                paint = makeTextPaint(44f * scale, textSecondary, resolveTypeface(config.fontStyle, bold = false)),
                x = 130f * scale,
                y = (h * 0.56f + titleHeight + 36f * scale).coerceAtMost(h - 320f * scale),
                maxWidth = (w - 260f * scale).toInt(),
                align = Layout.Alignment.ALIGN_CENTER,
            )
        }

        drawTextBlock(
            canvas = canvas,
            text = config.author,
            paint = makeTextPaint(52f * scale, accent, resolveTypeface(config.fontStyle, bold = true)),
            x = 110f * scale,
            y = h - 220f * scale,
            maxWidth = (w - 220f * scale).toInt(),
            align = Layout.Alignment.ALIGN_CENTER,
        )
    }

    private fun drawBackgroundPhoto(canvas: Canvas, path: String, targetW: Int, targetH: Int) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > targetW * 2 || bounds.outHeight / sampleSize > targetH * 2) {
            sampleSize *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sampleSize },
        ) ?: return

        try {
            val srcRatio = decoded.width.toFloat() / decoded.height.toFloat()
            val dstRatio = targetW.toFloat() / targetH.toFloat()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (decoded.height * dstRatio).toInt()
                val left = (decoded.width - cropW) / 2
                Rect(left, 0, left + cropW, decoded.height)
            } else {
                val cropH = (decoded.width / dstRatio).toInt()
                val top = (decoded.height - cropH) / 2
                Rect(0, top, decoded.width, top + cropH)
            }
            val dstRect = Rect(0, 0, targetW, targetH)
            canvas.drawBitmap(decoded, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
        } finally {
            decoded.recycle()
        }
    }

    private fun drawPhotoScrim(canvas: Canvas, w: Float, h: Float, scrimAlpha: Float) {
        val maxA = (scrimAlpha.coerceIn(0.25f, 0.85f) * 255).toInt()
        val topA = (maxA * 0.65f).toInt()
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(
                    Color.argb(topA, 10, 10, 14),
                    Color.argb((maxA * 0.55f).toInt(), 10, 10, 14),
                    Color.argb(maxA.coerceAtLeast(150), 8, 8, 12),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, scrimPaint)
    }

    private fun drawEmblem(
        canvas: Canvas,
        emblem: CoverEmblem,
        cx: Float,
        cy: Float,
        size: Float,
        color: Int,
    ) {
        val r = size / 2f
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.055f).coerceAtLeast(2f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }

        when (emblem) {
            CoverEmblem.NONE -> Unit
            CoverEmblem.BOOK -> {
                val pathLeft = Path().apply {
                    moveTo(cx, cy - r * 0.55f)
                    lineTo(cx - r * 0.9f, cy - r * 0.35f)
                    lineTo(cx - r * 0.9f, cy + r * 0.65f)
                    lineTo(cx, cy + r * 0.45f)
                    close()
                }
                val pathRight = Path().apply {
                    moveTo(cx, cy - r * 0.55f)
                    lineTo(cx + r * 0.9f, cy - r * 0.35f)
                    lineTo(cx + r * 0.9f, cy + r * 0.65f)
                    lineTo(cx, cy + r * 0.45f)
                    close()
                }
                canvas.drawPath(pathLeft, strokePaint)
                canvas.drawPath(pathRight, strokePaint)
                canvas.drawLine(cx, cy - r * 0.55f, cx, cy + r * 0.45f, strokePaint)
            }
            CoverEmblem.QUILL -> {
                val feather = Path().apply {
                    moveTo(cx - r * 0.6f, cy + r * 0.75f)
                    quadTo(cx - r * 0.45f, cy - r * 0.35f, cx + r * 0.65f, cy - r * 0.8f)
                    quadTo(cx + r * 0.45f, cy + r * 0.25f, cx - r * 0.35f, cy + r * 0.45f)
                    close()
                }
                canvas.drawPath(feather, strokePaint)
                canvas.drawLine(cx - r * 0.75f, cy + r * 0.88f, cx + r * 0.52f, cy - r * 0.64f, strokePaint)
            }
            CoverEmblem.CRESCENT -> {
                val path = Path().apply {
                    addCircle(cx, cy, r * 0.75f, Path.Direction.CW)
                }
                val cutout = Path().apply {
                    addCircle(cx + r * 0.32f, cy - r * 0.14f, r * 0.62f, Path.Direction.CW)
                }
                path.op(cutout, Path.Op.DIFFERENCE)
                canvas.drawPath(path, fillPaint)
                drawStarShape(canvas, cx + r * 0.55f, cy - r * 0.32f, r * 0.22f, fillPaint)
            }
            CoverEmblem.STAR -> {
                drawStarShape(canvas, cx, cy, r * 0.82f, fillPaint)
            }
            CoverEmblem.COMPASS -> {
                canvas.drawCircle(cx, cy, r * 0.76f, strokePaint)
                val diamond = Path().apply {
                    moveTo(cx, cy - r * 0.6f)
                    lineTo(cx + r * 0.18f, cy)
                    lineTo(cx, cy + r * 0.6f)
                    lineTo(cx - r * 0.18f, cy)
                    close()
                }
                canvas.drawPath(diamond, fillPaint)
            }
            CoverEmblem.MOUNTAIN -> {
                val m1 = Path().apply {
                    moveTo(cx - r * 0.9f, cy + r * 0.55f)
                    lineTo(cx - r * 0.2f, cy - r * 0.55f)
                    lineTo(cx + r * 0.5f, cy + r * 0.55f)
                    close()
                }
                val m2 = Path().apply {
                    moveTo(cx - r * 0.1f, cy + r * 0.55f)
                    lineTo(cx + r * 0.4f, cy - r * 0.25f)
                    lineTo(cx + r * 0.9f, cy + r * 0.55f)
                    close()
                }
                canvas.drawPath(m1, strokePaint)
                canvas.drawPath(m2, strokePaint)
            }
            CoverEmblem.FLOWER -> {
                for (i in 0 until 6) {
                    val angle = i * Math.PI / 3.0
                    val px = cx + (cos(angle) * r * 0.38f).toFloat()
                    val py = cy + (sin(angle) * r * 0.38f).toFloat()
                    canvas.drawCircle(px, py, r * 0.24f, strokePaint)
                }
                canvas.drawCircle(cx, cy, r * 0.18f, fillPaint)
            }
        }
    }

    private fun drawStarShape(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val path = Path()
        val inner = radius * 0.42f
        for (i in 0 until 10) {
            val angle = -Math.PI / 2.0 + i * Math.PI / 5.0
            val dist = if (i % 2 == 0) radius else inner
            val x = cx + (cos(angle) * dist).toFloat()
            val y = cy + (sin(angle) * dist).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun resolveTypeface(style: CoverFontStyle, bold: Boolean): Typeface = when (style) {
        CoverFontStyle.SERIF -> Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        CoverFontStyle.SANS -> Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        CoverFontStyle.CLASSIC_ITALIC -> Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD_ITALIC else Typeface.ITALIC)
        CoverFontStyle.MONO -> Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun makeTextPaint(
        sizePx: Float,
        color: Int,
        typeface: Typeface,
        letterSpacing: Float = 0f,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = sizePx
        this.color = color
        this.typeface = typeface
        this.letterSpacing = letterSpacing
    }

    private fun drawTextBlock(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        maxWidth: Int,
        align: Layout.Alignment,
        lineSpacingMult: Float = 1.15f,
    ): Float {
        if (text.isBlank() || maxWidth <= 10) return 0f
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth)
            .setAlignment(align)
            .setLineSpacing(0f, lineSpacingMult)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun isLightColor(color: Int): Boolean {
        val lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0
        return lum > 0.6
    }
}
