package com.example.beacon.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.beacon.data.StartupState
import com.example.beacon.domain.MapLocationUri
import com.example.beacon.location.AndroidLocationProvider
import com.example.beacon.photo.PhotoFileStore
import com.example.beacon.ui.screens.camera.CameraScreen
import com.example.beacon.ui.screens.capture.CaptureConfirmScreen
import com.example.beacon.ui.screens.detail.ItemDetailScreen
import com.example.beacon.ui.screens.home.HomeScreen
import com.example.beacon.ui.screens.settings.SettingsScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val CAMERA = "camera"
    const val CONFIRM = "confirm"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{itemId}"
    const val ITEM_ID = "itemId"

    fun detail(itemId: String) = "detail/$itemId"
}

private const val UNDO_MESSAGE = "照片已更新，旧照片将在 5 秒后删除"

@Composable
fun BeaconApp(
    viewModel: BeaconViewModel,
    locationProvider: AndroidLocationProvider,
    photoFileStore: PhotoFileStore,
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val items by viewModel.items.collectAsStateWithLifecycle()
    val showCoordinates by viewModel.showCoordinates.collectAsStateWithLifecycle()
    val startupState by viewModel.startupState.collectAsStateWithLifecycle()

    fun navigateAfterSave(itemId: String, returnToDetail: Boolean) {
        val destination = if (returnToDetail) Routes.detail(itemId) else Routes.HOME
        navController.navigate(destination) {
            popUpTo(Routes.HOME) { inclusive = false }
            launchSingleTop = true
        }
    }

    fun beginUpdate(itemId: String, returnToDetail: Boolean) {
        scope.launch {
            if (!viewModel.startUpdate(itemId, returnToDetail)) {
                viewModel.showMessage("物品已不存在")
            } else if (navController.currentDestination?.route != Routes.CAMERA) {
                navController.navigate(Routes.CAMERA) { launchSingleTop = true }
            }
        }
    }

    LaunchedEffect(viewModel) {
        var activeGeneration = 0L
        var undoSnackbarJob: Job? = null
        var undoTimerJob: Job? = null
        viewModel.saveCompleted.collect { event ->
            activeGeneration += 1L
            val generation = activeGeneration
            undoSnackbarJob?.cancel()
            undoTimerJob?.cancel()
            snackbarHostState.currentSnackbarData?.dismiss()
            navigateAfterSave(event.itemId, event.returnToDetail)
            val expiresAt = event.undoExpiresAtEpochMillis
            if (event.canUndo && expiresAt != null) {
                undoTimerJob = launch {
                    delay((expiresAt - System.currentTimeMillis()).coerceAtLeast(0L))
                    if (generation == activeGeneration) {
                        snackbarHostState.currentSnackbarData
                            ?.takeIf { it.visuals.message == UNDO_MESSAGE }
                            ?.dismiss()
                    }
                }
                undoSnackbarJob = launch {
                    val result = snackbarHostState.showSnackbar(
                        message = UNDO_MESSAGE,
                        actionLabel = "撤销",
                        withDismissAction = false,
                        duration = SnackbarDuration.Indefinite,
                    )
                    if (
                        result == SnackbarResult.ActionPerformed &&
                        generation == activeGeneration
                    ) {
                        undoTimerJob.cancel()
                        viewModel.undoLastUpdate()
                    }
                }
            } else {
                undoSnackbarJob = launch {
                    snackbarHostState.showSnackbar(
                        message = "物品已保存",
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(
                message = message.text,
                duration = SnackbarDuration.Short,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (startupState is StartupState.Ready) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize(),
            ) {
            composable(Routes.HOME) {
                HomeScreen(
                    items = items,
                    onAddItem = { name, category ->
                        val error = viewModel.startNewItem(name, category)
                        if (error == null && navController.currentDestination?.route != Routes.CAMERA) {
                            navController.navigate(Routes.CAMERA)
                        }
                        error
                    },
                    onOpenItem = { itemId ->
                        navController.navigate(Routes.detail(itemId))
                    },
                    onUpdateItem = { itemId ->
                        beginUpdate(itemId, returnToDetail = false)
                    },
                    onOpenSettings = {
                        navController.navigate(Routes.SETTINGS)
                    },
                )
            }

            composable(Routes.CAMERA) {
                CameraScreen(
                    viewModel = viewModel,
                    locationProvider = locationProvider,
                    photoFileStore = photoFileStore,
                    onClose = {
                        navController.popBackStack()
                    },
                    onPhotoPrepared = {
                        if (navController.currentDestination?.route == Routes.CAMERA) {
                            navController.navigate(Routes.CONFIRM) {
                                launchSingleTop = true
                            }
                        }
                    },
                )
            }

            composable(Routes.CONFIRM) {
                val pending by viewModel.pendingCapture.collectAsStateWithLifecycle()
                CaptureConfirmScreen(
                    pending = pending,
                    onDiscard = {
                        viewModel.discardCaptureAndClose()
                        navController.popBackStack(Routes.CAMERA, inclusive = true)
                    },
                    onRetake = {
                        viewModel.retake()
                        navController.popBackStack(Routes.CAMERA, inclusive = false)
                    },
                    onPlaceNoteChange = viewModel::updatePendingPlaceNote,
                    onSave = viewModel::savePendingCapture,
                    onRetryRender = viewModel::retryRender,
                )
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument(Routes.ITEM_ID) { type = NavType.StringType }),
            ) { backStackEntry ->
                val itemId = backStackEntry.arguments?.getString(Routes.ITEM_ID).orEmpty()
                val item by remember(itemId) { viewModel.observeItem(itemId) }
                    .collectAsStateWithLifecycle(initialValue = null)
                ItemDetailScreen(
                    item = item,
                    onBack = { navController.popBackStack() },
                    onUpdatePhoto = { beginUpdate(itemId, returnToDetail = true) },
                    onOpenMap = { current ->
                        launchMap(context, current.latitude, current.longitude).onFailure {
                            viewModel.showMessage("未找到可用的地图应用")
                        }
                    },
                    onShare = { id -> viewModel.createShareCopy(id) },
                    onLaunchShare = { uri, name ->
                        launchShare(context, uri, name).onFailure {
                            viewModel.showMessage("未找到可用的分享应用")
                        }
                    },
                    onRename = { id, name -> viewModel.renameItem(id, name) },
                    onDelete = { id -> viewModel.deleteItem(id) },
                    onDeleted = {
                        navController.popBackStack(Routes.HOME, inclusive = false)
                        viewModel.showMessage("物品已删除")
                    },
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    showCoordinates = showCoordinates,
                    onShowCoordinatesChange = viewModel::setShowCoordinates,
                    onBack = { navController.popBackStack() },
                )
            }
            }
        } else {
            StartupGate(
                state = startupState,
                onRetry = viewModel::retryStartupCleanup,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 96.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                actionColor = MaterialTheme.colorScheme.inversePrimary,
            )
        }
    }
}

@Composable
private fun StartupGate(
    state: StartupState,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (state is StartupState.Failed) {
            Text(
                text = "无法检查本地照片",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .padding(top = 24.dp)
                    .height(48.dp),
            ) {
                Text("重试清理")
            }
        } else {
            CircularProgressIndicator()
            Text(
                text = "正在检查本地照片",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

private fun launchMap(
    context: Context,
    latitude: Double?,
    longitude: Double?,
): Result<Unit> {
    if (latitude == null || longitude == null) {
        return Result.failure(IllegalStateException("缺少坐标"))
    }
    val intent = Intent(
        Intent.ACTION_VIEW,
        MapLocationUri.forCoordinates(latitude, longitude).toUri(),
    )
    return runCatching {
        context.startActivity(intent)
    }.recoverCatching { error ->
        if (error is ActivityNotFoundException) throw error
        throw error
    }
}

private fun launchShare(
    context: Context,
    uri: Uri,
    itemName: String,
): Result<Unit> {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(itemName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching {
        context.startActivity(
            Intent.createChooser(send, "分享“$itemName”的当前照片"),
        )
    }
}
