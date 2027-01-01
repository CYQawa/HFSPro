package com.cyq.awa.hfspro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cyq.awa.hfspro.data.DatabaseManager
import com.cyq.awa.hfspro.data.PaperOverview
import com.cyq.awa.hfspro.data.RankSnapshot
import com.cyq.awa.hfspro.data.ScoreFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import java.util.Locale

private val PositiveGreen = Color(0xFF4CAF50)
private val NegativeRed = Color(0xFFF44336)
private val NeutralGray = Color(0xFF757575)

/** 排名详情：完全基于本地快照展示，不请求网络，可删除记录。 */
@Composable
fun RankDetailScreen(
    examId: Long,
    showToast: (String) -> Unit,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onOpenAnswer: (PaperOverview, String?) -> Unit,
) {
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var snapshot by remember { mutableStateOf<RankSnapshot?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(examId) {
        loading = true
        if (examId <= 0L) {
            snapshot = null
            errorMessage = "数据异常：缺少考试记录 ID"
            loading = false
            return@LaunchedEffect
        }
        val saved = withContext(Dispatchers.IO) { DatabaseManager.getRankSnapshot(examId) }
        if (saved == null) {
            snapshot = null
            errorMessage = "该记录不存在或已被删除"
        } else {
            snapshot = saved
            errorMessage = null
        }
        loading = false
    }

    val current = snapshot
    MochiLazyCompactTitleScaffold(
        title = current?.examName?.takeIf { it.isNotBlank() } ?: "排名详情",
        navigationIcon = { MochiBackButton() },
        actions = {
            if (current != null) {
                IconAction(
                    name = "trash-2",
                    description = "删除这条排名记录",
                    onClick = { showDeleteDialog = true },
                )
            }
        },
    ) {
        when {
            loading -> item(key = "loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiActivityIndicator(size = 28.dp)
                }
            }

            errorMessage != null -> item(key = "error") {
                MochiEmptyState(
                    title = "无法查看这条记录",
                    message = errorMessage,
                    icon = {
                        MochiLucideIcon(
                            "circle-alert",
                            tint = MochiTheme.colorScheme.onSurfaceVariant,
                            size = 36.dp,
                        )
                    },
                    modifier = Modifier.padding(top = 48.dp),
                )
            }

            current != null -> {
                item(key = "summary") {
                    RankSummaryCard(current)
                }

                item(key = "overview") {
                    MochiListSection(header = "概况") {
                        MochiListRow(
                            title = "最差的科目",
                            value = current.worstSubject?.takeIf { it.isNotBlank() } ?: "—",
                            leading = {
                                MochiLucideIcon(
                                    "triangle-alert",
                                    tint = MochiTheme.colorScheme.primary,
                                )
                            },
                        )
                    }
                }

                item(key = "defeat") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiListSectionHeader("击败情况")
                        MochiSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MochiTheme.shapes.large,
                            color = MochiDefaults.groupedContainer(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                DefeatRatioRow(
                                    label = "班级",
                                    ratio = current.classDefeatRatio,
                                )
                                DefeatRatioRow(
                                    label = "年段",
                                    ratio = current.gradeDefeatRatio,
                                )
                            }
                        }
                    }
                }

                item(key = "changes") {
                    val scoreRaise = current.scoreRaise
                    val rankRaise = current.rankRaise
                    MochiListSection(header = "进步情况") {
                        MochiListRow(
                            title = "分数变化",
                            subtitle = if (scoreRaise == 0.0) "分数变化：0 分" else null,
                            leading = {
                                MochiLucideIcon(
                                    name = when {
                                        scoreRaise > 0 -> "arrow-up"
                                        scoreRaise < 0 -> "arrow-down"
                                        else -> "minus"
                                    },
                                    tint = when {
                                        scoreRaise > 0 -> PositiveGreen
                                        scoreRaise < 0 -> NegativeRed
                                        else -> NeutralGray
                                    },
                                )
                            },
                            trailing = {
                                Text(
                                    text = when {
                                        scoreRaise > 0 -> "+${ScoreFormat.format(scoreRaise)} 分"
                                        scoreRaise < 0 -> "${ScoreFormat.format(scoreRaise)} 分"
                                        else -> "0 分"
                                    },
                                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = when {
                                        scoreRaise > 0 -> PositiveGreen
                                        scoreRaise < 0 -> NegativeRed
                                        else -> NeutralGray
                                    },
                                )
                            },
                        )
                        MochiListRow(
                            title = "排名变化",
                            subtitle = if (rankRaise == 0) "排名不变" else null,
                            leading = {
                                MochiLucideIcon(
                                    name = when {
                                        rankRaise > 0 -> "arrow-up"
                                        rankRaise < 0 -> "arrow-down"
                                        else -> "minus"
                                    },
                                    tint = when {
                                        rankRaise > 0 -> PositiveGreen
                                        rankRaise < 0 -> NegativeRed
                                        else -> NeutralGray
                                    },
                                )
                            },
                            trailing = {
                                Text(
                                    text = when {
                                        rankRaise > 0 -> "+$rankRaise 名"
                                        rankRaise < 0 -> "$rankRaise 名"
                                        else -> "不变"
                                    },
                                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = when {
                                        rankRaise > 0 -> PositiveGreen
                                        rankRaise < 0 -> NegativeRed
                                        else -> NeutralGray
                                    },
                                )
                            },
                        )
                    }
                }

                item(key = "lost") {
                    MochiListSection(header = "失分分布") {
                        MochiListRow(
                            title = "简单题失分",
                            value = "${ScoreFormat.format(current.simpleLost)} 分",
                            leading = {
                                MochiLucideIcon("circle", tint = MochiTheme.colorScheme.primary, size = 14.dp)
                            },
                        )
                        MochiListRow(
                            title = "中等题失分",
                            value = "${ScoreFormat.format(current.middleLost)} 分",
                            leading = {
                                MochiLucideIcon("circle", tint = MochiTheme.colorScheme.primary, size = 14.dp)
                            },
                        )
                        MochiListRow(
                            title = "难题失分",
                            value = "${ScoreFormat.format(current.hardLost)} 分",
                            leading = {
                                MochiLucideIcon("circle", tint = MochiTheme.colorScheme.primary, size = 14.dp)
                            },
                        )
                    }
                }

                if (current.papers.isNotEmpty()) {
                    item(key = "papers") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MochiListSectionHeader("各学科成绩")
                            SubjectGrid(
                                papers = current.papers,
                                onPaperClick = { paper -> onOpenAnswer(paper, current.examName) },
                            )
                        }
                    }
                }
            }
        }
    }

    ConfirmDialog(
        visible = showDeleteDialog,
        title = "删除这条记录？",
        message = "删除后将无法恢复，历史排名不会再次从服务器获取。",
        confirmLabel = "删除",
        destructive = true,
        onDismiss = { showDeleteDialog = false },
        onConfirm = {
            showDeleteDialog = false
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { DatabaseManager.deleteRankSnapshot(examId) }
                    showToast("已删除")
                    onDeleted()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    showToast("删除失败：${e.message ?: "未知错误"}")
                }
            }
        },
    )
}

@Composable
private fun RankSummaryCard(snapshot: RankSnapshot) {
    MochiSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MochiTheme.shapes.extraLarge,
        color = MochiDefaults.groupedContainer(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScoreRing(
                score = snapshot.score,
                manfen = snapshot.manfen,
                size = 140.dp,
                strokeWidth = 12.dp,
            )
            Text(
                text = snapshot.examName?.takeIf { it.isNotBlank() } ?: "考试 ${snapshot.examId}",
                style = MochiTheme.textStyles.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                MochiLucideIcon(
                    name = "calendar-days",
                    tint = MochiTheme.colorScheme.onSurfaceVariant,
                    size = 15.dp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "考试时间：${formatDateMillis(snapshot.examTime, "—")}",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RankStatTile(
                    label = "班级排名",
                    rank = snapshot.classRank,
                    total = snapshot.classStuNum,
                    icon = "users-round",
                    modifier = Modifier.weight(1f),
                )
                RankStatTile(
                    label = "年段排名",
                    rank = snapshot.gradeRank,
                    total = snapshot.gradeStuNum,
                    icon = "school",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RankStatTile(
    label: String,
    rank: Int,
    total: Int,
    icon: String,
    modifier: Modifier = Modifier,
) {
    MochiSurface(
        modifier = modifier,
        shape = MochiTheme.shapes.large,
        color = MochiTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MochiLucideIcon(
                    name = icon,
                    tint = MochiTheme.colorScheme.primary,
                    size = 15.dp,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = rankText(rank),
                    style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
                Text(
                    text = " / ${countText(total)}",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DefeatRatioRow(label: String, ratio: Double) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${label}击败率",
                style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.Medium),
            )
            Text(
                text = "击败了 ${String.format(Locale.getDefault(), "%.1f", ratio)}% 的同学",
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
        MochiProgressBar(
            progress = (ratio / 100.0).toFloat().coerceIn(0f, 1f),
            height = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
