package com.android.setup

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.LocaleList
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.android.internal.app.LocaleHelper
import com.android.internal.app.LocalePicker
import com.android.internal.app.LocaleStore
import com.android.setup.compose.ui.theme.SetupTheme
import com.android.setup.compose.ui.widget.SetupNextButton
import com.android.setup.compose.ui.widget.StickyShapeFirst
import com.android.setup.compose.ui.widget.StickyShapeLast
import com.android.setup.compose.ui.widget.StickyShapeMiddle
import com.android.setup.compose.ui.widget.StickyShapeSingle
import com.android.setup.util.DeviceUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/**
 * 语言选择页，移植自 LineageOS SetupWizard 的 `LocaleActivity`。
 *
 * 与原版的对应关系：
 *  - 数据源同为 `LocaleStore.getLevelLocales()`（顶级语言 → 地区二级列表）
 *  - 排序同为 `LocaleHelper.LocaleInfoComparator`
 *  - 「建议」与「全部语言」分组同原版
 *  - 选中后走 `LocalePicker.updateLocales()` 做系统级持久化
 *
 * 差异：界面用 Compose 重写以贴合本项目风格；原版选完直接 nextAction，
 * 这里保留页面并提供右下角「下一步」进入 [ThemeActivity]。
 */
class LauActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SetupTheme {
                LocaleScreen(
                    onNext = {
                        // 主题页依赖 API 31 的夜间模式接口，低版本直接进入下一页
                        val next = if (DeviceUtils.supportsThemeSwitch()) {
                            ThemeActivity::class.java
                        } else {
                            StartActivity::class.java
                        }
                        startActivity(Intent(this, next))
                    }
                )
            }
        }
    }
}

/** 列表中的一行：顶级语言或某个语言的地区 */
private data class LocaleEntry(
    val id: String,
    val label: String,
    val locale: Locale,
    val info: LocaleStore.LocaleInfo?,
    val hasChildren: Boolean,
    val suggested: Boolean,
)

/** 一次加载的结果：父语言名（二级页标题用）+ 当前层级的条目 */
private data class LocaleLevel(
    val parentLabel: String?,
    val entries: List<LocaleEntry>,
)

@Composable
private fun LocaleScreen(onNext: () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    // 语言变化后系统会重建 Activity，这里也用语言标签作为重新加载的 key
    val localeKey = configuration.locales.toLanguageTags()

    var parentId by rememberSaveable { mutableStateOf<String?>(null) }
    var parentLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var level by remember { mutableStateOf(LocaleLevel(null, emptyList())) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(parentId, localeKey) {
        loading = true
        level = withContext(Dispatchers.IO) { loadLevel(context, parentId) }
        loading = false
    }

    // 地区页按返回键回到语言列表，而不是直接退出引导
    BackHandler(enabled = parentId != null) {
        parentId = null
        parentLabel = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        LocaleHeader(
            parentLabel = if (parentId != null) parentLabel else null,
            onBack = {
                parentId = null
                parentLabel = null
            }
        )

        Box(modifier = Modifier.weight(1f)) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).size(32.dp)
                )
            } else {
                LocaleList(
                    level = level,
                    isRegionLevel = parentId != null,
                    onEntryClick = { entry ->
                        if (parentId == null && entry.hasChildren) {
                            parentLabel = entry.label
                            parentId = entry.id
                        } else if (!applyLocale(context, entry.locale)) {
                            Toast.makeText(
                                context,
                                R.string.lau_apply_failed,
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

@Composable
private fun LocaleHeader(parentLabel: String?, onBack: () -> Unit) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 24.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (parentLabel != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.lau_back)
                    )
                }
            } else {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_language),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = parentLabel ?: stringResource(R.string.lau_title),
                style = MaterialTheme.typography.headlineSmall
            )
        }
        Text(
            text = stringResource(R.string.lau_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp)
        )
    }
}

@Composable
private fun LocaleList(
    level: LocaleLevel,
    isRegionLevel: Boolean,
    onEntryClick: (LocaleEntry) -> Unit,
) {
    // 只点亮一个条目：先精确匹配当前 Locale，再退化为同语种的无地区项
    val current = Locale.getDefault()
    val selectedId = remember(level.entries, current) {
        level.entries.firstOrNull {
            it.locale.toLanguageTag().equals(current.toLanguageTag(), ignoreCase = true)
        }?.id ?: level.entries.firstOrNull {
            it.locale.language == current.language &&
                it.locale.country.isEmpty() &&
                it.locale.script.isEmpty()
        }?.id
    }

    LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp)) {
        if (isRegionLevel) {
            itemsIndexed(level.entries, key = { _, entry -> entry.id }) { index, entry ->
                LocaleRow(
                    entry = entry,
                    selected = entry.id == selectedId,
                    shape = stickyShape(index, level.entries.size),
                    onClick = { onEntryClick(entry) }
                )
            }
        } else {
            val suggested = level.entries.filter { it.suggested }
            val others = level.entries.filterNot { it.suggested }

            if (suggested.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.lau_suggested)) }
                itemsIndexed(suggested, key = { _, entry -> entry.id }) { index, entry ->
                    LocaleRow(
                        entry = entry,
                        selected = entry.id == selectedId,
                        shape = stickyShape(index, suggested.size),
                        onClick = { onEntryClick(entry) }
                    )
                }
            }
            if (others.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.lau_all)) }
                itemsIndexed(others, key = { _, entry -> entry.id }) { index, entry ->
                    LocaleRow(
                        entry = entry,
                        selected = entry.id == selectedId,
                        shape = stickyShape(index, others.size),
                        onClick = { onEntryClick(entry) }
                    )
                }
            }
        }
    }
}

/** 同一组内的卡片首尾相连：首项只圆上角、末项只圆下角、中间直角 */
private fun stickyShape(index: Int, count: Int): Shape = when {
    count <= 1 -> StickyShapeSingle
    index == 0 -> StickyShapeFirst
    index == count - 1 -> StickyShapeLast
    else -> StickyShapeMiddle
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 6.dp)
    )
}

@Composable
private fun LocaleRow(
    entry: LocaleEntry,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        // 显式给 contentColor：带 alpha 的颜色 contentColorFor 推不出来，会退回黑色
        color = if (selected) colorScheme.secondaryContainer else colorScheme.surfaceContainerHigh,
        contentColor = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
        shape = shape,
        // 垂直方向不留间距，相邻行自然连成整张卡片
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            if (entry.hasChildren) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 数据

/**
 * 加载指定层级。优先使用平台 `LocaleStore`（与 LineageOS SetupWizard 同源），
 * 隐藏 API 不可用时依次退化为 `LocalePicker` 适配器、`Locale.getAvailableLocales()`。
 */
private fun loadLevel(context: Context, parentId: String?): LocaleLevel {
    val fromStore = runCatching { loadFromStore(context, parentId) }.getOrNull()
    if (fromStore != null && fromStore.entries.isNotEmpty()) return fromStore

    return LocaleLevel(null, loadFromPicker(context))
}

private fun loadFromStore(context: Context, parentId: String?): LocaleLevel {
    val top = LocaleStore.getLevelLocales(context, emptySet<String>(), null, true)
        .filterNot { isPseudoLocale(it.locale) }
    if (top.isEmpty()) return LocaleLevel(null, emptyList())

    val parent = parentId?.let { id -> top.firstOrNull { it.id == id } }
    val level = LocaleStore.getLevelLocales(context, emptySet<String>(), parent, true)
        .filterNot { isPseudoLocale(it.locale) }
    if (level.isEmpty()) return LocaleLevel(null, emptyList())

    val isTop = parent == null
    val sorted = level.sortedWith(
        LocaleHelper.LocaleInfoComparator(Locale.getDefault(), !isTop)
    )

    val entries = sorted.map { info ->
        LocaleEntry(
            id = info.id ?: info.locale.toLanguageTag(),
            // 地区层只显示国家名，语言层显示语言本名
            label = if (isTop) {
                info.fullNameNative ?: info.locale.getDisplayName(info.locale)
            } else {
                countryNameOf(info)
            },
            locale = info.locale,
            info = info,
            hasChildren = isTop && childCount(context, info) > 1,
            suggested = isTop && isSuggested(info),
        )
    }
    return LocaleLevel(parent?.fullNameNative, entries)
}

/** 该语言下有几个地区；用于决定是否显示「>」并可进入二级页 */
private fun childCount(context: Context, info: LocaleStore.LocaleInfo): Int = try {
    LocaleStore.getLevelLocales(context, emptySet<String>(), info, true).size
} catch (t: Throwable) {
    0
}

/**
 * 与 LocaleList.isPseudoLocale 判定一致：
 * en-XA（伪语言）与 ar-XB（双向文本测试）是系统预置的测试语言，不应出现在列表里。
 */
private fun isPseudoLocale(locale: Locale): Boolean =
    (locale.language == "en" && locale.country == "XA") ||
        (locale.language == "ar" && locale.country == "XB")

/** LocaleInfo#isSuggested() 是包级私有，只能反射调用 */
private fun isSuggested(info: LocaleStore.LocaleInfo): Boolean = try {
    val method = LocaleStore.LocaleInfo::class.java.getDeclaredMethod("isSuggested")
    method.isAccessible = true
    method.invoke(info) as Boolean
} catch (t: Throwable) {
    false
}

/** LocaleInfo#getFullCountryNameNative() 是包级私有，只能反射调用 */
private fun countryNameOf(info: LocaleStore.LocaleInfo): String = try {
    val method = LocaleStore.LocaleInfo::class.java
        .getDeclaredMethod("getFullCountryNameNative")
    method.isAccessible = true
    method.invoke(info) as? String ?: info.fullNameNative
} catch (t: Throwable) {
    info.fullNameNative
}

/** 兜底一：LocalePicker 的适配器（系统语言列表，label 已本地化） */
private fun loadFromPicker(context: Context): List<LocaleEntry> {
    val entries = mutableListOf<LocaleEntry>()
    runCatching {
        val adapter = LocalePicker.constructAdapter(
            context,
            R.layout.item_locale_picker,
            R.id.locale
        )
        for (i in 0 until adapter.count) {
            val info = adapter.getItem(i) ?: continue
            val locale = info.locale ?: continue
            if (isPseudoLocale(locale)) continue
            entries.add(
                LocaleEntry(
                    id = locale.toLanguageTag(),
                    label = info.label ?: locale.getDisplayName(locale),
                    locale = locale,
                    info = null,
                    hasChildren = false,
                    suggested = false,
                )
            )
        }
    }
    if (entries.isNotEmpty()) return entries

    // 兜底二：Java 自带语言表
    val display = Locale.getDefault()
    val collator = Collator.getInstance(display)
    val all = Locale.getAvailableLocales()
        .filter {
            it.language.isNotEmpty() &&
                !it.language.equals("und", true) &&
                !isPseudoLocale(it)
        }
        .distinctBy { it.toLanguageTag() }

    return all
        .map { locale ->
            LocaleEntry(
                id = locale.toLanguageTag(),
                label = locale.getDisplayName(display),
                locale = locale,
                info = null,
                hasChildren = false,
                suggested = false,
            )
        }
        .sortedWith { a, b -> collator.compare(a.label, b.label) }
}

/**
 * 应用语言：走与 LineageOS SetupWizard 相同的 `LocalePicker.updateLocales()`，
 * 由系统写入持久化配置；没有系统权限时退化为应用内语言并重建页面。
 */
private fun applyLocale(context: Context, locale: Locale): Boolean {
    return try {
        LocalePicker.updateLocales(LocaleList(locale))
        true
    } catch (t: Throwable) {
        Log.w(TAG, "updateLocales failed, falling back to in-app locale", t)
        try {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.create(locale))
            (context as? Activity)?.recreate()
            true
        } catch (t2: Throwable) {
            Log.w(TAG, "in-app locale failed", t2)
            false
        }
    }
}

private const val TAG = "LauActivity"
