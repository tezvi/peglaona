package com.peglaona.radio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.peglaona.radio.domain.model.ThemeMode

@Composable
fun PeglaonaTheme(
    themeMode: ThemeMode = ThemeMode.System,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val colorScheme = when {
        dynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> PeglaonaDarkColorScheme
        else -> PeglaonaLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}

private val PeglaonaLightColorScheme = lightColorScheme(
    primary = Color(0xFF006A66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF9CF1EB),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFF4A6260),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8E5),
    onSecondaryContainer = Color(0xFF05201E),
    tertiary = Color(0xFF536277),
    background = Color(0xFFF7FAF9),
    onBackground = Color(0xFF181D1C),
    surface = Color(0xFFF7FAF9),
    onSurface = Color(0xFF181D1C),
    surfaceVariant = Color(0xFFDAE5E3),
    onSurfaceVariant = Color(0xFF3F4947),
)

private val PeglaonaDarkColorScheme = darkColorScheme(
    primary = Color(0xFF80D5CF),
    onPrimary = Color(0xFF003735),
    primaryContainer = Color(0xFF00504D),
    onPrimaryContainer = Color(0xFF9CF1EB),
    secondary = Color(0xFFB0CCC9),
    onSecondary = Color(0xFF1C3533),
    secondaryContainer = Color(0xFF324B49),
    onSecondaryContainer = Color(0xFFCCE8E5),
    tertiary = Color(0xFFBBC7DF),
    background = Color(0xFF101414),
    onBackground = Color(0xFFDEE4E2),
    surface = Color(0xFF101414),
    onSurface = Color(0xFFDEE4E2),
    surfaceVariant = Color(0xFF3F4947),
    onSurfaceVariant = Color(0xFFBEC9C6),
)
