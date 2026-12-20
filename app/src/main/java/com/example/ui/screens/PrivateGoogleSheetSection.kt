package com.example.ui.screens

import android.app.Activity
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.sheets.GoogleSheetsAuthManager
import com.example.ui.GoogleSheetsUiState
import com.example.ui.components.ResonCard
import com.example.ui.theme.AzureAccent
import com.example.ui.theme.AzureDarkContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TaiwanGainRed
import com.example.ui.theme.TaiwanGainRedContainer
import com.example.ui.theme.TaiwanLossGreen
import com.example.ui.theme.TaiwanLossGreenContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun PrivateGoogleSheetCard(
    googleState: GoogleSheetsUiState,
    onStartSignIn: (Activity, (PendingIntent) -> Unit) -> Unit,
    onConsentResult: (Int, Intent?) -> Unit,
    onSwitchAccount: (Activity, (PendingIntent) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onPrivateSheetInputChange: (String) -> Unit,
    onFetchMetadata: () -> Unit,
    onSelectWorksheet: (String) -> Unit,
    onLoadWorksheetPreview: () -> Unit,
    onSaveOptionalWebClientId: (String) -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showSetupGuide by remember { mutableStateOf(false) }
    var webClientIdDraft by remember(googleState.optionalWebClientId) {
        mutableStateOf(googleState.optionalWebClientId)
    }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onConsentResult(result.resultCode, result.data)
    }

    fun launchConsent(pendingIntent: PendingIntent) {
        consentLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
    }

    ResonCard(
        borderColor = if (googleState.isAuthorized) TaiwanLossGreen.copy(alpha = 0.5f) else AzureAccent.copy(alpha = 0.45f),
        modifier = modifier.testTag("private_google_sheet_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Title & Minimal Scope Badge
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
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "私人 Google Sheet 授權",
                        tint = AzureAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "私人 Google Sheet 授權匯入",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    color = if (googleState.isAuthorized) TaiwanLossGreenContainer else AzureDarkContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (googleState.isAuthorized) "已授權唯讀" else "Sheets API",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (googleState.isAuthorized) TaiwanLossGreen else AzureAccent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "透過 Google 登入並僅授權最小唯讀範圍（spreadsheets.readonly），無須將試算表設為公開即可直接讀取私人 Google Sheet 並選擇工作表。",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            // Account State / Sign-In Action
            if (!googleState.isAuthorized) {
                Button(
                    onClick = {
                        val activity = context.findActivity()
                        if (activity != null) {
                            onStartSignIn(activity, ::launchConsent)
                        }
                    },
                    enabled = !googleState.isAuthorizing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AzureAccent,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_sheets_button")
                ) {
                    if (googleState.isAuthorizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianBg
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (googleState.isAuthorizing) "正在連線 Google 授權…" else "使用 Google 帳戶登入")
                }
            } else {
                // Signed-in account panel
                Surface(
                    color = ObsidianBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_signed_in_account_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "已登入 Google 帳戶",
                                tint = TaiwanLossGreen,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = googleState.account?.displayName ?: "Google 帳戶",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = googleState.account?.email ?: "",
                                    style = MonoNumberSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val activity = context.findActivity()
                                    if (activity != null) {
                                        onSwitchAccount(activity, ::launchConsent)
                                    }
                                },
                                enabled = !googleState.isAuthorizing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("google_switch_account_button")
                            ) {
                                Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("切換帳戶")
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                enabled = !googleState.isAuthorizing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("google_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp), tint = TaiwanGainRed)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("登出", color = TaiwanGainRed)
                            }
                        }
                    }
                }

                // Private Google Sheet URL / Spreadsheet ID input
                OutlinedTextField(
                    value = googleState.privateSheetInput,
                    onValueChange = onPrivateSheetInputChange,
                    label = { Text("貼上私人 Google Sheet 網址或試算表 ID") },
                    placeholder = { Text("https://docs.google.com/spreadsheets/d/.../edit") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("private_sheet_id_input")
                )

                Button(
                    onClick = onFetchMetadata,
                    enabled = !googleState.isLoadingMetadata && googleState.privateSheetInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampagneGold,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fetch_worksheets_button")
                ) {
                    if (googleState.isLoadingMetadata) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianBg
                        )
                    } else {
                        Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (googleState.isLoadingMetadata) "讀取試算表工作表中…" else "讀取工作表清單")
                }

                // Worksheet selection once metadata is fetched
                googleState.spreadsheetMetadata?.let { meta ->
                    Surface(
                        color = ObsidianBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("worksheet_selector_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "試算表：${meta.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = ChampagneGold
                            )
                            Text(
                                text = "選擇要匯入的工作表（共 ${meta.worksheets.size} 個）：",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                meta.worksheets.forEach { ws ->
                                    FilterChip(
                                        selected = googleState.selectedWorksheetTitle == ws.title,
                                        onClick = { onSelectWorksheet(ws.title) },
                                        label = { Text(ws.title) },
                                        modifier = Modifier.testTag("worksheet_chip_${ws.title}")
                                    )
                                }
                            }

                            Button(
                                onClick = onLoadWorksheetPreview,
                                enabled = !googleState.isLoadingWorksheet && !googleState.selectedWorksheetTitle.isNullOrBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("load_worksheet_preview_button")
                            ) {
                                if (googleState.isLoadingWorksheet) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (googleState.isLoadingWorksheet) "載入工作表資料中…"
                                    else "讀取「${googleState.selectedWorksheetTitle.orEmpty()}」並預覽匯入"
                                )
                            }
                        }
                    }
                }
            }

            // Clear Error Banner for Auth / Permission / API failures
            if (!googleState.authErrorMessage.isNullOrBlank()) {
                Surface(
                    color = TaiwanGainRedContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sheets_auth_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "授權錯誤",
                            tint = TaiwanGainRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = googleState.authErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TaiwanGainRed
                        )
                    }
                }
            }

            // Expandable Google Cloud OAuth Setup Guide (No Firebase)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showSetupGuide = !showSetupGuide },
                    modifier = Modifier.testTag("toggle_oauth_setup_guide")
                ) {
                    Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChampagneGold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Google Cloud OAuth 設定步驟（免 Firebase）", color = ChampagneGold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showSetupGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showSetupGuide) {
                Surface(
                    color = ObsidianBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("oauth_setup_guide_content")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "權限範圍說明（最小權限原則）",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampagneGold
                        )
                        Text(
                            text = "本 App 僅申請 spreadsheets.readonly（搭配 openid/email/profile 顯示登入帳戶），刻意不申請 drive.readonly 或 drive.file，避免要求瀏覽整份 Google 雲端硬碟；您只需貼上指定試算表網址或 ID 即可安全讀取。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Google Cloud Console 設定清單",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampagneGold
                        )

                        CopyableCredentialRow(
                            label = "Android 套件名稱",
                            value = GoogleSheetsAuthManager.APP_PACKAGE_NAME,
                            onCopy = {
                                copyPlainText(context, "套件名稱", GoogleSheetsAuthManager.APP_PACKAGE_NAME)
                                onCopyFeedback("已複製套件名稱")
                            }
                        )
                        CopyableCredentialRow(
                            label = "Debug SHA-1 指紋",
                            value = GoogleSheetsAuthManager.DEBUG_SHA1_FINGERPRINT,
                            onCopy = {
                                copyPlainText(context, "SHA-1", GoogleSheetsAuthManager.DEBUG_SHA1_FINGERPRINT)
                                onCopyFeedback("已複製 Debug SHA-1 指紋")
                            }
                        )

                        Text(
                            text = "1. 於 Google Cloud Console 建立或選擇專案（無須啟用 Firebase）。\n" +
                                "2. 前往「API 和服務 → 程式庫」，搜尋並啟用「Google Sheets API」。\n" +
                                "3. 前往「Google Auth Platform → 對象 / OAuth 同意畫面」，設定外部測試並加入您的 Gmail 為測試使用者，範圍加入 spreadsheets.readonly。\n" +
                                "4. 前往「用戶端 → 建立用戶端 → Android」，填入上方套件名稱與 SHA-1（Release 版請改填正式金鑰 SHA-1）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "選填：Web 用戶端 ID（用於 Credential Manager 帳戶選單）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "此為公開 Client ID（非密鑰）。若留空，App 會直接使用 Android OAuth 用戶端授權；若填入同一專案的 Web Client ID，登入時會先彈出 Credential Manager 帳戶選擇卡片。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = webClientIdDraft,
                                onValueChange = { webClientIdDraft = it },
                                label = { Text("Web Client ID（選填）") },
                                placeholder = { Text("xxxx.apps.googleusercontent.com") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("optional_web_client_id_input")
                            )
                            OutlinedButton(
                                onClick = { onSaveOptionalWebClientId(webClientIdDraft) },
                                modifier = Modifier.testTag("save_web_client_id_button")
                            ) {
                                Text("儲存")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyableCredentialRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
                text = value,
                style = MonoNumberSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
        }
        IconButton(onClick = onCopy) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "複製 $label",
                tint = ChampagneGold,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun copyPlainText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
