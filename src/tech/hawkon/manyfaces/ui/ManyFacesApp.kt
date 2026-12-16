package tech.hawkon.manyfaces.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import tech.hawkon.manyfaces.BuildConfig
import tech.hawkon.manyfaces.ForwardHistoryStore
import tech.hawkon.manyfaces.IconUtils
import tech.hawkon.manyfaces.R
import tech.hawkon.manyfaces.RelayNotificationBuilder
import tech.hawkon.manyfaces.RelayService
import tech.hawkon.manyfaces.Rule
import tech.hawkon.manyfaces.RuleStore
import tech.hawkon.manyfaces.UsageAccess
import tech.hawkon.manyfaces.updates.UpdateHost
import tech.hawkon.manyfaces.updates.UpdateSettingsRow
import tech.hawkon.manyfaces.updates.UpdateViewModel

@Composable
fun ManyFacesApp(
    updates: UpdateViewModel,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var refreshTick by remember { mutableIntStateOf(0) }
    var historyTick by remember { mutableIntStateOf(0) }
    var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var draft by remember { mutableStateOf<RuleDraft?>(null) }
    var showThemeDialog by remember { mutableStateOf(false) }

    val versionKey = resumeTick + refreshTick
    val listenerEnabled = remember(versionKey) { isListenerEnabled(context) }
    val notificationsEnabled = remember(versionKey) { isNotificationsGranted(context) }
    val usageAccessGranted = remember(versionKey) { UsageAccess.isGranted(context) }
    val installedAppsDefined = remember { definesInstalledAppsPermission(context) }
    val installedAppsGranted = remember(versionKey) {
        !installedAppsDefined || hasInstalledAppsPermission(context)
    }
    val masterEnabled = remember(versionKey) { RuleStore.isMasterEnabled(context) }
    val ready = listenerEnabled && notificationsEnabled && usageAccessGranted && installedAppsGranted
    val rules = remember(versionKey) { RuleStore.loadRules(context) }
    val history = remember(versionKey, historyTick) { ForwardHistoryStore.load(context) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                historyTick++
            }
        }
        val filter = IntentFilter(ForwardHistoryStore.ACTION_CHANGED)
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshTick++
        toast(
            context,
            if (granted) "已允许发送通知" else "未允许发送通知，转发不会生效",
        )
    }

    val askNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAppNotificationSettings(context)
        }
    }
    val installedAppsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        refreshTick++
    }
    val askInstalledAppsPermission: () -> Unit = {
        if (installedAppsDefined && !hasInstalledAppsPermission(context)) {
            installedAppsPermission.launch(INSTALLED_APPS_PERMISSION)
        } else {
            openAppDetails(context)
        }
    }

    val sendTest: (Rule) -> Unit = { rule ->
        if (!isNotificationsGranted(context)) {
            toast(context, "请先允许发送通知")
            askNotificationPermission()
        } else {
            try {
                RelayNotificationBuilder.postTest(context, rule)
                toast(context, "已发送测试通知，请下拉通知栏查看")
            } catch (t: Throwable) {
                toast(context, "发送测试失败：${t.message ?: "未知错误"}")
            }
        }
    }

    val toggleRule: (Rule, Boolean) -> Unit = { rule, checked ->
        val fresh = RuleStore.findById(context, rule.id)
        if (fresh != null) {
            fresh.enabled = checked
            RuleStore.saveRule(context, fresh)
            refreshTick++
        }
    }

    val deleteRule: (Rule) -> Unit = { rule ->
        RuleStore.deleteRule(context, rule.id)
        RelayNotificationBuilder.deleteRuleChannels(context, rule)
        deleteQuietly(rule.logoPath)
        toast(context, "已删除")
        refreshTick++
    }

    val saveDraft: () -> Unit = save@{
        val d = draft ?: return@save
        val pkg = d.sourcePkg.trim()
        if (pkg.isEmpty()) {
            toast(context, "请先选择要监听的 App")
            return@save
        }
        val name = d.aliasName.trim()
        if (name.isEmpty()) {
            toast(context, "请填写显示名称")
            return@save
        }
        val clash = RuleStore.findRuleBySource(context, pkg)
        if (clash != null && clash.id != d.id) {
            toast(context, "已经有一条监听这个 App 的规则，请直接编辑它")
            return@save
        }
        val r = d.original ?: Rule()
        r.id = d.id
        r.sourcePkg = pkg
        r.sourceLabel = d.sourceLabel.ifBlank { pkg }
        r.aliasName = name
        r.logoPath = d.logoPath
        r.onlyMessage = d.onlyMessage
        r.soundUri = d.soundUri ?: RelayNotificationBuilder.SOUND_DEFAULT
        r.vibrate = d.vibrate
        r.scrubSourceName = d.scrubSourceName
        if (d.original == null) r.enabled = true
        RuleStore.saveRule(context, r)
        RelayNotificationBuilder.ensureRuleChannel(context, r)
        if (d.originalLogoPath.isNotEmpty() && d.originalLogoPath != d.logoPath) {
            deleteQuietly(d.originalLogoPath)
        }
        toast(context, "已保存")
        refreshTick++
        draft = null
        screen = AppScreen.HOME
    }

    val deleteDraft: () -> Unit = {
        val d = draft
        if (d != null) {
            RuleStore.deleteRule(context, d.id)
            d.original?.let { RelayNotificationBuilder.deleteRuleChannels(context, it) }
            deleteQuietly(d.originalLogoPath)
            deleteQuietly(d.logoPath)
            toast(context, "已删除")
            refreshTick++
            draft = null
            screen = AppScreen.HOME
        }
    }

    val navigateBack: () -> Unit = {
        when (screen) {
            AppScreen.APP_PICKER -> screen = AppScreen.RULE_EDITOR
            AppScreen.RULE_EDITOR -> {
                draft = null
                screen = AppScreen.HOME
            }
            else -> screen = AppScreen.HOME
        }
    }

    LaunchedEffect(resumeTick) {
        if (isListenerEnabled(context) && !RelayService.isConnected()) requestListenerRebind(context)
    }
    LaunchedEffect(screen, draft) {
        if ((screen == AppScreen.RULE_EDITOR || screen == AppScreen.APP_PICKER) && draft == null) {
            screen = AppScreen.HOME
        }
    }

    UpdateHost(updates)
    BackHandler(enabled = screen != AppScreen.HOME) { navigateBack() }

    val title = when (screen) {
        AppScreen.HOME -> "千面 ManyFaces"
        AppScreen.HISTORY -> "记录"
        AppScreen.SETTINGS -> "设置"
        AppScreen.HELP -> "使用说明"
        AppScreen.PERMISSIONS -> "使用前准备"
        AppScreen.APP_PICKER -> "选择应用"
        AppScreen.RULE_EDITOR -> if (draft?.original != null) "编辑规则" else "添加规则"
    }
    val showBack = screen == AppScreen.HELP || screen == AppScreen.PERMISSIONS ||
        screen == AppScreen.APP_PICKER || screen == AppScreen.RULE_EDITOR
    val showStatus = screen == AppScreen.HOME || screen == AppScreen.HISTORY ||
        screen == AppScreen.SETTINGS
    val pill = when {
        !ready -> Triple(
            "开启权限",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        masterEnabled && rules.isNotEmpty() -> Triple(
            "转发中",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        else -> Triple(
            "准备就绪",
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.secondary,
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = title,
                showBack = showBack,
                onBack = navigateBack,
                pill = pill.takeIf { showStatus },
                onStatus = { screen = AppScreen.PERMISSIONS },
            )
        },
        bottomBar = {
            when (screen) {
                AppScreen.HOME -> Column {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Button(
                            onClick = {
                                draft = RuleDraft(null)
                                screen = AppScreen.RULE_EDITOR
                            },
                            modifier = Modifier.fillMaxWidth().padding(
                                start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp,
                            ).height(52.dp),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("添加规则")
                        }
                    }
                    AppBottomBar(screen) { screen = it }
                }
                AppScreen.HISTORY, AppScreen.SETTINGS -> AppBottomBar(screen) { screen = it }
                AppScreen.RULE_EDITOR -> Surface(color = MaterialTheme.colorScheme.surface) {
                    Button(
                        onClick = saveDraft,
                        modifier = Modifier.fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                    ) { Text("保存规则") }
                }
                else -> Unit
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (screen) {
                AppScreen.HOME -> HomeScreen(
                    rules = rules,
                    masterEnabled = masterEnabled,
                    onMasterChange = { enabled ->
                        RuleStore.setMasterEnabled(context, enabled)
                        if (!enabled) RelayNotificationBuilder.cancelTest(context)
                        toast(context, if (enabled) "已开启通知转发" else "已关闭通知转发")
                        refreshTick++
                    },
                    onAdd = {
                        draft = RuleDraft(null)
                        screen = AppScreen.RULE_EDITOR
                    },
                    onEdit = { rule ->
                        draft = RuleDraft(rule)
                        screen = AppScreen.RULE_EDITOR
                    },
                    onTest = sendTest,
                    onToggle = toggleRule,
                    onDelete = deleteRule,
                )
                AppScreen.HISTORY -> HistoryScreen(
                    entries = history,
                    rules = rules,
                    onClear = {
                        ForwardHistoryStore.clear(context)
                        historyTick++
                        toast(context, "已清空转发记录")
                    },
                    onOpenEntry = { entry ->
                        val sourcePkg = ForwardHistoryStore.resolveSourcePkg(context, entry)
                        if (!openSourceApp(context, sourcePkg)) {
                            toast(context, "找不到来源 App，可能已卸载")
                        }
                    },
                )
                AppScreen.SETTINGS -> SettingsScreen(
                    themeMode = themeMode,
                    onThemeClick = { showThemeDialog = true },
                    ready = ready,
                    onPermissions = { screen = AppScreen.PERMISSIONS },
                    onHelp = { screen = AppScreen.HELP },
                    updates = updates,
                )
                AppScreen.HELP -> HelpScreen()
                AppScreen.PERMISSIONS -> PermissionsScreen(
                    listenerEnabled = listenerEnabled,
                    notificationsEnabled = notificationsEnabled,
                    usageAccessGranted = usageAccessGranted,
                    installedAppsDefined = installedAppsDefined,
                    installedAppsGranted = installedAppsGranted,
                    onOpenListener = { openListenerSettings(context) },
                    onRequestNotifications = askNotificationPermission,
                    onRequestUsageAccess = { openUsageAccessSettings(context) },
                    onRequestInstalledApps = askInstalledAppsPermission,
                    onOpenAppDetails = { openAppDetails(context) },
                    onOpenChannelSettings = { openSharedChannelSettings(context) },
                    onRecheck = {
                        refreshTick++
                        if (ready) screen = AppScreen.HOME
                    },
                )
                AppScreen.APP_PICKER -> AppPickerScreen { pkg, label ->
                    draft?.let {
                        it.sourcePkg = pkg
                        it.sourceLabel = label
                        if (it.aliasName.isBlank()) it.aliasName = label
                    }
                    screen = AppScreen.RULE_EDITOR
                }
                AppScreen.RULE_EDITOR -> draft?.let { current ->
                    RuleEditorScreen(
                        draft = current,
                        onPickSource = { screen = AppScreen.APP_PICKER },
                        onSave = saveDraft,
                        onDelete = deleteDraft,
                    )
                }
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("外观") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RadioButton(
                                selected = themeMode == mode,
                                onClick = null,
                            )
                            Text(mode.label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("关闭") }
            },
        )
    }
}

@Composable
private fun AppTopBar(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    pill: Triple<String, Color, Color>?,
    onStatus: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (showBack) 0.dp else 2.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBack) {
                IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回")
                }
                Spacer(Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (pill != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = pill.second,
                    modifier = Modifier.clickable(onClick = onStatus),
                ) {
                    Text(
                        pill.first,
                        Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = pill.third,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppBottomBar(
    screen: AppScreen,
    onSelect: (AppScreen) -> Unit,
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        NavigationBarItem(
            selected = screen == AppScreen.HOME,
            onClick = { onSelect(AppScreen.HOME) },
            icon = { Icon(Icons.Outlined.Notifications, null) },
            label = { Text("规则") },
        )
        NavigationBarItem(
            selected = screen == AppScreen.HISTORY,
            onClick = { onSelect(AppScreen.HISTORY) },
            icon = { Icon(Icons.Outlined.History, null) },
            label = { Text("记录") },
        )
        NavigationBarItem(
            selected = screen == AppScreen.SETTINGS,
            onClick = { onSelect(AppScreen.SETTINGS) },
            icon = { Icon(Icons.Outlined.Settings, null) },
            label = { Text("设置") },
        )
    }
}

@Composable
private fun HomeScreen(
    rules: List<Rule>,
    masterEnabled: Boolean,
    onMasterChange: (Boolean) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Rule) -> Unit,
    onTest: (Rule) -> Unit,
    onToggle: (Rule, Boolean) -> Unit,
    onDelete: (Rule) -> Unit,
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<Rule?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(22.dp),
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
                            Icons.Outlined.Notifications,
                            null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "通知转发",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (masterEnabled) "总开关已开启" else "总开关已关闭",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .78f),
                        )
                    }
                    Switch(
                        checked = masterEnabled,
                        onCheckedChange = onMasterChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedTrackColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            checkedBorderColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            uncheckedTrackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .28f),
                            uncheckedBorderColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .55f),
                        ),
                    )
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "转发规则",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (rules.isEmpty()) "暂无" else "${rules.size} 条",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (rules.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier.size(56.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(26.dp))
                        }
                        Text(
                            "还没有转发规则",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "选择要监听的 App，再设置显示的\n名称和 LOGO。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = onAdd,
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("添加第一条规则") }
                    }
                }
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                RuleCard(
                    rule = rule,
                    onEdit = { onEdit(rule) },
                    onTest = { onTest(rule) },
                    onToggle = { checked -> onToggle(rule, checked) },
                    onDelete = { pendingDelete = rule },
                )
            }
        }
    }
    pendingDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除规则") },
            text = {
                Text("删除后，来自「${rule.sourceLabel.ifBlank { rule.sourcePkg }}」的新通知将恢复原样显示。")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDelete(rule)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun RuleCard(
    rule: Rule,
    onEdit: () -> Unit,
    onTest: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val logo = remember(rule.logoPath, rule.id) {
        if (rule.logoPath.isBlank()) null
        else runCatching { IconUtils.loadLogo(context, rule, 160) }.getOrNull()?.asImageBitmap()
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (logo != null) {
                    Image(
                        logo,
                        contentDescription = null,
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)),
                    )
                } else {
                    Image(
                        painterResource(R.drawable.ic_app_logo),
                        contentDescription = null,
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)),
                    )
                }
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        rule.aliasName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "监听 " + rule.sourceLabel.ifBlank { rule.sourcePkg } +
                            (if (rule.onlyMessage) " · 仅消息类" else "") +
                            (if (!rule.enabled) " · 已停用" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "提示音：" + RelayNotificationBuilder.describeSound(context, rule.soundUri) +
                            " · 振动：" + (if (rule.vibrate) "开" else "关"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(checked = rule.enabled, onCheckedChange = onToggle)
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onEdit) { Text("编辑") }
                TextButton(onClick = onTest) { Text("发送测试") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        "删除",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeClick: () -> Unit,
    ready: Boolean,
    onPermissions: () -> Unit,
    onHelp: () -> Unit,
    updates: UpdateViewModel,
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            SettingsGroup("通用") {
                SettingsRow(
                    title = "使用前准备",
                    value = if (ready) "准备就绪" else "需开启",
                    icon = Icons.Outlined.Security,
                    onClick = onPermissions,
                )
                SettingsRow(
                    title = "外观",
                    value = themeMode.label,
                    icon = Icons.Outlined.Palette,
                    onClick = onThemeClick,
                )
            }
            SettingsGroup("关于") {
                SettingsRow(
                    title = "开源仓库",
                    value = "GitHub",
                    icon = Icons.Outlined.Code,
                    onClick = { openUrl(context, REPOSITORY_URL) },
                )
                UpdateSettingsRow(updates)
                SettingsRow(
                    title = "使用说明",
                    value = "",
                    icon = Icons.Outlined.Info,
                    onClick = onHelp,
                )
            }
        }
        Text(
            "仅供学习、研究与测试 · 请遵守法律法规及平台规则",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
