package org.fossify.gallery.ui.browse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.PictureDrawable
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.RequestManager
import com.bumptech.glide.integration.webp.WebpBitmapFactory
import com.bumptech.glide.integration.webp.decoder.WebpDownsampler
import com.bumptech.glide.integration.webp.decoder.WebpDrawable
import com.bumptech.glide.integration.webp.decoder.WebpDrawableTransformation
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.FitCenter
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.bumptech.glide.signature.ObjectKey
import com.squareup.picasso.Picasso
import org.fossify.commons.extensions.isGif
import org.fossify.commons.extensions.isPng
import org.fossify.commons.extensions.isWebP
import org.fossify.gallery.R
import org.fossify.gallery.helpers.TYPE_GIFS
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.helpers.TYPE_RAWS
import org.fossify.gallery.helpers.TYPE_SVGS
import org.fossify.gallery.helpers.TYPE_VIDEOS
import org.fossify.gallery.immich.ImmichImageRequest
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val MainHandler by lazy { Handler(Looper.getMainLooper()) }
private const val MIN_THUMBNAIL_PX = 64

private class RetainedThumbnailHandle {
    var target: CustomTarget<*>? = null
    var animatable: Animatable? = null
    var animatedDrawable: Drawable? = null

    fun stopAnimation() {
        animatable?.stop()
        animatedDrawable?.let { animated ->
            animated.callback = null
            MainHandler.removeCallbacksAndMessages(animated)
        }
        animatable = null
        animatedDrawable = null
    }

    fun replaceTarget(requestManager: RequestManager, newTarget: CustomTarget<*>?) {
        val previousTarget = target
        target = newTarget
        if (previousTarget != null && previousTarget !== newTarget) {
            MainHandler.post { requestManager.clear(previousTarget) }
        }
    }

    fun releaseTarget(requestManager: RequestManager) {
        val toClear = target ?: return
        target = null
        // Defer clearing delivered bitmaps until the cleared frame has synced to RenderThread.
        MainHandler.post { requestManager.clear(toClear) }
    }
}

/**
 * Pure Compose thumbnail renderer backed by Glide.
 *
 * Avoids hosting an AndroidView/MySquareImageView per grid cell, starts decoding
 * immediately with an explicit target pixel size, cancels in-flight Glide requests
 * synchronously as soon as a cell scrolls out of view, retains the previous bitmap
 * across cell-size changes (such as pinch-to-resize) until the resized bitmap is ready,
 * and lets Compose handle rounded-corner clipping on the GPU instead of allocating a
 * second bitmap on the CPU.
 */
@Composable
internal fun GlideThumbnail(
    path: String,
    type: Int,
    signatureKey: String,
    contentDescription: String?,
    cropThumbnails: Boolean,
    animateGifs: Boolean,
    targetWidthPx: Int,
    modifier: Modifier = Modifier,
    targetHeightPx: Int = targetWidthPx,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val requestManager = remember(appContext) { Glide.with(appContext) }
    val widthPx = targetWidthPx.coerceAtLeast(MIN_THUMBNAIL_PX)
    val heightPx = targetHeightPx.coerceAtLeast(MIN_THUMBNAIL_PX)

    var drawable by remember { mutableStateOf<Drawable?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var animationTick by remember { mutableIntStateOf(0) }
    val retained = remember { RetainedThumbnailHandle() }

    // Clear the displayed bitmap and release its Glide target when the media identity changes
    // or the cell leaves composition. Size-only changes keep the previous bitmap visible until
    // the resized decode completes so pinch-to-resize never flashes blank cells.
    DisposableEffect(path, type, signatureKey, cropThumbnails, animateGifs) {
        onDispose {
            retained.stopAnimation()
            drawable = null
            loadFailed = false
            retained.releaseTarget(requestManager)
        }
    }

    DisposableEffect(path, type, signatureKey, cropThumbnails, animateGifs, widthPx, heightPx) {
        if (path.isEmpty()) {
            retained.stopAnimation()
            drawable = null
            loadFailed = false
            retained.releaseTarget(requestManager)
            return@DisposableEffect onDispose {}
        }

        var active = true
        var deliveredResource = false
        var picassoTarget: com.squareup.picasso.Target? = null
        val objectKey = ObjectKey(signatureKey)

        fun commitDrawable(resource: Drawable, newTarget: CustomTarget<*>?) {
            retained.stopAnimation()
            if (resource is Animatable) {
                val callback = object : Drawable.Callback {
                    override fun invalidateDrawable(who: Drawable) {
                        if (active || retained.animatedDrawable === who) animationTick++
                    }

                    override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
                        if (active || retained.animatedDrawable === who) {
                            MainHandler.postAtTime(what, who, `when`)
                        }
                    }

                    override fun unscheduleDrawable(who: Drawable, what: Runnable) {
                        MainHandler.removeCallbacks(what, who)
                    }
                }
                resource.callback = callback
                resource.start()
                retained.animatable = resource
                retained.animatedDrawable = resource
            }
            retained.replaceTarget(requestManager, newTarget)
            drawable = resource
        }

        loadFailed = false

        val glideTarget: CustomTarget<*> = if (type == TYPE_SVGS) {
            val svgTarget = object : CustomTarget<PictureDrawable>(widthPx, heightPx) {
                override fun onResourceReady(
                    resource: PictureDrawable,
                    transition: Transition<in PictureDrawable>?,
                ) {
                    if (!active) return
                    val rasterized = rasterizePictureDrawable(appContext, resource, widthPx, heightPx)
                    deliveredResource = true
                    loadFailed = false
                    commitDrawable(rasterized ?: resource, this)
                }

                override fun onLoadCleared(placeholder: Drawable?) {
                    if (retained.target === this) {
                        retained.stopAnimation()
                        retained.target = null
                        drawable = null
                    }
                }

                override fun onLoadFailed(errorDrawable: Drawable?) {
                    if (!active) return
                    retained.stopAnimation()
                    retained.releaseTarget(requestManager)
                    drawable = null
                    loadFailed = true
                }
            }
            requestManager
                .`as`(PictureDrawable::class.java)
                .load(path)
                .apply(
                    RequestOptions()
                        .signature(objectKey)
                        .override(widthPx, heightPx)
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                )
                .into(svgTarget)
            svgTarget
        } else {
            val tryPicassoFallback = type == TYPE_IMAGES && path.isPng()
            val target = object : CustomTarget<Drawable>(widthPx, heightPx) {
                override fun onResourceReady(
                    resource: Drawable,
                    transition: Transition<in Drawable>?,
                ) {
                    if (!active) return
                    deliveredResource = true
                    loadFailed = false
                    commitDrawable(resource, this)
                }

                override fun onLoadCleared(placeholder: Drawable?) {
                    if (retained.target === this) {
                        retained.stopAnimation()
                        retained.target = null
                        drawable = null
                    }
                }

                override fun onLoadFailed(errorDrawable: Drawable?) {
                    if (!active) return
                    if (tryPicassoFallback) {
                        val fallback = createPicassoFallbackTarget(
                            appContext = appContext,
                            onSuccess = { bmpDrawable ->
                                if (active) {
                                    deliveredResource = false
                                    loadFailed = false
                                    commitDrawable(bmpDrawable, newTarget = null)
                                }
                            },
                            onFailure = {
                                if (active) {
                                    retained.stopAnimation()
                                    retained.releaseTarget(requestManager)
                                    drawable = null
                                    loadFailed = true
                                }
                            },
                        )
                        picassoTarget = fallback
                        loadThumbnailWithPicasso(
                            path = path,
                            widthPx = widthPx,
                            heightPx = heightPx,
                            cropThumbnails = cropThumbnails,
                            signature = objectKey,
                            target = fallback,
                        )
                    } else {
                        retained.stopAnimation()
                        retained.releaseTarget(requestManager)
                        drawable = null
                        loadFailed = true
                    }
                }
            }
            loadThumbnailWithGlide(
                requestManager = requestManager,
                path = path,
                type = type,
                widthPx = widthPx,
                heightPx = heightPx,
                cropThumbnails = cropThumbnails,
                animateGifs = animateGifs,
                signature = objectKey,
                target = target,
            )
            target
        }

        onDispose {
            active = false
            picassoTarget?.let { Picasso.get().cancelRequest(it) }
            if (!deliveredResource && retained.target !== glideTarget) {
                // Cancel in-flight offscreen or superseded decodes synchronously so they do not
                // starve visible cells. Delivered targets stay retained until replaced or disposed.
                requestManager.clear(glideTarget)
            }
        }
    }

    ThumbnailCanvasBox(
        drawable = drawable,
        loadFailed = loadFailed,
        cropThumbnails = cropThumbnails,
        contentDescription = contentDescription,
        modifier = modifier,
        animationTickProvider = { animationTick },
    )
}

@Composable
internal fun GlideImmichThumbnail(
    request: ImmichImageRequest,
    signatureKey: String,
    contentDescription: String?,
    cropThumbnails: Boolean,
    targetWidthPx: Int,
    modifier: Modifier = Modifier,
    targetHeightPx: Int = targetWidthPx,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val requestManager = remember(appContext) { Glide.with(appContext) }
    val widthPx = targetWidthPx.coerceAtLeast(MIN_THUMBNAIL_PX)
    val heightPx = targetHeightPx.coerceAtLeast(MIN_THUMBNAIL_PX)

    var drawable by remember { mutableStateOf<Drawable?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    val retained = remember { RetainedThumbnailHandle() }

    DisposableEffect(request, signatureKey, cropThumbnails) {
        onDispose {
            retained.stopAnimation()
            drawable = null
            loadFailed = false
            retained.releaseTarget(requestManager)
        }
    }

    DisposableEffect(request, signatureKey, cropThumbnails, widthPx, heightPx) {
        if (request.assetId.isBlank()) {
            retained.stopAnimation()
            drawable = null
            loadFailed = false
            retained.releaseTarget(requestManager)
            return@DisposableEffect onDispose {}
        }

        var active = true
        var deliveredResource = false
        val objectKey = ObjectKey(signatureKey)
        loadFailed = false

        val target = object : CustomTarget<Drawable>(widthPx, heightPx) {
            override fun onResourceReady(
                resource: Drawable,
                transition: Transition<in Drawable>?,
            ) {
                if (!active) return
                deliveredResource = true
                loadFailed = false
                retained.stopAnimation()
                retained.replaceTarget(requestManager, this)
                drawable = resource
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                if (retained.target === this) {
                    retained.stopAnimation()
                    retained.target = null
                    drawable = null
                }
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (!active) return
                retained.stopAnimation()
                retained.releaseTarget(requestManager)
                drawable = null
                loadFailed = true
            }
        }

        loadImmichThumbnailWithGlide(
            requestManager = requestManager,
            request = request,
            widthPx = widthPx,
            heightPx = heightPx,
            cropThumbnails = cropThumbnails,
            signature = objectKey,
            target = target,
        )

        onDispose {
            active = false
            if (!deliveredResource && retained.target !== target) {
                requestManager.clear(target)
            }
        }
    }

    ThumbnailCanvasBox(
        drawable = drawable,
        loadFailed = loadFailed,
        cropThumbnails = cropThumbnails,
        contentDescription = contentDescription,
        modifier = modifier,
    )
}

@Composable
private fun ThumbnailCanvasBox(
    drawable: Drawable?,
    loadFailed: Boolean,
    cropThumbnails: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    animationTickProvider: () -> Int = { 0 },
) {
    val semanticsModifier = if (!contentDescription.isNullOrEmpty()) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    Box(
        modifier = semanticsModifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .drawBehind {
                val current = drawable ?: return@drawBehind
                if (current is Animatable) {
                    // Subscribe draw scope only when an animated GIF/WebP ticks a new frame.
                    animationTickProvider()
                }
                val bitmap = (current as? BitmapDrawable)?.bitmap
                if (bitmap != null && bitmap.isRecycled) return@drawBehind
                drawIntoCanvas { canvas ->
                    drawScaledDrawable(
                        canvas = canvas.nativeCanvas,
                        drawable = current,
                        canvasWidth = size.width,
                        canvasHeight = size.height,
                        cropThumbnails = cropThumbnails,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (loadFailed) {
            Image(
                painter = painterResource(R.drawable.ic_vector_warning_colored),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

private fun loadImmichThumbnailWithGlide(
    requestManager: RequestManager,
    request: ImmichImageRequest,
    widthPx: Int,
    heightPx: Int,
    cropThumbnails: Boolean,
    signature: ObjectKey,
    target: CustomTarget<Drawable>,
) {
    val options = RequestOptions()
        .signature(signature)
        .override(widthPx, heightPx)
        .priority(Priority.NORMAL)
        .diskCacheStrategy(DiskCacheStrategy.DATA)
        .format(DecodeFormat.PREFER_ARGB_8888)
        .dontAnimate()
        .decode(Bitmap::class.java)

    if (cropThumbnails) {
        options.optionalTransform(CenterCrop())
    } else {
        options.optionalTransform(FitCenter())
    }

    WebpBitmapFactory.sUseSystemDecoder = false // CVE-2023-4863
    requestManager
        .load(request)
        .apply(options)
        .set(WebpDownsampler.USE_SYSTEM_DECODER, false) // CVE-2023-4863
        .into(target)
}

private fun loadThumbnailWithGlide(
    requestManager: RequestManager,
    path: String,
    type: Int,
    widthPx: Int,
    heightPx: Int,
    cropThumbnails: Boolean,
    animateGifs: Boolean,
    signature: ObjectKey,
    target: CustomTarget<Drawable>,
) {
    val decodeFormat = if (prefersOpaqueRgb565(type, path)) {
        DecodeFormat.PREFER_RGB_565
    } else {
        DecodeFormat.PREFER_ARGB_8888
    }
    val options = RequestOptions()
        .signature(signature)
        .override(widthPx, heightPx)
        .priority(Priority.NORMAL)
        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
        .format(decodeFormat)

    if (cropThumbnails) {
        options.optionalTransform(CenterCrop())
        options.optionalTransform(
            WebpDrawable::class.java,
            WebpDrawableTransformation(CenterCrop()),
        )
    } else {
        options.optionalTransform(FitCenter())
        options.optionalTransform(
            WebpDrawable::class.java,
            WebpDrawableTransformation(FitCenter()),
        )
    }

    val shouldAnimate = animateGifs && (type == TYPE_GIFS || path.isGif() || path.isWebP())
    if (shouldAnimate) {
        options.decode(Drawable::class.java)
    } else {
        options.dontAnimate()
        options.decode(Bitmap::class.java)
    }

    WebpBitmapFactory.sUseSystemDecoder = false // CVE-2023-4863
    requestManager
        .load(path)
        .apply(options)
        .set(WebpDownsampler.USE_SYSTEM_DECODER, false) // CVE-2023-4863
        .into(target)
}

internal fun prefersOpaqueRgb565(type: Int, path: String): Boolean {
    if (type == TYPE_VIDEOS || type == TYPE_RAWS) return true
    if (type != TYPE_IMAGES) return false
    return path.endsWith(".jpg", ignoreCase = true) || path.endsWith(".jpeg", ignoreCase = true)
}

private fun createPicassoFallbackTarget(
    appContext: Context,
    onSuccess: (BitmapDrawable) -> Unit,
    onFailure: () -> Unit,
): com.squareup.picasso.Target = object : com.squareup.picasso.Target {
    override fun onBitmapLoaded(bitmap: Bitmap, from: Picasso.LoadedFrom) {
        onSuccess(BitmapDrawable(appContext.resources, bitmap))
    }

    override fun onBitmapFailed(e: Exception?, errorDrawable: Drawable?) {
        onFailure()
    }

    override fun onPrepareLoad(placeHolderDrawable: Drawable?) = Unit
}

private fun loadThumbnailWithPicasso(
    path: String,
    widthPx: Int,
    heightPx: Int,
    cropThumbnails: Boolean,
    signature: ObjectKey,
    target: com.squareup.picasso.Target,
) {
    val pathToLoad = "file://$path".replace("%", "%25").replace("#", "%23")
    try {
        var builder = Picasso.get()
            .load(pathToLoad)
            .stableKey(signature.toString())
            .resize(widthPx, heightPx)
        builder = if (cropThumbnails) builder.centerCrop() else builder.centerInside()
        builder.into(target)
    } catch (_: Exception) {
        target.onBitmapFailed(null, null)
    }
}

private fun rasterizePictureDrawable(
    appContext: Context,
    pictureDrawable: PictureDrawable,
    widthPx: Int,
    heightPx: Int,
): BitmapDrawable? {
    val picture = pictureDrawable.picture ?: return null
    val intrinsicWidth = pictureDrawable.intrinsicWidth.takeIf { it > 0 } ?: widthPx
    val intrinsicHeight = pictureDrawable.intrinsicHeight.takeIf { it > 0 } ?: heightPx
    val scale = min(widthPx.toFloat() / intrinsicWidth, heightPx.toFloat() / intrinsicHeight)
    val bmpWidth = (intrinsicWidth * scale).roundToInt().coerceAtLeast(1)
    val bmpHeight = (intrinsicHeight * scale).roundToInt().coerceAtLeast(1)
    return try {
        val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        pictureDrawable.setBounds(0, 0, bmpWidth, bmpHeight)
        canvas.drawPicture(picture, android.graphics.Rect(0, 0, bmpWidth, bmpHeight))
        BitmapDrawable(appContext.resources, bitmap)
    } catch (_: Exception) {
        null
    }
}

private fun drawScaledDrawable(
    canvas: Canvas,
    drawable: Drawable,
    canvasWidth: Float,
    canvasHeight: Float,
    cropThumbnails: Boolean,
) {
    val intrinsicWidth = drawable.intrinsicWidth
    val intrinsicHeight = drawable.intrinsicHeight
    if (intrinsicWidth <= 0 || intrinsicHeight <= 0) {
        drawable.setBounds(0, 0, canvasWidth.roundToInt(), canvasHeight.roundToInt())
        drawable.draw(canvas)
        return
    }

    val scale = if (cropThumbnails) {
        max(canvasWidth / intrinsicWidth, canvasHeight / intrinsicHeight)
    } else {
        min(canvasWidth / intrinsicWidth, canvasHeight / intrinsicHeight)
    }
    val drawWidth = (intrinsicWidth * scale).roundToInt()
    val drawHeight = (intrinsicHeight * scale).roundToInt()
    val left = ((canvasWidth - drawWidth) / 2f).roundToInt()
    val top = ((canvasHeight - drawHeight) / 2f).roundToInt()

    val saveCount = canvas.save()
    canvas.clipRect(0f, 0f, canvasWidth, canvasHeight)
    drawable.setBounds(left, top, left + drawWidth, top + drawHeight)
    drawable.draw(canvas)
    canvas.restoreToCount(saveCount)
}
