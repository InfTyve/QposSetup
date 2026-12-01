package com.android.setup.compose.ui.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.android.setup.widget.NextButton

/**
 * 把 XML 里的 [NextButton] 包进 Compose，保证 Compose 页面与 XML 页面的
 * 「下一步」按钮完全一致（同样的最小尺寸、箭头位置与主题色）。
 *
 * @param text 按钮文案，语言切换后会通过 update 重新赋值
 * @param onClick 点击回调
 */
@Composable
fun SetupNextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            NextButton(ctx).apply {
                setText(text)
                setOnClickListener { onClick() }
            }
        },
        update = { it.text = text },
    )
}
