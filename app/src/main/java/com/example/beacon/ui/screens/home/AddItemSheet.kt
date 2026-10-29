package com.example.beacon.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.example.beacon.domain.model.Category
import com.example.beacon.ui.theme.BeaconSize
import com.example.beacon.ui.theme.BeaconSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddItemSheet(
    onDismiss: () -> Unit,
    onConfirm: (name: String, category: Category) -> String?,
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Category.BICYCLE) }
    var error by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(
                    start = BeaconSpacing.page.dp,
                    end = BeaconSpacing.page.dp,
                    bottom = BeaconSpacing.lg.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(BeaconSpacing.md.dp),
        ) {
            Text("添加物品", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "先记录物品，再拍下它最后出现的位置。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = name,
                onValueChange = {
                    if (it.length <= 40) name = it
                    error = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("名称") },
                placeholder = { Text("例如：通勤自行车") },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            Text("类型", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
                verticalArrangement = Arrangement.spacedBy(BeaconSpacing.xs.dp),
            ) {
                Category.entries.forEach { candidate ->
                    FilterChip(
                        selected = category == candidate,
                        onClick = { category = candidate },
                        label = { Text(candidate.displayName) },
                        leadingIcon = {
                            Icon(
                                imageVector = candidate.icon,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = if (category == candidate) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "已选择",
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
            Spacer(Modifier.height(BeaconSpacing.xxs.dp))
            Button(
                onClick = {
                    error = onConfirm(name, category)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BeaconSize.minimumTouch.dp),
            ) {
                Text("去拍第一张照片")
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BeaconSize.minimumTouch.dp),
            ) {
                Text("取消")
            }
        }
    }
}
