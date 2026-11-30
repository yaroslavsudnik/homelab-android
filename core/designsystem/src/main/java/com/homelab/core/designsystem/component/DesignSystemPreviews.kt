package com.homelab.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSpacing
import com.homelab.core.designsystem.theme.HomelabTheme

/** Preview-only samples: the components deliberately carry no user-facing strings. */
@Preview(name = "Cards light", showBackground = true)
@Preview(name = "Cards dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DesignSystemComponentsPreview() {
    HomelabTheme {
        Column(
            modifier = Modifier.padding(AppSpacing.l),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.l),
        ) {
            DemoModeBanner(
                enabled = true,
                onToggle = {},
                title = "Demo Mode",
                supportingText = "Simulated data, no network used",
            )
            ServiceSectionCard(
                title = "LiteLLM",
                status = { StatusChip(status = ServiceStatusChip.CONNECTED, label = "Connected") },
            ) {
                OutlinedTextField(
                    value = "https://llm.example.dev",
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = "Base URL") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(AppRadius.field),
                    supportingText = {
                        Text(
                            text = "Checked 3 min ago - 142 ms",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                )
                PasswordField(
                    value = "secret-value",
                    visible = false,
                    onValueChange = {},
                    onToggleVisibility = {},
                    label = "API Key",
                    supportingText = "min 10 characters",
                )
            }
        }
    }
}

@Preview(name = "Status chips light", showBackground = true)
@Preview(
    name = "Status chips dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun StatusChipsPreview() {
    HomelabTheme {
        Column(
            modifier = Modifier.padding(AppSpacing.l),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            StatusChip(status = ServiceStatusChip.IDLE, label = "Not checked")
            StatusChip(status = ServiceStatusChip.CHECKING, label = "Checking")
            StatusChip(status = ServiceStatusChip.CONNECTED, label = "Connected")
            StatusChip(status = ServiceStatusChip.ERROR, label = "Error")
        }
    }
}