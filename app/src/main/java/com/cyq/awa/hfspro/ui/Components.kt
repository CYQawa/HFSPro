package com.cyq.awa.hfspro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cyq.awa.hfspro.data.PaperOverview
import com.cyq.awa.hfspro.data.ScoreFormat
import kotlinx.collections.immutable.persistentListOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 全局 Mochi 胶囊提示状态，由根布局提供并渲染唯一的 ToastHost。 */
val LocalAppToast = staticCompositionLocalOf<MochiToastState?> { null }

data class MessageDialogState(val title: String, val message: String)

/** 统一的提示弹窗。 */
@Composable
fun MessageDialog(state: MessageDialogState?, onDismiss: () -> Unit) {
    MochiDialog(
        visible = state != null,
        onDismissRequest = onDismiss,
        title = state?.title.orEmpty(),
        message = state?.message,
        actions = persistentListOf(
            MochiDialogAction("确定", MochiDialogActionRole.Primary),
        ),
    )
}

/** 统一的确认弹窗（危险操作默认使用警示色）。 */
@Composable
fun ConfirmDialog(
    visible: Boolean,
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    MochiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction(
                confirmLabel,
                if (destructive) MochiDialogActionRole.Destructive else MochiDialogActionRole.Primary,
                onClick = onConfirm,
            ),
        ),
    )
}

/** 顶栏纯图标按钮，带可读的无障碍描述。 */
@Composable
fun IconAction(
    name: String,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    MochiBarIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description },
        contentKey = name,
    ) {
        MochiLucideIcon(name)
    }
}

/** 应用品牌标记：用主题色块与毕业帽图标代替直接贴位图，保持整套界面语言一致。 */
@Composable
fun AppBrandMark(modifier: Modifier = Modifier, size: Dp = 84.dp) {
    MochiSurface(
        modifier = modifier.size(size),
        shape = MochiTheme.shapes.extraLarge,
        color = MochiTheme.colorScheme.primaryContainer,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MochiLucideIcon(
                name = "graduation-cap",
                tint = MochiTheme.colorScheme.onPrimaryContainer,
                size = size * 0.48f,
            )
        }
    }
}

/** 得分圆环：圆环中心显示得分与满分。 */
@Composable
fun ScoreRing(
    score: Double,
    manfen: Double,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    strokeWidth: Dp = 12.dp,
) {
    val progress = if (manfen > 0.0) (score / manfen).toFloat().coerceIn(0f, 1f) else 0f
    MochiProgressRing(
        progress = progress,
        modifier = modifier,
        size = size,
        strokeWidth = strokeWidth,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = ScoreFormat.format(score),
                style = MochiTheme.textStyles.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
            )
            Text(
                text = "/ ${ScoreFormat.format(manfen)}",
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** 三列学科卡片网格。 */
@Composable
fun SubjectGrid(
    papers: List<PaperOverview>,
    onPaperClick: (PaperOverview) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (rowItems in papers.chunked(3)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (paper in rowItems) {
                    SubjectTile(
                        paper = paper,
                        modifier = Modifier.weight(1f),
                        onClick = { onPaperClick(paper) },
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SubjectTile(
    paper: PaperOverview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = if (paper.manfen > 0.0) (paper.score / paper.manfen).toFloat().coerceIn(0f, 1f) else 0f
    MochiSurface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 112.dp),
        shape = MochiTheme.shapes.large,
        color = MochiDefaults.groupedContainer(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = paper.subject?.takeIf { it.isNotBlank() } ?: "学科",
                style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = ScoreFormat.format(paper.score),
                    style = MochiTheme.textStyles.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
                Text(
                    text = " / ${ScoreFormat.format(paper.manfen)}",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(2.dp))
            MochiProgressBar(progress = fraction, height = 4.dp)
        }
    }
}

fun formatDateMillis(time: Long, fallback: String = "时间未知"): String {
    if (time <= 0L) return fallback
    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(time))
}

/** 用系统浏览器打开外部链接，失败时通过 Mochi 提示反馈。 */
@Composable
fun rememberOpenUrl(): (String) -> Unit {
    val context = LocalContext.current
    val toast = LocalAppToast.current
    return remember(context, toast) {
        { url ->
            val opened = runCatching {
                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
            }.isSuccess
            if (!opened) toast?.show("无法打开链接")
        }
    }
}

fun rankText(rank: Int): String = if (rank > 0) rank.toString() else "—"

fun countText(count: Int): String = if (count > 0) count.toString() else "—"

/** 复制文本到系统剪贴板，返回是否成功；提示文案由调用方通过 Mochi Toast 展示。 */
fun android.content.Context.copyToClipboard(label: String, text: String): Boolean {
    val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    return if (clipboard != null) {
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
        true
    } else {
        false
    }
}
