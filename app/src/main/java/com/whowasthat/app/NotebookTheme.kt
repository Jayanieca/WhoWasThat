package com.whowasthat.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val lightNotebook = lightColorScheme(
    primary = Color(0xFF175248),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC5EBDD),
    onPrimaryContainer = Color(0xFF0D372E),
    secondaryContainer = Color(0xFFE4E8DC),
    onSecondaryContainer = Color(0xFF39453B),
    background = Color(0xFFF7F8F3),
    onBackground = Color(0xFF17221D),
    surface = Color(0xFFF7F8F3),
    onSurface = Color(0xFF17221D),
    surfaceVariant = Color(0xFFE2E9E0),
    onSurfaceVariant = Color(0xFF46564D),
    surfaceContainer = Color(0xFFE9EEE7),
    surfaceContainerLow = Color(0xFFEEF2EA),
    outline = Color(0xFF717F76),
)

private val darkNotebook = darkColorScheme(
    primary = Color(0xFFA4DBCC),
    onPrimary = Color(0xFF0B372E),
    primaryContainer = Color(0xFF245749),
    onPrimaryContainer = Color(0xFFD0F5E8),
    secondaryContainer = Color(0xFF333F38),
    onSecondaryContainer = Color(0xFFD8E6DB),
    background = Color(0xFF111715),
    onBackground = Color(0xFFE6F0E9),
    surface = Color(0xFF111715),
    onSurface = Color(0xFFE6F0E9),
    surfaceVariant = Color(0xFF36453E),
    onSurfaceVariant = Color(0xFFC0CDC4),
    surfaceContainer = Color(0xFF232D27),
    surfaceContainerLow = Color(0xFF1C2620),
    outline = Color(0xFF89978F),
)

@Composable
internal fun WhoWasThatTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkNotebook else lightNotebook,
        content = content,
    )
}
