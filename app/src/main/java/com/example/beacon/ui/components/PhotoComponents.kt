package com.example.beacon.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.beacon.domain.model.Item
import com.example.beacon.ui.theme.BeaconSpacing
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun BeaconPhoto(
    item: Item,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    onImageSize: ((width: Float, height: Float) -> Unit)? = null,
) {
    val context = LocalContext.current
    val file = remember(item.photoFileName) { currentPhotoFile(context, item.photoFileName) }
    if (file?.isFile == true) {
        AsyncImage(
            model = file,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            onSuccess = { result ->
                val size = result.painter.intrinsicSize
                if (size.width > 0f && size.height > 0f) {
                    onImageSize?.invoke(size.width, size.height)
                }
            },
        )
    } else {
        PhotoPlaceholder(modifier)
    }
}

@Composable
fun PhotoFile(
    file: File,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    onImageSize: ((width: Float, height: Float) -> Unit)? = null,
) {
    AsyncImage(
        model = file,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        onSuccess = { result ->
            val size = result.painter.intrinsicSize
            if (size.width > 0f && size.height > 0f) {
                onImageSize?.invoke(size.width, size.height)
            }
        },
    )
}

@Composable
private fun PhotoPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "照片文件缺失",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = BeaconSpacing.md.dp),
            )
        }
    }
}

fun currentPhotoFile(context: Context, photoFileName: String): File? =
    photoFileName.takeIf { it.isNotBlank() }
        ?.let { File(context.filesDir, "beacon/photos/$it") }

@Composable
fun rememberCurrentTimeMillis(intervalMillis: Long = 60_000L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMillis) {
        while (true) {
            delay(intervalMillis)
            now = System.currentTimeMillis()
        }
    }
    return now
}
