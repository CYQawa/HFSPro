package com.cyq.awa.hfspro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.cyq.awa.hfspro.data.MarkInfo
import com.cyq.awa.hfspro.domain.AnswerImageRepository
import kotlinx.coroutines.CancellationException
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

private sealed interface BitmapUiState {
    data object Loading : BitmapUiState
    data class Ready(val image: ImageBitmap) : BitmapUiState
    data class Failed(val message: String) : BitmapUiState
}

/**
 * 加载并显示答题卡 / 原卷图片。marks 非空时会绘制分数标注；加载失败可就地重试。
 */
@Composable
fun AnswerBitmap(
    url: String,
    marks: List<MarkInfo>,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.FillWidth,
    zoomable: Boolean = false,
    darkBackground: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val cached = remember(url, marks) { AnswerImageRepository.cachedBitmap(url, marks) }
    var attempt by remember(url, marks) { mutableIntStateOf(0) }
    val state by produceState<BitmapUiState>(
        initialValue = cached?.let { BitmapUiState.Ready(it.asImageBitmap()) } ?: BitmapUiState.Loading,
        url,
        marks,
        attempt,
    ) {
        if (attempt == 0 && cached != null) {
            value = BitmapUiState.Ready(cached.asImageBitmap())
            return@produceState
        }
        value = BitmapUiState.Loading
        value = try {
            BitmapUiState.Ready(AnswerImageRepository.loadBitmap(url, marks).asImageBitmap())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BitmapUiState.Failed(e.message ?: "未知错误")
        }
    }

    val secondary = if (darkBackground) Color.White.copy(alpha = 0.78f) else MochiTheme.colorScheme.onSurfaceVariant
    val primary = if (darkBackground) Color.White else MochiTheme.colorScheme.onSurface

    Box(modifier, contentAlignment = Alignment.Center) {
        when (val current = state) {
            BitmapUiState.Loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MochiActivityIndicator(size = 28.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "正在加载图片…",
                    style = MochiTheme.textStyles.footnote,
                    color = secondary,
                )
            }

            is BitmapUiState.Failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(20.dp),
            ) {
                MochiLucideIcon(
                    name = "cloud-off",
                    tint = secondary,
                    size = 34.dp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "图片加载失败",
                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = primary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = current.message,
                    style = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center),
                    color = secondary,
                )
                Spacer(Modifier.height(12.dp))
                MochiButton(onClick = { attempt++ }) {
                    Text("重试")
                }
            }

            is BitmapUiState.Ready -> {
                if (zoomable) {
                    ZoomableBitmap(image = current.image, modifier = Modifier.fillMaxSize())
                } else {
                    val ratio = if (current.image.height > 0) {
                        current.image.width.toFloat() / current.image.height.toFloat()
                    } else {
                        1f
                    }
                    Image(
                        bitmap = current.image,
                        contentDescription = if (marks.isEmpty()) "试卷图片" else "答题卡图片",
                        contentScale = contentScale,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio.coerceIn(0.1f, 10f))
                            .then(
                                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomableBitmap(image: ImageBitmap, modifier: Modifier = Modifier) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 6f)
                    scale = nextScale
                    offset = if (nextScale <= 1f) Offset.Zero else offset + pan
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = image,
            contentDescription = "图片预览",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

/** 全屏图片预览：黑底、双指缩放、拖动与双击复位。 */
@Composable
fun ImagePreviewDialog(
    url: String,
    marks: List<MarkInfo>,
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
            modifier = Modifier.fillMaxSize().background(Color.Black),
        ) {
            AnswerBitmap(
                url = url,
                marks = marks,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                zoomable = true,
                darkBackground = true,
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .zIndex(2f)
                    .size(48.dp)
                    .clip(MochiTheme.shapes.full)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(role = Role.Button, onClick = onDismiss)
                    .semantics { contentDescription = "关闭预览" },
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon(
                    name = "x",
                    tint = Color.White,
                    contentDescription = null,
                )
            }

            Text(
                text = "双指缩放 · 拖动查看 · 双击复位",
                style = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center),
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(20.dp),
            )
        }
    }
}
