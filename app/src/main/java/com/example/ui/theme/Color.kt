package com.example.ui.theme

import androidx.compose.ui.graphics.Color

data class DirectDropColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val dashedBorder: Color,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val accentSubtleBackground: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val switchTrackOff: Color,
    val switchThumbOff: Color,
    val warningBackground: Color,
    val warningBorder: Color,
    val warningText: Color,
    val danger: Color,
    val dangerBackground: Color,
    val success: Color,
    val successBackground: Color
)

// Swiss Utility / Monolith — Dark Palette (60% Carbon #0E0F12, 30% Graphite #16181D/#262A33, 10% Signal Vermilion #FF5A36)
val DarkDirectDropColors = DirectDropColors(
    background = Color(0xFF0E0F12),
    surface = Color(0xFF16181D),
    surfaceElevated = Color(0xFF1F232B),
    border = Color(0xFF2A2E38),
    dashedBorder = Color(0xFF3E4452),
    accent = Color(0xFFFF5A36),
    onAccent = Color(0xFF0E0F12),
    accentText = Color(0xFFFF7A5C),
    accentSubtleBackground = Color(0xFF2A1916),
    textPrimary = Color(0xFFF4F4F5),
    textSecondary = Color(0xFFB4B8C2),
    textMuted = Color(0xFF8B909D),
    switchTrackOff = Color(0xFF2D323E),
    switchThumbOff = Color(0xFFD4D7DF),
    warningBackground = Color(0xFF271F0E),
    warningBorder = Color(0xFFD97706),
    warningText = Color(0xFFFDE68A),
    danger = Color(0xFFF87171),
    dangerBackground = Color(0xFF31161A),
    success = Color(0xFF4ADE80),
    successBackground = Color(0xFF132A1C)
)

// Swiss Utility / Monolith — Light Palette (60% Warm Stone #F4F4F2, 30% Crisp White #FFFFFF/#D8D8D2, 10% Deep Vermilion #C93014)
val LightDirectDropColors = DirectDropColors(
    background = Color(0xFFF4F4F2),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFECECE8),
    border = Color(0xFFD8D8D2),
    dashedBorder = Color(0xFFAEAEA6),
    accent = Color(0xFFC93014),
    onAccent = Color(0xFFFFFFFF),
    accentText = Color(0xFFB8280E),
    accentSubtleBackground = Color(0xFFFBECE9),
    textPrimary = Color(0xFF111214),
    textSecondary = Color(0xFF494B50),
    textMuted = Color(0xFF66686E),
    switchTrackOff = Color(0xFFC9C9C2),
    switchThumbOff = Color(0xFFFFFFFF),
    warningBackground = Color(0xFFFEF3C7),
    warningBorder = Color(0xFFB45309),
    warningText = Color(0xFF78350F),
    danger = Color(0xFFB91C1C),
    dangerBackground = Color(0xFFFEE2E2),
    success = Color(0xFF15803D),
    successBackground = Color(0xFFDCFCE7)
)
