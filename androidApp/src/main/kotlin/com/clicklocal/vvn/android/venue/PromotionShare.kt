package com.clicklocal.vvn.android.venue

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.presentation.PromotionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import kotlin.math.min

class PromotionShareFileProvider : FileProvider()

internal suspend fun sharePromotion(
    context: Context,
    promo: PromotionCard,
    venueName: String,
    venueLogoUrl: String?,
) {
    val photo = loadShareImage(context, promo.imageUrl)
    val logo = if (photo == null) loadShareImage(context, venueLogoUrl) else null
    val uri = withContext(Dispatchers.IO) {
        savePromotionPng(context, promo, venueName, photo, logo)
    }
    if (uri != null) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("cupon.png", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, promo.title))
    } else {
        val code = promo.code?.let { " Código: $it." }.orEmpty()
        ExternalActions.share(context, "${promo.title}$code — $venueName", promo.title)
    }
}

private suspend fun loadShareImage(context: Context, url: String?): Bitmap? {
    if (url == null || Uri.parse(url).scheme != "https") return null
    return withTimeoutOrNull(5_000) {
        val request = ImageRequest.Builder(context).data(url).size(768).allowHardware(false).build()
        (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
    }
}

private fun savePromotionPng(
    context: Context,
    promo: PromotionCard,
    venueName: String,
    photo: Bitmap?,
    logo: Bitmap?,
): Uri? {
    val cache = File(context.cacheDir, "promotion-shares")
    val staleBefore = System.currentTimeMillis() - 86_400_000L
    cache.listFiles()?.filter { it.lastModified() < staleBefore }?.forEach { it.deleteRecursively() }
    val folder = File(cache, UUID.randomUUID().toString())
    val file = File(folder, "cupon.png")
    return runCatching {
        check(folder.mkdirs())
        val artwork = promotionArtwork(promo, venueName, photo, logo)
        try {
            file.outputStream().use { check(artwork.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            artwork.recycle()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.promotion-share", file)
    }.getOrElse {
        folder.deleteRecursively()
        null
    }
}

private const val ticketWidth = 320
private const val stubWidth = 88f
private const val detailWidth = ticketWidth - 88 - 28
private val green = Color.rgb(26, 122, 26)
private val wash = Color.rgb(236, 248, 236)
private val ink = Color.rgb(45, 49, 48)
private val secondary = Color.rgb(95, 101, 99)

private fun promotionArtwork(promo: PromotionCard, venueName: String, photo: Bitmap?, logo: Bitmap?): Bitmap {
    val stubInk = if (promo.isRedeemableCoupon) Color.WHITE else green
    val label = textLayout(if (promo.isRedeemableCoupon) "CUPÓN" else "OFERTA", 10f, stubInk, 72, bold = true, center = true)
    val badge = textLayout(promo.badgeLabel, 23f, stubInk, 72, bold = true, center = true)
    val business = textLayout(venueName, 10f, stubInk, 72, center = true)
    val details = buildList {
        if (photo != null) add(textLayout(promo.badgeLabel, 11f, green, detailWidth, bold = true) to wash)
        add(textLayout(promo.title, 15f, ink, detailWidth, bold = true) to null)
        promo.description?.let { add(textLayout(it, 13f, secondary, detailWidth) to null) }
        if (promo.isRedeemableCoupon) promo.code?.let {
            add(textLayout("Código  $it", 13f, green, detailWidth, bold = true, monospace = true) to wash)
        }
        promo.validityLabel?.let { add(textLayout(it, 11f, secondary, detailWidth) to null) }
        promo.terms?.let { add(textLayout(it, 10f, secondary, detailWidth) to null) }
        if (photo != null) add(textLayout(venueName, 11f, ink, detailWidth, bold = true) to null)
    }
    val detailsHeight = details.sumOf { (text, background) -> text.height + if (background == null) 0 else 10 }
    val stubHeight = if (photo == null) label.height + badge.height + business.height + 66 else 0
    val ticketHeight = maxOf(28 + detailsHeight + (details.size - 1) * 6, stubHeight)
    val scale = min(960f / ticketWidth, 920f / ticketHeight)
    val top = (1080 - ticketHeight * scale) / 2
    val bitmap = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawColor(Color.rgb(232, 228, 219))
    canvas.save()
    canvas.translate((1080 - ticketWidth * scale) / 2, top)
    canvas.scale(scale, scale)
    val bounds = RectF(0f, 0f, ticketWidth.toFloat(), ticketHeight.toFloat())
    canvas.clipPath(Path().apply { addRoundRect(bounds, 15f, 15f, Path.Direction.CW) })
    canvas.drawColor(Color.WHITE)
    val stub = RectF(0f, 0f, stubWidth, bounds.bottom)
    if (photo != null) {
        canvas.drawFitted(photo, stub, paint, crop = true)
    } else {
        paint.color = if (promo.isRedeemableCoupon) green else wash
        canvas.drawRect(stub, paint)
        var y = (ticketHeight - stubHeight) / 2f + 10
        canvas.drawTextLayout(label, 8f, y)
        y += label.height + 3
        canvas.drawTextLayout(badge, 8f, y)
        y += badge.height + 7
        if (logo != null) {
            canvas.drawFitted(logo, RectF(26f, y, 62f, y + 36), paint, crop = false)
        } else {
            paint.color = Color.WHITE
            canvas.drawCircle(44f, y + 18, 15f, paint)
            val initial = venueName.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "•"
            val initialText = textLayout(initial, 12f, green, 72, bold = true, center = true)
            canvas.drawTextLayout(initialText, 8f, y + (36 - initialText.height) / 2f)
        }
        canvas.drawTextLayout(business, 8f, y + 40)
    }
    paint.color = Color.rgb(220, 222, 214)
    paint.strokeWidth = 1f
    paint.pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f)
    canvas.drawLine(stubWidth, 0f, stubWidth, bounds.bottom, paint)
    paint.pathEffect = null
    paint.color = Color.rgb(232, 228, 219)
    canvas.drawCircle(stubWidth, 0f, 5f, paint)
    canvas.drawCircle(stubWidth, bounds.bottom, 5f, paint)

    var y = 14f
    details.forEach { (text, background) ->
        if (background != null) {
            paint.color = background
            val width = (0 until text.lineCount).maxOf { text.getLineWidth(it) }
            canvas.drawRoundRect(102f, y, 102f + width + 10, y + text.height + 10, 6f, 6f, paint)
            canvas.drawTextLayout(text, 107f, y + 5)
            y += 10
        } else {
            canvas.drawTextLayout(text, 102f, y)
        }
        y += text.height + 6
    }
    canvas.restore()
    paint.color = Color.rgb(176, 170, 159)
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 17f
    canvas.drawText("Vive Valle Norte", 540f, top + ticketHeight * scale + 36, paint)
    return bitmap
}

private fun textLayout(
    text: String,
    size: Float,
    color: Int,
    width: Int,
    bold: Boolean = false,
    center: Boolean = false,
    monospace: Boolean = false,
): StaticLayout {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(if (monospace) "monospace" else "sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setIncludePad(false)
        .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
        .build()
}

private fun Canvas.drawTextLayout(layout: StaticLayout, x: Float, y: Float) {
    save()
    translate(x, y)
    layout.draw(this)
    restore()
}

private fun Canvas.drawFitted(bitmap: Bitmap, destination: RectF, paint: Paint, crop: Boolean) {
    val widthScale = destination.width() / bitmap.width
    val heightScale = destination.height() / bitmap.height
    val scale = if (crop) maxOf(widthScale, heightScale) else minOf(widthScale, heightScale)
    val halfWidth = bitmap.width * scale / 2
    val halfHeight = bitmap.height * scale / 2
    val x = destination.centerX()
    val y = destination.centerY()
    save()
    clipRect(destination)
    drawBitmap(bitmap, null, RectF(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight), paint)
    restore()
}
