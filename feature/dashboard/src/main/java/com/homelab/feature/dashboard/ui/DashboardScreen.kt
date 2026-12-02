package com.homelab.feature.dashboard.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.homelab.core.designsystem.component.ServiceSectionCard
import com.homelab.core.designsystem.component.ServiceStatusChip
import com.homelab.core.designsystem.component.StatusChip
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.AppSpacing
import com.homelab.core.designsystem.theme.HomelabTheme
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.R
import com.homelab.feature.dashboard.presentation.DashboardIntent
import com.homelab.feature.dashboard.presentation.DashboardState
import com.homelab.feature.dashboard.presentation.ServiceCardUi
import com.homelab.feature.dashboard.presentation.ServiceStatusUi

/**
 * Stateless dashboard: it renders [state] and reports user actions through [onIntent]. No
 * ViewModel, repository or literal user-facing string lives here — only theme tokens and string
 * resources. [nowEpochMs] is a parameter so "Just now", "Stale, N min" and the key badge stay
 * deterministic in previews and tests.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: DashboardState,
    onIntent: (DashboardIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    nowEpochMs: Long = System.currentTimeMillis(),
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DashboardTopBar(
                demoMode = state.demoMode,
                isRefreshing = state.isRefreshing && !state.isInitialLoading,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onIntent(DashboardIntent.Refresh) },
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            when {
                state.isInitialLoading -> DashboardSkeletons()
                DashboardUiText.isEmpty(state) -> DashboardEmptyState(
                    onConfigure = { onIntent(DashboardIntent.OpenConfigureConnection) },
                )

                else -> DashboardCards(
                    state = state,
                    nowEpochMs = nowEpochMs,
                    onIntent = onIntent,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardTopBar(
    demoMode: Boolean,
    isRefreshing: Boolean,
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.dashboard_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        actions = {
            if (isRefreshing) {
                StatusChip(
                    status = ServiceStatusChip.CHECKING,
                    label = stringResource(R.string.dashboard_refreshing),
                    modifier = Modifier.padding(end = AppSpacing.s),
                )
            }
            if (demoMode) {
                DemoChip(modifier = Modifier.padding(end = AppSpacing.l))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

@Composable
private fun DashboardCards(
    state: DashboardState,
    nowEpochMs: Long,
    onIntent: (DashboardIntent) -> Unit,
) {
    val cards = remember(state.cards) { state.cards.take(DashboardLimits.MAX_SERVICE_CARDS) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppSpacing.l),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.l),
    ) {
        items(
            items = cards,
            key = { card -> card.kind },
            contentType = { card -> card.kind.name },
        ) { card ->
            ServiceReadinessCard(
                card = card,
                demoMode = state.demoMode,
                capturedAtEpochMs = state.capturedAtEpochMs,
                nowEpochMs = nowEpochMs,
                onIntent = onIntent,
            )
        }
    }
}

@Composable
private fun ServiceReadinessCard(
    card: ServiceCardUi,
    demoMode: Boolean,
    capturedAtEpochMs: Long?,
    nowEpochMs: Long,
    onIntent: (DashboardIntent) -> Unit,
) {
    ServiceSectionCard(
        title = stringResource(card.kind.titleRes()),
        modifier = Modifier.clickable { onIntent(DashboardIntent.OpenConnection(card.kind)) },
        icon = card.kind.icon(),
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
                    status = DashboardUiText.chipStatus(card.status),
                    label = card.chipLabel(),
                )
            }
        },
    ) {
        when (card.status) {
            ServiceStatusUi.Connected -> ConnectedDetails(
                card = card,
                capturedAtEpochMs = capturedAtEpochMs,
                nowEpochMs = nowEpochMs,
            )

            ServiceStatusUi.Degraded, ServiceStatusUi.Error -> FailureRow(
                card = card,
                onRetry = { onIntent(DashboardIntent.Refresh) },
            )

            ServiceStatusUi.Idle, ServiceStatusUi.Checking -> Unit
        }
    }
}

@Composable
private fun ConnectedDetails(
    card: ServiceCardUi,
    capturedAtEpochMs: Long?,
    nowEpochMs: Long,
) {
    val captured = DashboardUiText.capturedLabel(capturedAtEpochMs, nowEpochMs)
    val latency = DashboardUiText.latencyLabel(card.latencyMs)
    val capturedText = captured?.text()
    val latencyText = latency?.text()
    val metadata = listOfNotNull(capturedText, latencyText).joinToString(METADATA_SEPARATOR)
    if (metadata.isNotEmpty()) {
        MetadataText(text = metadata)
    }

    if (card.kind == ServiceKind.ADGUARD_HOME) {
        card.version?.let { version ->
            MetadataText(text = stringResource(R.string.dashboard_adguard_version, version))
        }
        card.protectionEnabled?.let { enabled ->
            MetadataText(
                text = stringResource(
                    if (enabled) {
                        R.string.dashboard_protection_on
                    } else {
                        R.string.dashboard_protection_off
                    },
                ),
            )
        }
    }

    if (DashboardUiText.isKeyUnverified(card, nowEpochMs)) {
        KeyUnverifiedBadge()
    }
}

@Composable
private fun FailureRow(
    card: ServiceCardUi,
    onRetry: () -> Unit,
) {
    val messageRes = DashboardUiText.failureRes(card.failure) ?: DashboardUiText.statusRes(card.status)
    val code = card.failureCode()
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
                text = stringResource(R.string.dashboard_retry),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun MetadataText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun KeyUnverifiedBadge() {
    Surface(
        shape = RoundedCornerShape(AppRadius.chip),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = stringResource(R.string.dashboard_key_unverified),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = AppSpacing.s, vertical = AppSpacing.xs),
        )
    }
}

@Composable
private fun DemoChip(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(AppRadius.chip),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = stringResource(R.string.dashboard_demo_chip),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = AppSpacing.s, vertical = AppSpacing.xs),
        )
    }
}

@Composable
private fun DashboardSkeletons() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppSpacing.l),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.l),
    ) {
        repeat(SKELETON_CARD_COUNT) {
            ServiceSkeleton()
        }
    }
}

@Composable
private fun DashboardEmptyState(onConfigure: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.dashboard_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.dashboard_empty_supporting),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onConfigure,
            modifier = Modifier.defaultMinSize(minHeight = AppSize.minTouchTarget),
            shape = RoundedCornerShape(AppRadius.button),
        ) {
            Text(
                text = stringResource(R.string.dashboard_empty_action),
                style = MaterialTheme.typography.labelMedium,
            )
        }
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

/** Label of the status chip; failure texts carry the server code where the message needs it. */
@Composable
private fun ServiceCardUi.chipLabel(): String {
    val code = failureCode()
    return when (status) {
        ServiceStatusUi.Idle,
        ServiceStatusUi.Checking,
        ServiceStatusUi.Connected,
        -> stringResource(DashboardUiText.statusRes(status))

        ServiceStatusUi.Degraded, ServiceStatusUi.Error -> {
            val messageRes = DashboardUiText.failureRes(failure) ?: DashboardUiText.statusRes(status)
            if (code != null) {
                stringResource(messageRes, code)
            } else {
                stringResource(messageRes)
            }
        }
    }
}

@Composable
private fun MetadataLabel.text(): String = stringResource(id, *args.toTypedArray())

private fun ServiceCardUi.failureCode(): Int? = when (val reason = failure) {
    is ConnectionFailure.ServerError -> reason.code
    is ConnectionFailure.Unknown -> reason.code
    else -> null
}

private fun ServiceKind.titleRes(): Int = when (this) {
    ServiceKind.LITELLM -> R.string.dashboard_litellm_title
    ServiceKind.ADGUARD_HOME -> R.string.dashboard_adguard_title
}

private fun ServiceKind.icon(): ImageVector = when (this) {
    ServiceKind.LITELLM -> Icons.Outlined.Science
    ServiceKind.ADGUARD_HOME -> Icons.Outlined.Settings
}

private const val SKELETON_CARD_COUNT = 2
private const val METADATA_SEPARATOR = " · "
private const val PREVIEW_NOW_EPOCH_MS = 1_700_000_000_000L

@Preview(name = "Loading light", showBackground = true)
@Preview(
    name = "Loading dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun DashboardScreenLoadingPreview() {
    HomelabTheme {
        DashboardScreen(state = DashboardState(), onIntent = {})
    }
}

@Preview(name = "Empty light", showBackground = true)
@Preview(
    name = "Empty dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun DashboardScreenEmptyPreview() {
    HomelabTheme {
        DashboardScreen(
            state = DashboardState(
                demoMode = false,
                isInitialLoading = false,
                cards = PREVIEW_IDLE_CARDS,
            ),
            onIntent = {},
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
        )
    }
}

@Preview(name = "Demo content light", showBackground = true)
@Preview(
    name = "Demo content dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun DashboardScreenDemoPreview() {
    HomelabTheme {
        DashboardScreen(
            state = DashboardState(
                demoMode = true,
                isInitialLoading = false,
                isRefreshing = true,
                cards = PREVIEW_CONNECTED_CARDS,
                capturedAtEpochMs = PREVIEW_NOW_EPOCH_MS - 5_000L,
            ),
            onIntent = {},
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
        )
    }
}

@Preview(name = "Mixed statuses light", showBackground = true)
@Preview(
    name = "Mixed statuses dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun DashboardScreenMixedPreview() {
    HomelabTheme {
        DashboardScreen(
            state = DashboardState(
                demoMode = false,
                isInitialLoading = false,
                isOffline = true,
                cards = listOf(
                    ServiceCardUi(
                        kind = ServiceKind.LITELLM,
                        configured = true,
                        status = ServiceStatusUi.Connected,
                        latencyMs = 142L,
                        keyVerifiedAtEpochMs = PREVIEW_NOW_EPOCH_MS - 600_000L,
                    ),
                    ServiceCardUi(
                        kind = ServiceKind.ADGUARD_HOME,
                        configured = true,
                        status = ServiceStatusUi.Degraded,
                        latencyMs = 86L,
                        failure = ConnectionFailure.ServerError(503),
                    ),
                ),
                capturedAtEpochMs = PREVIEW_NOW_EPOCH_MS - 300_000L,
            ),
            onIntent = {},
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
        )
    }
}

private val PREVIEW_IDLE_CARDS = listOf(
    ServiceCardUi(kind = ServiceKind.LITELLM),
    ServiceCardUi(kind = ServiceKind.ADGUARD_HOME),
)

private val PREVIEW_CONNECTED_CARDS = listOf(
    ServiceCardUi(
        kind = ServiceKind.LITELLM,
        configured = true,
        status = ServiceStatusUi.Connected,
        latencyMs = 142L,
        version = "demo",
    ),
    ServiceCardUi(
        kind = ServiceKind.ADGUARD_HOME,
        configured = true,
        status = ServiceStatusUi.Connected,
        latencyMs = 86L,
        version = "demo",
        protectionEnabled = true,
    ),
)
