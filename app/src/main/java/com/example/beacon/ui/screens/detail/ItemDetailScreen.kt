package com.example.beacon.ui.screens.detail

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.beacon.domain.LocationPresentation
import com.example.beacon.domain.RelativeTimeFormatter
import com.example.beacon.domain.model.Item
import com.example.beacon.ui.components.BeaconPhoto
import com.example.beacon.ui.components.rememberCurrentTimeMillis
import com.example.beacon.ui.theme.BeaconSize
import com.example.beacon.ui.theme.BeaconSpacing
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ItemDetailScreen(
    item: Item?,
    onBack: () -> Unit,
    onUpdatePhoto: () -> Unit,
    onOpenMap: (Item) -> Unit,
    onShare: suspend (String) -> Uri?,
    onLaunchShare: (Uri, String) -> Unit,
    onRename: suspend (String, String) -> Boolean,
    onDelete: suspend (String) -> Boolean,
    onDeleted: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    if (item == null) {
        Scaffold(
            topBar = {
                DetailTopBar(
                    onBack = onBack,
                    menuExpanded = false,
                    onMenuExpandedChange = {},
                    onRename = {},
                    onDelete = {},
                    menuEnabled = false,
                )
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(
                        text = "正在读取物品",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = BeaconSpacing.md.dp),
                    )
                }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            DetailTopBar(
                onBack = onBack,
                menuExpanded = menuExpanded,
                onMenuExpandedChange = { menuExpanded = it },
                onRename = {
                    menuExpanded = false
                    showRename = true
                },
                onDelete = {
                    menuExpanded = false
                    showDeleteConfirm = true
                },
                menuEnabled = !busy,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { scaffoldPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding),
        ) {
            val wide = maxWidth >= 840.dp && maxWidth > maxHeight
            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(BeaconSpacing.page.dp),
                    horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.lg.dp),
                ) {
                    PhotoPanel(
                        item = item,
                        modifier = Modifier.weight(1.25f),
                    )
                    DetailInformation(
                        item = item,
                        busy = busy,
                        onUpdatePhoto = onUpdatePhoto,
                        onOpenMap = { onOpenMap(item) },
                        onShare = {
                            scope.launch {
                                busy = true
                                runCatching { onShare(item.id) }
                                    .getOrNull()
                                    ?.let { onLaunchShare(it, item.name) }
                                busy = false
                            }
                        },
                        onRename = { showRename = true },
                        modifier = Modifier
                            .width(420.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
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
                    PhotoPanel(
                        item = item,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DetailInformation(
                        item = item,
                        busy = busy,
                        onUpdatePhoto = onUpdatePhoto,
                        onOpenMap = { onOpenMap(item) },
                        onShare = {
                            scope.launch {
                                busy = true
                                runCatching { onShare(item.id) }
                                    .getOrNull()
                                    ?.let { onLaunchShare(it, item.name) }
                                busy = false
                            }
                        },
                        onRename = { showRename = true },
                    )
                }
            }
        }
    }

    if (showRename) {
        RenameDialog(
            initialName = item.name,
            onDismiss = { showRename = false },
            onConfirm = { name ->
                scope.launch {
                    busy = true
                    if (onRename(item.id, name)) {
                        showRename = false
                    }
                    busy = false
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!busy) showDeleteConfirm = false },
            title = { Text("删除这件物品？") },
            text = {
                Text("“${item.name}”及其当前照片会从本机永久删除，无法撤销。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            busy = true
                            if (onDelete(item.id)) {
                                showDeleteConfirm = false
                                onDeleted()
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                ) {
                    Text("永久删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    enabled = !busy,
                ) {
                    Text("取消")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTopBar(
    onBack: () -> Unit,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    menuEnabled: Boolean,
) {
    TopAppBar(
        title = { Text("物品详情") },
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(BeaconSize.minimumTouch.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
            }
        },
        actions = {
            Box {
                IconButton(
                    onClick = { onMenuExpandedChange(true) },
                    enabled = menuEnabled,
                    modifier = Modifier.size(BeaconSize.minimumTouch.dp),
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "更多操作")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { onMenuExpandedChange(false) },
                ) {
                    DropdownMenuItem(
                        text = { Text("改名") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Edit, contentDescription = null)
                        },
                        onClick = onRename,
                    )
                    DropdownMenuItem(
                        text = {
                            Text("删除物品", color = MaterialTheme.colorScheme.error)
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = onDelete,
                    )
                }
            }
        },
    )
}

@Composable
private fun PhotoPanel(
    item: Item,
    modifier: Modifier = Modifier,
) {
    var photoAspectRatio by remember(item.photoFileName) {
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
                .heightIn(min = 260.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                BeaconPhoto(
                    item = item,
                    contentDescription = "${item.name}的当前照片",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    onImageSize = { width, height ->
                        photoAspectRatio = width / height
                    },
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(BeaconSpacing.md.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = BeaconSpacing.sm.dp,
                            vertical = BeaconSpacing.xs.dp,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
                    ) {
                        Icon(
                            imageVector = item.category.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = item.category.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailInformation(
    item: Item,
    busy: Boolean,
    onUpdatePhoto: () -> Unit,
    onOpenMap: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = rememberCurrentTimeMillis()
    val location = LocationPresentation.forItem(item)
    val exactTime = remember(item.capturedAtEpochMillis) {
        DateTimeFormatter
            .ofPattern("yyyy 年 M 月 d 日  HH:mm:ss", Locale.SIMPLIFIED_CHINESE)
            .format(
                Instant.ofEpochMilli(item.capturedAtEpochMillis)
                    .atZone(ZoneId.systemDefault()),
            )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(BeaconSpacing.md.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = location.primary,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Button(
            onClick = onUpdatePhoto,
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .height(BeaconSize.minimumTouch.dp),
        ) {
            Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
            Text(
                text = "更新照片",
                modifier = Modifier.padding(start = BeaconSpacing.xs.dp),
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
            verticalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
        ) {
            FilledTonalButton(
                onClick = onOpenMap,
                enabled = item.hasCoordinates && !busy,
                modifier = Modifier.height(BeaconSize.minimumTouch.dp),
            ) {
                Icon(Icons.Rounded.Map, contentDescription = null)
                Text("在地图中打开", modifier = Modifier.padding(start = BeaconSpacing.xs.dp))
            }
            OutlinedButton(
                onClick = onShare,
                enabled = item.hasPhoto && !busy,
                modifier = Modifier.height(BeaconSize.minimumTouch.dp),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Text("分享", modifier = Modifier.padding(start = BeaconSpacing.xs.dp))
            }
            OutlinedButton(
                onClick = onRename,
                enabled = !busy,
                modifier = Modifier.height(BeaconSize.minimumTouch.dp),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null)
                Text("改名", modifier = Modifier.padding(start = BeaconSpacing.xs.dp))
            }
        }

        InformationSection(title = "拍摄时间") {
            Text(
                text = exactTime,
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(
                modifier = Modifier.padding(top = BeaconSpacing.xs.dp),
                horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
            ) {
                SuggestionChip(
                    onClick = {},
                    label = {
                        Text(RelativeTimeFormatter.relative(item.capturedAtEpochMillis, now))
                    },
                )
                SuggestionChip(
                    onClick = {},
                    label = {
                        Text(RelativeTimeFormatter.absolute(item.capturedAtEpochMillis, now))
                    },
                )
            }
        }

        InformationSection(title = "地点") {
            DetailValue(label = "地点备注", value = item.placeNote)
            DetailValue(label = "系统地址", value = item.address)
            if (!item.hasCoordinates) {
                DetailValue(label = "坐标", value = "未记录地点")
            } else {
                Text(
                    text = location.coordinates.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = BeaconSpacing.xs.dp),
                )
                Text(
                    text = buildString {
                        append(
                            LocationPresentation.accuracyLabel(item.accuracyMeters)
                                ?: "未记录定位精度",
                        )
                        if (item.usedCoarseLocation) append(" · 仅大致位置")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = BeaconSpacing.xxs.dp),
                )
            }
        }
    }
}

@Composable
private fun InformationSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(BeaconSpacing.md.dp),
            verticalArrangement = Arrangement.spacedBy(BeaconSpacing.xxs.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = BeaconSpacing.xs.dp),
            )
            content()
        }
    }
}

@Composable
private fun DetailValue(
    label: String,
    value: String?,
) {
    Text(
        text = "$label：${value?.takeIf { it.isNotBlank() } ?: "未记录"}",
        style = MaterialTheme.typography.bodyMedium,
        color = if (value.isNullOrBlank()) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    )
}

@Composable
private fun RenameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val error = when {
        name.isBlank() -> "名称不能为空"
        name.length > 40 -> "名称不能超过 40 个字符"
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改名称") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 40) name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("物品名称") },
                singleLine = true,
                isError = error != null && name.isNotEmpty(),
                supportingText = if (name.isNotEmpty() && error != null) {
                    { Text(error) }
                } else {
                    { Text("${name.length}/40") }
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = error == null,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
