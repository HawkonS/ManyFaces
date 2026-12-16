package tech.hawkon.manyfaces.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun PermissionsScreen(
    listenerEnabled: Boolean,
    notificationsEnabled: Boolean,
    usageAccessGranted: Boolean,
    installedAppsDefined: Boolean,
    installedAppsGranted: Boolean,
    onOpenListener: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestInstalledApps: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onRecheck: () -> Unit,
) {
    val ready = listenerEnabled && notificationsEnabled && usageAccessGranted &&
        (!installedAppsDefined || installedAppsGranted)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (ready) "权限已就绪" else "开启使用前权限",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (ready) "千面已经可以读取并重新发出通知。"
                else "开启下面的权限后，千面才能接管通知。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f)),
        ) {
            Column {
                PermissionItem(
                    title = "通知使用权",
                    detail = "读取来源通知，并改写成千面通知",
                    granted = listenerEnabled,
                    onClick = onOpenListener,
                )
                HorizontalDivider(
                    Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f),
                )
                PermissionItem(
                    title = "发送通知",
                    detail = "允许千面在通知栏与锁屏发出通知",
                    granted = notificationsEnabled,
                    onClick = onRequestNotifications,
                )
                HorizontalDivider(
                    Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f),
                )
                PermissionItem(
                    title = "使用情况访问",
                    detail = "从桌面直接打开来源 App 后，自动清理对应的千面通知",
                    granted = usageAccessGranted,
                    onClick = onRequestUsageAccess,
                )
                if (installedAppsDefined) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f),
                    )
                    PermissionItem(
                        title = "获取应用列表",
                        detail = "添加规则时列出手机上已安装的应用",
                        granted = installedAppsGranted,
                        onClick = onRequestInstalledApps,
                    )
                }
            }
        }

        SettingsGroup("澎湃 OS 额外设置") {
            SettingsCard {
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "应用信息 → 权限管理 → 其他权限：开启「锁屏显示」和「后台弹出界面」。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "设置 → 通知 → 锁屏通知：选择「显示默认对话和已设为静音的对话」。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "通知类别 →「千面通知」：首次安装后打开「悬浮通知」和「在锁定屏幕上 → 显示通知及其内容」。声音和振动由 App 按规则自行播放，系统渠道里显示「无 / 关」是正常的。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "通知被收进「更多通知」：展开通知栏 → 长按一条「千面」通知 → 点图标按钮「不收纳」→ 确定。设置一次后，千面的通知会直接显示在通知中心。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenAppDetails,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("应用信息") }
                        OutlinedButton(
                            onClick = onOpenChannelSettings,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("渠道设置") }
                    }
                }
            }
        }

        Button(
            onClick = onRecheck,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            shape = RoundedCornerShape(16.dp),
        ) { Text(if (ready) "返回工作台" else "重新检查") }

        Text(
            "部分系统设置不会立即生效，开启后回到本页即可重新检查。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PermissionItem(
    title: String,
    detail: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                if (granted) "已开启" else "未开启",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.secondary,
            )
            Icon(
                if (granted) Icons.Outlined.Check else Icons.Outlined.ChevronRight,
                null,
                modifier = Modifier.size(18.dp),
                tint = if (granted) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
