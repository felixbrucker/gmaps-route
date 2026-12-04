package com.felixbrucker.gmapsroute.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.felixbrucker.gmapsroute.domain.GeoUtils
import com.felixbrucker.gmapsroute.domain.model.OptimizedRoute

@Composable
fun SavedRoutesScreen(
    routes: List<OptimizedRoute>,
    snackbarHostState: SnackbarHostState,
    onOpenRoute: (OptimizedRoute) -> Unit,
    onStartRoute: (OptimizedRoute) -> Unit,
    onDeleteRoute: (Long) -> Unit,
    onImportClicked: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            RouteTopBar(
                title = "Saved Routes",
                showBack = false,
                onBackClicked = {},
                onOpenSettings = onOpenSettings,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        SavedRoutesScreenContent(
            routes = routes,
            onOpenRoute = onOpenRoute,
            onStartRoute = onStartRoute,
            onDeleteRoute = onDeleteRoute,
            onNewRouteClicked = { showDialog = true },
            modifier = Modifier.padding(innerPadding),
        )
    }

    if (showDialog) {
        NewRouteUrlDialog(
            onDismiss = { showDialog = false },
            onConfirm = { url ->
                showDialog = false
                onImportClicked(url)
            },
        )
    }
}

@Composable
private fun SavedRoutesScreenContent(
    routes: List<OptimizedRoute>,
    onOpenRoute: (OptimizedRoute) -> Unit,
    onStartRoute: (OptimizedRoute) -> Unit,
    onDeleteRoute: (Long) -> Unit,
    onNewRouteClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SavedRoutesListContent(
            routes = routes,
            onOpenRoute = onOpenRoute,
            onStartRoute = onStartRoute,
            onDeleteRoute = onDeleteRoute,
            modifier = Modifier.weight(1f),
        )
        NewRouteButton(onNewRouteClicked = onNewRouteClicked)
    }
}

@Composable
private fun NewRouteUrlDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val urlState = rememberTextFieldState()
    val urlText = urlState.text.toString()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "New Route") },
        text = {
            OutlinedTextField(
                state = urlState,
                label = { Text(text = "Google Maps shared list URL") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(urlText) },
                enabled = urlText.isNotBlank(),
            ) {
                Text(text = "Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun SavedRoutesListContent(
    routes: List<OptimizedRoute>,
    onOpenRoute: (OptimizedRoute) -> Unit,
    onStartRoute: (OptimizedRoute) -> Unit,
    onDeleteRoute: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (routes.isEmpty()) {
        EmptySavedRoutesHint(modifier = modifier)
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = routes, key = { it.routeId }) { route ->
            SavedRouteCard(
                route = route,
                onOpenRoute = onOpenRoute,
                onStartRoute = onStartRoute,
                onDeleteRoute = onDeleteRoute,
            )
        }
    }
}

@Composable
private fun EmptySavedRoutesHint(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No saved routes yet.",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "Share a Saved Places list from Google Maps or tap New Route below to import the url manually.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun SavedRouteCard(
    route: OptimizedRoute,
    onOpenRoute: (OptimizedRoute) -> Unit,
    onStartRoute: (OptimizedRoute) -> Unit,
    onDeleteRoute: (Long) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenRoute(route) },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
    ) {
        SavedRouteCardContent(
            route = route,
            onStartRoute = onStartRoute,
            onDeleteRoute = onDeleteRoute,
        )
    }
}

@Composable
private fun SavedRouteCardContent(
    route: OptimizedRoute,
    onStartRoute: (OptimizedRoute) -> Unit,
    onDeleteRoute: (Long) -> Unit,
) {
    val stopCount = (route.stops.size - 1).coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = route.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$stopCount stops • ${GeoUtils.formatDistance(route.totalDistanceMeters)} • ${GeoUtils.formatDuration(route.totalDurationSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilledTonalIconButton(onClick = { onStartRoute(route) }) {
            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Start route")
        }
        IconButton(onClick = { onDeleteRoute(route.routeId) }) {
            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete route")
        }
    }
}

@Composable
private fun NewRouteButton(onNewRouteClicked: () -> Unit) {
    Button(
        onClick = onNewRouteClicked,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
    ) {
        Text(text = "New Route")
    }
}
