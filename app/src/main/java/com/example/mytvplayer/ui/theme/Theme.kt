package com.example.mytvplayer.ui.theme

import androidx.compose.material3.MaterialTheme as M3MaterialTheme
import androidx.compose.material3.darkColorScheme as m3DarkColorScheme
import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MyTVPlayerTheme(
    isInDarkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val tvColorScheme = darkColorScheme(
        primary = NetflixRed,
        secondary = SurfaceElevated,
        tertiary = NetflixRed,
        background = BgObsidian,
        surface = SurfaceDark,
        onPrimary = TextPrimary,
        onBackground = TextPrimary,
        onSurface = TextPrimary
    )

    val m3ColorScheme = m3DarkColorScheme(
        primary = NetflixRed,
        secondary = SurfaceElevated,
        tertiary = NetflixRed,
        background = BgObsidian,
        surface = SurfaceDark,
        surfaceVariant = SurfaceElevated,
        outline = BorderSubtle,
        onPrimary = TextPrimary,
        onBackground = TextPrimary,
        onSurface = TextPrimary,
        onSurfaceVariant = TextSecondary
    )

    M3MaterialTheme(
        colorScheme = m3ColorScheme,
        typography = AppTypography
    ) {
        MaterialTheme(
            colorScheme = tvColorScheme,
            typography = Typography,
            content = content
        )
    }
}