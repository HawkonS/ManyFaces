package tech.hawkon.manyfaces.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import tech.hawkon.manyfaces.ForwardHistoryStore
import tech.hawkon.manyfaces.IconUtils
import tech.hawkon.manyfaces.R
import tech.hawkon.manyfaces.Rule
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
internal fun HistoryScreen(
    entries: List<ForwardHistoryStore.Entry>,
    rules: List<Rule>,
    onClear: () -> Unit,
    onOpenEntry: (ForwardHistoryStore.Entry) -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    if (entries.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
            Surface(
                modifier = Modifier.size(68.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.History,
                        null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "还没有转发记录",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "发送测试或收到新的通知后，转发过的内容会显示在这里。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            }
            HistoryFooter()
        }
        return
    }

    var bySource by rememberSaveable { mutableStateOf(true) }
    var expandedSources by remember { mutableStateOf(setOf<String>()) }
    var expandedDays by remember { mutableStateOf(setOf<Long>()) }
    val visuals = remember(entries, rules) { buildHistoryVisuals(entries, rules) }
    val daySections = remember(entries) { buildDateSections(entries) }
    val sourceSections = remember(entries, visuals) { buildSourceSections(entries, visuals) }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        item(key = "summary") {
            HistorySummary(entries = entries, onClearClick = { confirmClear = true })
        }
        item(key = "grouping") {
            HistoryGroupingRow(bySource = bySource, onSelect = { bySource = it })
        }
        if (bySource) {
            sourceSections.forEach { section ->
                item(key = "source-${section.key}") {
                    val expanded = section.key in expandedSources
                    HistorySourceGroup(
                        section = section,
                        visuals = visuals,
                        expanded = expanded,
                        onToggle = {
                            expandedSources = if (expanded) {
                                expandedSources - section.key
                            } else {
                                expandedSources + section.key
                            }
                        },
                        onOpenEntry = onOpenEntry,
                    )
                }
            }
        } else {
            daySections.forEach { section ->
                item(key = "day-${section.dayStart}") {
                    if (section.entries.size == 1) {
                        val entry = section.entries.first()
                        HistorySingleCard(
                            entry = entry,
                            logoPath = visuals[entry.id]?.logoPath.orEmpty(),
                            showDate = false,
                            onClick = { onOpenEntry(entry) },
                        )
                    } else {
                        val expanded = section.dayStart in expandedDays
                        HistoryDayGroup(
                            section = section,
                            visuals = visuals,
                            expanded = expanded,
                            onToggle = {
                                expandedDays = if (expanded) {
                                    expandedDays - section.dayStart
                                } else {
                                    expandedDays + section.dayStart
                                }
                            },
                            onOpenEntry = onOpenEntry,
                        )
                    }
                }
            }
        }
        }
        HistoryFooter()
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空转发记录？") },
            text = { Text("清空后无法恢复，不会影响规则和已发送的通知。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClear()
                    },
                ) {
                    Text("清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun HistoryFooter() {
    Text(
        "最多保留最近 ${ForwardHistoryStore.MAX_ENTRIES} 条，清空后无法恢复。",
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun HistorySummary(
    entries: List<ForwardHistoryStore.Entry>,
    onClearClick: () -> Unit,
) {
    val latest = entries.firstOrNull()?.timestamp ?: 0L
    val latestText = if (latest > 0L) "最近 ${formatHistoryLatest(latest)}" else "暂无记录时间"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .14f),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.History,
                    null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "最近转发 ${entries.size} 条记录",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    latestText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = onClearClick,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Text("清空")
            }
        }
    }
}

@Composable
private fun HistoryGroupingRow(bySource: Boolean, onSelect: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "分组",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        GroupingChip(label = "按时间", selected = !bySource) { onSelect(false) }
        GroupingChip(label = "按来源", selected = bySource) { onSelect(true) }
    }
}

@Composable
private fun GroupingChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Surface(
        modifier = Modifier.clip(shape).clickable(onClick = onClick),
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = if (selected) null else BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f),
        ),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun HistoryDayHeader(
    label: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 12.dp, top = 15.dp, bottom = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.DateRange,
                null,
                modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "$count 条",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = if (expanded) "收起分组" else "展开分组",
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistorySourceHeader(
    label: String,
    count: Int,
    logoPath: String,
    sourcePkg: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenSource: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).clickable(onClick = onOpenSource),
            contentAlignment = Alignment.Center,
        ) {
            HistorySourceAppLogo(
                sourcePkg = sourcePkg,
                modifier = Modifier.size(36.dp),
            )
        }
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HistoryLogo(logoPath = logoPath, size = 36.dp, corner = 11.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "$count 条",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "收起分组" else "展开分组",
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistorySourceGroup(
    section: HistorySourceSection,
    visuals: Map<String, HistoryVisual>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenEntry: (ForwardHistoryStore.Entry) -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = .38f),
        ),
    ) {
        Column(Modifier.fillMaxWidth()) {
            HistorySourceHeader(
                label = section.label,
                count = section.entries.size,
                logoPath = section.logoPath,
                sourcePkg = visuals[section.entries.first().id]?.sourcePkg.orEmpty(),
                expanded = expanded,
                onToggle = onToggle,
                onOpenSource = { onOpenEntry(section.entries.first()) },
            )
            if (expanded) {
                HistoryGroupDivider()
                section.entries.forEachIndexed { index, entry ->
                    HistoryRecordRow(
                        entry = entry,
                        logoPath = visuals[entry.id]?.logoPath.orEmpty(),
                        showDate = true,
                        onClick = { onOpenEntry(entry) },
                        showSourceIdentity = false,
                    )
                    if (index < section.entries.lastIndex) HistoryGroupDivider(inset = true)
                }
            }
        }
    }
}

@Composable
private fun HistoryDayGroup(
    section: HistoryDaySection,
    visuals: Map<String, HistoryVisual>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenEntry: (ForwardHistoryStore.Entry) -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = .38f),
        ),
    ) {
        Column(Modifier.fillMaxWidth()) {
            HistoryDayHeader(
                label = section.label,
                count = section.entries.size,
                expanded = expanded,
                onToggle = onToggle,
            )
            if (expanded) {
                HistoryGroupDivider()
                section.entries.forEachIndexed { index, entry ->
                    HistoryRecordRow(
                        entry = entry,
                        logoPath = visuals[entry.id]?.logoPath.orEmpty(),
                        showDate = false,
                        onClick = { onOpenEntry(entry) },
                        showSourceIdentity = true,
                    )
                    if (index < section.entries.lastIndex) HistoryGroupDivider(inset = true)
                }
            }
        }
    }
}

@Composable
private fun HistorySingleCard(
    entry: ForwardHistoryStore.Entry,
    logoPath: String,
    showDate: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = .38f),
        ),
    ) {
        HistoryRecordRow(
            entry = entry,
            logoPath = logoPath,
            showDate = showDate,
            onClick = onClick,
            showSourceIdentity = true,
        )
    }
}

@Composable
private fun HistoryGroupDivider(inset: Boolean = false) {
    HorizontalDivider(
        modifier = Modifier.fillMaxWidth().padding(
            start = if (inset) 16.dp else 0.dp,
            end = if (inset) 16.dp else 0.dp,
        ),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f),
    )
}

@Composable
private fun HistoryTestBadge() {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Text(
            "测试",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

@Composable
private fun HistoryRecordRow(
    entry: ForwardHistoryStore.Entry,
    logoPath: String,
    showDate: Boolean,
    onClick: () -> Unit,
    showSourceIdentity: Boolean,
) {
    val alias = entry.aliasName.trim().ifEmpty { "千面" }
    val title = entry.title.trim()
    val text = entry.text.trim()

    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (showSourceIdentity) 14.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (showSourceIdentity) 9.dp else 6.dp),
    ) {
        if (showSourceIdentity) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HistoryLogo(logoPath = logoPath, size = 32.dp, corner = 10.dp)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            alias,
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (entry.test) {
                            Spacer(Modifier.width(7.dp))
                            HistoryTestBadge()
                        }
                    }
                    Text(
                        if (showDate) {
                            formatHistoryTime(entry.timestamp)
                        } else {
                            formatHistoryClock(entry.timestamp)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = "打开来源 App",
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (showDate) {
                        formatHistoryTime(entry.timestamp)
                    } else {
                        formatHistoryClock(entry.timestamp)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (entry.test) {
                    Spacer(Modifier.width(7.dp))
                    HistoryTestBadge()
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = "打开来源 App",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
        }
        if (title.isNotEmpty()) {
            Text(
                title,
                style = if (showSourceIdentity) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.titleSmall
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (text.isNotEmpty()) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else if (text.isNotEmpty()) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                "（无内容）",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryLogo(logoPath: String, size: Dp, corner: Dp) {
    val context = LocalContext.current
    val bitmap = remember(logoPath) {
        if (logoPath.isBlank()) {
            null
        } else {
            val temp = Rule().apply { this.logoPath = logoPath }
            runCatching { IconUtils.loadLogo(context, temp, 160) }.getOrNull()?.asImageBitmap()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap,
            contentDescription = null,
            modifier = Modifier.size(size).clip(RoundedCornerShape(corner)),
        )
    } else {
        Image(
            painterResource(R.drawable.ic_app_logo),
            contentDescription = null,
            modifier = Modifier.size(size).clip(RoundedCornerShape(corner)),
        )
    }
}

@Composable
private fun HistorySourceAppLogo(sourcePkg: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(sourcePkg) {
        if (sourcePkg.isBlank()) {
            null
        } else {
            runCatching {
                context.packageManager.getApplicationIcon(sourcePkg).toBitmap(96, 96).asImageBitmap()
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap,
            contentDescription = "打开来源 App",
            modifier = modifier.clip(RoundedCornerShape(11.dp)),
        )
    } else {
        Box(
            modifier.clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Apps,
                contentDescription = "打开来源 App",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class HistoryDaySection(
    val dayStart: Long,
    val label: String,
    val entries: List<ForwardHistoryStore.Entry>,
)

private data class HistorySourceSection(
    val key: String,
    val label: String,
    val logoPath: String,
    val entries: List<ForwardHistoryStore.Entry>,
)

private data class HistoryVisual(
    val sourceKey: String,
    val label: String,
    val logoPath: String,
    val sourcePkg: String,
)

private fun buildHistoryVisuals(
    entries: List<ForwardHistoryStore.Entry>,
    rules: List<Rule>,
): Map<String, HistoryVisual> {
    val map = LinkedHashMap<String, HistoryVisual>()
    for (entry in entries) {
        val sourcePkg = entry.sourcePkg.trim()
        var rule = if (sourcePkg.isEmpty()) {
            null
        } else {
            rules.firstOrNull { it.sourcePkg.trim() == sourcePkg }
        }
        if (rule == null) {
            val alias = entry.aliasName.trim()
            if (alias.isNotEmpty()) {
                val matches = rules.filter { it.aliasName.trim() == alias }
                val packages = matches.map { it.sourcePkg.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                if (packages.size == 1) {
                    rule = matches.firstOrNull { it.sourcePkg.trim() == packages[0] }
                }
            }
        }
        val label = rule?.aliasName?.trim().orEmpty()
            .ifEmpty { entry.aliasName.trim().ifEmpty { "千面" } }
        val sourceKey = rule?.sourcePkg?.trim().orEmpty()
            .ifEmpty { entry.sourcePkg.trim() }
            .ifEmpty { "alias:$label" }
        val visualSourcePkg = rule?.sourcePkg?.trim().orEmpty()
            .ifEmpty { entry.sourcePkg.trim() }
        map[entry.id] = HistoryVisual(
            sourceKey = sourceKey,
            label = label,
            logoPath = rule?.logoPath.orEmpty(),
            sourcePkg = visualSourcePkg,
        )
    }
    return map
}

private fun buildDateSections(
    entries: List<ForwardHistoryStore.Entry>,
): List<HistoryDaySection> {
    val today = startOfDay(System.currentTimeMillis())
    val yesterday = Calendar.getInstance().apply {
        timeInMillis = today
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis
    val byDay = LinkedHashMap<Long, MutableList<ForwardHistoryStore.Entry>>()
    for (entry in entries) {
        val day = startOfDay(entry.timestamp)
        byDay.getOrPut(day) { mutableListOf() }.add(entry)
    }
    return byDay.map { (day, list) ->
        HistoryDaySection(dayStart = day, label = dayLabel(day, today, yesterday), entries = list)
    }
}

private fun buildSourceSections(
    entries: List<ForwardHistoryStore.Entry>,
    visuals: Map<String, HistoryVisual>,
): List<HistorySourceSection> {
    val bySource = LinkedHashMap<String, MutableList<ForwardHistoryStore.Entry>>()
    for (entry in entries) {
        val key = visuals[entry.id]?.sourceKey ?: entry.aliasName.ifBlank { "千面" }
        bySource.getOrPut(key) { mutableListOf() }.add(entry)
    }
    return bySource.map { (key, list) ->
        val visual = visuals[list.firstOrNull()?.id]
        HistorySourceSection(
            key = key,
            label = visual?.label ?: "千面",
            logoPath = visual?.logoPath.orEmpty(),
            entries = list,
        )
    }
}

private fun dayLabel(day: Long, today: Long, yesterday: Long): String {
    if (day == today) return "今天"
    if (day == yesterday) return "昨天"
    val calendar = Calendar.getInstance().apply { timeInMillis = day }
    val formatter = if (calendar.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)) {
        SimpleDateFormat("M月d日 E", Locale.CHINA)
    } else {
        SimpleDateFormat("yyyy年M月d日", Locale.CHINA)
    }
    return formatter.format(Date(day))
}

private fun startOfDay(timestamp: Long): Long {
    if (timestamp <= 0L) return 0L
    return Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun formatHistoryTime(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
    val sameDay = sameYear && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val pattern = when {
        sameDay -> "HH:mm"
        sameYear -> "MM-dd HH:mm"
        else -> "yyyy-MM-dd HH:mm"
    }
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
}

private fun formatHistoryLatest(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestamp }
    val pattern = if (now.get(Calendar.YEAR) == then.get(Calendar.YEAR)) {
        "MM-dd HH:mm"
    } else {
        "yyyy-MM-dd HH:mm"
    }
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
}

private fun formatHistoryClock(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
}
