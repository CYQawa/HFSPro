package com.cyq.awa.hfspro.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cyq.awa.hfspro.data.ApiClient
import com.cyq.awa.hfspro.data.DatabaseManager
import com.cyq.awa.hfspro.data.ExamItem
import com.cyq.awa.hfspro.data.ExamListItem
import com.cyq.awa.hfspro.data.NetworkErrors
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

private data class DisplayExam(
    val examId: Long,
    val name: String,
    val time: Long,
    val fromNetwork: Boolean,
)

private data class AllExamsResult(
    val ok: Boolean,
    val count: Int,
    val message: String,
)

private fun normalizeExamName(name: String?, examId: Long): String =
    name?.takeIf { it.trim().isNotEmpty() } ?: "考试 $examId"

private fun mergeExams(local: List<ExamItem>, online: List<ExamListItem>): List<DisplayExam> {
    val merged = LinkedHashMap<Long, DisplayExam>()
    for (item in local) {
        merged[item.examId] = DisplayExam(
            examId = item.examId,
            name = normalizeExamName(item.name, item.examId),
            time = item.time,
            fromNetwork = false,
        )
    }
    for (item in online) {
        merged[item.examId] = DisplayExam(
            examId = item.examId,
            name = normalizeExamName(item.name, item.examId),
            time = item.time,
            fromNetwork = true,
        )
    }
    return merged.values.sortedWith(compareByDescending { it.time })
}

/** 考试列表页：本地缓存优先，在线列表只做增量刷新；支持一键拉取全部考试与手动输入 examId。 */
@Composable
fun ExamListScreen(
    showToast: (String) -> Unit,
    onBack: () -> Unit,
    onOpenExam: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()

    var localExams by remember { mutableStateOf<List<ExamItem>>(emptyList()) }
    var onlineExams by remember { mutableStateOf<List<ExamListItem>>(emptyList()) }
    var initialLoading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingAll by remember { mutableStateOf(false) }
    var showInputDialog by remember { mutableStateOf(false) }
    var examIdInput by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf<MessageDialogState?>(null) }

    val displayExams = remember(localExams, onlineExams) { mergeExams(localExams, onlineExams) }

    suspend fun fetchAllExams(): AllExamsResult {
        val response = try {
            ApiClient.authService.getMoreExamList()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return AllExamsResult(false, 0, "获取全部考试失败：${NetworkErrors.describe(e)}")
        }
        val body = response.body()
        if (!response.isSuccessful || body == null || !body.isSuccess || body.data == null) {
            return AllExamsResult(false, 0, "获取全部考试失败")
        }
        val seen = HashSet<Long>()
        val distinct = ArrayList<ExamItem>()
        for (subject in body.data) {
            val list = subject?.examList ?: continue
            for (exam in list) {
                if (exam == null) continue
                val examId = exam.examIdLong() ?: continue
                if (!seen.add(examId)) continue
                distinct.add(ExamItem(examId, exam.examName, exam.examTime, isNetwork = false))
            }
        }
        withContext(Dispatchers.IO) { DatabaseManager.insertOrUpdateExams(distinct) }
        return AllExamsResult(true, distinct.size, "已获取全部考试，共${distinct.size}场")
    }

    suspend fun fetchOnline() {
        if (refreshing) return
        refreshing = true
        try {
            val response = ApiClient.authService.getExamList()
            val body = response.body()
            val online = if (response.isSuccessful && body != null && body.isSuccess && body.data != null) {
                body.data.list
            } else {
                null
            }
            if (!online.isNullOrEmpty()) {
                onlineExams = online
            } else if (displayExams.isNotEmpty()) {
                showToast("在线列表接口无数据，已展示本地考试")
            }
            // 合并结果为空时由空态提供「重试」，与本地/在线都无数据的情况对应
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (displayExams.isNotEmpty()) showToast("在线列表接口无数据，已展示本地考试")
        } finally {
            refreshing = false
        }
    }

    LaunchedEffect(Unit) {
        var local = withContext(Dispatchers.IO) { DatabaseManager.getAllExams() }
        localExams = local
        if (local.isEmpty()) {
            val result = fetchAllExams()
            showToast(result.message)
            local = withContext(Dispatchers.IO) { DatabaseManager.getAllExams() }
            localExams = local
        }
        initialLoading = false
        fetchOnline()
    }

    fun loadAllExams() {
        if (loadingAll) return
        loadingAll = true
        scope.launch {
            val result = fetchAllExams()
            showToast(result.message)
            localExams = withContext(Dispatchers.IO) { DatabaseManager.getAllExams() }
            loadingAll = false
        }
    }

    MochiLazyCompactTitleScaffold(
        title = "考试",
        navigationIcon = { MochiBackButton() },
        actions = {
            IconAction(
                name = "refresh-cw",
                description = "刷新在线考试列表",
                enabled = !refreshing && !initialLoading,
                onClick = { scope.launch { fetchOnline() } },
            )
        },
    ) {
        if (initialLoading) {
            item(key = "initial-loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiActivityIndicator(size = 28.dp)
                }
            }
        } else {
            mochiListSection(key = "tools", header = "工具") {
                row(key = "input-exam-id") {
                    MochiListRow(
                        title = "输入考试 ID",
                        subtitle = "超过 120 天的考试也能查看",
                        leading = {
                            MochiLucideIcon("plus", tint = MochiTheme.colorScheme.primary)
                        },
                        chevron = true,
                        onClick = {
                            examIdInput = ""
                            showInputDialog = true
                        },
                    )
                }
                row(key = "load-all") {
                    MochiListRow(
                        title = if (loadingAll) "正在获取全部考试…" else "获取全部考试",
                        subtitle = "从服务器同步历史考试列表",
                        leading = {
                            if (loadingAll) {
                                MochiActivityIndicator(size = 22.dp)
                            } else {
                                MochiLucideIcon(
                                    "cloud-download",
                                    tint = MochiTheme.colorScheme.primary,
                                )
                            }
                        },
                        chevron = !loadingAll,
                        enabled = !loadingAll,
                        onClick = { loadAllExams() },
                    )
                }
            }

            if (refreshing) {
                item(key = "refreshing") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiActivityIndicator(size = 18.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "正在刷新在线考试列表…",
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (displayExams.isEmpty()) {
                item(key = "empty") {
                    MochiEmptyState(
                        title = "暂无考试数据",
                        message = "在线列表接口不可用，可点「重试」重新获取",
                        icon = {
                            MochiLucideIcon(
                                "cloud-off",
                                tint = MochiTheme.colorScheme.onSurfaceVariant,
                                size = 36.dp,
                            )
                        },
                        action = {
                            MochiButton(
                                onClick = {
                                    scope.launch {
                                        if (displayExams.isEmpty()) {
                                            val result = fetchAllExams()
                                            showToast(result.message)
                                            localExams = withContext(Dispatchers.IO) {
                                                DatabaseManager.getAllExams()
                                            }
                                        }
                                        fetchOnline()
                                    }
                                },
                            ) {
                                Text("重试")
                            }
                        },
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }
            } else {
                mochiListSection(
                    key = "exams",
                    header = "考试列表",
                    footer = "共 ${displayExams.size} 场考试",
                ) {
                    rows(displayExams, key = { it.examId }) { exam ->
                        val subtitle = buildString {
                            append(formatDateMillis(exam.time))
                            append(" · examId ")
                            append(exam.examId)
                            if (!exam.fromNetwork) append(" · 本地记录")
                        }
                        MochiListRow(
                            title = exam.name,
                            subtitle = subtitle,
                            leading = {
                                MochiLucideIcon(
                                    "graduation-cap",
                                    tint = MochiTheme.colorScheme.primary,
                                )
                            },
                            chevron = true,
                            onClick = { onOpenExam(exam.examId) },
                        )
                    }
                }
            }
        }
    }

    MessageDialog(dialog, onDismiss = { dialog = null })

    MochiDialog(
        visible = showInputDialog,
        onDismissRequest = { showInputDialog = false },
        title = "请输入 examId",
        message = "输入 examId 查看考试，超过 120 天的也能看。\n请求成功后，会自动记录到本地",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("确定", MochiDialogActionRole.Primary) {
                val id = examIdInput.trim().toLongOrNull()
                if (id == null) {
                    dialog = MessageDialogState("提示", "请输入有效的数字ID哦~")
                } else {
                    onOpenExam(id)
                }
            },
        ),
    ) {
        MochiTextField(
            value = examIdInput,
            onValueChange = { examIdInput = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "examId",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            leading = {
                MochiLucideIcon(
                    "graduation-cap",
                    tint = MochiTheme.colorScheme.onSurfaceVariant,
                    contentDescription = null,
                )
            },
        )
    }
}
