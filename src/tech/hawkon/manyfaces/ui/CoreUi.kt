package tech.hawkon.manyfaces.ui

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import tech.hawkon.manyfaces.RelayNotificationBuilder
import tech.hawkon.manyfaces.RelayService
import tech.hawkon.manyfaces.Rule
import java.io.File
import java.util.UUID

internal const val INSTALLED_APPS_PERMISSION = "com.android.permission.GET_INSTALLED_APPS"
internal const val REPOSITORY_URL = "https://github.com/HawkonS/ManyFaces"
internal const val RELEASES_PAGE_URL = "https://github.com/HawkonS/ManyFaces/releases"
internal const val LICENSE_URL = "https://github.com/HawkonS/ManyFaces/blob/main/LICENSE"

internal enum class AppScreen { HOME, HISTORY, SETTINGS, HELP, PERMISSIONS, APP_PICKER, RULE_EDITOR }

/** 编辑中的规则；在页面之间切换时由 Compose 状态持有，不会丢掉草稿。 */
internal class RuleDraft(val original: Rule?) {
    val id: String = original?.id ?: UUID.randomUUID().toString()
    var sourcePkg by mutableStateOf(original?.sourcePkg ?: "")
    var sourceLabel by mutableStateOf(original?.sourceLabel ?: "")
    var aliasName by mutableStateOf(original?.aliasName ?: "")
    var logoPath by mutableStateOf(original?.logoPath ?: "")
    val originalLogoPath: String = original?.logoPath ?: ""
    var soundUri by mutableStateOf(
        original?.soundUri ?: RelayNotificationBuilder.SOUND_DEFAULT,
    )
    var vibrate by mutableStateOf(original?.vibrate ?: true)
    var onlyMessage by mutableStateOf(original?.onlyMessage ?: false)
    var scrubSourceName by mutableStateOf(original?.scrubSourceName ?: true)
}

internal fun toast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

internal fun isListenerEnabled(context: Context): Boolean {
    val component = ComponentName(context, RelayService::class.java)
    return try {
        if (Build.VERSION.SDK_INT >= 27) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.isNotificationListenerAccessGranted(component) == true
        } else {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            flat?.contains(component.flattenToString()) == true
        }
    } catch (_: Throwable) {
        false
    }
}

internal fun isNotificationsGranted(context: Context): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.areNotificationsEnabled() == true
    } catch (_: Throwable) {
        false
    }
}

internal fun definesInstalledAppsPermission(context: Context): Boolean {
    return try {
        context.packageManager.getPermissionInfo(INSTALLED_APPS_PERMISSION, 0)
        true
    } catch (_: Throwable) {
        false
    }
}

internal fun hasInstalledAppsPermission(context: Context): Boolean {
    return try {
        ContextCompat.checkSelfPermission(context, INSTALLED_APPS_PERMISSION) ==
            PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }
}

internal fun requestListenerRebind(context: Context) {
    try {
        NotificationListenerService.requestRebind(ComponentName(context, RelayService::class.java))
    } catch (_: Throwable) {
        // 部分系统版本要求用户到设置页重新授权；界面提供入口。
    }
}

internal fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (t: Throwable) {
        toast(context, "无法打开链接：${t.message ?: "未知错误"}")
    }
}

internal fun openSourceApp(context: Context, sourcePkg: String): Boolean {
    if (sourcePkg.isBlank()) return false
    return try {
        val intent = context.packageManager.getLaunchIntentForPackage(sourcePkg) ?: return false
        context.startActivity(intent)
        true
    } catch (_: Throwable) {
        false
    }
}

internal fun openListenerSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    } catch (t: Throwable) {
        toast(context, "无法打开系统设置：${t.message ?: "未知错误"}")
    }
}

internal fun openUsageAccessSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    } catch (t: Throwable) {
        toast(context, "无法打开使用情况访问设置：${t.message ?: "未知错误"}")
        openAppDetails(context)
    }
}

internal fun openAppDetails(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:${context.packageName}")),
        )
    } catch (t: Throwable) {
        toast(context, "无法打开应用信息：${t.message ?: "未知错误"}")
    }
}

internal fun openAppNotificationSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    } catch (t: Throwable) {
        toast(context, "无法打开通知设置：${t.message ?: "未知错误"}")
    }
}

/** 直接打开共用展示渠道的 HyperOS 系统设置页（悬浮通知、锁屏显示等由此控制）。 */
internal fun openSharedChannelSettings(context: Context) {
    try {
        RelayNotificationBuilder.ensureRuleChannel(context, null)
        context.startActivity(
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, RelayNotificationBuilder.displayChannelId()),
        )
    } catch (t: Throwable) {
        // 极少数系统不支持渠道设置 Intent，退回到应用通知管理页。
        openAppNotificationSettings(context)
    }
}

internal fun openNotificationSettings(context: Context) {
    try {
        context.startActivity(Intent("android.settings.NOTIFICATION_SETTINGS"))
    } catch (t: Throwable) {
        toast(context, "无法打开通知设置：${t.message ?: "未知错误"}")
    }
}

internal fun deleteQuietly(path: String?) {
    if (path.isNullOrEmpty()) return
    try {
        val file = File(path)
        if (file.exists()) file.delete()
    } catch (_: Throwable) {
    }
}
