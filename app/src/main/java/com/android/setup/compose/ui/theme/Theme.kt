package com.android.setup.compose.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val CyanBlue = Color(0xFF00BCD4)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F6AC9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF001257),
    secondary = Color(0xFF5B5D72),
    tertiary = Color(0xFF77536D),
    tertiaryContainer = Color(0xFFFFD7F0),
    onTertiaryContainer = Color(0xFF2C1129),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE2E1EC),
    onSurfaceVariant = Color(0xFF46464F),
    surfaceContainer = Color(0xFFF1EFF7),
    surfaceContainerHigh = Color(0xFFECE6F0),
    surfaceContainerHighest = Color(0xFFE6E1EC),
    surfaceBright = Color(0xFFFBF8FF),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1B1B21),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9C3FF),
    onPrimary = Color(0xFF182778),
    primaryContainer = Color(0xFF344792),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFFC5C5DD),
    tertiary = Color(0xFFE5BAD8),
    tertiaryContainer = Color(0xFF5C3B53),
    onTertiaryContainer = Color(0xFFFFD7F0),
    surface = Color(0xFF131318),
    onSurface = Color(0xFFE4E1E9),
    surfaceVariant = Color(0xFF46464F),
    onSurfaceVariant = Color(0xFFC6C6D0),
    surfaceContainer = Color(0xFF1E1E23),
    surfaceContainerHigh = Color(0xFF2B2A31),
    surfaceContainerHighest = Color(0xFF37363E),
    surfaceBright = Color(0xFF3A3A40),
    background = Color(0xFF131318),
    onBackground = Color(0xFFE4E1E9),
)

/**
 * 全局主题。
 *
 * 这里比常规写法多包了一层 [Surface]。原因：Compose 的 `LocalContentColor`
 * 默认值是**黑色**，如果只把内容放进 `MaterialTheme`，那些没有显式写 `color`
 * 的 Text 在深色模式下就会「黑底黑字」。外层 Surface 统一铺 `background`
 * 背景并给出 `onBackground` 文字色，页面里带 alpha 的卡片（contentColorFor
 * 取不到对应值时）也能正确继承。
 */
@Composable
fun SetupTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
    ) {
        // 不写 fillMaxSize：Preference 里的 ComposeView 也要复用这个主题，
        // 撑满会把列表项顶成整屏高；页面根布局本身是 fillMaxSize，Surface 自然铺满。
        Surface(
            color = colorScheme.background,
            contentColor = colorScheme.onBackground,
            content = content,
        )
    }
}
