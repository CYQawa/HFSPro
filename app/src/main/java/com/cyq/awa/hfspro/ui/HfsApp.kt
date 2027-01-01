package com.cyq.awa.hfspro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cyq.awa.hfspro.data.DatabaseManager
import com.cyq.awa.hfspro.domain.UpdateChecker
import com.cyq.awa.hfspro.domain.UpdateInfo
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.markdown.MochiMarkdown
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController

private enum class RootStage { Checking, Auth, Main }

/** 应用根 Composable：主题、启动检查、登录流程与登录后的主导航。 */
@Composable
fun HfsApp() {
    val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
    val toast = rememberMochiToastState()
    MochiTheme(controller = controller) {
        CompositionLocalProvider(LocalAppToast provides toast) {
            Box(Modifier.fillMaxSize()) {
                var stage by remember { mutableStateOf(RootStage.Checking) }

                LaunchedEffect(Unit) {
                    val hasToken = withContext(Dispatchers.IO) {
                        runCatching { DatabaseManager.hasToken() }.getOrDefault(false)
                    }
                    stage = if (hasToken) RootStage.Main else RootStage.Auth
                }

                when (stage) {
                    RootStage.Checking -> SplashScreen()
                    RootStage.Auth -> AuthFlow(onAuthenticated = { stage = RootStage.Main })
                    RootStage.Main -> MainRoot(onLoggedOut = { stage = RootStage.Auth })
                }

                MochiToastHost(state = toast)
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppBrandMark(size = 88.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "HFSPro",
                style = MochiTheme.textStyles.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = "更好的好分数",
                style = MochiTheme.textStyles.subhead,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            MochiActivityIndicator(size = 24.dp)
        }
    }
}

@Composable
private fun AuthFlow(onAuthenticated: () -> Unit) {
    val navigator = rememberMochiNavigator("welcome")
    MochiNavHost(navigator) { route ->
        when (route) {
            "welcome" -> WelcomeScreen(
                onStart = { navigator.push("agreement") },
                onOpenAgreement = { navigator.push("agreement") },
            )

            "agreement" -> AgreementScreen(
                onBack = { navigator.pop() },
                onAgree = { navigator.push("login") },
            )

            "login" -> LoginScreen(
                onBack = { navigator.pop() },
                onLoggedIn = onAuthenticated,
            )

            else -> WelcomeScreen(
                onStart = { navigator.push("agreement") },
                onOpenAgreement = { navigator.push("agreement") },
            )
        }
    }
}

@Composable
private fun MainRoot(onLoggedOut: () -> Unit) {
    val context = LocalContext.current
    val toast = LocalAppToast.current
    val showToast: (String) -> Unit = remember(toast) {
        { message -> toast?.show(message) }
    }

    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var rankRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        updateInfo = try {
            UpdateChecker.check(context)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    val navigator = rememberMochiNavigator("tabs")
    MochiNavHost(navigator) { route ->
        when {
            route == "tabs" -> MainTabs(
                navigator = navigator,
                updateInfo = updateInfo,
                onDismissUpdate = { updateInfo = null },
                onLoggedOut = onLoggedOut,
            )

            route == "exams" -> ExamListScreen(
                showToast = showToast,
                onBack = { navigator.pop() },
                onOpenExam = { examId -> navigator.push("exam/$examId") },
            )

            route.startsWith("exam/") -> {
                val examId = route.removePrefix("exam/").substringBefore("?").toLongOrNull()
                if (examId == null) {
                    RouteErrorScreen(
                        message = "考试链接无效，无法打开这场考试。",
                        onBack = { navigator.pop() },
                    )
                } else {
                    ExamDetailScreen(
                        examId = examId,
                        onBack = { navigator.pop() },
                        onOpenAnswer = { paper, examName ->
                            navigator.push(buildAnswerRoute(examId, examName, paper))
                        },
                    )
                }
            }

            route.startsWith("answer?") -> {
                val args = parseAnswerRoute(route)
                if (args == null) {
                    RouteErrorScreen(
                        message = "答题卡链接无效，无法打开原卷或答题卡。",
                        onBack = { navigator.pop() },
                    )
                } else {
                    AnswerScreen(
                        args = args,
                        showToast = showToast,
                        onBack = { navigator.pop() },
                    )
                }
            }

            route == "ranks" -> RankListScreen(
                showToast = showToast,
                reloadKey = rankRevision,
                onBack = { navigator.pop() },
                onOpenRank = { rankExamId -> navigator.push("rank/$rankExamId") },
            )

            route.startsWith("rank/") -> {
                val rankExamId = route.removePrefix("rank/").substringBefore("?").toLongOrNull() ?: -1L
                RankDetailScreen(
                    examId = rankExamId,
                    showToast = showToast,
                    onBack = { navigator.pop() },
                    onDeleted = {
                        rankRevision++
                        navigator.pop()
                    },
                    onOpenAnswer = { paper, examName ->
                        navigator.push(buildAnswerRoute(rankExamId, examName, paper))
                    },
                )
            }

            else -> MainTabs(
                navigator = navigator,
                updateInfo = updateInfo,
                onDismissUpdate = { updateInfo = null },
                onLoggedOut = onLoggedOut,
            )
        }
    }
}

@Composable
private fun RouteErrorScreen(message: String, onBack: () -> Unit) {
    MochiCompactTitleScaffold(
        title = "页面无法打开",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiEmptyState(
            title = "链接无效",
            message = message,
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
}

@Composable
private fun MainTabs(
    navigator: MochiNavigator,
    updateInfo: UpdateInfo?,
    onDismissUpdate: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val context = LocalContext.current
    val toast = LocalAppToast.current
    val scope = rememberCoroutineScope()
    val tabState = rememberMochiTabScaffoldState()
    val updateSheetState = rememberMochiSheetState()
    var showUpdateSheet by remember { mutableStateOf(false) }
    val currentUpdate = updateInfo

    LaunchedEffect(showUpdateSheet, currentUpdate) {
        if (showUpdateSheet && currentUpdate != null) {
            updateSheetState.show()
        } else {
            updateSheetState.hide()
        }
    }

    MochiTabScaffold(
        items = persistentListOf(
            MochiTabItem(
                label = "首页",
                icon = { tint -> MochiLucideIcon("house", tint = tint) },
            ),
            MochiTabItem(
                label = "我的",
                icon = { tint -> MochiLucideIcon("user-round", tint = tint) },
            ),
        ),
        state = tabState,
    ) { index ->
        when (index) {
            0 -> HomeScreen(
                updateInfo = currentUpdate,
                onOpenExams = { navigator.push("exams") },
                onOpenRanks = { navigator.push("ranks") },
                onShowUpdate = { showUpdateSheet = true },
            )

            else -> MineScreen(onLoggedOut = onLoggedOut)
        }
    }

    if (currentUpdate != null) {
        MochiSheet(
            state = updateSheetState,
            onDismiss = { showUpdateSheet = false },
        ) {
            UpdateSheetContent(
                update = currentUpdate,
                onClose = {
                    updateSheetState.hide()
                    showUpdateSheet = false
                },
                onIgnore = {
                    val ignoredTag = currentUpdate.release.tagName ?: currentUpdate.latestVersion
                    UpdateChecker.ignore(context, ignoredTag)
                    toast?.show("已忽略版本 $ignoredTag")
                    updateSheetState.hide()
                    showUpdateSheet = false
                    onDismissUpdate()
                },
            )
        }
    }
}

@Composable
private fun UpdateSheetContent(
    update: UpdateInfo,
    onClose: () -> Unit,
    onIgnore: () -> Unit,
) {
    val toast = LocalAppToast.current
    val openUrl = rememberOpenUrl()
    val versionTag = update.release.tagName ?: update.latestVersion

    MochiSheetScaffold(
        header = {
            MochiSheetHeader(
                title = "发现新版本 $versionTag",
                navigationIcon = {
                    MochiBarIconButton(onClick = onClose) {
                        MochiLucideIcon("x", contentDescription = "关闭更新说明")
                    }
                },
            )
        },
    ) {
        MochiSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = MochiTheme.shapes.large,
            color = MochiDefaults.groupedContainer(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "当前版本",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = update.currentVersion.ifBlank { "未知" },
                        style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                MochiLucideIcon(
                    name = "arrow-right",
                    tint = MochiTheme.colorScheme.onSurfaceVariant,
                    size = 18.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "最新版本",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = update.latestVersion,
                        style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = MochiTheme.colorScheme.primary,
                    )
                }
            }
        }

        MochiMarkdown(
            text = update.cleanBody,
            modifier = Modifier.fillMaxWidth(),
            onLinkClick = { url ->
                openUrl(url)
                true
            },
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (update.directLink.isNotBlank()) {
                MochiButton(
                    onClick = {
                        openUrl(update.directLink)
                        onClose()
                    },
                    style = MochiButtonStyle.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MochiLucideIcon(
                        name = "link",
                        tint = ui.feice.mochi.theme.LocalContentColor.current,
                        size = 18.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("直链下载")
                }
            }

            MochiButton(
                onClick = {
                    val apkUrl = update.apkAssetUrl
                    if (apkUrl != null) {
                        openUrl(apkUrl)
                    } else {
                        toast?.show("未找到 APK 下载链接")
                    }
                    onClose()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                MochiLucideIcon(
                    name = "download",
                    tint = ui.feice.mochi.theme.LocalContentColor.current,
                    size = 18.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text("前往下载更新")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MochiButton(
                    onClick = onClose,
                    style = MochiButtonStyle.Tonal,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("稍后")
                }
                MochiButton(
                    onClick = onIgnore,
                    style = MochiButtonStyle.Text,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("忽略本次更新")
                }
            }
        }

        Text(
            text = "更新包由 GitHub Releases 提供，下载后请自行校验并安装。",
            style = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center),
            color = MochiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
