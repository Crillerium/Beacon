package com.example.beacon.ui.screens.capture

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.beacon.ui.PendingCapture
import com.example.beacon.ui.PendingCaptureState
import com.example.beacon.ui.components.PhotoFile
import com.example.beacon.ui.theme.BeaconSize
import com.example.beacon.ui.theme.BeaconSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureConfirmScreen(
    pending: PendingCapture?,
    onDiscard: () -> Unit,
    onRetake: () -> Unit,
    onPlaceNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    onRetryRender: () -> Unit,
) {
    if (pending == null) {
        BackHandler(onBack = onDiscard)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("拍摄结果已失效", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    val ready = pending.state as? PendingCaptureState.Ready
    val processing = pending.state is PendingCaptureState.Processing
    val renderFailed = pending.state as? PendingCaptureState.Failed
    val updating = pending.target.itemId != null
    val backAction = {
        if (!pending.isSaving) onDiscard()
    }
    BackHandler(onBack = backAction)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (updating) "确认更新" else "确认照片",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = pending.target.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = backAction,
                        enabled = !pending.isSaving,
                        modifier = Modifier.size(BeaconSize.minimumTouch.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "放弃本次拍摄")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { scaffoldPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding)
                .imePadding(),
        ) {
            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val wide = maxWidth >= 720.dp && maxWidth > maxHeight
                if (wide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(BeaconSpacing.page.dp),
                        horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.lg.dp),
                    ) {
                        PendingPhoto(
                            pending = pending,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        ConfirmDetails(
                            pending = pending,
                            processing = processing,
                            renderFailed = renderFailed,
                            onPlaceNoteChange = onPlaceNoteChange,
                            onRetryRender = onRetryRender,
                            modifier = Modifier
                                .width(380.dp)
                                .fillMaxHeight(),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(BeaconSpacing.page.dp),
                        verticalArrangement = Arrangement.spacedBy(BeaconSpacing.md.dp),
                    ) {
                        PendingPhoto(
                            pending = pending,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ConfirmDetails(
                            pending = pending,
                            processing = processing,
                            renderFailed = renderFailed,
                            onPlaceNoteChange = onPlaceNoteChange,
                            onRetryRender = onRetryRender,
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(
                            horizontal = BeaconSpacing.page.dp,
                            vertical = BeaconSpacing.md.dp,
                        ),
                ) {
                    val stackActions = maxWidth < 340.dp
                    val retake = @Composable {
                        OutlinedButton(
                            onClick = onRetake,
                            enabled = !pending.isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(BeaconSize.minimumTouch.dp),
                        ) {
                            Text("重拍")
                        }
                    }
                    val save = @Composable {
                        Button(
                            onClick = onSave,
                            enabled = ready != null && !pending.isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(BeaconSize.minimumTouch.dp),
                        ) {
                            if (pending.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text(if (updating) "保存并更新" else "保存")
                            }
                        }
                    }
                    if (stackActions) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
                        ) {
                            save()
                            retake()
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.sm.dp),
                        ) {
                            Box(Modifier.weight(1f)) { retake() }
                            Box(Modifier.weight(2f)) { save() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingPhoto(
    pending: PendingCapture,
    modifier: Modifier = Modifier,
) {
    val state = pending.state
    val renderedFile = (state as? PendingCaptureState.Ready)?.renderedFile
    var photoAspectRatio by remember(renderedFile) {
        mutableStateOf<Float?>(null)
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = photoAspectRatio?.let { ratio ->
                Modifier.aspectRatio(ratio)
            } ?: Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp, max = 460.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            when (state) {
                is PendingCaptureState.Ready -> PhotoFile(
                    file = state.renderedFile,
                    contentDescription = "${pending.target.name}的带水印照片",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    onImageSize = { width, height ->
                        photoAspectRatio = width / height
                    },
                )

                is PendingCaptureState.Processing -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = BeaconSpacing.md.dp),
                    )
                }

                is PendingCaptureState.Failed -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(BeaconSpacing.lg.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    OutlinedButton(
                        onClick = { },
                        enabled = false,
                        modifier = Modifier.padding(top = BeaconSpacing.md.dp),
                    ) {
                        Text("请重拍或重试")
                    }
                }

                PendingCaptureState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun ConfirmDetails(
    pending: PendingCapture,
    processing: Boolean,
    renderFailed: PendingCaptureState.Failed?,
    onPlaceNoteChange: (String) -> Unit,
    onRetryRender: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(BeaconSpacing.sm.dp),
    ) {
        Text(
            text = "最后出现的地点",
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = "手动备注会优先显示在水印中；没有备注时会使用系统地址或坐标。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = pending.placeNote,
            onValueChange = {
                if (it.length <= 120) onPlaceNoteChange(it)
            },
            enabled = !pending.isSaving,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("地点备注（可选）") },
            placeholder = { Text("例如：东门自行车棚 3 号车架") },
            minLines = 2,
            maxLines = 3,
            supportingText = { Text("${pending.placeNote.length}/120") },
        )
        pending.saveError?.let { message ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.large,
            ) {
                Text(
                    text = "$message\n当前照片已保留，可直接重试。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(BeaconSpacing.md.dp),
                )
            }
        }
        if (renderFailed != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.large,
            ) {
                Column(modifier = Modifier.padding(BeaconSpacing.md.dp)) {
                    Text(
                        text = renderFailed.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    OutlinedButton(
                        onClick = onRetryRender,
                        modifier = Modifier.padding(top = BeaconSpacing.sm.dp),
                    ) {
                        Text("重新生成水印")
                    }
                }
            }
        } else if (processing) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = "正在把最新备注写入最终照片",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
