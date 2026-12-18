package com.felixbrucker.gmapsroute

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.felixbrucker.gmapsroute.domain.model.OptimizedRoute
import com.felixbrucker.gmapsroute.ui.RouteNavEvent
import com.felixbrucker.gmapsroute.ui.RouteUiState
import com.felixbrucker.gmapsroute.ui.RouteViewModel
import com.felixbrucker.gmapsroute.ui.components.OptimizedRouteScreen
import com.felixbrucker.gmapsroute.ui.components.PlanningScreen
import com.felixbrucker.gmapsroute.ui.components.SavedRoutesScreen
import com.felixbrucker.gmapsroute.ui.components.SettingsScreen
import com.felixbrucker.gmapsroute.ui.navigation.RouteDestination
import com.felixbrucker.gmapsroute.ui.theme.GMapsRouteTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: RouteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            GMapsRouteTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    GMapsRouteAppScreen(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: intent.dataString ?: return
                viewModel.onSharedTextReceived(sharedText)
            }
            Intent.ACTION_VIEW -> {
                val url = intent.dataString ?: return
                viewModel.onSharedTextReceived(url)
            }
        }
    }
}

@Composable
private fun GMapsRouteAppScreen(
    state: RouteUiState,
    viewModel: RouteViewModel,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val backStack = rememberNavBackStack(RouteDestination.SavedRoutes)

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshLocation() }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.onStartRouteNavigation()
    }

    LaunchedEffect(Unit) {
        locationLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                is RouteNavEvent.Push -> {
                    if (backStack.lastOrNull() != event.destination) {
                        backStack.add(event.destination)
                    }
                }
                RouteNavEvent.Pop -> backStack.removeLastOrNull()
                RouteNavEvent.PopToRoot -> {
                    while (backStack.size > 1) {
                        backStack.removeLastOrNull()
                    }
                }
            }
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onDismissError()
    }

    val startWithNotificationCheck: (OptimizedRoute?) -> Unit = { route ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.onStartRouteNavigation(routeToStart = route)
        }
    }

    val handleBack: () -> Unit = {
        if (backStack.lastOrNull() == RouteDestination.Planning) {
            viewModel.onResetPlanningState()
        }
        backStack.removeLastOrNull()
    }

    GMapsNavDisplay(
        state = state,
        backStack = backStack,
        snackbarHostState = snackbarHostState,
        onOpenSavedRoute = { route ->
            viewModel.onOpenSavedRoute(route)
            backStack.add(RouteDestination.OptimizedRoute)
        },
        onDeleteSavedRoute = viewModel::onDeleteSavedRoute,
        onImportClicked = viewModel::onSharedTextReceived,
        onRetryLocation = viewModel::refreshLocation,
        onUseLastKnownLocation = viewModel::onUseLastKnownLocation,
        onTogglePlace = viewModel::onTogglePlace,
        onMovePlace = viewModel::onMovePlace,
        onToggleUseLiveLocationAsStartEnd = viewModel::onToggleUseLiveLocationAsStartEnd,
        onToggleReturnToStart = viewModel::onToggleReturnToStart,
        onTitleChanged = viewModel::onTitleChanged,
        onCalculateClicked = viewModel::onCalculateOptimalRoute,
        onSaveRouteClicked = viewModel::onSaveOptimizedRoute,
        onStartClicked = startWithNotificationCheck,
        onSaveSettings = viewModel::onSaveSettings,
        onOpenSettings = {
            if (backStack.lastOrNull() != RouteDestination.Settings) {
                backStack.add(RouteDestination.Settings)
            }
        },
        handleBack = handleBack,
    )
}

@Composable
private fun GMapsNavDisplay(
    state: RouteUiState,
    backStack: NavBackStack<NavKey>,
    snackbarHostState: SnackbarHostState,
    onOpenSavedRoute: (OptimizedRoute) -> Unit,
    onDeleteSavedRoute: (Long) -> Unit,
    onImportClicked: (String) -> Unit,
    onRetryLocation: () -> Unit,
    onUseLastKnownLocation: () -> Unit,
    onTogglePlace: (String) -> Unit,
    onMovePlace: (String, String) -> Unit,
    onToggleUseLiveLocationAsStartEnd: (Boolean) -> Unit,
    onToggleReturnToStart: (Boolean) -> Unit,
    onTitleChanged: (String) -> Unit,
    onCalculateClicked: () -> Unit,
    onSaveRouteClicked: () -> Unit,
    onStartClicked: (OptimizedRoute?) -> Unit,
    onSaveSettings: (Double) -> Unit,
    onOpenSettings: () -> Unit,
    handleBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slideInFromRight = remember {
        slideInHorizontally(
            initialOffsetX = { fullWidth -> fullWidth / 6 },
            animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing),
        ) + fadeIn(animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing))
    }
    val slideOutToLeft = remember {
        slideOutHorizontally(
            targetOffsetX = { fullWidth -> -fullWidth / 6 },
            animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing),
        ) + fadeOut(animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing))
    }
    val slideInFromLeft = remember {
        slideInHorizontally(
            initialOffsetX = { fullWidth -> -fullWidth / 6 },
            animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing),
        ) + fadeIn(animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing))
    }
    val slideOutToRight = remember {
        slideOutHorizontally(
            targetOffsetX = { fullWidth -> fullWidth / 6 },
            animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing),
        ) + fadeOut(animationSpec = tween(TRANSITION_MS, easing = FastOutSlowInEasing))
    }

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = handleBack,
        transitionSpec = { slideInFromRight togetherWith slideOutToLeft },
        popTransitionSpec = { slideInFromLeft togetherWith slideOutToRight },
        predictivePopTransitionSpec = { slideInFromLeft togetherWith slideOutToRight },
        entryProvider = entryProvider {
            entry<RouteDestination.SavedRoutes> {
                SavedRoutesScreen(
                    routes = state.savedRoutes,
                    snackbarHostState = snackbarHostState,
                    onOpenRoute = onOpenSavedRoute,
                    onStartRoute = { route -> onStartClicked(route) },
                    onDeleteRoute = onDeleteSavedRoute,
                    onImportClicked = onImportClicked,
                    onOpenSettings = onOpenSettings,
                )
            }
            entry<RouteDestination.Planning> {
                PlanningScreen(
                    state = state,
                    snackbarHostState = snackbarHostState,
                    onBackClicked = handleBack,
                    onTitleChanged = onTitleChanged,
                    onRetryLocation = onRetryLocation,
                    onUseLastKnownLocation = onUseLastKnownLocation,
                    onTogglePlace = onTogglePlace,
                    onMovePlace = onMovePlace,
                    onToggleUseLiveLocationAsStartEnd = onToggleUseLiveLocationAsStartEnd,
                    onToggleReturnToStart = onToggleReturnToStart,
                    onCalculateClicked = onCalculateClicked,
                )
            }
            entry<RouteDestination.OptimizedRoute> {
                val activeRoute = state.optimizedRoute
                if (activeRoute != null) {
                    OptimizedRouteScreen(
                        route = activeRoute,
                        snackbarHostState = snackbarHostState,
                        onBackClicked = handleBack,
                        onTitleChanged = onTitleChanged,
                        onSaveClicked = onSaveRouteClicked,
                        onStartClicked = { onStartClicked(null) },
                    )
                }
            }
            entry<RouteDestination.Settings> {
                SettingsScreen(
                    settings = state.settings,
                    snackbarHostState = snackbarHostState,
                    onBackClicked = handleBack,
                    onSave = onSaveSettings,
                )
            }
        },
    )
}

private const val TRANSITION_MS = 300
