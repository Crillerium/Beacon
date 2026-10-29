package com.example.beacon.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.beacon.R
import com.example.beacon.domain.LocationPresentation
import com.example.beacon.domain.RelativeTimeFormatter
import com.example.beacon.domain.model.Category
import com.example.beacon.domain.model.Item
import com.example.beacon.ui.components.BeaconPhoto
import com.example.beacon.ui.components.rememberCurrentTimeMillis
import com.example.beacon.ui.theme.BeaconSize
import com.example.beacon.ui.theme.BeaconSpacing

@Composable
fun HomeScreen(
    items: List<Item>,
    onAddItem: (String, Category) -> String?,
    onOpenItem: (String) -> Unit,
    onUpdateItem: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var selectedItemId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSheet = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("添加物品") },
            )
        },
    ) { scaffoldPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding),
        ) {
            val expanded = maxWidth >= BeaconSize.expandedBreakpoint.dp
            val twoColumns = maxWidth >= BeaconSize.compactBreakpoint.dp
            Column(modifier = Modifier.fillMaxSize()) {
                BrandHeader(onOpenSettings = onOpenSettings)
                if (items.isEmpty()) {
                    EmptyState(
                        onAddItem = { showAddSheet = true },
                        modifier = Modifier.weight(1f),
                    )
                } else if (expanded) {
                    ExpandedContent(
                        items = items,
                        selectedItemId = selectedItemId,
                        onSelectItem = { selectedItemId = it },
                        onOpenItem = onOpenItem,
                        onUpdateItem = onUpdateItem,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (twoColumns) 2 else 1),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = BeaconSpacing.page.dp,
                            end = BeaconSpacing.page.dp,
                            top = BeaconSpacing.sm.dp,
                            bottom = BeaconSpacing.fabClearance.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.sm.dp),
                        verticalArrangement = Arrangement.spacedBy(BeaconSpacing.sm.dp),
                    ) {
                        items(items, key = { it.id }) { item ->
                            ItemCard(
                                item = item,
                                onOpen = { onOpenItem(item.id) },
                                onUpdate = { onUpdateItem(item.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddItemSheet(
            onDismiss = { showAddSheet = false },
            onConfirm = { name, category ->
                val error = onAddItem(name, category)
                if (error == null) showAddSheet = false
                error
            },
        )
    }
}

@Composable
private fun BrandHeader(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = BeaconSpacing.page.dp,
                end = BeaconSpacing.sm.dp,
                top = BeaconSpacing.md.dp,
                bottom = BeaconSpacing.sm.dp,
            ),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "信标",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = BeaconSpacing.xxs.dp),
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.size(BeaconSize.iconButton.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "设置",
            )
        }
    }
}

@Composable
private fun EmptyState(
    onAddItem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = BeaconSpacing.page.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(112.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(52.dp),
                )
            }
        }
        Text(
            text = "还没有信标",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = BeaconSpacing.lg.dp),
        )
        Text(
            text = "拍下自行车、耳机或行李最后一次出现的位置。\n以后只保留最新一张。",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = BeaconSpacing.sm.dp),
        )
        FilledTonalButton(
            onClick = onAddItem,
            modifier = Modifier
                .padding(top = BeaconSpacing.lg.dp)
                .height(BeaconSize.minimumTouch.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(BeaconSpacing.xs.dp))
            Text("添加第一件物品")
        }
    }
}

@Composable
private fun ExpandedContent(
    items: List<Item>,
    selectedItemId: String?,
    onSelectItem: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onUpdateItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = items.firstOrNull { it.id == selectedItemId } ?: items.first()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = BeaconSpacing.page.dp, end = BeaconSpacing.page.dp),
        horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.md.dp),
    ) {
        LazyColumn(
            modifier = Modifier
                .width(BeaconSize.listPaneWidth.dp)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = BeaconSpacing.fabClearance.dp),
            verticalArrangement = Arrangement.spacedBy(BeaconSpacing.sm.dp),
        ) {
            items(items, key = { it.id }) { item ->
                ItemCard(
                    item = item,
                    compact = true,
                    onOpen = { onSelectItem(item.id) },
                    onSelect = { onSelectItem(item.id) },
                    onUpdate = { onUpdateItem(item.id) },
                )
            }
        }
        ExpandedPreview(
            item = selected,
            onOpen = { onOpenItem(selected.id) },
            onUpdate = { onUpdateItem(selected.id) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun ExpandedPreview(
    item: Item,
    onOpen: () -> Unit,
    onUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = rememberCurrentTimeMillis()
    val location = LocationPresentation.forItem(item)
    Column(
        modifier = modifier
            .padding(bottom = BeaconSpacing.fabClearance.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable(onClick = onOpen)
            .padding(BeaconSpacing.sm.dp),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            BeaconPhoto(
                item = item,
                contentDescription = "${item.name}的当前照片",
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = BeaconSpacing.md.dp),
        )
        Text(
            text = "${RelativeTimeFormatter.relative(item.capturedAtEpochMillis, now)} · " +
                RelativeTimeFormatter.absolute(item.capturedAtEpochMillis, now),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = BeaconSpacing.xxs.dp),
        )
        Text(
            text = location.primary,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = BeaconSpacing.xs.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = BeaconSpacing.md.dp),
            horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.sm.dp),
        ) {
            FilledTonalButton(
                onClick = onUpdate,
                modifier = Modifier.height(BeaconSize.minimumTouch.dp),
            ) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                Spacer(Modifier.width(BeaconSpacing.xs.dp))
                Text("更新照片")
            }
            FilledTonalButton(
                onClick = onOpen,
                modifier = Modifier.height(BeaconSize.minimumTouch.dp),
            ) {
                Text("查看详情")
                Spacer(Modifier.width(BeaconSpacing.xxs.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
            }
        }
    }
}

@Composable
private fun ItemCard(
    item: Item,
    onOpen: () -> Unit,
    onUpdate: () -> Unit,
    compact: Boolean = false,
    onSelect: (() -> Unit)? = null,
) {
    val now = rememberCurrentTimeMillis()
    val location = LocationPresentation.forItem(item)
    val stale = RelativeTimeFormatter.staleLabel(item.capturedAtEpochMillis, now)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (onSelect != null) onSelect.invoke() else onOpen()
            }
            .semantics { contentDescription = "${item.name}，${location.primary}" },
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Box {
            BeaconPhoto(
                item = item,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 132.dp else BeaconSize.cardPhotoMinHeight.dp),
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .padding(BeaconSpacing.sm.dp)
                    .size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = item.category.icon,
                        contentDescription = item.category.displayName,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(BeaconSpacing.md.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = BeaconSpacing.xs.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${RelativeTimeFormatter.relative(item.capturedAtEpochMillis, now)} · " +
                        RelativeTimeFormatter.absolute(item.capturedAtEpochMillis, now),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = BeaconSpacing.xxs.dp),
                )
            }
            Row(
                modifier = Modifier.padding(top = BeaconSpacing.xs.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Place,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = location.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = BeaconSpacing.xxs.dp),
                )
            }
            if (stale != null) {
                Text(
                    text = stale,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = BeaconSpacing.xs.dp),
                )
            }
            FilledTonalButton(
                onClick = {
                    onSelect?.invoke()
                    onUpdate()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = BeaconSpacing.sm.dp)
                    .height(BeaconSize.minimumTouch.dp),
            ) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                Spacer(Modifier.width(BeaconSpacing.xs.dp))
                Text("更新照片")
            }
        }
    }
}
