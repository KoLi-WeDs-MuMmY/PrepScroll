package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.Subject
import com.example.data.ThemeMode

@Immutable
data class QuantaStyle(
    val mode: ThemeMode,
    val isDark: Boolean,
    val showDotMatrix: Boolean,
    val cardCornerRadius: Dp,
    val cardElevation: Dp,
    val floatingElevation: Dp,
    val cardBorderWidth: Dp,
    val borderColor: Color,
    val positiveColor: Color,
    val warningColor: Color,
    val dotColor: Color,
    val shadowColor: Color,
    val glowColor: Color,
) {
    fun subjectColor(subject: Subject): Color = when (subject) {
        Subject.PHYSICS -> PhysicsBlue
        Subject.CHEMISTRY -> ChemistryEmerald
        Subject.MATHS -> MathsAmber
        Subject.BIOLOGY -> BiologyCoral
    }

    fun subjectSoftBg(subject: Subject): Color = if (isDark) {
        subjectColor(subject).copy(alpha = 0.16f)
    } else if (mode == ThemeMode.PLAYFUL_BENTO) {
        when (subject) {
            Subject.PHYSICS -> PhysicsSoft
            Subject.CHEMISTRY -> ChemistrySoft
            Subject.MATHS -> MathsSoft
            Subject.BIOLOGY -> BiologySoft
        }
    } else {
        subjectColor(subject).copy(alpha = 0.11f)
    }
}

val LocalQuantaStyle = staticCompositionLocalOf {
    QuantaStyle(
        mode = ThemeMode.AMOLED_VOID,
        isDark = true,
        showDotMatrix = true,
        cardCornerRadius = 18.dp,
        cardElevation = 6.dp,
        floatingElevation = 14.dp,
        cardBorderWidth = 1.dp,
        borderColor = VoidBorder,
        positiveColor = VoidPositive,
        warningColor = VoidWarning,
        dotColor = Color.White.copy(alpha = 0.08f),
        shadowColor = Color(0x66000000),
        glowColor = NothingRed.copy(alpha = 0.28f),
    )
}

@Composable
fun QuantaTheme(
    themeMode: ThemeMode,
    dynamicAccent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current

    val colorScheme = when (themeMode) {
        ThemeMode.AMOLED_VOID -> {
            if (dynamicAccent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val dyn = dynamicDarkColorScheme(context)
                darkColorScheme(
                    primary = dyn.primary,
                    onPrimary = dyn.onPrimary,
                    primaryContainer = dyn.primaryContainer,
                    onPrimaryContainer = dyn.onPrimaryContainer,
                    secondary = dyn.secondary,
                    onSecondary = dyn.onSecondary,
                    tertiary = VoidWarning,
                    background = VoidBlack,
                    onBackground = VoidInk,
                    surface = VoidSurface,
                    onSurface = VoidInk,
                    surfaceVariant = VoidSurfaceHigh,
                    onSurfaceVariant = VoidMuted,
                    outline = VoidBorder,
                    outlineVariant = VoidBorder.copy(alpha = 0.6f),
                    error = NothingRed,
                    onError = Color.White,
                )
            } else {
                darkColorScheme(
                    primary = NothingRed,
                    onPrimary = Color.White,
                    primaryContainer = NothingRedDim,
                    onPrimaryContainer = Color(0xFFFFB4B4),
                    secondary = VoidInk,
                    onSecondary = VoidBlack,
                    secondaryContainer = VoidSurfaceHigh,
                    onSecondaryContainer = VoidInk,
                    tertiary = VoidPositive,
                    onTertiary = VoidBlack,
                    background = VoidBlack,
                    onBackground = VoidInk,
                    surface = VoidSurface,
                    onSurface = VoidInk,
                    surfaceVariant = VoidSurfaceHigh,
                    onSurfaceVariant = VoidMuted,
                    outline = VoidBorder,
                    outlineVariant = VoidBorder.copy(alpha = 0.6f),
                    error = NothingRed,
                    onError = Color.White,
                )
            }
        }

        ThemeMode.WARM_PAPER -> lightColorScheme(
            primary = ClaudeTerracotta,
            onPrimary = Color.White,
            primaryContainer = ClaudeTerracottaSoft,
            onPrimaryContainer = Color(0xFF7B3821),
            secondary = ClaudeSage,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE6F0EC),
            onSecondaryContainer = Color(0xFF28463B),
            tertiary = ClaudeAmber,
            onTertiary = Color.White,
            background = PaperCanvas,
            onBackground = PaperInk,
            surface = PaperSurface,
            onSurface = PaperInk,
            surfaceVariant = PaperSurfaceAlt,
            onSurfaceVariant = PaperMuted,
            outline = PaperBorder,
            outlineVariant = PaperBorder.copy(alpha = 0.65f),
            error = Color(0xFFB3261E),
            onError = Color.White,
        )

        ThemeMode.PLAYFUL_BENTO -> lightColorScheme(
            primary = BentoIndigo,
            onPrimary = Color.White,
            primaryContainer = BentoIndigoSoft,
            onPrimaryContainer = Color(0xFF1E329F),
            secondary = BentoMint,
            onSecondary = Color.White,
            secondaryContainer = ChemistrySoft,
            onSecondaryContainer = Color(0xFF065F46),
            tertiary = BentoAmber,
            onTertiary = BentoInk,
            background = BentoCanvas,
            onBackground = BentoInk,
            surface = BentoSurface,
            onSurface = BentoInk,
            surfaceVariant = BentoSurfaceAlt,
            onSurfaceVariant = BentoMuted,
            outline = BentoBorder,
            outlineVariant = BentoBorder.copy(alpha = 0.7f),
            error = BentoCoral,
            onError = Color.White,
        )
    }

    val typography = when (themeMode) {
        ThemeMode.AMOLED_VOID -> AmoledTypography
        ThemeMode.WARM_PAPER -> WarmPaperTypography
        ThemeMode.PLAYFUL_BENTO -> PlayfulBentoTypography
    }

    val quantaStyle = when (themeMode) {
        ThemeMode.AMOLED_VOID -> QuantaStyle(
            mode = themeMode,
            isDark = true,
            showDotMatrix = true,
            cardCornerRadius = 18.dp,
            cardElevation = 8.dp,
            floatingElevation = 16.dp,
            cardBorderWidth = 1.dp,
            borderColor = VoidBorder,
            positiveColor = VoidPositive,
            warningColor = VoidWarning,
            dotColor = Color.White.copy(alpha = 0.08f),
            shadowColor = colorScheme.primary.copy(alpha = 0.28f),
            glowColor = colorScheme.primary.copy(alpha = 0.34f),
        )

        ThemeMode.WARM_PAPER -> QuantaStyle(
            mode = themeMode,
            isDark = false,
            showDotMatrix = false,
            cardCornerRadius = 20.dp,
            cardElevation = 8.dp,
            floatingElevation = 16.dp,
            cardBorderWidth = 0.75.dp,
            borderColor = PaperBorder.copy(alpha = 0.85f),
            positiveColor = ClaudeSage,
            warningColor = ClaudeAmber,
            dotColor = Color.Transparent,
            shadowColor = Color(0x2E4A3B2C),
            glowColor = ClaudeTerracotta.copy(alpha = 0.20f),
        )

        ThemeMode.PLAYFUL_BENTO -> QuantaStyle(
            mode = themeMode,
            isDark = false,
            showDotMatrix = false,
            cardCornerRadius = 26.dp,
            cardElevation = 7.dp,
            floatingElevation = 15.dp,
            cardBorderWidth = 1.5.dp,
            borderColor = BentoBorder,
            positiveColor = BentoMint,
            warningColor = BentoAmber,
            dotColor = Color.Transparent,
            shadowColor = Color(0x241D4ED8),
            glowColor = BentoIndigo.copy(alpha = 0.24f),
        )
    }

    val shapes = Shapes(
        small = RoundedCornerShape(if (themeMode == ThemeMode.PLAYFUL_BENTO) 14.dp else 10.dp),
        medium = RoundedCornerShape(quantaStyle.cardCornerRadius),
        large = RoundedCornerShape(quantaStyle.cardCornerRadius + 4.dp),
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = Color.Transparent.toArgb()
                window.navigationBarColor = Color.Transparent.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !quantaStyle.isDark
                controller.isAppearanceLightNavigationBars = !quantaStyle.isDark
            }
        }
    }

    CompositionLocalProvider(LocalQuantaStyle provides quantaStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
