package tech.hawkon.manyfaces.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

private data class AppChoice(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap?,
)

@Composable
internal fun AppPickerScreen(onPick: (String, String) -> Unit) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppChoice>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val definesPermission = remember { definesInstalledAppsPermission(context) }
    var permissionGranted by remember {
        mutableStateOf(!definesPermission || hasInstalledAppsPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        permissionGranted = hasInstalledAppsPermission(context)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
                permissionGranted = !definesPermission || hasInstalledAppsPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (definesPermission && !hasInstalledAppsPermission(context)) {
            permissionLauncher.launch(INSTALLED_APPS_PERMISSION)
        }
    }

    LaunchedEffect(permissionGranted, resumeTick) {
        if (!permissionGranted) {
            apps = emptyList()
            return@LaunchedEffect
        }
        apps = null
        loadError = null
        try {
            apps = withContext(Dispatchers.IO) { loadInstalledApps(context) }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            loadError = t.javaClass.simpleName + (t.message?.let { "：$it" } ?: "")
        }
    }

    val list = apps
    val filtered = list?.filter { app ->
        val q = query.trim().lowercase(Locale.ROOT)
        q.isEmpty() || app.label.lowercase(Locale.ROOT).contains(q) ||
            app.pkg.lowercase(Locale.ROOT).contains(q)
    }.orEmpty()

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 6.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索应用名称或包名") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        if (!permissionGranted) {
            AppListMessage(
                title = "需要「获取应用列表」权限",
                detail = "部分系统需要此权限才能列出已安装的应用。授权后即可搜索选择。",
                actionLabel = "重新请求权限",
                onAction = { permissionLauncher.launch(INSTALLED_APPS_PERMISSION) },
                secondaryLabel = "打开应用信息",
                onSecondary = { openAppDetails(context) },
            )
        } else if (list == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp))
            Text(
                "正在加载应用列表…",
                modifier = Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                if (loadError != null) "读取应用列表失败"
                else "共 ${list.size} 个应用，当前显示 ${filtered.size} 个",
                modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (loadError != null) {
                Text(
                    "读取应用列表失败：\n$loadError",
                    modifier = Modifier.padding(top = 20.dp),
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (list.isEmpty() && definesPermission) {
                AppListMessage(
                    title = "没有读出应用列表",
                    detail = "Android 权限已开启，但系统的「获取应用列表」可能仍在询问。请到应用信息 → 权限管理 → 获取应用列表，设为「允许」，返回后会自动重新加载。",
                    actionLabel = "打开应用信息",
                    onAction = { openAppDetails(context) },
                    secondaryLabel = "重新检查",
                    onSecondary = {
                        permissionGranted = hasInstalledAppsPermission(context)
                        resumeTick++
                    },
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(filtered, key = { it.pkg }) { app ->
                        AppRow(app) { onPick(app.pkg, app.label) }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f),
                        )
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                "没有找到匹配的应用",
                                modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: AppChoice, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (app.icon != null) {
            Image(
                app.icon,
                contentDescription = null,
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)),
            )
        } else {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Apps, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                app.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                app.pkg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Outlined.ChevronRight,
            null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .65f),
        )
    }
}

@Composable
private fun AppListMessage(
    title: String,
    detail: String,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f)),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(actionLabel) }
            TextButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth()) {
                Text(secondaryLabel)
            }
        }
    }
}

private fun loadInstalledApps(context: Context): List<AppChoice> {
    val pm = context.packageManager
    val self = context.packageName
    val result = ArrayList<AppChoice>()
    val installed: List<ApplicationInfo> = pm.getInstalledApplications(0)
    for (ai in installed) {
        val pkg = ai.packageName
        if (pkg.isNullOrEmpty() || pkg == self) continue
        val rawLabel = runCatching { ai.loadLabel(pm)?.toString()?.trim() }
            .getOrNull()
            .takeUnless { it.isNullOrEmpty() } ?: pkg
        val bitmap = runCatching {
            ai.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
        result.add(AppChoice(pkg, rawLabel, bitmap))
    }
    val collator = Collator.getInstance(Locale.getDefault())
    result.sortWith { a, b ->
        val c = collator.compare(a.label, b.label)
        if (c != 0) c else a.pkg.compareTo(b.pkg)
    }
    return result
}
