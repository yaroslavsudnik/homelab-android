package com.homelab.feature.connection.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homelab.core.navigation.AppNavigator
import com.homelab.feature.connection.presentation.ConnectionSideEffect
import com.homelab.feature.connection.presentation.ConnectionViewModel

/**
 * Stateful route of the Connection screen: owns the ViewModel subscription and translates
 * one-off [ConnectionSideEffect]s into a snackbar or navigation. The screen itself stays
 * stateless.
 */
@Composable
fun ConnectionRoute(
    navigator: AppNavigator,
    modifier: Modifier = Modifier,
    viewModel: ConnectionViewModel = hiltViewModel(),
) {
    val state by viewModel.container.stateFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel, navigator, snackbarHostState) {
        viewModel.container.sideEffectFlow.collect { sideEffect ->
            when (sideEffect) {
                is ConnectionSideEffect.ShowMessage -> snackbarHostState.showSnackbar(
                    message = if (sideEffect.args.isEmpty()) {
                        context.getString(sideEffect.id)
                    } else {
                        context.getString(sideEffect.id, *sideEffect.args.toTypedArray())
                    },
                )

                ConnectionSideEffect.NavigateToDashboard -> navigator.toDashboard()
            }
        }
    }

    ConnectionScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        nowEpochMs = System.currentTimeMillis(),
    )
}