package com.cyq.awa.hfspro.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cyq.awa.hfspro.data.AnswerPictureData
import com.cyq.awa.hfspro.data.ApiClient
import com.cyq.awa.hfspro.data.MarkInfo
import com.cyq.awa.hfspro.data.NetworkErrors
import com.cyq.awa.hfspro.data.PaperOverview
import com.cyq.awa.hfspro.domain.AnswerImageRepository
import com.cyq.awa.hfspro.domain.AnswerMarks
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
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
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

data class AnswerRouteArgs(
    val examId: Long,
    val examName: String?,
    val paperId: String,
    val pid: String,
    val subject: String,
    val score: Double,
    val manfen: Double,
    val weakAdvantageStatus: Int,
)

/** 将试卷信息编码进路由，返回或进程重建后仍可直接还原答题卡页。 */
fun buildAnswerRoute(examId: Long, examName: String?, paper: PaperOverview): String {
    val query = Uri.Builder()
        .appendQueryParameter("examId", examId.toString())
        .appendQueryParameter("examName", examName.orEmpty())
        .appendQueryParameter("paperId", paper.paperId.orEmpty())
        .appendQueryParameter("pid", paper.pid.orEmpty())
        .appendQueryParameter("subject", paper.subject.orEmpty())
        .appendQueryParameter("score", paper.score.toString())
        .appendQueryParameter("manfen", paper.manfen.toString())
        .appendQueryParameter("weak", paper.weakAdvantageStatus.toString())
        .build()
        .encodedQuery
        .orEmpty()
    return "answer?$query"
}

fun parseAnswerRoute(route: String): AnswerRouteArgs? {
    val uri = Uri.parse("hfspro://route/$route")
    val examId = uri.getQueryParameter("examId")?.toLongOrNull() ?: return null
    return AnswerRouteArgs(
        examId = examId,
        examName = uri.getQueryParameter("examName")?.takeIf { it.isNotBlank() },
        paperId = uri.getQueryParameter("paperId").orEmpty(),
        pid = uri.getQueryParameter("pid").orEmpty(),
        subject = uri.getQueryParameter("subject").orEmpty(),
        score = uri.getQueryParameter("score")?.toDoubleOrNull() ?: 0.0,
        manfen = uri.getQueryParameter("manfen")?.toDoubleOrNull() ?: 0.0,
        weakAdvantageStatus = uri.getQueryParameter("weak")?.toIntOrNull() ?: 0,
    )
}

private enum class DownloadTarget { Paper, Answer }

private data class DownloadSelection(
    val target: DownloadTarget,
    val title: String,
    val urls: List<String>,
)

private data class DownloadRequest(
    val target: DownloadTarget,
    val urls: List<String>,
    val indices: List<Int>,
)

/** 答题卡页：原卷 / 答题卡分页、逐题标注、全屏缩放预览与多选保存到相册。 */
@Composable
fun AnswerScreen(
    args: AnswerRouteArgs,
    showToast: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<AnswerPictureData?>(null) }
    var marksPerSheet by remember { mutableStateOf<List<List<MarkInfo>>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var tabIndex by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<MessageDialogState?>(null) }

    var previewUrl by remember { mutableStateOf<String?>(null) }
    var previewMarks by remember { mutableStateOf<List<MarkInfo>>(emptyList()) }

    var downloadDialog by remember { mutableStateOf<DownloadSelection?>(null) }
    var selectedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var showModeDialog by remember { mutableStateOf(false) }
    var pendingModeRequest by remember { mutableStateOf<DownloadRequest?>(null) }
    var saveMode by remember { mutableIntStateOf(0) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var requestPermission by remember { mutableStateOf(false) }
    var permissionResultTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(args, retryKey) {
        loading = true
        errorMessage = null
        if (args.paperId.isBlank() || args.pid.isBlank()) {
            val message = "数据异常：缺少试卷参数"
            errorMessage = message
            dialog = MessageDialogState("请求失败", message)
            loading = false
            return@LaunchedEffect
        }
        try {
            val response = ApiClient.authService.getAnswerPicture(args.examId, args.paperId, args.pid)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val payload = body.data
                if (body.isSuccess && payload != null) {
                    val marks = withContext(Dispatchers.Default) { AnswerMarks.build(payload) }
                    data = payload
                    marksPerSheet = marks
                    tabIndex = 0
                    if (payload.paperPic == null) {
                        dialog = MessageDialogState("提示", "没有原卷")
                    } else {
                        showToast("请耐心等待加载")
                    }
                } else {
                    val message = if (body.isSuccess) {
                        "数据异常：答题卡数据为空"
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
                val message = "数据异常：答题卡数据为空"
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

    fun startDownload(
        target: DownloadTarget,
        urls: List<String>,
        indices: List<Int>,
        drawMarks: Boolean,
    ) {
        for (index in indices) {
            if (index !in urls.indices) continue
            val url = urls[index]
            scope.launch {
                try {
                    if (target == DownloadTarget.Answer && drawMarks) {
                        val marks = marksPerSheet.getOrNull(index).orEmpty()
                        AnswerImageRepository.downloadMarkedToGallery(context, url, marks)
                    } else {
                        AnswerImageRepository.downloadOriginalToGallery(context, url)
                    }
                    showToast("已保存到相册")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val reason = e.message ?: "未知错误"
                    if (target == DownloadTarget.Answer && drawMarks) {
                        showToast("绘制图下载失败: $reason")
                    } else {
                        showToast("下载失败: $reason")
                    }
                }
            }
        }
    }

    fun handleDownload() {
        val snapshot = data
        if (snapshot == null) {
            showToast("数据还未加载")
            return
        }
        val paperPics = snapshot.paperPic.orEmpty()
        val answerPics = snapshot.url.orEmpty()
        val hasPaperTab = paperPics.isNotEmpty()

        val target: DownloadTarget
        val urls: List<String>
        val title: String
        when {
            !hasPaperTab -> {
                target = DownloadTarget.Answer
                urls = answerPics
                title = "选择答题卡下载"
            }

            tabIndex == 0 -> {
                target = DownloadTarget.Paper
                urls = paperPics
                title = "选择原卷下载"
            }

            else -> {
                target = DownloadTarget.Answer
                urls = answerPics
                title = "选择答题卡下载"
            }
        }

        if (urls.isEmpty()) {
            showToast("没有可下载的图片")
            return
        }

        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            showPermissionDialog = true
            return
        }

        selectedIndices = emptySet()
        downloadDialog = DownloadSelection(target, title, urls)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionResultTick++
        } else {
            showToast("需要存储权限才能保存图片")
        }
    }

    LaunchedEffect(requestPermission) {
        if (requestPermission) {
            requestPermission = false
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    LaunchedEffect(permissionResultTick) {
        if (permissionResultTick > 0) handleDownload()
    }

    val paperPics = data?.paperPic.orEmpty()
    val answerPics = data?.url.orEmpty()
    val tabs = if (paperPics.isNotEmpty()) listOf("原卷", "答题卡") else listOf("答题卡")
    val safeTab = tabIndex.coerceIn(0, tabs.lastIndex)
    val isPaperTab = tabs.size == 2 && safeTab == 0
    val currentUrls = if (isPaperTab) paperPics else answerPics

    MochiLazyCompactTitleScaffold(
        title = args.subject.ifBlank { "答题卡" },
        subtitle = args.examName?.takeIf { it.isNotBlank() } ?: "原卷与答题卡",
        navigationIcon = { MochiBackButton() },
        actions = {
            IconAction(
                name = "download",
                description = "下载图片到相册",
                onClick = { handleDownload() },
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
                    title = "答题卡加载失败",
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

            data != null -> {
                if (tabs.size > 1) {
                    item(key = "tabs") {
                        MochiSegmentedControl(
                            selectedIndex = safeTab,
                            onSelect = { tabIndex = it },
                            items = tabs.toImmutableList(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (currentUrls.isEmpty()) {
                    item(key = "empty") {
                        MochiEmptyState(
                            title = "暂无可显示的图片",
                            message = if (isPaperTab) "这场考试没有提供原卷图片" else "没有返回答题卡图片",
                            icon = {
                                MochiLucideIcon(
                                    "images",
                                    tint = MochiTheme.colorScheme.onSurfaceVariant,
                                    size = 36.dp,
                                )
                            },
                            modifier = Modifier.padding(top = 48.dp),
                        )
                    }
                } else {
                    itemsIndexed(
                        items = currentUrls,
                        key = { index, _ -> "image-$safeTab-$index" },
                    ) { index, url ->
                        val marks = if (isPaperTab) emptyList() else marksPerSheet.getOrNull(index).orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isPaperTab) "原卷 · 第 ${index + 1} 页" else "答题卡 · 第 ${index + 1} 页",
                                    style = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.Medium),
                                    color = MochiTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "共 ${currentUrls.size} 页 · 点击放大",
                                    style = MochiTheme.textStyles.footnote,
                                    color = MochiTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            MochiSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MochiTheme.shapes.large,
                                color = MochiDefaults.groupedContainer(),
                            ) {
                                AnswerBitmap(
                                    url = url,
                                    marks = marks,
                                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                                    onClick = {
                                        previewUrl = url
                                        previewMarks = marks
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewUrl?.let { url ->
        ImagePreviewDialog(
            url = url,
            marks = previewMarks,
            onDismiss = { previewUrl = null },
        )
    }

    MessageDialog(dialog, onDismiss = { dialog = null })

    MochiDialog(
        visible = downloadDialog != null,
        onDismissRequest = { downloadDialog = null },
        title = downloadDialog?.title ?: "选择下载",
        message = "请选择要保存到相册的图片，可多选。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("下载所选", MochiDialogActionRole.Primary) {
                val selection = downloadDialog
                if (selection != null) {
                    val indices = selectedIndices.sorted()
                    if (indices.isEmpty()) {
                        showToast("请至少选择一张图片")
                    } else if (selection.target == DownloadTarget.Answer) {
                        pendingModeRequest = DownloadRequest(selection.target, selection.urls, indices)
                        saveMode = 0
                        showModeDialog = true
                    } else {
                        startDownload(selection.target, selection.urls, indices, drawMarks = false)
                    }
                }
            },
        ),
    ) {
        val selection = downloadDialog
        if (selection != null) {
            MochiListSection {
                selection.urls.forEachIndexed { index, _ ->
                    val checked = index in selectedIndices
                    MochiListRow(
                        title = "图 ${index + 1}",
                        subtitle = "第 ${index + 1} 页",
                        checked = checked,
                        toggleableState = ToggleableState(checked),
                        onClick = {
                            selectedIndices = if (checked) {
                                selectedIndices - index
                            } else {
                                selectedIndices + index
                            }
                        },
                    )
                }
            }
        }
    }

    MochiDialog(
        visible = showModeDialog,
        onDismissRequest = {
            showModeDialog = false
            pendingModeRequest = null
        },
        title = "保存模式",
        message = "答题卡可以保存未标注的原图，也可以保存带分数标注的绘制图。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("确定", MochiDialogActionRole.Primary) {
                val request = pendingModeRequest
                if (request != null) {
                    startDownload(
                        target = request.target,
                        urls = request.urls,
                        indices = request.indices,
                        drawMarks = saveMode == 1,
                    )
                }
            },
        ),
    ) {
        MochiListSection {
            MochiListRow(
                title = "保存原图",
                subtitle = "不绘制对错框与得分",
                checked = saveMode == 0,
                onClick = { saveMode = 0 },
            )
            MochiListRow(
                title = "保存绘制分数图",
                subtitle = "在答题卡上绘制对错框与逐题得分",
                checked = saveMode == 1,
                onClick = { saveMode = 1 },
            )
        }
    }

    ConfirmDialog(
        visible = showPermissionDialog,
        title = "需要存储权限",
        message = "为了将图片保存到相册，需要获取存储空间权限。",
        confirmLabel = "确定",
        destructive = false,
        onDismiss = { showPermissionDialog = false },
        onConfirm = {
            showPermissionDialog = false
            requestPermission = true
        },
    )
}
