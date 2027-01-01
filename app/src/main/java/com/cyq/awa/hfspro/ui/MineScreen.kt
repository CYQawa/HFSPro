package com.cyq.awa.hfspro.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cyq.awa.hfspro.data.DatabaseManager
import com.cyq.awa.hfspro.domain.LogHelper
import com.cyq.awa.hfspro.domain.UpdateChecker
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private const val GITHUB_PROJECT_URL = "https://github.com/CYQawa/HFSPro"
private const val GITHUB_ISSUES_URL = "https://github.com/CYQawa/HFSPro/issues"

/** 个人页：应用信息、GitHub、Token、SAF 日志导出与退出登录。 */
@Composable
fun MineScreen(onLoggedOut: () -> Unit) {
    val context = LocalContext.current
    val toast = LocalAppToast.current
    val openUrl = rememberOpenUrl()
    val scope = rememberCoroutineScope()
    val versionName = remember { UpdateChecker.currentVersionName(context) }

    var tokenText by remember { mutableStateOf("") }
    var showTokenDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val exportLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: error("无法打开输出流")
                    output.use { stream -> LogHelper.writeAllLogs(stream) }
                }
            }
            if (result.isSuccess) {
                toast?.show("日志已导出")
            } else {
                val reason = result.exceptionOrNull()?.message ?: "未知错误"
                toast?.show("导出日志失败：$reason")
            }
        }
    }

    MochiLargeTitleScaffold(
        title = "我的",
        subtitle = "账号、日志与关于",
    ) {
        MochiSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = MochiTheme.shapes.extraLarge,
            color = MochiDefaults.groupedContainer(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppBrandMark(size = 64.dp)
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "HFSPro",
                        style = MochiTheme.textStyles.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = "by CYQawa",
                        style = MochiTheme.textStyles.subhead,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (versionName.isNotBlank()) "版本 $versionName" else "非官方好分数客户端",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        MochiListSection(header = "关于") {
            MochiListRow(
                title = "GitHub 项目主页",
                subtitle = "github.com/CYQawa/HFSPro",
                leading = {
                    MochiLucideIcon("code-xml", tint = MochiTheme.colorScheme.primary)
                },
                chevron = true,
                onClick = { openUrl(GITHUB_PROJECT_URL) },
            )
            MochiListRow(
                title = "问题反馈",
                subtitle = "遇到问题时可以附上导出的日志",
                leading = {
                    MochiLucideIcon("bug", tint = MochiTheme.colorScheme.primary)
                },
                chevron = true,
                onClick = { openUrl(GITHUB_ISSUES_URL) },
            )
        }

        MochiListSection(
            header = "账号与数据",
            footer = "Token 与考试记录只保存在本机数据库中，不会上传到第三方服务。",
        ) {
            MochiListRow(
                title = "查看 Token",
                subtitle = "仅保存在本机，请不要发送给他人",
                leading = {
                    MochiLucideIcon("key-round", tint = MochiTheme.colorScheme.primary)
                },
                chevron = true,
                onClick = {
                    scope.launch {
                        tokenText = withContext(Dispatchers.IO) { DatabaseManager.getToken() }.orEmpty()
                        showTokenDialog = true
                    }
                },
            )
            MochiListRow(
                title = "导出日志",
                subtitle = "通过系统文件选择器保存 logcat 与崩溃日志",
                leading = {
                    MochiLucideIcon("scroll-text", tint = MochiTheme.colorScheme.primary)
                },
                chevron = true,
                onClick = {
                    val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date())
                    exportLogLauncher.launch("HFSPro-log-$timestamp.txt")
                },
            )
        }

        MochiListSection(footer = "退出后需要重新登录或输入 Token。") {
            MochiListRow(
                title = "退出登录",
                leading = {
                    MochiLucideIcon("log-out", tint = MochiTheme.colorScheme.error)
                },
                destructive = true,
                onClick = { showLogoutDialog = true },
            )
        }
    }

    MochiDialog(
        visible = showTokenDialog,
        onDismissRequest = { showTokenDialog = false },
        title = "你的 Token",
        message = "仅保存在本机。请不要把 Token 发送给任何人。",
        icon = {
            MochiLucideIcon("key-round", tint = MochiTheme.colorScheme.primary)
        },
        actions = persistentListOf(
            MochiDialogAction("关闭", MochiDialogActionRole.Cancel),
            MochiDialogAction("复制 Token", MochiDialogActionRole.Primary) {
                if (tokenText.isNotBlank()) {
                    val copied = context.copyToClipboard("HFSPro Token", tokenText)
                    toast?.show(if (copied) "已复制到剪贴板" else "复制失败")
                } else {
                    toast?.show("暂无 Token")
                }
            },
        ),
        dismissOnOutsideTap = true,
    ) {
        MochiDialogScrollContent {
            MochiSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = MochiTheme.shapes.medium,
                color = MochiDefaults.groupedContainer(),
            ) {
                Text(
                    text = tokenText.ifBlank { "暂无 Token" },
                    style = MochiTheme.textStyles.footnote.copy(fontFamily = FontFamily.Monospace),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                )
            }
        }
    }

    ConfirmDialog(
        visible = showLogoutDialog,
        title = "确定退出登录？",
        message = "点击确定退出登录。本地已保存的考试和排名记录不会被删除。",
        confirmLabel = "退出登录",
        destructive = true,
        onDismiss = { showLogoutDialog = false },
        onConfirm = {
            showLogoutDialog = false
            scope.launch {
                withContext(Dispatchers.IO) { DatabaseManager.clearToken() }
                onLoggedOut()
            }
        },
    )
}
