package com.cyq.awa.hfspro.ui

import android.util.Base64
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cyq.awa.hfspro.data.ApiClient
import com.cyq.awa.hfspro.data.DatabaseManager
import com.cyq.awa.hfspro.data.LoginRequest
import com.cyq.awa.hfspro.data.NetworkErrors
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.markdown.MochiMarkdownDocument
import ui.feice.mochi.markdown.mochiMarkdown
import ui.feice.mochi.markdown.parseMochiMarkdown
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

private const val GITHUB_URL = "https://github.com/CYQawa/HFSPro"

/** 未登录时的欢迎页（引导第一步）。 */
@Composable
fun WelcomeScreen(
    onStart: () -> Unit,
    onOpenAgreement: () -> Unit,
) {
    val openUrl = rememberOpenUrl()
    MochiLargeTitleScaffold(
        title = "HFSPro",
        subtitle = "更好的好分数",
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppBrandMark(size = 92.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "欢迎使用 HFSPro",
                style = MochiTheme.textStyles.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "把好分数里的成绩、排名和答题卡，整理成清晰好读的视图。",
                style = MochiTheme.textStyles.subhead.copy(textAlign = TextAlign.Center),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }

        MochiListSection(header = "你可以用它") {
            MochiListRow(
                title = "成绩与排名",
                subtitle = "考试总览、学科得分和年段排名",
                leading = { MochiLucideIcon("trophy", tint = MochiTheme.colorScheme.primary) },
            )
            MochiListRow(
                title = "答题卡回顾",
                subtitle = "原卷、答题卡与逐题得分标注",
                leading = { MochiLucideIcon("file-text", tint = MochiTheme.colorScheme.primary) },
            )
            MochiListRow(
                title = "本地记录",
                subtitle = "最近考试排名自动保存，离线也能查看",
                leading = { MochiLucideIcon("book-open", tint = MochiTheme.colorScheme.primary) },
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MochiButton(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Text("开始使用")
            }
            MochiButton(
                onClick = onOpenAgreement,
                style = MochiButtonStyle.Tonal,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("查看用户协议")
            }
            MochiButton(
                onClick = { openUrl(GITHUB_URL) },
                style = MochiButtonStyle.Text,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MochiLucideIcon("external-link", tint = LocalContentColor.current, size = 18.dp)
                Spacer(Modifier.width(8.dp))
                Text("GitHub 项目主页")
            }
        }

        Text(
            text = "非官方第三方客户端 · 与好分数官方无关联",
            style = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center),
            color = MochiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 用户协议页，使用 MochiMarkdown 渲染，跟随主题深浅色。 */
@Composable
fun AgreementScreen(
    onBack: () -> Unit,
    onAgree: () -> Unit,
) {
    val context = LocalContext.current
    val document by produceState<MochiMarkdownDocument?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            val text = context.assets.open("UserAgreement.md").bufferedReader().use { it.readText() }
            parseMochiMarkdown(text)
        }
    }

    MochiLazyCompactTitleScaffold(
        title = "用户协议",
        navigationIcon = { MochiBackButton() },
    ) {
        val doc = document
        if (doc == null) {
            item(key = "loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiActivityIndicator(size = 28.dp)
                }
            }
        } else {
            mochiMarkdown(doc)
            item(key = "agree") {
                MochiButton(
                    onClick = onAgree,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("同意并继续")
                }
            }
        }
    }
}

/** 登录页：家长端/学生端、账号密码登录、忘记密码和手动 Token 登录。 */
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onLoggedIn: () -> Unit,
) {
    val toast = LocalAppToast.current
    val openUrl = rememberOpenUrl()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var roleIndex by rememberSaveable { mutableIntStateOf(0) }
    var account by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var accountError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordError by rememberSaveable { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<MessageDialogState?>(null) }
    var showTokenDialog by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }

    fun submit() {
        val trimmedAccount = account.trim()
        val trimmedPassword = password.trim()
        accountError = if (trimmedAccount.isEmpty()) "请输入账号" else null
        passwordError = if (trimmedPassword.isEmpty()) "请输入密码" else null
        if (accountError != null || passwordError != null || loading) return

        loading = true
        focusManager.clearFocus()
        scope.launch {
            try {
                val roleType = if (roleIndex == 1) 1 else 2
                val response = ApiClient.authService.login(
                    LoginRequest(
                        loginName = trimmedAccount,
                        password = encodePassword(trimmedPassword),
                        roleType = roleType,
                    ),
                )
                val body = response.body()
                when {
                    response.isSuccessful && body != null -> {
                        val token = body.data?.token
                        when {
                            body.isSuccess && !token.isNullOrBlank() -> {
                                withContext(Dispatchers.IO) { DatabaseManager.saveToken(token) }
                                toast?.show("登录成功")
                                onLoggedIn()
                            }

                            body.isSuccess -> dialog = MessageDialogState("登录失败", "数据异常：登录响应为空")
                            else -> dialog = MessageDialogState(
                                "登录失败",
                                "登录失败: ${body.msg}\ncode: ${body.code}",
                            )
                        }
                    }

                    !response.isSuccessful -> dialog = MessageDialogState("登录失败", "服务器错误: ${response.code()}")
                    else -> dialog = MessageDialogState("登录失败", "数据异常：登录响应为空")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                dialog = MessageDialogState("登录失败", NetworkErrors.describe(e))
            } finally {
                loading = false
            }
        }
    }

    MochiCompactTitleScaffold(
        title = "登录",
        navigationIcon = { MochiBackButton() },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "使用你的好分数账号登录 HFSPro",
                    style = MochiTheme.textStyles.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = "密码只会以 Base64 编码随登录请求发送，不会保存在本机。",
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }

            MochiSegmentedControl(
                selectedIndex = roleIndex,
                onSelect = { roleIndex = it },
                items = persistentListOf("家长端", "学生端"),
                modifier = Modifier.fillMaxWidth(),
            )

            MochiTextField(
                value = account,
                onValueChange = {
                    account = it
                    accountError = null
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "邮箱/用户名/手机号",
                error = accountError,
                clearButton = false,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                leading = {
                    MochiLucideIcon(
                        "user",
                        tint = MochiTheme.colorScheme.onSurfaceVariant,
                        contentDescription = null,
                    )
                },
            )

            MochiTextField(
                value = password,
                onValueChange = {
                    password = it
                    passwordError = null
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "密码",
                secure = true,
                error = passwordError,
                supportingText = "密码需由数字、字母和符号组成",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    submit()
                }),
                leading = {
                    MochiLucideIcon(
                        "lock",
                        tint = MochiTheme.colorScheme.onSurfaceVariant,
                        contentDescription = null,
                    )
                },
            )

            MochiButton(
                onClick = { submit() },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (loading) {
                    MochiActivityIndicator(size = 18.dp, color = LocalContentColor.current)
                    Spacer(Modifier.width(8.dp))
                    Text("登录中…")
                } else {
                    Text("登录")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MochiButton(
                    onClick = {
                        val roleType = if (roleIndex == 1) 1 else 2
                        openUrl("https://app.haofenshu.com/findPwd/?roleType=$roleType")
                    },
                    style = MochiButtonStyle.Text,
                ) {
                    Text("忘记密码")
                }
                MochiButton(
                    onClick = {
                        tokenInput = ""
                        showTokenDialog = true
                    },
                    style = MochiButtonStyle.Text,
                ) {
                    Text("使用 Token 登录")
                }
            }

            Text(
                text = "如果你没有设置密码，请前往好分数 App 设置密码或找回密码。登录即表示你已阅读并同意用户协议。",
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    MessageDialog(dialog, onDismiss = { dialog = null })

    MochiDialog(
        visible = showTokenDialog,
        onDismissRequest = { showTokenDialog = false },
        title = "输入 Token",
        message = "在好分数登录后获取的 hfs-token，仅保存在本机，不会上传到其他服务。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("使用 Token", MochiDialogActionRole.Primary) {
                val value = tokenInput.trim()
                if (value.isEmpty()) {
                    dialog = MessageDialogState("提示", "请输入有效的token")
                } else {
                    scope.launch {
                        withContext(Dispatchers.IO) { DatabaseManager.saveToken(value) }
                        onLoggedIn()
                    }
                }
            },
        ),
    ) {
        MochiTextField(
            value = tokenInput,
            onValueChange = { tokenInput = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "hfs-token",
            singleLine = false,
            maxLines = 4,
            leading = {
                MochiLucideIcon(
                    "key-round",
                    tint = MochiTheme.colorScheme.onSurfaceVariant,
                    contentDescription = null,
                )
            },
        )
    }
}

private fun encodePassword(text: String): String =
    Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.DEFAULT)
