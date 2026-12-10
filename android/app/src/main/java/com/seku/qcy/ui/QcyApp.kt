package com.seku.qcy.ui

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seku.qcy.core.AppState
import com.seku.qcy.core.ConnectionStatus
import com.seku.qcy.core.DeviceState
import com.seku.qcy.core.EarbudsController
import com.seku.qcy.core.EqItem
import com.seku.qcy.core.FakeEarbudsController
import com.seku.qcy.core.GesturesItem
import com.seku.qcy.core.ModelInfo
import com.seku.qcy.core.PanelAction
import com.seku.qcy.ui.components.LaunchIntroOverlay
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.screens.BluetoothOffScreen
import com.seku.qcy.ui.screens.ConnectingScreen
import com.seku.qcy.ui.screens.DisconnectedScreen
import com.seku.qcy.ui.screens.DiscoveryScreen
import com.seku.qcy.ui.screens.EqTab
import com.seku.qcy.ui.screens.GesturesTab
import com.seku.qcy.ui.screens.HomeTab
import com.seku.qcy.ui.screens.PermissionsGateScreen
import com.seku.qcy.ui.screens.SettingsTab
import com.seku.qcy.ui.screens.requiredBlePermissions
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.LocalScreenActive
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.rememberQcyHaptics
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

private enum class ConnectedDestination(
    val label: String,
    val icon: ImageVector,
) {
    Home("Genel", QcyIcons.Home),
    Eq("Ekolayzır", QcyIcons.Equalizer),
    Gestures("Kontroller", QcyIcons.TouchGesture),
    Settings("Ayarlar", QcyIcons.Settings),
}

private enum class AppStage {
    Permissions,
    BluetoothOff,
    Discovery,
    Connecting,
    Connected,
    Disconnected,
    Failed,
}

@Composable
fun QcyApp(
    controller: EarbudsController,
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showLaunchIntro by rememberSaveable { mutableStateOf(true) }

    val permissions = remember { requiredBlePermissions() }
    var hasPermissions by remember { mutableStateOf(checkPermissions(context, permissions)) }
    var deniedOnce by rememberSaveable { mutableStateOf(false) }
    var isBluetoothOn by remember { mutableStateOf(checkBluetoothEnabledOrAbsent(context)) }
    var userStoppedScan by rememberSaveable { mutableStateOf(false) }

    // Bağlanıyor ve bağlantı koptu ekranları için son seçilen/bağlı cihaz özeti
    var lastDeviceId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastDeviceName by rememberSaveable { mutableStateOf<String?>(null) }
    var lastDeviceModel by remember { mutableStateOf<ModelInfo?>(null) }

    val device = state.device
    LaunchedEffect(device?.id, device?.name, device?.model) {
        if (device != null) {
            lastDeviceId = device.id
            lastDeviceName = device.name
            lastDeviceModel = device.model
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = permissions.all { perm ->
            result[perm] == true ||
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
        hasPermissions = granted
        if (!granted) {
            deniedOnce = true
        }
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        isBluetoothOn = checkBluetoothEnabledOrAbsent(context)
    }

    // Ayarlardan dönünce izin/BT durumunu ve bağlıysa kulaklık durumunu yenile
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermissions = checkPermissions(context, permissions)
                isBluetoothOn = checkBluetoothEnabledOrAbsent(context)
                if (controller.state.value.status == ConnectionStatus.Connected) {
                    controller.refresh()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Bluetooth aç/kapa değişikliklerini canlı dinle
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                    val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    isBluetoothOn = btState == BluetoothAdapter.STATE_ON
                }
            }
        }
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // İzinler ve Bluetooth hazırsa ilk açılışta taramayı otomatik başlat
    LaunchedEffect(hasPermissions, isBluetoothOn, state.status, userStoppedScan) {
        if (hasPermissions && isBluetoothOn && state.status == ConnectionStatus.Idle && !userStoppedScan) {
            controller.startScan()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        val msg = state.error
        if (!msg.isNullOrBlank()) {
            try {
                snackbarHostState.showSnackbar(
                    message = msg,
                    withDismissAction = true,
                    duration = SnackbarDuration.Short,
                )
            } finally {
                controller.clearError()
            }
        }
    }

    val stage = when {
        !hasPermissions -> AppStage.Permissions
        !isBluetoothOn -> AppStage.BluetoothOff
        state.status == ConnectionStatus.Connected && state.device != null -> AppStage.Connected
        state.status == ConnectionStatus.Connecting -> AppStage.Connecting
        state.status == ConnectionStatus.Disconnected -> AppStage.Disconnected
        state.status == ConnectionStatus.Failed -> AppStage.Failed
        else -> AppStage.Discovery
    }

    Box(modifier = modifier.fillMaxSize()) {
        QcyAppContent(
            stage = stage,
            state = state,
            deniedOnce = deniedOnce,
            lastDeviceId = lastDeviceId,
            lastDeviceName = lastDeviceName,
            lastDeviceModel = lastDeviceModel,
            snackbarHostState = snackbarHostState,
            onRequestPermissions = { permissionLauncher.launch(permissions) },
            onOpenAppSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                runCatching { context.startActivity(intent) }
            },
            onEnableBluetooth = {
                val btIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                try {
                    enableBluetoothLauncher.launch(btIntent)
                } catch (_: SecurityException) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                }
            },
            onOpenBluetoothSettings = {
                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            },
            onStartScan = {
                userStoppedScan = false
                controller.startScan()
            },
            onStopScan = {
                userStoppedScan = true
                controller.stopScan()
            },
            onSelectDevice = { found ->
                lastDeviceId = found.id
                lastDeviceName = found.name
                lastDeviceModel = found.model
                controller.connect(found.id)
            },
            onReconnect = {
                val id = lastDeviceId ?: state.lastDevice?.id
                if (id != null) {
                    controller.connect(id)
                } else {
                    userStoppedScan = false
                    controller.startScan()
                }
            },
            onDisconnect = {
                controller.disconnect()
            },
            onRefresh = {
                controller.refresh()
            },
            onAction = { action ->
                controller.perform(action)
            },
        )

        if (showLaunchIntro) {
            LaunchIntroOverlay(
                onFinished = { showLaunchIntro = false },
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun QcyAppContent(
    stage: AppStage,
    state: AppState,
    deniedOnce: Boolean,
    lastDeviceId: String?,
    lastDeviceName: String?,
    lastDeviceModel: ModelInfo?,
    snackbarHostState: SnackbarHostState,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onSelectDevice: (com.seku.qcy.core.FoundDevice) -> Unit,
    onReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (PanelAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val resolvedLastName = lastDeviceName ?: state.lastDevice?.name
    val resolvedLastModel = lastDeviceModel ?: state.lastDevice?.model
    val resolvedCanReconnect = (lastDeviceId ?: state.lastDevice?.id) != null

    // stageTransition.currentState'i kompozisyonda okumadan Connecting -> Connected bilgisini kilitle
    var previousStage by remember { mutableStateOf(stage) }
    var latchedFromConnecting by remember { mutableStateOf(false) }
    if (stage != previousStage) {
        latchedFromConnecting = (previousStage == AppStage.Connecting && stage == AppStage.Connected)
    }
    SideEffect {
        previousStage = stage
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { outerPadding ->
        SharedTransitionLayout(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding),
        ) {
            val stageTransition = updateTransition(targetState = stage, label = "appStage")
            stageTransition.AnimatedContent(
                transitionSpec = {
                    val spec = if (!animationsEnabled) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else when {
                        initialState == AppStage.Connecting && targetState == AppStage.Connected -> {
                            (fadeIn(QcyMotion.floatGentle) +
                                slideInVertically(QcyMotion.intOffsetGentle) { it / 16 })
                                .togetherWith(
                                    fadeOut(tween(durationMillis = 220)) +
                                        scaleOut(QcyMotion.floatGentle, targetScale = 1.04f),
                                )
                        }
                        initialState == AppStage.Discovery && targetState == AppStage.Connecting -> {
                            (fadeIn(QcyMotion.floatGentle) +
                                scaleIn(QcyMotion.floatGentle, initialScale = 0.94f))
                                .togetherWith(
                                    fadeOut(QcyMotion.floatSnappy) +
                                        scaleOut(QcyMotion.floatSnappy, targetScale = 1.03f),
                                )
                        }
                        else -> {
                            (fadeIn(QcyMotion.floatGentle) +
                                scaleIn(QcyMotion.floatGentle, initialScale = 0.98f))
                                .togetherWith(fadeOut(QcyMotion.floatSnappy))
                        }
                    }
                    spec.using(SizeTransform(clip = false))
                },
            ) { currentStage ->
                // Çıkış yapan aşamalarda tüm sonsuz animasyonlar anında duraklatılır
                CompositionLocalProvider(LocalScreenActive provides (currentStage == stage)) {
                    when (currentStage) {
                        AppStage.Permissions -> PermissionsGateScreen(
                            deniedOnce = deniedOnce,
                            onRequestPermissions = onRequestPermissions,
                            onOpenSettings = onOpenAppSettings,
                        )

                        AppStage.BluetoothOff -> BluetoothOffScreen(
                            onEnableBluetooth = onEnableBluetooth,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                        )

                        AppStage.Discovery -> DiscoveryScreen(
                            status = state.status,
                            found = state.found,
                            onStartScan = onStartScan,
                            onStopScan = onStopScan,
                            onSelectDevice = onSelectDevice,
                        )

                        AppStage.Connecting -> ConnectingScreen(
                            targetName = resolvedLastName,
                            targetModel = resolvedLastModel,
                            onCancel = onDisconnect,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this@AnimatedContent,
                        )

                        AppStage.Disconnected -> DisconnectedScreen(
                            isFailed = false,
                            lastDeviceName = resolvedLastName,
                            lastDeviceModel = resolvedLastModel,
                            canReconnect = resolvedCanReconnect,
                            onReconnect = onReconnect,
                            onStartScan = onStartScan,
                        )

                        AppStage.Failed -> DisconnectedScreen(
                            isFailed = true,
                            lastDeviceName = resolvedLastName,
                            lastDeviceModel = resolvedLastModel,
                            canReconnect = resolvedCanReconnect,
                            onReconnect = onReconnect,
                            onStartScan = onStartScan,
                        )

                        AppStage.Connected -> {
                            val connectedDevice = state.device
                            if (connectedDevice != null) {
                                ConnectedShell(
                                    device = connectedDevice,
                                    busy = state.busy,
                                    enteredFromConnecting = latchedFromConnecting,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    stageAnimatedVisibilityScope = this@AnimatedContent,
                                    onRefresh = onRefresh,
                                    onDisconnect = onDisconnect,
                                    onAction = onAction,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun ConnectedShell(
    device: DeviceState,
    busy: Boolean,
    enteredFromConnecting: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    stageAnimatedVisibilityScope: AnimatedVisibilityScope? = null,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    onAction: (PanelAction) -> Unit,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val haptics = rememberQcyHaptics()
    var heroFlyInConsumed by remember(device.id) { mutableStateOf(false) }

    val eqItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<EqItem>() }
    }
    val gesturesItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<GesturesItem>() }
    }

    val destinations by remember(eqItems.size, gesturesItems.size) {
        derivedStateOf {
            buildList {
                add(ConnectedDestination.Home)
                if (eqItems.isNotEmpty()) add(ConnectedDestination.Eq)
                if (gesturesItems.isNotEmpty()) add(ConnectedDestination.Gestures)
                add(ConnectedDestination.Settings)
            }
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(ConnectedDestination.Home) }
    LaunchedEffect(destinations) {
        if (currentTab !in destinations) {
            currentTab = ConnectedDestination.Home
        }
    }

    // Android 14+ Predictive Back desteği: ikincil sekmelerde kaydırma ilerledikçe
    // içerik GPU graphicsLayer üzerinde canlı ölçeklenir ve kayar (0 recomposition / 0 relayout).
    val backProgress = remember { Animatable(0f) }
    val backSwipeEdge = remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val backClipShape = remember { RoundedCornerShape(24.dp) }

    PredictiveBackHandler(enabled = currentTab != ConnectedDestination.Home) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                backSwipeEdge.intValue = backEvent.swipeEdge
                if (animationsEnabled) {
                    backProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
                }
            }
            haptics.click()
            currentTab = ConnectedDestination.Home
            backProgress.snapTo(0f)
        } catch (_: CancellationException) {
            if (animationsEnabled) {
                backProgress.animateTo(0f, QcyMotion.floatSnappy)
            } else {
                backProgress.snapTo(0f)
            }
        }
    }

    val isExpandedWidth = LocalConfiguration.current.screenWidthDp >= 600
    val parentScreenActive = LocalScreenActive.current

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (isExpandedWidth) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Spacer(Modifier.height(12.dp))
                destinations.forEach { dest ->
                    NavigationRailItem(
                        selected = currentTab == dest,
                        onClick = {
                            if (currentTab != dest) {
                                haptics.tick()
                                currentTab = dest
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        label = { Text(dest.label, style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        }

        Scaffold(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = when (currentTab) {
                                    ConnectedDestination.Home -> "QCUi"
                                    ConnectedDestination.Eq -> "Ekolayzır"
                                    ConnectedDestination.Gestures -> "Dokunmatik kontroller"
                                    ConnectedDestination.Settings -> "Ayarlar"
                                },
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onRefresh()
                                },
                                enabled = !busy,
                            ) {
                                Icon(
                                    imageVector = QcyIcons.Refresh,
                                    contentDescription = "Durumu yenile",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            if (currentTab == ConnectedDestination.Home) {
                                IconButton(
                                    onClick = {
                                        haptics.click()
                                        onDisconnect()
                                    },
                                ) {
                                    Icon(
                                        imageVector = QcyIcons.Disconnect,
                                        contentDescription = "Bağlantıyı kes",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                    // Engellemeyen ince komut/yenileme göstergesi
                    Box(modifier = Modifier.fillMaxWidth().height(2.5.dp)) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = busy,
                            enter = fadeIn(QcyMotion.floatSnappy),
                            exit = fadeOut(QcyMotion.floatSnappy),
                        ) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainer,
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (!isExpandedWidth) {
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            destinations.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentTab == dest,
                                    onClick = {
                                        if (currentTab != dest) {
                                            haptics.tick()
                                            currentTab = dest
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.label,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            // Sekmeler arası ortak eksenli (shared-axis) yatay geçiş + Predictive Back GPU dönüşümü
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    if (!animationsEnabled) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (fadeIn(tween(durationMillis = 210)) +
                            slideInHorizontally(QcyMotion.intOffsetGentle) { fullW ->
                                (fullW * 0.08f * dir).roundToInt()
                            })
                            .togetherWith(
                                fadeOut(tween(durationMillis = 150)) +
                                    slideOutHorizontally(QcyMotion.intOffsetGentle) { fullW ->
                                        (-fullW * 0.06f * dir).roundToInt()
                                    },
                            )
                            .using(SizeTransform(clip = false))
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .graphicsLayer {
                        val p = backProgress.value
                        if (p > 0.002f) {
                            val s = 1f - p * 0.08f
                            scaleX = s
                            scaleY = s
                            val dir = if (backSwipeEdge.intValue == BackEventCompat.EDGE_RIGHT) -1f else 1f
                            translationX = dir * p * 26.dp.toPx()
                            alpha = 1f - p * 0.14f
                            shape = backClipShape
                            clip = true
                        }
                    },
                label = "connectedTabTransition",
            ) { tab ->
                // Yalnızca seçili sekme aktif sayılır; diğer sekmelerde sensörler ve sonsuz animasyonlar durur
                val isTabActive = parentScreenActive && (tab == currentTab)
                CompositionLocalProvider(LocalScreenActive provides isTabActive) {
                    when (tab) {
                        ConnectedDestination.Home -> HomeTab(
                            device = device,
                            busy = busy,
                            onRefresh = onRefresh,
                            onAction = onAction,
                            onOpenEq = {
                                if (ConnectedDestination.Eq in destinations) {
                                    currentTab = ConnectedDestination.Eq
                                }
                            },
                            onOpenGestures = {
                                if (ConnectedDestination.Gestures in destinations) {
                                    currentTab = ConnectedDestination.Gestures
                                }
                            },
                            onOpenSettings = {
                                currentTab = ConnectedDestination.Settings
                            },
                            playHeroFlyIn = !heroFlyInConsumed,
                            cameFromConnecting = enteredFromConnecting,
                            onHeroFlyInStarted = { heroFlyInConsumed = true },
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = stageAnimatedVisibilityScope,
                        )

                        ConnectedDestination.Eq -> EqTab(
                            eqItems = eqItems,
                            onAction = onAction,
                        )

                        ConnectedDestination.Gestures -> GesturesTab(
                            gesturesItems = gesturesItems,
                            onAction = onAction,
                        )

                        ConnectedDestination.Settings -> SettingsTab(
                            device = device,
                            onAction = onAction,
                            onDisconnect = onDisconnect,
                        )
                    }
                }
            }
        }
    }
}

private fun checkPermissions(context: Context, permissions: Array<String>): Boolean =
    permissions.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

private fun checkBluetoothEnabledOrAbsent(context: Context): Boolean {
    val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val adapter = manager?.adapter ?: return true
    return adapter.isEnabled
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun ConnectedShellPreview() {
    QcyTheme {
        ConnectedShell(
            device = FakeEarbudsController.demoDevice(),
            busy = false,
            onRefresh = {},
            onDisconnect = {},
            onAction = {},
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun ConnectedShellDarkBusyPreview() {
    QcyTheme(darkTheme = true) {
        ConnectedShell(
            device = FakeEarbudsController.demoDevice(),
            busy = true,
            onRefresh = {},
            onDisconnect = {},
            onAction = {},
        )
    }
}
