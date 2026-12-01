package app.tabletalk.android

// TAB-17 probe: an android-only change, never merged.

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import app.tabletalk.design.Tokens

/** Material 3 themed from the generated design tokens, so Android matches the iOS theme. */
@Composable
fun TableTalkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Tokens.colorPrimary, surface = Tokens.colorSurface),
        typography = Typography(bodyLarge = Tokens.typeBody),
        shapes = Shapes(medium = RoundedCornerShape(Tokens.radiusMd)),
        content = content,
    )
}
