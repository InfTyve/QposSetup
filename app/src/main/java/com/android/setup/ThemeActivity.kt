package com.android.setup

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.setup.compose.ui.theme.SetupTheme
import com.android.setup.compose.ui.widget.SetupNextButton
import com.android.setup.compose.ui.widget.SwitchWidget
import com.android.setup.util.DeviceUtils

/**
 * 主题（明暗）页，移植自 LineageOS SetupWizard 的 `ThemeSettingsActivity`。
 *
 * 原版结构：主题预览图 + 深色/浅色分段按钮 + 纯黑背景开关。
 *  - 明暗切换调用 `UiModeManager.setNightModeActivated()`，系统级持久化
 *  - 纯黑背景读写 LineageSettings.Secure.BERRY_BLACK_THEME（"berry_black_theme"）
 *
 * 界面用 Compose 重写，控件换成 Material3 分段按钮，并保留右下角「下一步」。
 */
class ThemeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 低版本没有可靠的系统级明暗切换接口，直接从本页跳过
        if (!DeviceUtils.supportsThemeSwitch()) {
            startActivity(Intent(this, StartActivity::class.java))
            finish()
            return
        }

        enableEdgeToEdge()
        setContent {
            SetupTheme {
                ThemeScreen(
                    onNext = {
                        startActivity(Intent(this, StartActivity::class.java))
                    }
                )
            }
        }
    }
}

@Composable
private fun ThemeScreen(onNext: () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isNight =
        (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    // 纯黑背景写的是 Lineage 的 berry_black_theme，非 Lineage 系统上不显示这个开关
    val isLineageOs = remember { DeviceUtils.isLineageOs() }
    var pureBlack by remember { mutableStateOf(isLineageOs && readPureBlack(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        // 标题区
        Column(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.theme_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            Text(
                text = stringResource(R.string.theme_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ThemePreviewCard()

            // 深色 / 浅色
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                SegmentedButton(
                    selected = isNight,
                    onClick = { applyNightMode(context, true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { SegmentedButtonDefaults.Icon(active = isNight) },
                    label = { Text(stringResource(R.string.theme_mode_dark)) }
                )
                SegmentedButton(
                    selected = !isNight,
                    onClick = { applyNightMode(context, false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { SegmentedButtonDefaults.Icon(active = !isNight) },
                    label = { Text(stringResource(R.string.theme_mode_light)) }
                )
            }

            // 纯黑背景：只有 LineageOS 带 berry_black_theme，其它系统不显示
            if (isLineageOs) {
                SwitchWidget(
                    title = stringResource(R.string.pure_black_theme),
                    description = stringResource(R.string.pure_black_theme_desc),
                    checked = pureBlack,
                    onCheckedChange = { value ->
                        if (writePureBlack(context, value)) {
                            pureBlack = value
                        } else {
                            Toast.makeText(
                                context,
                                R.string.pure_black_theme_failed,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SetupNextButton(
                text = stringResource(R.string.lau_next),
                onClick = onNext
            )
        }
    }
}

/** 主题预览：壁纸 + QS 面板矢量图叠加，和 Lineage 原版一致 */
@Composable
private fun ThemePreviewCard() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(260.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.theme_preview_wallpaper),
                    contentDescription = stringResource(R.string.theme_preview),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Image(
                    painter = painterResource(R.drawable.theme_preview_qs),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 设置读写

/** LineageSettings.Secure.BERRY_BLACK_THEME 的实际键名 */
private const val KEY_BERRY_BLACK_THEME = "berry_black_theme"

private fun readPureBlack(context: Context): Boolean = try {
    Settings.Secure.getInt(context.contentResolver, KEY_BERRY_BLACK_THEME, 0) != 0
} catch (t: Throwable) {
    false
}

private fun writePureBlack(context: Context, enabled: Boolean): Boolean = try {
    Settings.Secure.putInt(
        context.contentResolver,
        KEY_BERRY_BLACK_THEME,
        if (enabled) 1 else 0
    )
} catch (t: Throwable) {
    Log.w(TAG, "write berry_black_theme failed", t)
    false
}

/**
 * 切换系统明暗：优先 `UiModeManager.setNightModeActivated()`（系统级，重启后仍生效），
 * 无权限时退化为应用内夜间模式并重建页面。
 *
 * 该方法是 @SystemApi，编译期 android.jar 里没有，只能反射调用。
 */
private fun applyNightMode(context: Context, night: Boolean) {
    val manager = context.getSystemService(UiModeManager::class.java)

    val applied = try {
        val method = UiModeManager::class.java.getMethod(
            "setNightModeActivated",
            Boolean::class.javaPrimitiveType
        )
        method.invoke(manager, night) as? Boolean ?: false
    } catch (t: Throwable) {
        Log.w(TAG, "setNightModeActivated failed, falling back to app mode", t)
        false
    }

    if (!applied) {
        // 兜底：应用级夜间模式（公开 API），只影响本应用，同样会触发配置变化重建页面
        try {
            manager?.setApplicationNightMode(
                if (night) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
            )
        } catch (t: Throwable) {
            Log.w(TAG, "setApplicationNightMode failed", t)
        }
    }
}

private const val TAG = "ThemeActivity"
