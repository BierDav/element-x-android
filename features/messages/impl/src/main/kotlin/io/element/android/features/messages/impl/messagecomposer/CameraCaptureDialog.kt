/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import android.content.Context
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.ui.strings.CommonStrings
import timber.log.Timber
import java.io.File
import kotlin.math.abs

private val SWIPE_UP_DISTANCE = 56.dp

/**
 * Full screen camera, with the most recent photos of the gallery at hand. Swiping up replaces the camera with the whole gallery.
 */
@Composable
internal fun CameraCaptureDialog(
    onPhotoCaptured: (Uri) -> Unit,
    onGalleryPhotoSelected: (Uri) -> Unit,
    onError: (Throwable) -> Unit,
    onDismiss: () -> Unit,
) {
    var isGalleryOpen by rememberSaveable { mutableStateOf(false) }
    Dialog(
        onDismissRequest = { if (isGalleryOpen) isGalleryOpen = false else onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        CameraCaptureContent(
            isGalleryOpen = isGalleryOpen,
            onGalleryOpenChange = { isGalleryOpen = it },
            onPhotoCaptured = onPhotoCaptured,
            onGalleryPhotoSelected = onGalleryPhotoSelected,
            onError = onError,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun CameraCaptureContent(
    isGalleryOpen: Boolean,
    onGalleryOpenChange: (Boolean) -> Unit,
    onPhotoCaptured: (Uri) -> Unit,
    onGalleryPhotoSelected: (Uri) -> Unit,
    onError: (Throwable) -> Unit,
    onDismiss: () -> Unit,
) {
    val gallery = rememberGalleryPhotosState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        CameraView(
            gallery = gallery,
            onOpenGallery = { onGalleryOpenChange(true) },
            onPhotoCaptured = onPhotoCaptured,
            onGalleryPhotoSelected = onGalleryPhotoSelected,
            onError = onError,
            onDismiss = onDismiss,
        )
        AnimatedVisibility(
            visible = isGalleryOpen,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            FullGalleryView(
                gallery = gallery,
                onPhotoSelected = onGalleryPhotoSelected,
                onClose = { onGalleryOpenChange(false) },
            )
        }
    }
}

@Composable
private fun CameraView(
    gallery: GalleryPhotosState,
    onOpenGallery: () -> Unit,
    onPhotoCaptured: (Uri) -> Unit,
    onGalleryPhotoSelected: (Uri) -> Unit,
    onError: (Throwable) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    var isFrontCamera by rememberSaveable { mutableStateOf(false) }
    var isFlashOn by rememberSaveable { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    val controller = remember {
        if (isInspection) {
            null
        } else {
            LifecycleCameraController(context).apply { setEnabledUseCases(CameraController.IMAGE_CAPTURE) }
        }
    }
    val latestOnOpenGallery by rememberUpdatedState(onOpenGallery)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Observe the gesture before the children, since the camera preview consumes every touch
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.singleOrNull()?.takeIf { it.id == down.id && it.pressed } ?: break
                        val delta = change.position - down.position
                        if (delta.y < -SWIPE_UP_DISTANCE.toPx() && abs(delta.y) > 2 * abs(delta.x)) {
                            latestOnOpenGallery()
                            break
                        }
                    }
                }
            },
    ) {
        if (controller != null) {
            CameraPreview(
                controller = controller,
                isFrontCamera = isFrontCamera,
                isFlashOn = isFlashOn,
                onError = onError,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CameraButton(onClick = onDismiss) {
                Icon(CompoundIcons.Close(), contentDescription = stringResource(CommonStrings.action_close), tint = Color.White)
            }
            CameraButton(onClick = { isFlashOn = !isFlashOn }) {
                Text(
                    text = stringResource(if (isFlashOn) CommonStrings.screen_camera_flash_on else CommonStrings.screen_camera_flash_off),
                    style = ElementTheme.typography.fontBodySmMedium,
                    color = Color.White,
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.4f))
                .navigationBarsPadding()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GalleryPhotoCarousel(
                gallery = gallery,
                onPhotoSelected = onGalleryPhotoSelected,
                onOpenFullGallery = onOpenGallery,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CameraButton(onClick = onOpenGallery) {
                    Icon(
                        CompoundIcons.Image(),
                        contentDescription = stringResource(CommonStrings.screen_room_quick_gallery_more),
                        tint = Color.White,
                    )
                }
                val takePhotoLabel = stringResource(CommonStrings.a11y_camera_take_photo)
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .clickable(enabled = !isCapturing, role = Role.Button, onClickLabel = takePhotoLabel) {
                            isCapturing = true
                            controller?.capture(
                                context = context,
                                onSuccess = onPhotoCaptured,
                                onFailure = {
                                    isCapturing = false
                                    onError(it)
                                },
                            )
                        }
                        .padding(10.dp)
                        .background(Color.White.copy(alpha = if (isCapturing) 0.4f else 1f), CircleShape),
                )
                CameraButton(onClick = { isFrontCamera = !isFrontCamera }) {
                    Icon(
                        CompoundIcons.SwitchCameraSolid(),
                        contentDescription = stringResource(CommonStrings.a11y_camera_switch),
                        tint = Color.White,
                    )
                }
            }
            Text(
                modifier = Modifier.padding(top = 12.dp),
                text = stringResource(CommonStrings.screen_camera_swipe_up_hint),
                style = ElementTheme.typography.fontBodySmRegular,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun CameraPreview(
    controller: LifecycleCameraController,
    isFrontCamera: Boolean,
    isFlashOn: Boolean,
    onError: (Throwable) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnError by rememberUpdatedState(onError)
    DisposableEffect(controller, lifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)
        onDispose { controller.unbind() }
    }
    DisposableEffect(controller, isFrontCamera, isFlashOn) {
        controller.imageCaptureFlashMode = if (isFlashOn && !isFrontCamera) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        try {
            controller.cameraSelector = if (isFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        } catch (e: IllegalStateException) {
            Timber.w(e, "Unable to select the camera")
            latestOnError(e)
        }
        onDispose { }
    }
    AndroidView(
        factory = { context ->
            PreviewView(context).apply {
                // The dialog animates and is covered by the gallery, which a SurfaceView does not support well
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                this.controller = controller
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun CameraButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(onClick = onClick, content = content)
    }
}

private fun LifecycleCameraController.capture(
    context: Context,
    onSuccess: (Uri) -> Unit,
    onFailure: (Throwable) -> Unit,
) {
    val file = File(context.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
    takePicture(
        ImageCapture.OutputFileOptions.Builder(file).build(),
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                onSuccess(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
            }

            override fun onError(exception: ImageCaptureException) {
                Timber.e(exception, "Unable to take a photo")
                file.delete()
                onFailure(exception)
            }
        },
    )
}

@PreviewsDayNight
@Composable
internal fun CameraCaptureContentPreview() = ElementPreview {
    CameraCaptureContent(
        isGalleryOpen = false,
        onGalleryOpenChange = {},
        onPhotoCaptured = {},
        onGalleryPhotoSelected = {},
        onError = {},
        onDismiss = {},
    )
}

@PreviewsDayNight
@Composable
internal fun CameraCaptureContentGalleryPreview() = ElementPreview {
    CameraCaptureContent(
        isGalleryOpen = true,
        onGalleryOpenChange = {},
        onPhotoCaptured = {},
        onGalleryPhotoSelected = {},
        onError = {},
        onDismiss = {},
    )
}
