package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = SagePrimary,
    onPrimary = OnSagePrimary,
    primaryContainer = SagePrimaryContainer,
    onPrimaryContainer = OnSagePrimaryContainer,
    secondary = SoftBlueSecondary,
    onSecondary = OnSoftBlueSecondary,
    secondaryContainer = SoftBlueContainer,
    onSecondaryContainer = OnSoftBlueContainer,
    tertiary = WarmTerracottaTertiary,
    onTertiary = OnWarmTertiary,
    tertiaryContainer = WarmSandContainer,
    onTertiaryContainer = OnWarmSandContainer,
    background = WarmNeutralBackground,
    onBackground = OnWarmNeutralBackground,
    surface = WarmNeutralSurface,
    onSurface = OnWarmNeutralBackground,
    surfaceVariant = SurfaceVariantSage,
    onSurfaceVariant = OnSurfaceVariantSage,
    outline = OutlineSage,
    outlineVariant = OutlineVariantSage,
    error = SoftCoralError,
    onError = OnSoftCoralError,
    errorContainer = SoftCoralErrorContainer,
    onErrorContainer = OnSoftCoralErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSagePrimary,
    onPrimary = DarkOnSagePrimary,
    primaryContainer = DarkSageContainer,
    onPrimaryContainer = DarkOnSageContainer,
    secondary = DarkSoftBlueSecondary,
    onSecondary = DarkOnSoftBlueSecondary,
    secondaryContainer = DarkSoftBlueContainer,
    onSecondaryContainer = DarkOnSoftBlueContainer,
    tertiary = DarkWarmTertiary,
    onTertiary = DarkOnWarmTertiary,
    tertiaryContainer = DarkWarmContainer,
    onTertiaryContainer = DarkOnWarmContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = SoftCoralErrorContainer,
    onError = OnSoftCoralErrorContainer
)

@Composable
fun RuangTenangTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RuangTenangTypography,
        shapes = RuangTenangShapes,
        content = content
    )
}
