package com.cyq.awa.hfspro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private const val ISSUES_URL = "https://github.com/CYQawa/HFSPro/issues"

/** 崩溃页：只展示并复制崩溃信息，保持极简、可读。 */
@Composable
fun CrashScreen(crashInfo: String) {
    val context = LocalContext.current
    val toast = LocalAppToast.current
    val openUrl = rememberOpenUrl()

    fun copyCrashInfo() {
        if (context.copyToClipboard("崩溃信息", crashInfo)) {
            toast?.show("已复制到剪贴板")
        } else {
            toast?.show("复制失败")
        }
    }

    MochiLargeTitleScaffold(
        title = "应用崩溃了",
        subtitle = "很抱歉，HFSPro 遇到了一个错误",
        actions = {
            IconAction(
                name = "copy",
                description = "复制崩溃信息",
                onClick = { copyCrashInfo() },
            )
        },
    ) {
        MochiSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = MochiTheme.shapes.large,
            color = MochiTheme.colorScheme.errorContainer,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MochiLucideIcon(
                    name = "triangle-alert",
                    tint = MochiTheme.colorScheme.onErrorContainer,
                    size = 24.dp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "你可以这样告诉我们",
                        style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = MochiTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = "复制下面的崩溃信息，附在 GitHub Issues 中。如果问题可以复现，请顺便写下当时正在进行的操作。",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MochiButton(
                onClick = { copyCrashInfo() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                MochiLucideIcon(
                    name = "copy",
                    tint = LocalContentColor.current,
                    size = 18.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text("复制崩溃信息")
            }
            MochiButton(
                onClick = { openUrl(ISSUES_URL) },
                style = MochiButtonStyle.Tonal,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MochiLucideIcon(
                    name = "external-link",
                    tint = LocalContentColor.current,
                    size = 18.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text("前往 GitHub Issues 反馈")
            }
        }

        MochiSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = MochiTheme.shapes.large,
            color = MochiDefaults.groupedContainer(),
        ) {
            SelectionContainer {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "崩溃详情",
                        style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = crashInfo,
                        style = MochiTheme.textStyles.footnote.copy(fontFamily = FontFamily.Monospace),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
