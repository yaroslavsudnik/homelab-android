package com.homelab.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.homelab.core.designsystem.component.ComingSoonScreen
import com.homelab.core.designsystem.theme.HomelabTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HomelabTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ComingSoonScreen(title = stringResource(R.string.coming_soon_title))
                }
            }
        }
    }
}
