package com.uwu.animex.ui.background

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.Appearance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun CustomBlurBackground(
    modifier: Modifier = Modifier,
    enableParallax: Boolean = true,
) {
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    val path = settings.customBgPath
    val retainColor = settings.customBgRetainColor
    val cs = MaterialTheme.colorScheme
    val parallax = rememberParallaxState(enableParallax, LocalContext.current, sensitivity = 0.25f)

    val bakedImage by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value =
            if (path.isBlank()) {
                null
            } else {
                withContext(Dispatchers.IO) {
                    val file = File(path)
                    if (!file.exists()) {
                        null
                    } else {
                        runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
                    }
                }
            }
    }

    val image = bakedImage
    if (image == null) {
        AmbientGlowBackground(modifier = modifier, enableParallax = enableParallax)
        return
    }

    val colorFilter =
        if (retainColor) {
            null
        } else {
            ColorFilter.tint(cs.primary.copy(alpha = 0.6f), BlendMode.Color)
        }

    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = colorFilter,
        modifier =
            modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (enableParallax) {
                        scaleX = 1.06f
                        scaleY = 1.06f
                        translationX = parallax.tiltX.value * size.width * 0.03f
                        translationY = parallax.tiltY.value * size.height * 0.03f
                    }
                },
    )
}
