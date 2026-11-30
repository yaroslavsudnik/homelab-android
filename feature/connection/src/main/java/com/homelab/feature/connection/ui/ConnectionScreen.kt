package com.homelab.feature.connection.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.homelab.core.designsystem.component.DemoModeBanner
import com.homelab.core.designsystem.component.PasswordField
import com.homelab.core.designsystem.component.ServiceSectionCard
import com.homelab.core.designsystem.component.ServiceStatusChip
import com.homelab.core.designsystem.component.StatusChip
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.AppSpacing
import com.homelab.core.designsystem.theme.HomelabTheme
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlValidation
import com.homelab.feature.connection.R
import com.homelab.feature.connection.presentation.ConnectionIntent
import com.homelab.feature.connection.presentation.ConnectionState
import com.homelab.feature.connection.presentation.ServiceStatusUi
import com.homelab.feature.connection.presentation.ServiceUiState

/**
 * Stateless Connection screen: it renders [state] and reports user actions through [onIntent].
 * No ViewModel, repository or literal user-facing string lives here — only theme tokens and
 * string resources.
 */
@Composable
fun ConnectionScreen(
    state: ConnectionState,
    onIntent: (ConnectionIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    nowEpochMs: Long = System.currentTimeMillis(),
) {
    var infoVisible by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ConnectionTopBar(onInfoClick = { infoVisible = true }) },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            if (state.isInitialLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.l, vertical = AppSpacing.l),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.l),
            ) {
                DemoModeBanner(
                    enabled = state.demoMode,
                    onToggle = { onIntent(ConnectionIntent.ToggleDemoMode) },
                    title = stringResource(R.string.connection_demo_title),
                    supportingText = stringResource(R.string.connection_demo_supporting),
                )
                if (state.isInitialLoading) {
                    ServiceSkeleton()
                    ServiceSkeleton()
                } else {
                    ServiceSection(
                        service = state.liteLlm,
                        demoMode = state.demoMode,
                        nowEpochMs = nowEpochMs,
                        onIntent = onIntent,
                    )
                    ServiceSection(
                        service = state.adGuard,
                        demoMode = state.demoMode,
                        nowEpochMs = nowEpochMs,
                        onIntent = onIntent,
                    )
                }
                TextButton(
                    onClick = { onIntent(ConnectionIntent.ContinueToDashboard) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AppSize.minTouchTarget),
                    shape = RoundedCornerShape(AppRadius.button),
                ) {
                    Text(
                        text = stringResource(R.string.connection_continue_without_test),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }

    if (infoVisible) {
        DemoModeInfoSheet(onDismiss = { infoVisible = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionTopBar(onInfoClick: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.connection_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        actions = {
            IconButton(
                onClick = onInfoClick,
                modifier = Modifier.size(AppSize.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.connection_info_action),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(AppSize.topBarIcon),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

@Composable
private fun ServiceSection(
    service: ServiceUiState,
    demoMode: Boolean,
    nowEpochMs: Long,
    onIntent: (ConnectionIntent) -> Unit,
) {
    val isChecking = service.status == ServiceStatusUi.Checking
    val urlError = ConnectionUiText.urlErrorRes(service.urlValidation)

    ServiceSectionCard(
        title = stringResource(ConnectionUiText.titleRes(service.kind)),
        icon = when (service.kind) {
            ServiceKind.LITELLM -> Icons.Outlined.Science
            ServiceKind.ADGUARD_HOME -> Icons.Outlined.Settings
        },
        dimmed = demoMode,
        status = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (demoMode) {
                    DemoChip()
                }
                StatusChip(
                    status = service.status.toChip(),
                    label = stringResource(ConnectionUiText.statusRes(service.status)),
                )
            }
        },
    ) {
        OutlinedTextField(
            value = service.baseUrl,
            onValueChange = { onIntent(ConnectionIntent.UrlChanged(service.kind, it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(R.string.connection_base_url)) },
            placeholder = { Text(text = stringResource(R.string.connection_base_url_placeholder)) },
            singleLine = true,
            readOnly = isChecking,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = RoundedCornerShape(AppRadius.field),
            isError = urlError != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next,
            ),
            supportingText = if (urlError != null) {
                {
                    Text(
                        text = stringResource(urlError),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            } else {
                null
            },
        )

        if (service.kind == ServiceKind.ADGUARD_HOME) {
            OutlinedTextField(
                value = service.username,
                onValueChange = { onIntent(ConnectionIntent.UsernameChanged(service.kind, it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.connection_username)) },
                singleLine = true,
                readOnly = isChecking,
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(AppRadius.field),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
        }

        PasswordField(
            value = service.secretDraft,
            visible = service.isSecretVisible,
            onValueChange = { onIntent(ConnectionIntent.SecretChanged(service.kind, it)) },
            onToggleVisibility = { onIntent(ConnectionIntent.ToggleSecretVisibility(service.kind)) },
            label = stringResource(
                if (service.kind == ServiceKind.LITELLM) {
                    R.string.connection_api_key
                } else {
                    R.string.connection_password
                },
            ),
            supportingText = stringResource(
                R.string.connection_api_key_supporting,
                ConnectionLimits.API_KEY_MIN_LENGTH,
            ),
            enabled = !isChecking,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { onIntent(ConnectionIntent.TestConnection(service.kind)) },
                enabled = ConnectionUiText.canTest(service),
                modifier = Modifier.defaultMinSize(minHeight = AppSize.minTouchTarget),
                shape = RoundedCornerShape(AppRadius.button),
            ) {
                Text(
                    text = stringResource(
                        if (isChecking) {
                            R.string.connection_test_in_progress
                        } else {
                            R.string.connection_test
                        },
                    ),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            TextButton(
                onClick = { onIntent(ConnectionIntent.Save(service.kind)) },
                enabled = !isChecking,
                modifier = Modifier.defaultMinSize(minHeight = AppSize.minTouchTarget),
                shape = RoundedCornerShape(AppRadius.button),
            ) {
                Text(
                    text = stringResource(R.string.connection_save),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        if (service.status == ServiceStatusUi.Error) {
            FailureRow(
                failure = service.failure,
                onRetry = { onIntent(ConnectionIntent.TestConnection(service.kind)) },
            )
        }

        if (service.status == ServiceStatusUi.Connected) {
            val metadata = ConnectionUiText.metadataRes(service, nowEpochMs)
            if (metadata != null) {
                Text(
                    text = stringResource(metadata.id, *metadata.formatArgs()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (demoMode) {
                Text(
                    text = stringResource(R.string.connection_demo_check_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FailureRow(
    failure: ConnectionFailure?,
    onRetry: () -> Unit,
) {
    val messageRes = ConnectionUiText.failureRes(failure) ?: R.string.connection_status_error
    val code = ConnectionUiText.failureCodeArg(failure)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (code != null) {
                stringResource(messageRes, code)
            } else {
                stringResource(messageRes)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.defaultMinSize(minHeight = AppSize.minTouchTarget),
            shape = RoundedCornerShape(AppRadius.button),
        ) {
            Text(
                text = stringResource(R.string.connection_retry),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun DemoChip() {
    Surface(
        shape = RoundedCornerShape(AppRadius.chip),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = stringResource(R.string.connection_demo_chip),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = AppSpacing.s, vertical = AppSpacing.xs),
        )
    }
}

@Composable
private fun ServiceSkeleton() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.l),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.m),
        ) {
            SkeletonBar(widthFraction = 0.4f, height = AppSpacing.xl)
            SkeletonBar(widthFraction = 1f, height = AppSize.skeletonHeight)
            SkeletonBar(widthFraction = 1f, height = AppSize.skeletonHeight)
            SkeletonBar(widthFraction = 0.6f, height = AppSize.skeletonHeight)
        }
    }
}

@Composable
private fun SkeletonBar(widthFraction: Float, height: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(RoundedCornerShape(AppRadius.chip))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DemoModeInfoSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.l),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Text(
                text = stringResource(R.string.connection_info_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.connection_info_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = AppSize.minTouchTarget),
                shape = RoundedCornerShape(AppRadius.button),
            ) {
                Text(
                    text = stringResource(R.string.connection_info_close),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

private fun ServiceStatusUi.toChip(): ServiceStatusChip = when (this) {
    ServiceStatusUi.Idle -> ServiceStatusChip.IDLE
    ServiceStatusUi.Checking -> ServiceStatusChip.CHECKING
    ServiceStatusUi.Connected -> ServiceStatusChip.CONNECTED
    ServiceStatusUi.Error -> ServiceStatusChip.ERROR
}

private fun MetadataLabel.formatArgs(): Array<Any> = args.map { it as Any }.toTypedArray()

private const val PREVIEW_NOW_EPOCH_MS = 1_700_000_000_000L

@Preview(name = "Loading light", showBackground = true)
@Preview(
    name = "Loading dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ConnectionScreenLoadingPreview() {
    HomelabTheme {
        ConnectionScreen(state = ConnectionState(), onIntent = {})
    }
}

@Preview(name = "Empty demo light", showBackground = true)
@Preview(
    name = "Empty demo dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ConnectionScreenEmptyPreview() {
    HomelabTheme {
        ConnectionScreen(
            state = ConnectionState(demoMode = true, isInitialLoading = false),
            onIntent = {},
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
        )
    }
}

@Preview(name = "Checking and error light", showBackground = true)
@Preview(
    name = "Checking and error dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ConnectionScreenCheckingErrorPreview() {
    HomelabTheme {
        ConnectionScreen(
            state = ConnectionState(
                demoMode = false,
                isInitialLoading = false,
                liteLlm = ServiceUiState(
                    kind = ServiceKind.LITELLM,
                    baseUrl = "https://llm.example.dev",
                    hasStoredSecret = true,
                    urlValidation = UrlValidation.Valid("https://llm.example.dev"),
                    status = ServiceStatusUi.Checking,
                ),
                adGuard = ServiceUiState(
                    kind = ServiceKind.ADGUARD_HOME,
                    baseUrl = "https://guard.example.dev",
                    username = "admin",
                    urlValidation = UrlValidation.Valid("https://guard.example.dev"),
                    status = ServiceStatusUi.Error,
                    failure = ConnectionFailure.NotFound,
                ),
            ),
            onIntent = {},
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
        )
    }
}

@Preview(name = "Connected light", showBackground = true)
@Preview(
    name = "Connected dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ConnectionScreenConnectedPreview() {
    HomelabTheme {
        ConnectionScreen(
            state = ConnectionState(
                demoMode = false,
                isInitialLoading = false,
                liteLlm = ServiceUiState(
                    kind = ServiceKind.LITELLM,
                    baseUrl = "https://llm.example.dev",
                    hasStoredSecret = true,
                    urlValidation = UrlValidation.Valid("https://llm.example.dev"),
                    status = ServiceStatusUi.Connected,
                    lastVerifiedAtEpochMs = PREVIEW_NOW_EPOCH_MS - 180_000L,
                    latencyMs = 142L,
                ),
                adGuard = ServiceUiState(
                    kind = ServiceKind.ADGUARD_HOME,
                    baseUrl = "https://guard.example.dev",
                    username = "admin",
                    hasStoredSecret = true,
                    urlValidation = UrlValidation.Valid("https://guard.example.dev"),
                    status = ServiceStatusUi.Connected,
                    lastVerifiedAtEpochMs = PREVIEW_NOW_EPOCH_MS - 60_000L,
                    latencyMs = 86L,
                ),
            ),
            onIntent = {},
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
        )
    }
}
