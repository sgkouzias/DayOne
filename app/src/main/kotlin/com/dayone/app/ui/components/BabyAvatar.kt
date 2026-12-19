package com.dayone.app.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dayone.app.R
import com.dayone.app.ui.theme.SunGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val babyAvatarBitmapCache = LruCache<String, ImageBitmap>(4)

/** Clears cached decoded baby avatar bitmaps (called after a full local data reset). */
fun clearBabyAvatarCache() {
    babyAvatarBitmapCache.evictAll()
}

/**
 * Displays the baby's circular/shaped photo decoded on [Dispatchers.IO] and cached in an in-memory
 * [LruCache], falling back to the DayOne sun badge when [photoPath] is absent or unreadable.
 */
@Composable
fun BabyAvatar(
    photoPath: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    borderWidth: Dp = 2.dp,
    borderColor: Color = SunGold,
    shadowElevation: Dp = 2.dp,
    shape: Shape = CircleShape,
) {
    val normalizedPath = photoPath?.takeIf { it.isNotBlank() }
    val cachedBitmap = normalizedPath?.let { babyAvatarBitmapCache.get(it) }

    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = cachedBitmap,
        key1 = normalizedPath,
    ) {
        if (normalizedPath == null) {
            value = null
            return@produceState
        }

        val cached = babyAvatarBitmapCache.get(normalizedPath)
        if (cached != null) {
            value = cached
            return@produceState
        }

        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(normalizedPath)
                if (file.exists() && file.isFile) {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                } else {
                    null
                }
            }.getOrNull()
        }

        if (decoded != null) {
            babyAvatarBitmapCache.put(normalizedPath, decoded)
        }
        value = decoded
    }

    Surface(
        shape = shape,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = shadowElevation,
        modifier = modifier,
    ) {
        val loaded = imageBitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.dayone_sun_badge),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
