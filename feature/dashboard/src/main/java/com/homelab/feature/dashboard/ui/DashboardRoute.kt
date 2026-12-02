package com.homelab.feature.dashboard.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homelab.core.navigation.AppNavigator
import com.homelab.feature.dashboard.R
import com.homelab.feature.dashboard.presentation.DashboardSideEffect
import com.homelab.feature.dashboard.presentation.DashboardViewModel

/**
 * Stateful route of the dashboard: owns the ViewModel subscription, keeps polling inside
 * `STARTED` and translates one-off [DashboardSideEffect]s into navigation or a snackbar. The
 * screen itself stays stateless.
 */
@Composable
fun DashboardRoute(
    navigator: AppNavigator,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.container.stateFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onStart()
                Lifecycle.Event.ON_STOP -> viewModel.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onStop()
        }
    }

    LaunchedEffect(viewModel, navigator, snackbarHostState) {
        viewModel.container.sideEffectFlow.collect { sideEffect ->
            when (sideEffect) {
                is DashboardSideEffect.NavigateToConnection -> navigator.toConnection(sideEffect.kind)

                DashboardSideEffect.ShowOfflineMessage -> snackbarHostState.showSnackbar(
                    message = context.getString(R.string.dashboard_offline_message),
                )
            }
        }
    }

    DashboardScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        nowEpochMs = System.currentTimeMillis(),
    )
}
