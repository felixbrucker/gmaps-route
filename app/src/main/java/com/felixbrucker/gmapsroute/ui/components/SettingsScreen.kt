package com.felixbrucker.gmapsroute.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.felixbrucker.gmapsroute.data.local.UserSettings

@Composable
fun SettingsScreen(
    settings: UserSettings,
    snackbarHostState: SnackbarHostState,
    onBackClicked: () -> Unit,
    onSave: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            RouteTopBar(
                title = "Settings",
                showBack = true,
                onBackClicked = onBackClicked,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        SettingsScreenContent(
            settings = settings,
            onSave = onSave,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
private fun SettingsScreenContent(
    settings: UserSettings,
    onSave: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val radiusState = rememberTextFieldState(
        initialText = (settings.maxDistanceMeters / 1000.0).toString(),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsFields(radiusState = radiusState)
        Spacer(modifier = Modifier.weight(1f))
        SettingsSaveButton(
            onClick = {
                val meters = (radiusState.text.toString().toDoubleOrNull() ?: 5.0) * 1000.0
                onSave(meters)
            },
        )
    }
}

@Composable
private fun SettingsFields(
    radiusState: TextFieldState,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            state = radiusState,
            label = { Text(text = "Auto-select radius (km)") },
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SettingsSaveButton(
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
    ) {
        Text(text = "Save")
    }
}
