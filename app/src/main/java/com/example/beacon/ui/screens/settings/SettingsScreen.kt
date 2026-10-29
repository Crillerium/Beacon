package com.example.beacon.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.beacon.BuildConfig
import com.example.beacon.R
import com.example.beacon.ui.theme.BeaconSize
import com.example.beacon.ui.theme.BeaconSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    showCoordinates: Boolean,
    onShowCoordinatesChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(BeaconSize.minimumTouch.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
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
                .verticalScroll(rememberScrollState())
                .padding(BeaconSpacing.page.dp),
            verticalArrangement = Arrangement.spacedBy(BeaconSpacing.md.dp),
        ) {
            Text(
                text = "本地照片",
                style = MaterialTheme.typography.headlineSmall,
            )
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            role = Role.Switch,
                            onClick = { onShowCoordinatesChange(!showCoordinates) },
                        )
                        .semantics { role = Role.Switch }
                        .padding(BeaconSpacing.md.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.md.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "照片水印显示坐标",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "关闭后仍会保存定位，仅从新照片的水印中隐藏坐标。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = BeaconSpacing.xxs.dp),
                        )
                    }
                    Switch(
                        checked = showCoordinates,
                        onCheckedChange = onShowCoordinatesChange,
                    )
                }
            }

            Text(
                text = "隐私与数据",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = BeaconSpacing.xs.dp),
            )
            SettingsCard {
                PrivacyRow(
                    icon = Icons.Rounded.Lock,
                    title = "照片和位置仅保存在本机",
                    body = "信标不上传照片、坐标或地址，不需要账号，也不会读取系统相册。",
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = BeaconSpacing.md.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                PrivacyRow(
                    icon = Icons.Rounded.CloudOff,
                    title = "不参与云备份",
                    body = "应用已关闭照片、数据库和设置的云备份与换机迁移。",
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = BeaconSpacing.md.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                PrivacyRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "卸载会删除全部记录",
                    body = "当前版本没有账号或云同步。卸载应用后，物品和照片无法恢复。",
                )
            }

            Text(
                text = "关于",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = BeaconSpacing.xs.dp),
            )
            SettingsCard {
                Column(
                    modifier = Modifier.padding(BeaconSpacing.md.dp),
                    verticalArrangement = Arrangement.spacedBy(BeaconSpacing.sm.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("信标", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "版本 ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "开源许可",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "AndroidX、Jetpack Compose、CameraX、Room、DataStore、Coil " +
                            "和 Kotlin 均按其 Apache 2.0 或项目附带许可证使用。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(content = content)
    }
}

@Composable
private fun PrivacyRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(BeaconSpacing.md.dp),
        horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.md.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = BeaconSpacing.xxs.dp),
            )
        }
    }
}
