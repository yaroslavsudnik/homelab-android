package com.homelab.feature.chat.ui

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
import com.homelab.core.model.ServiceKind
import com.homelab.core.navigation.AppNavigator
import com.homelab.feature.chat.R
import com.homelab.feature.chat.presentation.ChatSideEffect
import com.homelab.feature.chat.presentation.ChatViewModel

/**
 * Stateful route of the chat: owns the ViewModel subscription, keeps the stream inside `STARTED`
 * and translates one-off [ChatSideEffect]s into navigation or a snackbar. The screen itself stays
 * stateless.
 */
@Composable
fun ChatRoute(
    navigator: AppNavigator,
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = hiltViewModel(),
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
                ChatSideEffect.NavigateToConnection -> navigator.toConnection(ServiceKind.LITELLM)

                ChatSideEffect.ShowOfflineMessage -> snackbarHostState.showSnackbar(
                    message = context.getString(R.string.chat_offline_message),
                )

                ChatSideEffect.ShowStreamBusy -> snackbarHostState.showSnackbar(
                    message = context.getString(R.string.chat_stream_busy),
                )

                is ChatSideEffect.ShowMessage -> snackbarHostState.showSnackbar(
                    message = context.getString(
                        sideEffect.id,
                        *sideEffect.args.toTypedArray(),
                    ),
                )
            }
        }
    }

    ChatScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}
