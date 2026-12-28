/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.core.data.tryOrNull
import io.element.android.libraries.designsystem.theme.components.CircularProgressIndicator
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

private const val MAX_DECODE_SIDE_PX = 2048
private const val CROPPED_OUTPUT_SIZE_PX = 800
private const val CROP_CIRCLE_FRACTION = 0.82f
private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 5f

/**
 * Full-screen circular avatar editor allowing users to pinch-to-zoom, drag/pan,
 * and rotate a picked or captured image before setting it as a user or room avatar.
 */
@Composable
fun AvatarCropperDialog(
    sourceUri: String,
    onConfirm: (croppedUri: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var sourceBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var isSaving by remember(sourceUri) { mutableStateOf(false) }

    var scale by remember(sourceUri) { mutableFloatStateOf(1f) }
    var offset by remember(sourceUri) { mutableStateOf(Offset.Zero) }
    var rotationSteps by remember(sourceUri) { mutableIntStateOf(0) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(sourceUri) {
        isLoading = true
        val loaded = withContext(Dispatchers.IO) {
            decodeOrientedBitmap(context, sourceUri.toUri())
        }
        sourceBitmap = loaded
        isLoading = false
        if (loaded == null) {
            // Fall back to the original URI if decoding fails for an unexpected format.
            Timber.w("AvatarCropperDialog could not decode source URI; falling back to original")
            onConfirm(sourceUri)
        }
    }

    val cropDiameter = remember(viewportSize) {
        min(viewportSize.width, viewportSize.height) * CROP_CIRCLE_FRACTION
    }

    fun clampOffset(candidate: Offset, currentScale: Float, currentRotationSteps: Int): Offset {
        val bmp = sourceBitmap ?: return Offset.Zero
        if (cropDiameter <= 0f) return Offset.Zero
        val (effW, effH) = effectiveDimensions(bmp.width, bmp.height, currentRotationSteps)
        val baseScale = cropDiameter / min(effW, effH)
        val displayedW = effW * baseScale * currentScale
        val displayedH = effH * baseScale * currentScale
        val maxX = ((displayedW - cropDiameter) / 2f).coerceAtLeast(0f)
        val maxY = ((displayedH - cropDiameter) / 2f).coerceAtLeast(0f)
        return Offset(
            x = candidate.x.coerceIn(-maxX, maxX),
            y = candidate.y.coerceIn(-maxY, maxY),
        )
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isSaving,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        enabled = !isSaving,
                    ) {
                        Icon(
                            imageVector = CompoundIcons.Close(),
                            contentDescription = stringResource(CommonStrings.action_cancel),
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = stringResource(CommonStrings.screen_avatar_crop_title),
                        style = ElementTheme.typography.fontHeadingSmMedium,
                        color = Color.White,
                    )
                    if (isSaving) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        }
                    } else {
                        TextButton(
                            text = stringResource(CommonStrings.action_save),
                            enabled = sourceBitmap != null && !isLoading,
                            onClick = {
                                val bmp = sourceBitmap ?: return@TextButton
                                if (cropDiameter <= 0f) return@TextButton
                                isSaving = true
                                coroutineScope.launch {
                                    val croppedUri = withContext(Dispatchers.IO) {
                                        renderAndSaveCroppedAvatar(
                                            context = context,
                                            bitmap = bmp,
                                            scale = scale,
                                            offset = offset,
                                            rotationSteps = rotationSteps,
                                            cropDiameter = cropDiameter,
                                        )
                                    }
                                    isSaving = false
                                    if (croppedUri != null) {
                                        onConfirm(croppedUri.toString())
                                    } else {
                                        onConfirm(sourceUri)
                                    }
                                }
                            },
                        )
                    }
                }

                // Interactive crop canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(sourceBitmap, cropDiameter, rotationSteps) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                                val scaleRatio = if (scale > 0f) newScale / scale else 1f
                                val candidate = Offset(
                                    x = offset.x * scaleRatio + pan.x,
                                    y = offset.y * scaleRatio + pan.y,
                                )
                                scale = newScale
                                offset = clampOffset(candidate, newScale, rotationSteps)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = sourceBitmap
                    if (isLoading || bmp == null) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        val drawPaint = remember {
                            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        }
                        val previewMatrix = remember { Matrix() }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (cropDiameter <= 0f) return@Canvas
                            val (effW, effH) = effectiveDimensions(bmp.width, bmp.height, rotationSteps)
                            val baseScale = cropDiameter / min(effW, effH)
                            val totalScale = baseScale * scale
                            previewMatrix.reset()
                            previewMatrix.postTranslate(-bmp.width / 2f, -bmp.height / 2f)
                            previewMatrix.postRotate(rotationSteps * 90f)
                            previewMatrix.postScale(totalScale, totalScale)
                            previewMatrix.postTranslate(
                                size.width / 2f + offset.x,
                                size.height / 2f + offset.y,
                            )
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawBitmap(bmp, previewMatrix, drawPaint)
                            }
                        }

                        // Circular cutout scrim + guide ring
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                        ) {
                            val radius = cropDiameter / 2f
                            if (radius <= 0f) return@Canvas
                            val center = Offset(size.width / 2f, size.height / 2f)
                            drawRect(color = Color.Black.copy(alpha = 0.65f))
                            drawCircle(
                                color = Color.Transparent,
                                radius = radius,
                                center = center,
                                blendMode = BlendMode.Clear,
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.9f),
                                radius = radius,
                                center = center,
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                    }
                }

                // Hint text
                Text(
                    text = stringResource(CommonStrings.screen_avatar_crop_hint),
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 12.dp, bottom = 8.dp),
                )

                // Bottom controls: rotate left, reset, rotate right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        text = "↺ 90°",
                        enabled = !isSaving && sourceBitmap != null,
                        onClick = {
                            val nextRotation = (rotationSteps + 3) % 4
                            rotationSteps = nextRotation
                            offset = clampOffset(Offset(offset.y, -offset.x), scale, nextRotation)
                        },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        text = stringResource(CommonStrings.action_reset),
                        enabled = !isSaving && sourceBitmap != null && (scale != 1f || offset != Offset.Zero || rotationSteps != 0),
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                            rotationSteps = 0
                        },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        text = "↻ 90°",
                        enabled = !isSaving && sourceBitmap != null,
                        onClick = {
                            val nextRotation = (rotationSteps + 1) % 4
                            rotationSteps = nextRotation
                            offset = clampOffset(Offset(-offset.y, offset.x), scale, nextRotation)
                        },
                    )
                }
            }
        }
    }
}

private fun effectiveDimensions(width: Int, height: Int, rotationSteps: Int): Pair<Float, Float> {
    return if (rotationSteps % 2 == 1) {
        height.toFloat() to width.toFloat()
    } else {
        width.toFloat() to height.toFloat()
    }
}

private fun decodeOrientedBitmap(context: Context, uri: Uri): Bitmap? {
    return tryOrNull {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxDim = maxOf(info.size.width, info.size.height)
                if (maxDim > MAX_DECODE_SIDE_PX) {
                    val ratio = MAX_DECODE_SIDE_PX.toFloat() / maxDim.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * ratio).toInt().coerceAtLeast(1),
                        (info.size.height * ratio).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > MAX_DECODE_SIDE_PX) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            } ?: return@tryOrNull null
            val orientation = tryOrNull {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }
            } ?: ExifInterface.ORIENTATION_NORMAL
            applyExifOrientation(decoded, orientation)
        }
    }
}

private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

private fun renderAndSaveCroppedAvatar(
    context: Context,
    bitmap: Bitmap,
    scale: Float,
    offset: Offset,
    rotationSteps: Int,
    cropDiameter: Float,
): Uri? {
    return tryOrNull {
        val output = createBitmap(CROPPED_OUTPUT_SIZE_PX, CROPPED_OUTPUT_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val (effW, effH) = effectiveDimensions(bitmap.width, bitmap.height, rotationSteps)
        val baseScale = cropDiameter / min(effW, effH)
        val totalScale = baseScale * scale
        val outScale = CROPPED_OUTPUT_SIZE_PX.toFloat() / cropDiameter

        val matrix = Matrix().apply {
            postTranslate(-bitmap.width / 2f, -bitmap.height / 2f)
            postRotate(rotationSteps * 90f)
            postScale(totalScale * outScale, totalScale * outScale)
            postTranslate(
                CROPPED_OUTPUT_SIZE_PX / 2f + offset.x * outScale,
                CROPPED_OUTPUT_SIZE_PX / 2f + offset.y * outScale,
            )
        }
        canvas.drawBitmap(bitmap, matrix, paint)

        val outFile = File(context.cacheDir, "avatar_cropped_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, 90, stream)
        }
        output.recycle()
        val authority = "${context.packageName}.fileprovider"
        FileProvider.getUriForFile(context, authority, outFile)
    }
}
