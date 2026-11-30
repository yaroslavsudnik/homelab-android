package com.homelab.core.designsystem.theme

import androidx.compose.ui.unit.dp

/** Spacing scale of the design system. Never hardcode padding in screens. */
object AppSpacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Corner radius scale of the design system. */
object AppRadius {
    val card = 16.dp
    val field = 12.dp
    val button = 12.dp
    val chip = 8.dp
}

/** Fixed icon, chip and touch-target sizes of the design system. */
object AppSize {
    val minTouchTarget = 48.dp
    val statusIcon = 16.dp
    val topBarIcon = 24.dp
    val accentStripe = 4.dp
    val progressStroke = 2.dp
    val chipMinHeight = 24.dp
    val chipBorder = 1.dp
    val skeletonHeight = 20.dp
    val cardElevation = 1.dp
}
