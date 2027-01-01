package com.cyq.awa.hfspro.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cyq.awa.hfspro.data.ApiClient
import com.cyq.awa.hfspro.data.DatabaseManager
import com.cyq.awa.hfspro.data.ExamOverviewData
import com.cyq.awa.hfspro.data.LastExamData
import com.cyq.awa.hfspro.data.NetworkErrors
import com.cyq.awa.hfspro.data.RankSnapshot
import com.cyq.awa.hfspro.data.ScoreFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/** 最近考试数据 + 考试详情合成一条排名快照，字段对应原项目 RankListActivity。 */
internal fun buildRankSnapshot(lastExam: LastExamData, overview: ExamOverviewData): RankSnapshot {
    val name = overview.name
    val extend = lastExam.extend
    return RankSnapshot(
        examId = lastExam.examId,
        examName = if (name.isNullOrBlank()) "考试 ${lastExam.examId}" else name,
        examTime = overview.timeInMillis,
        score = overview.score,
        manfen = overview.manfen,
        classRank = extend?.classRank ?: 0,
        classStuNum = extend?.classStuNum ?: 0,
        gradeRank = extend?.gradeRank ?: 0,
        gradeStuNum = extend?.gradeStuNum ?: 0,
        classDefeatRatio = extend?.classDefeatRatio ?: 0.0,
        gradeDefeatRatio = extend?.gradeDefeatRatio ?: 0.0,
        scoreRaise = lastExam.scoreRaise,
        rankRaise = lastExam.rankRaise,
        simpleLost = lastExam.simpleQuestionLostScores,
        middleLost = lastExam.middleQuestionLostScores,
        hardLost = lastExam.hardQuestionLostScores,
        worstSubject = lastExam.worstSubjectText,
        papers = overview.papers.orEmpty(),
        savedAt = System.currentTimeMillis(),
    )
}

/** 最近考试排名历史：先展示本地快照，再静默向服务器刷新 7 天内的最新排名。 */
@Composable
fun RankListScreen(
    showToast: (String) -> Unit,
    reloadKey: Int,
    onBack: () -> Unit,
    onOpenRank: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<RankSnapshot>>(emptyList()) }
    var initialLoading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }

    suspend fun refreshFromNetwork() {
        if (refreshing) return
        refreshing = true
        try {
            val lastResponse = ApiClient.authService.getLastExam()
            val lastBody = lastResponse.body()
            val lastExam = if (lastResponse.isSuccessful && lastBody != null && lastBody.isSuccess) {
                lastBody.data
            } else {
                null
            }
            if (lastExam == null) {
                if (items.isNotEmpty()) showToast("在线数据不可用，已显示本地记录")
                return
            }

            val overviewResponse = ApiClient.authService.getExamOverview(lastExam.examId)
            val overviewBody = overviewResponse.body()
            val overview = if (overviewResponse.isSuccessful && overviewBody != null && overviewBody.isSuccess) {
                overviewBody.data
            } else {
                null
            }
            if (overview == null) {
                if (items.isNotEmpty()) showToast("在线数据不可用，已显示本地记录")
                return
            }

            val snapshot = buildRankSnapshot(lastExam, overview)
            try {
                withContext(Dispatchers.IO) { DatabaseManager.saveRankSnapshot(snapshot) }
                items = withContext(Dispatchers.IO) { DatabaseManager.getAllRankSnapshots() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (items.isNotEmpty()) showToast("保存记录失败")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (items.isNotEmpty()) showToast("刷新失败：${NetworkErrors.describe(e)}")
        } finally {
            refreshing = false
        }
    }

    // 本地记录优先渲染，保证没有网络时也能立刻看到历史记录；删除记录返回后 reloadKey 会变化，重新读库。
    LaunchedEffect(reloadKey) {
        items = withContext(Dispatchers.IO) { DatabaseManager.getAllRankSnapshots() }
        initialLoading = false
    }

    // 首次进入只自动刷新一次，之后通过下拉或右上角刷新。
    LaunchedEffect(Unit) {
        refreshFromNetwork()
    }

    MochiLazyCompactTitleScaffold(
        title = "最近考试排名",
        navigationIcon = { MochiBackButton() },
        actions = {
            IconAction(
                name = "refresh-cw",
                description = "刷新最近考试排名",
                enabled = !refreshing,
                onClick = { scope.launch { refreshFromNetwork() } },
            )
        },
        onRefresh = { refreshFromNetwork() },
    ) {
        if (initialLoading || (refreshing && items.isEmpty())) {
            item(key = "initial-loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiActivityIndicator(size = 28.dp)
                }
            }
        } else {
            if (refreshing && items.isNotEmpty()) {
                item(key = "refreshing") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiActivityIndicator(size = 18.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "正在刷新最近考试排名…",
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                item(key = "empty") {
                    MochiEmptyState(
                        title = "暂无排名记录",
                        message = "在考试发布后 7 天内打开本页，会自动保存本次排名，过期后仍可在这里查看。",
                        icon = {
                            MochiLucideIcon(
                                "trophy",
                                tint = MochiTheme.colorScheme.onSurfaceVariant,
                                size = 36.dp,
                            )
                        },
                        action = {
                            MochiButton(onClick = { scope.launch { refreshFromNetwork() } }) {
                                Text("刷新")
                            }
                        },
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }
            } else {
                mochiListSection(
                    key = "rank-records",
                    header = "已保存的排名",
                    footer = "共 ${items.size} 条记录 · 7 天内打开会自动更新",
                ) {
                    rows(items, key = { it.examId }) { snapshot ->
                        val title = snapshot.examName?.takeIf { it.isNotBlank() }
                            ?: "考试 ${snapshot.examId}"
                        val meta = buildString {
                            append(formatDateMillis(snapshot.examTime))
                            if (snapshot.classRank > 0) append(" · 班级 ${snapshot.classRank}")
                            if (snapshot.gradeRank > 0) append(" · 年段 ${snapshot.gradeRank}")
                        }
                        MochiListRow(
                            title = title,
                            subtitle = meta,
                            leading = {
                                MochiLucideIcon(
                                    "trophy",
                                    tint = MochiTheme.colorScheme.primary,
                                )
                            },
                            trailing = {
                                androidx.compose.foundation.layout.Column(
                                    horizontalAlignment = Alignment.End,
                                ) {
                                    Text(
                                        text = ScoreFormat.format(snapshot.score),
                                        style = MochiTheme.textStyles.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "/ ${ScoreFormat.format(snapshot.manfen)}",
                                        style = MochiTheme.textStyles.footnote,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            },
                            chevron = true,
                            onClick = { onOpenRank(snapshot.examId) },
                        )
                    }
                }
            }
        }
    }
}
