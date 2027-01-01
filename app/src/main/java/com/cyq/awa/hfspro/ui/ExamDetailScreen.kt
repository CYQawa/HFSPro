package com.cyq.awa.hfspro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cyq.awa.hfspro.data.ApiClient
import com.cyq.awa.hfspro.data.DatabaseManager
import com.cyq.awa.hfspro.data.ExamItem
import com.cyq.awa.hfspro.data.ExamOverviewData
import com.cyq.awa.hfspro.data.NetworkErrors
import com.cyq.awa.hfspro.data.PaperOverview
import com.cyq.awa.hfspro.data.ScoreFormat
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.chart.MochiBarChart
import ui.feice.mochi.chart.MochiChartPoint
import ui.feice.mochi.chart.MochiSectorChart
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import kotlin.math.roundToInt

private enum class ChartKind { ScorePie, PercentBar }

/** 考试详情：总分与排名、学科卡片、得分分布扇形图与得分率柱状图，图表可点击全屏放大。 */
@Composable
fun ExamDetailScreen(
    examId: Long,
    onBack: () -> Unit,
    onOpenAnswer: (PaperOverview, String?) -> Unit,
) {
    var loading by remember { mutableStateOf(true) }
    var payload by remember { mutableStateOf<ExamOverviewData?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<MessageDialogState?>(null) }
    var zoomChart by remember { mutableStateOf<ChartKind?>(null) }

    LaunchedEffect(examId, retryKey) {
        loading = true
        payload = null
        errorMessage = null
        try {
            val response = ApiClient.authService.getExamOverview(examId)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val data = body.data
                if (body.isSuccess && data != null) {
                    payload = data
                    withContext(Dispatchers.IO) {
                        runCatching {
                            DatabaseManager.insertOrUpdateExam(
                                ExamItem(examId, data.name, data.timeInMillis, isNetwork = false),
                            )
                        }
                    }
                } else {
                    val message = if (body.isSuccess) {
                        "数据异常：考试详情为空"
                    } else {
                        "请求失败: ${body.msg}\ncode: ${body.code}"
                    }
                    errorMessage = message
                    dialog = MessageDialogState("请求失败", message)
                }
            } else if (!response.isSuccessful) {
                val message = "服务器错误: ${response.code()}"
                errorMessage = message
                dialog = MessageDialogState("请求失败", message)
            } else {
                val message = "数据异常：考试详情为空"
                errorMessage = message
                dialog = MessageDialogState("请求失败", message)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = NetworkErrors.describe(e)
            errorMessage = message
            dialog = MessageDialogState("请求失败", message)
        } finally {
            loading = false
        }
    }

    val current = payload
    val papers = current?.papers?.filterNotNull().orEmpty()

    MochiLazyCompactTitleScaffold(
        title = current?.name?.takeIf { it.isNotBlank() } ?: "考试详情",
        subtitle = current?.let { formatDateMillis(it.timeInMillis, "时间未知") } ?: "examId $examId",
        navigationIcon = { MochiBackButton() },
        actions = {
            IconAction(
                name = "refresh-cw",
                description = "刷新考试详情",
                enabled = !loading,
                onClick = { retryKey++ },
            )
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
                    title = "无法加载考试详情",
                    message = errorMessage,
                    icon = {
                        MochiLucideIcon(
                            "cloud-off",
                            tint = MochiTheme.colorScheme.onSurfaceVariant,
                            size = 36.dp,
                        )
                    },
                    action = {
                        MochiButton(onClick = { retryKey++ }) {
                            Text("重试")
                        }
                    },
                    modifier = Modifier.padding(top = 48.dp),
                )
            }

            current != null -> {
                item(key = "summary") {
                    ExamSummaryCard(current, examId)
                }

                if (papers.isNotEmpty()) {
                    item(key = "pie-chart") {
                        ChartCard(
                            title = "各学科得分分布",
                            hint = "点击放大",
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(250.dp),
                            ) {
                                ScorePieChart(
                                    papers = papers,
                                    totalScore = current.score,
                                    modifier = Modifier.fillMaxWidth().height(250.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable(onClickLabel = "放大查看各学科得分分布") {
                                            zoomChart = ChartKind.ScorePie
                                        },
                                )
                            }
                        }
                    }

                    item(key = "bar-chart") {
                        ChartCard(
                            title = "各学科得分百分比",
                            hint = "点击放大",
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(260.dp),
                            ) {
                                PercentBarChart(
                                    papers = papers,
                                    modifier = Modifier.fillMaxWidth().height(260.dp).padding(
                                        start = 8.dp,
                                        end = 12.dp,
                                        top = 12.dp,
                                        bottom = 8.dp,
                                    ),
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable(onClickLabel = "放大查看各学科得分百分比") {
                                            zoomChart = ChartKind.PercentBar
                                        },
                                )
                            }
                        }
                    }

                    item(key = "subjects") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MochiListSectionHeader("各学科成绩")
                            SubjectGrid(
                                papers = papers,
                                onPaperClick = { paper -> onOpenAnswer(paper, current.name) },
                            )
                            Text(
                                text = "点击学科卡片可查看原卷与答题卡",
                                style = MochiTheme.textStyles.footnote,
                                color = MochiTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                } else {
                    item(key = "no-papers") {
                        MochiEmptyState(
                            title = "暂无学科成绩",
                            message = "这场考试没有返回各学科的成绩明细。",
                            icon = {
                                MochiLucideIcon(
                                    "book-open",
                                    tint = MochiTheme.colorScheme.onSurfaceVariant,
                                    size = 36.dp,
                                )
                            },
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }
            }
        }
    }

    zoomChart?.let { kind ->
        if (current != null && papers.isNotEmpty()) {
            FullscreenChartDialog(
                kind = kind,
                papers = papers,
                totalScore = current.score,
                examName = current.name,
                onDismiss = { zoomChart = null },
            )
        }
    }

    MessageDialog(dialog, onDismiss = { dialog = null })
}

@Composable
private fun ExamSummaryCard(data: ExamOverviewData, examId: Long) {
    val gradeRank = data.curGradeRank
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
                score = data.score,
                manfen = data.manfen,
                size = 150.dp,
                strokeWidth = 12.dp,
            )
            Text(
                text = data.name?.takeIf { it.isNotBlank() } ?: "考试 $examId",
                style = MochiTheme.textStyles.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
            )
            Text(
                text = "考试时间：${formatDateMillis(data.timeInMillis, "—")}",
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            MochiSurface(
                modifier = Modifier.padding(top = 2.dp),
                shape = MochiTheme.shapes.full,
                color = if (gradeRank != null) {
                    MochiTheme.colorScheme.primaryContainer
                } else {
                    MochiTheme.colorScheme.errorContainer
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiLucideIcon(
                        name = if (gradeRank != null) "award" else "circle-alert",
                        tint = if (gradeRank != null) {
                            MochiTheme.colorScheme.onPrimaryContainer
                        } else {
                            MochiTheme.colorScheme.onErrorContainer
                        },
                        size = 17.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (gradeRank != null) {
                            "年段排名：第 $gradeRank 名"
                        } else {
                            "本场考试无法获取排名！"
                        },
                        style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.Medium),
                        color = if (gradeRank != null) {
                            MochiTheme.colorScheme.onPrimaryContainer
                        } else {
                            MochiTheme.colorScheme.onErrorContainer
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartCard(
    title: String,
    hint: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MochiTheme.textStyles.navTitle,
                color = MochiTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = hint,
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(4.dp))
                MochiLucideIcon(
                    name = "maximize-2",
                    tint = MochiTheme.colorScheme.primary,
                    size = 14.dp,
                )
            }
        }
        MochiSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = MochiTheme.shapes.extraLarge,
            color = MochiDefaults.groupedContainer(),
        ) {
            content()
        }
    }
}

@Composable
private fun ScorePieChart(
    papers: List<PaperOverview>,
    totalScore: Double,
    modifier: Modifier = Modifier,
) {
    val points = remember(papers) {
        papers.map { paper ->
            MochiChartPoint(
                label = paper.subject?.takeIf { it.isNotBlank() } ?: "学科",
                value = paper.score.toFloat(),
            )
        }.toImmutableList()
    }
    MochiSectorChart(
        points = points,
        modifier = modifier,
        valueFormatter = { value -> ScoreFormat.format(value.toDouble()) },
        centerContent = { selected ->
            val index = selected?.takeIf { it in papers.indices }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (index != null) {
                        papers[index].subject?.takeIf { it.isNotBlank() } ?: "学科"
                    } else {
                        "总得分"
                    },
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = ScoreFormat.format(
                            if (index != null) papers[index].score else totalScore,
                        ),
                        style = MochiTheme.textStyles.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                    )
                    Text(
                        text = if (index != null) {
                            " / ${ScoreFormat.format(papers[index].manfen)}"
                        } else {
                            " 分"
                        },
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        },
    )
}

@Composable
private fun PercentBarChart(
    papers: List<PaperOverview>,
    modifier: Modifier = Modifier,
) {
    val points = remember(papers) {
        papers.map { paper ->
            val percent = if (paper.manfen > 0.0) {
                ((paper.score / paper.manfen) * 100.0).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
            MochiChartPoint(
                label = paper.subject?.takeIf { it.isNotBlank() } ?: "学科",
                value = percent.toFloat(),
            )
        }.toImmutableList()
    }
    MochiBarChart(
        points = points,
        modifier = modifier,
        valueFormatter = { value -> "${value.roundToInt()}%" },
        axisValueFormatter = { value -> "${value.roundToInt()}%" },
        yTickCount = 5,
    )
}

@Composable
private fun FullscreenChartDialog(
    kind: ChartKind,
    papers: List<PaperOverview>,
    totalScore: Double,
    examName: String?,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (kind == ChartKind.ScorePie) "各学科得分分布" else "各学科得分百分比",
                            style = MochiTheme.textStyles.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        if (!examName.isNullOrBlank()) {
                            Text(
                                text = examName,
                                style = MochiTheme.textStyles.footnote,
                                color = MochiTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    MochiSurface(
                        onClick = onDismiss,
                        shape = MochiTheme.shapes.full,
                        color = MochiDefaults.groupedContainer(),
                    ) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            MochiLucideIcon(
                                name = "x",
                                contentDescription = "关闭图表放大视图",
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (kind == ChartKind.ScorePie) {
                        ScorePieChart(
                            papers = papers,
                            totalScore = totalScore,
                            modifier = Modifier.fillMaxWidth().height(380.dp),
                        )
                    } else {
                        PercentBarChart(
                            papers = papers,
                            modifier = Modifier.fillMaxWidth().height(400.dp).padding(horizontal = 4.dp),
                        )
                    }
                }

                Text(
                    text = if (kind == ChartKind.ScorePie) {
                        "扇区面积代表各学科得分，中心显示总得分或当前选中的学科"
                    } else {
                        "柱高为得分率：学科得分 ÷ 学科满分，四舍五入到整数百分比"
                    },
                    style = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
