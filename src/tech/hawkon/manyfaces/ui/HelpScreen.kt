package tech.hawkon.manyfaces.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tech.hawkon.manyfaces.BuildConfig

@Composable
internal fun HelpScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        SettingsGroup("通知显示") {
            HelpText(
                "在系统通知管理中，千面只有一个「千面通知」展示渠道。如果通知被收进「更多通知」，展开通知栏并点开「更多通知」，长按这条千面通知，点「不收纳」图标按钮，再点确定。设置一次后，千面的通知会直接显示在通知中心。",
            )
            HelpText(
                "锁屏与悬浮通知还需在系统里为「千面通知」渠道开启；可在「设置 → 使用前准备」点「渠道设置」直接打开这个系统页。",
            )
        }
        SettingsGroup("提醒与渠道") {
            HelpText(
                "每条规则独立名称、LOGO、提示音和振动，由 App 在转发时按规则播放，无需在系统渠道里开启声音或振动。系统只负责展示：首次安装或清除数据后，请到系统通知管理 → 千面 → 通知类别 →「千面通知」中打开「悬浮通知」和「在锁定屏幕上 → 显示通知及其内容」；以后新增规则会共用这个渠道。",
            )
        }
        SettingsGroup("自动清理") {
            HelpText(
                "从桌面直接打开来源 App 后，千面会清掉该来源的转发通知；前提是已在「设置 → 使用前准备 → 使用情况访问」中允许千面。点击任意一条千面通知仍会立即清理对应来源的通知。",
            )
        }
        SettingsGroup("隐私与更新") {
            HelpText(
                "只有检查更新时才会访问 GitHub；规则、LOGO、通知内容与转发记录都只保存在本机。底部「记录」可查看或清空最近转发，最多保留 200 条；记录里的来源 App 包名只用于点击记录跳转，旧记录会按显示名称匹配当前规则。",
            )
            HelpText("版本 ${BuildConfig.VERSION_NAME} · Apache-2.0")
        }
    }
}

@Composable
private fun HelpText(text: String) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
