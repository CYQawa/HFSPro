package com.cyq.awa.hfspro.ui

import androidx.compose.runtime.Composable
import com.cyq.awa.hfspro.domain.UpdateInfo
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/** 首页：更新提示与成绩查询入口。 */
@Composable
fun HomeScreen(
    updateInfo: UpdateInfo?,
    onOpenExams: () -> Unit,
    onOpenRanks: () -> Unit,
    onShowUpdate: () -> Unit,
) {
    MochiLazyLargeTitleScaffold(
        title = "HFSPro",
        subtitle = "更好的好分数",
    ) {
        if (updateInfo != null) {
            mochiListSection(key = "update") {
                row(key = "update-row") {
                    MochiListRow(
                        title = "发现新版本 ${updateInfo.latestVersion}",
                        subtitle = "${updateInfo.currentVersion} → ${updateInfo.latestVersion} · 点击查看更新内容",
                        leading = {
                            MochiLucideIcon(
                                "arrow-up-circle",
                                tint = MochiTheme.colorScheme.primary,
                            )
                        },
                        chevron = true,
                        onClick = onShowUpdate,
                    )
                }
            }
        }

        mochiListSection(
            key = "entries",
            header = "成绩查询",
            footer = "数据来自好分数官方接口，仅保存在本机",
        ) {
            row(key = "exams") {
                MochiListRow(
                    title = "考试",
                    subtitle = "查看考试与各科答题卡",
                    leading = {
                        MochiLucideIcon("graduation-cap", tint = MochiTheme.colorScheme.primary)
                    },
                    chevron = true,
                    onClick = onOpenExams,
                )
            }
            row(key = "ranks") {
                MochiListRow(
                    title = "最近考试排名",
                    subtitle = "支持查看最近 7 天考试的详细排名",
                    leading = {
                        MochiLucideIcon("trophy", tint = MochiTheme.colorScheme.primary)
                    },
                    chevron = true,
                    onClick = onOpenRanks,
                )
            }
        }
    }
}
