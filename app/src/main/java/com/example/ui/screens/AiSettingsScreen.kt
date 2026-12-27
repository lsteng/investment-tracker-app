package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ai.AiPortfolioEvaluation
import com.example.notification.DcaNotificationScheduler
import com.example.ui.AiSummaryUiState
import com.example.ui.ApiKeyUiState
import com.example.ui.AppUiState
import com.example.ui.components.AdaptiveButton
import com.example.ui.components.AdaptiveButtonMinHeight
import com.example.ui.components.AdaptiveOutlinedButton
import com.example.ui.components.AdaptiveTextButton
import com.example.ui.components.AutoSizeText
import com.example.ui.components.EqualHeightButtonRow
import com.example.ui.components.ResonCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedButtonLabel
import com.example.ui.components.SingleLineBadge
import com.example.ui.components.TwFormat
import com.example.ui.theme.AzureAccent
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDark
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TaiwanGainRed
import com.example.ui.theme.TaiwanGainRedContainer
import com.example.ui.theme.TaiwanLossGreen
import com.example.ui.theme.TaiwanLossGreenContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer

@Composable
fun AiSettingsScreen(
    state: AppUiState,
    aiState: AiSummaryUiState,
    apiKeyState: ApiKeyUiState,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onGenerateAiSummary: () -> Unit,
    onSaveReminder: (enabled: Boolean, day: Int, hour: Int, minute: Int) -> Unit,
    onSendTestNotification: () -> Boolean,
    onClearSampleData: () -> Unit,
    onReloadSampleData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = AI 評估摘要, 1 = 設定

    var hasPermission by remember { mutableStateOf(DcaNotificationScheduler.hasNotificationPermission(context)) }
    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || DcaNotificationScheduler.hasNotificationPermission(context)
        if (hasPermission) {
            pendingActionAfterPermission?.invoke()
        }
        pendingActionAfterPermission = null
    }

    // API Key input state (masked by default)
    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKeyPlaintext by remember { mutableStateOf(false) }
    var apiKeyInputError by remember { mutableStateOf<String?>(null) }
    var showClearKeyConfirm by remember { mutableStateOf(false) }

    // Reminder settings state
    var reminderEnabled by remember { mutableStateOf(state.settings.reminderEnabled) }
    var reminderDayText by remember { mutableStateOf(state.settings.reminderDay.toString()) }
    var reminderHourText by remember { mutableStateOf("%02d".format(state.settings.reminderHour)) }
    var reminderMinuteText by remember { mutableStateOf("%02d".format(state.settings.reminderMinute)) }
    var reminderError by remember { mutableStateOf<String?>(null) }

    var showClearSampleDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.settings) {
        reminderEnabled = state.settings.reminderEnabled
        reminderDayText = state.settings.reminderDay.toString()
        reminderHourText = "%02d".format(state.settings.reminderHour)
        reminderMinuteText = "%02d".format(state.settings.reminderMinute)
    }

    fun ensurePermissionThen(action: () -> Unit) {
        if (DcaNotificationScheduler.hasNotificationPermission(context)) {
            hasPermission = true
            action()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingActionAfterPermission = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("ai_settings_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top sub-tab switch between AI Summary and Settings
            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_settings_subtab_row")
                ) {
                    SegmentedButton(
                        selected = selectedSubTab == 0,
                        onClick = { selectedSubTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier
                            .heightIn(min = AdaptiveButtonMinHeight)
                            .testTag("subtab_ai_summary")
                    ) {
                        SegmentedButtonLabel("AI 評估摘要")
                    }
                    SegmentedButton(
                        selected = selectedSubTab == 1,
                        onClick = { selectedSubTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier
                            .heightIn(min = AdaptiveButtonMinHeight)
                            .testTag("subtab_settings")
                    ) {
                        SegmentedButtonLabel("設定（API Key／提醒）")
                    }
                }
            }

            if (selectedSubTab == 0) {
                // =====================================================
                // SUB-TAB 0: AI 評估摘要 (BYOK Gemini Only)
                // =====================================================
                item {
                    SectionHeader(
                        title = "AI 評估摘要",
                        subtitle = "使用您個人的 Gemini API Key，依目前持股配置、集中度、月投入達成率與損益產生繁體中文摘要"
                    )
                }

                if (!apiKeyState.hasSavedKey) {
                    // Disabled state when no API key is configured — NO fake/rule-based AI!
                    item {
                        ResonCard(
                            borderColor = WarningAmber.copy(alpha = 0.55f),
                            modifier = Modifier.testTag("ai_missing_key_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "AI 功能停用",
                                        tint = WarningAmber,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    AutoSizeText(
                                        text = "AI 評估摘要目前為停用狀態",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WarningAmber,
                                        minFontSize = 13.sp,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text(
                                    text = "尚未設定 Gemini API Key，請先到設定填入後才能使用 AI 評估摘要。",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Text(
                                    text = "本 App 不使用共享金鑰或雲端代管服務，亦不會以規則式文字冒充 AI 摘要；您的其他投資追蹤功能（總覽、持股交易、CSV 匯入、月投入與提醒）皆可離線完整使用。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )

                                // Explicitly disabled generate button as requested
                                AdaptiveButton(
                                    text = "產生 AI 評估摘要（需先設定 API Key）",
                                    onClick = {},
                                    enabled = false,
                                    leadingIcon = Icons.Default.AutoAwesome,
                                    minFontSize = 10.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("generate_ai_summary_button")
                                )

                                AdaptiveOutlinedButton(
                                    text = "前往設定填入 Gemini API Key",
                                    onClick = { selectedSubTab = 1 },
                                    leadingIcon = Icons.Default.Settings,
                                    iconTint = ChampagneGold,
                                    textColor = ChampagneGold,
                                    minFontSize = 10.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("go_to_settings_for_key_button")
                                )
                            }
                        }
                    }
                } else {
                    // Enabled state when user has configured their own Gemini API Key
                    item {
                        ResonCard(
                            borderColor = ChampagneGold.copy(alpha = 0.5f),
                            modifier = Modifier.testTag("ai_ready_action_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Key,
                                            contentDescription = "已設定個人 Key",
                                            tint = TaiwanLossGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            AutoSizeText(
                                                text = "已啟用個人 Gemini API Key",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TaiwanLossGreen,
                                                minFontSize = 12.sp,
                                                maxLines = 1
                                            )
                                            AutoSizeText(
                                                text = "本機加密儲存：${apiKeyState.maskedPreview ?: "••••••••"}",
                                                style = MonoNumberSmall,
                                                color = TextSecondary,
                                                minFontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AdaptiveTextButton(
                                        text = "管理 Key",
                                        onClick = { selectedSubTab = 1 },
                                        textColor = ChampagneGold,
                                        modifier = Modifier.testTag("manage_key_link_button")
                                    )
                                }

                                AdaptiveButton(
                                    text = if (aiState is AiSummaryUiState.Loading) "Gemini 分析中…"
                                    else if (aiState is AiSummaryUiState.Success) "重新產生 AI 評估摘要"
                                    else "產生 AI 評估摘要",
                                    onClick = onGenerateAiSummary,
                                    enabled = aiState !is AiSummaryUiState.Loading,
                                    leadingIcon = Icons.Default.AutoAwesome,
                                    isLoading = aiState is AiSummaryUiState.Loading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChampagneGold,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("generate_ai_summary_button")
                                )
                            }
                        }
                    }

                    // Render AI response / idle / loading / error states
                    item {
                        when (aiState) {
                            is AiSummaryUiState.Idle -> {
                                ResonCard {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "準備就緒",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "點擊上方「產生 AI 評估摘要」後，App 將使用您本機保存的 Gemini API Key 直接向 Google Gemini 請求分析，整理配置觀察、風險提醒、紀律檢視與下月行動清單。",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                            is AiSummaryUiState.Loading -> {
                                ResonCard {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = ChampagneGold,
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "正在透過您的 Gemini API Key 產生繁體中文評估摘要…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                }
                            }
                            is AiSummaryUiState.Error -> {
                                ResonCard(
                                    containerColor = TaiwanGainRedContainer,
                                    borderColor = TaiwanGainRed.copy(alpha = 0.6f),
                                    modifier = Modifier.testTag("ai_error_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = TaiwanGainRed, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("AI 評估摘要呼叫失敗", style = MaterialTheme.typography.titleMedium, color = TaiwanGainRed)
                                        }
                                        Text(
                                            text = aiState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        EqualHeightButtonRow(horizontalSpacing = 10.dp) {
                                            AdaptiveButton(
                                                text = "重試",
                                                onClick = onGenerateAiSummary,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            )
                                            AdaptiveOutlinedButton(
                                                text = "檢查 API Key",
                                                onClick = { selectedSubTab = 1 },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                            }
                            is AiSummaryUiState.Success -> {
                                AiEvaluationResultView(evaluation = aiState.evaluation)
                            }
                        }
                    }
                }

                // Mandatory Disclaimer Card
                item {
                    ResonCard(
                        containerColor = WarningAmberContainer,
                        borderColor = WarningAmber.copy(alpha = 0.5f),
                        modifier = Modifier.testTag("ai_disclaimer_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.GppMaybe,
                                contentDescription = "免責聲明",
                                tint = WarningAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "免責聲明",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WarningAmber
                                )
                                Text(
                                    text = AiPortfolioEvaluation.MANDATORY_DISCLAIMER,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            } else {
                // =====================================================
                // SUB-TAB 1: 設定 (Gemini API Key + 通知提醒 + 資料管理)
                // =====================================================
                item {
                    SectionHeader(
                        title = "Gemini API Key 設定",
                        subtitle = "選填項目：僅在您想使用 AI 評估摘要時需要填寫，未設定不影響任何其他功能"
                    )
                }

                item {
                    ResonCard(
                        borderColor = if (apiKeyState.hasSavedKey) TaiwanLossGreen.copy(alpha = 0.5f) else BorderHairline,
                        modifier = Modifier.testTag("gemini_api_key_settings_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = "Gemini API Key",
                                        tint = ChampagneGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AutoSizeText(
                                        text = "個人 Gemini API Key",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        minFontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                SingleLineBadge(
                                    text = if (apiKeyState.hasSavedKey) "已加密儲存" else "尚未設定",
                                    containerColor = if (apiKeyState.hasSavedKey) TaiwanLossGreenContainer else WarningAmberContainer,
                                    contentColor = if (apiKeyState.hasSavedKey) TaiwanLossGreen else WarningAmber,
                                    shape = RoundedCornerShape(999.dp),
                                    horizontalPadding = 10.dp,
                                    verticalPadding = 4.dp
                                )
                            }

                            if (apiKeyState.hasSavedKey && apiKeyState.maskedPreview != null) {
                                Surface(
                                    color = ObsidianBg,
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderHairline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AutoSizeText(
                                            text = "目前已儲存金鑰",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            minFontSize = 10.sp,
                                            maxLines = 1,
                                            modifier = Modifier.weight(0.9f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        AutoSizeText(
                                            text = apiKeyState.maskedPreview,
                                            style = MonoNumberSmall.copy(fontWeight = FontWeight.Bold),
                                            color = TaiwanLossGreen,
                                            minFontSize = 10.sp,
                                            maxLines = 1,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(1.1f)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = {
                                    apiKeyInput = it
                                    apiKeyInputError = null
                                },
                                label = {
                                    Text(
                                        if (apiKeyState.hasSavedKey) "輸入新的 Gemini API Key 以覆蓋"
                                        else "貼上您的 Gemini API Key"
                                    )
                                },
                                placeholder = { Text("AIza...") },
                                singleLine = true,
                                visualTransformation = if (showApiKeyPlaintext) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showApiKeyPlaintext = !showApiKeyPlaintext },
                                        modifier = Modifier.testTag("toggle_api_key_visibility")
                                    ) {
                                        Icon(
                                            imageVector = if (showApiKeyPlaintext) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showApiKeyPlaintext) "隱藏 API Key" else "顯示 API Key",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                isError = apiKeyInputError != null,
                                supportingText = apiKeyInputError?.let { msg -> { Text(msg) } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gemini_api_key_input")
                            )

                            EqualHeightButtonRow(horizontalSpacing = 10.dp) {
                                AdaptiveButton(
                                    text = "儲存 Key",
                                    onClick = {
                                        val trimmed = apiKeyInput.trim()
                                        if (trimmed.length < 10) {
                                            apiKeyInputError = "請輸入有效的 Gemini API Key"
                                        } else {
                                            onSaveApiKey(trimmed)
                                            apiKeyInput = ""
                                            showApiKeyPlaintext = false
                                            apiKeyInputError = null
                                        }
                                    },
                                    leadingIcon = Icons.Default.Save,
                                    iconSize = 16.dp,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChampagneGold,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("save_api_key_button")
                                )

                                AdaptiveOutlinedButton(
                                    text = "清除 Key",
                                    onClick = {
                                        if (apiKeyState.hasSavedKey) {
                                            showClearKeyConfirm = true
                                        } else {
                                            apiKeyInput = ""
                                            apiKeyInputError = null
                                        }
                                    },
                                    enabled = apiKeyState.hasSavedKey || apiKeyInput.isNotEmpty(),
                                    leadingIcon = Icons.Default.Delete,
                                    iconTint = TaiwanGainRed,
                                    textColor = TaiwanGainRed,
                                    iconSize = 16.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("clear_api_key_button")
                                )
                            }

                            // Purpose, security, and how-to-get-key explanation
                            Surface(
                                color = ObsidianBg,
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "安全性與取得方式說明",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ChampagneGold
                                    )
                                    Text(
                                        text = "• 用途：僅在您主動點擊「產生 AI 評估摘要」時，由裝置直接透過 HTTPS 傳送至 Google Gemini API 產生繁體中文持股評估。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "• 本機加密保護：金鑰以 Android Keystore（AES-256-GCM）加密保存於本機並排除系統雲端備份，絕不上傳至第三方伺服器。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "• 如何取得：請以瀏覽器開啟 Google AI Studio（aistudio.google.com/apikey），登入 Google 帳號後點擊「Create API key」即可免費建立個人金鑰。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Local Notification Settings Card
                item {
                    SectionHeader(
                        title = "本地投入提醒設定",
                        subtitle = "設定每月提醒日期與時間，設定會持久化保存，關閉 App 後仍可觸發提醒"
                    )
                }

                item {
                    ResonCard(modifier = Modifier.testTag("notification_settings_card")) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "每月投入提醒開關",
                                        tint = if (reminderEnabled) ChampagneGold else TextMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        AutoSizeText(
                                            text = "啟用每月定期定額提醒",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            minFontSize = 13.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (hasPermission) "系統通知權限：已允許" else "系統通知權限：尚未開啟（啟用時將請求）",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (hasPermission) TaiwanLossGreen else WarningAmber
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = reminderEnabled,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            ensurePermissionThen {
                                                reminderEnabled = true
                                                val d = reminderDayText.toIntOrNull()?.coerceIn(1, 28) ?: 5
                                                val h = reminderHourText.toIntOrNull()?.coerceIn(0, 23) ?: 9
                                                val m = reminderMinuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                                                onSaveReminder(true, d, h, m)
                                            }
                                        } else {
                                            reminderEnabled = false
                                            val d = reminderDayText.toIntOrNull()?.coerceIn(1, 28) ?: 5
                                            val h = reminderHourText.toIntOrNull()?.coerceIn(0, 23) ?: 9
                                            val m = reminderMinuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                                            onSaveReminder(false, d, h, m)
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = ObsidianBg,
                                        checkedTrackColor = ChampagneGold
                                    ),
                                    modifier = Modifier.testTag("reminder_enable_switch")
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = reminderDayText,
                                    onValueChange = { reminderDayText = it; reminderError = null },
                                    label = {
                                        AutoSizeText(
                                            text = "每月日期 (1-28)",
                                            minFontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .testTag("reminder_day_input")
                                )
                                OutlinedTextField(
                                    value = reminderHourText,
                                    onValueChange = { reminderHourText = it; reminderError = null },
                                    label = {
                                        AutoSizeText(
                                            text = "時 (0-23)",
                                            minFontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag("reminder_hour_input")
                                )
                                OutlinedTextField(
                                    value = reminderMinuteText,
                                    onValueChange = { reminderMinuteText = it; reminderError = null },
                                    label = {
                                        AutoSizeText(
                                            text = "分 (0-59)",
                                            minFontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag("reminder_minute_input")
                                )
                            }

                            Surface(
                                color = ObsidianBg,
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("提醒內容預覽", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (state.settings.hasDcaPlan && state.settings.monthlyTargetAmount > 0.0) {
                                            "本月定期定額目標金額為 ${TwFormat.twd(state.settings.monthlyTargetAmount)}，記得確認扣款帳戶餘額並記錄本月 ETF 投入！"
                                        } else {
                                            "記得確認扣款帳戶餘額並記錄本月 ETF 投入（尚未設定月投入目標金額）！"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            if (reminderError != null) {
                                Text(reminderError!!, color = TaiwanGainRed, style = MaterialTheme.typography.bodySmall)
                            }

                            EqualHeightButtonRow(horizontalSpacing = 10.dp) {
                                AdaptiveButton(
                                    text = "儲存排程",
                                    onClick = {
                                        val d = reminderDayText.trim().toIntOrNull()
                                        val h = reminderHourText.trim().toIntOrNull()
                                        val m = reminderMinuteText.trim().toIntOrNull()
                                        when {
                                            d == null || d !in 1..28 -> reminderError = "提醒日期請輸入 1 到 28"
                                            h == null || h !in 0..23 -> reminderError = "小時請輸入 0 到 23"
                                            m == null || m !in 0..59 -> reminderError = "分鐘請輸入 0 到 59"
                                            else -> {
                                                reminderError = null
                                                if (reminderEnabled) {
                                                    ensurePermissionThen { onSaveReminder(true, d, h, m) }
                                                } else {
                                                    onSaveReminder(false, d, h, m)
                                                }
                                            }
                                        }
                                    },
                                    leadingIcon = Icons.Default.CheckCircle,
                                    iconSize = 16.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("save_reminder_button")
                                )

                                AdaptiveOutlinedButton(
                                    text = "發送測試通知",
                                    onClick = {
                                        ensurePermissionThen {
                                            onSendTestNotification()
                                        }
                                    },
                                    leadingIcon = Icons.Default.Send,
                                    iconSize = 16.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("send_test_notification_button")
                                )
                            }
                        }
                    }
                }

                // Data & Sample Management Card
                item {
                    ResonCard(modifier = Modifier.testTag("data_management_card")) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "本地資料與範例管理",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "所有持股、交易與設定皆儲存於本機 Room 資料庫與 DataStore，完全支援離線瀏覽與編輯。",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            EqualHeightButtonRow(horizontalSpacing = 10.dp) {
                                AdaptiveOutlinedButton(
                                    text = "清除範例資料",
                                    onClick = { showClearSampleDialog = true },
                                    enabled = state.portfolio.hasSampleData,
                                    leadingIcon = Icons.Default.DeleteSweep,
                                    iconSize = 16.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("settings_clear_sample_btn")
                                )
                                AdaptiveOutlinedButton(
                                    text = "載入示範資料",
                                    onClick = onReloadSampleData,
                                    leadingIcon = Icons.Default.Refresh,
                                    iconSize = 16.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("settings_reload_sample_btn")
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showClearKeyConfirm) {
        AlertDialog(
            onDismissRequest = { showClearKeyConfirm = false },
            title = { Text("清除本機 Gemini API Key？") },
            text = { Text("清除後將會從裝置安全儲存中移除您的 Key，並停用 AI 評估摘要功能；其他投資追蹤資料不受影響。") },
            confirmButton = {
                AdaptiveButton(
                    text = "確認清除",
                    onClick = {
                        showClearKeyConfirm = false
                        apiKeyInput = ""
                        showApiKeyPlaintext = false
                        onClearApiKey()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TaiwanGainRed),
                    modifier = Modifier.testTag("confirm_clear_api_key_button")
                )
            },
            dismissButton = {
                AdaptiveTextButton(text = "取消", onClick = { showClearKeyConfirm = false })
            }
        )
    }

    if (showClearSampleDialog) {
        AlertDialog(
            onDismissRequest = { showClearSampleDialog = false },
            title = { Text("清除範例資料？") },
            text = { Text("將移除標記為「範例資料」的台股 ETF 與交易示範項目，您的個人新增或匯入紀錄不會受到影響。") },
            confirmButton = {
                AdaptiveButton(
                    text = "確認清除",
                    onClick = {
                        showClearSampleDialog = false
                        onClearSampleData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber, contentColor = ObsidianBg)
                )
            },
            dismissButton = {
                AdaptiveTextButton(text = "取消", onClick = { showClearSampleDialog = false })
            }
        )
    }
}

@Composable
private fun AiEvaluationResultView(evaluation: AiPortfolioEvaluation) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResonCard(
            borderColor = ChampagneGold.copy(alpha = 0.55f),
            modifier = Modifier.testTag("ai_evaluation_headline_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SingleLineBadge(
                        text = "Gemini (${evaluation.modelUsed})",
                        containerColor = ChampagneGoldDark,
                        contentColor = ChampagneGold,
                        shape = RoundedCornerShape(999.dp),
                        horizontalPadding = 10.dp,
                        verticalPadding = 4.dp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AutoSizeText(
                        text = evaluation.generatedAtLabel,
                        style = MonoNumberSmall,
                        color = TextMuted,
                        minFontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = evaluation.headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (evaluation.allocationObservations.isNotEmpty()) {
            EvaluationBulletCard("1. 配置觀察", evaluation.allocationObservations, ChampagneGold)
        }
        if (evaluation.riskReminders.isNotEmpty()) {
            EvaluationBulletCard("2. 風險提醒", evaluation.riskReminders, TaiwanGainRed)
        }
        if (evaluation.disciplineReview.isNotEmpty()) {
            EvaluationBulletCard("3. 定期定額紀律檢視", evaluation.disciplineReview, AzureAccent)
        }
        if (evaluation.nextMonthChecklist.isNotEmpty()) {
            EvaluationBulletCard("4. 下月行動清單", evaluation.nextMonthChecklist, TaiwanLossGreen)
        }
    }
}

@Composable
private fun EvaluationBulletCard(
    title: String,
    items: List<String>,
    accentColor: androidx.compose.ui.graphics.Color
) {
    ResonCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            items.forEach { line ->
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = accentColor,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
