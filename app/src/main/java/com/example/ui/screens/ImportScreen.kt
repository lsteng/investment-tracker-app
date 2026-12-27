package com.example.ui.screens

import android.app.Activity
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.importer.CsvColumnMapping
import com.example.data.importer.CsvImportEngine
import com.example.data.importer.CsvParsedRow
import com.example.data.importer.CsvPreviewResult
import com.example.data.importer.DuplicatePolicy
import com.example.data.local.TransactionType
import com.example.ui.GoogleSheetsUiState
import com.example.ui.ImportUiState
import com.example.ui.components.AdaptiveButton
import com.example.ui.components.AdaptiveButtonMinHeight
import com.example.ui.components.AdaptiveFilterChip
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
fun ImportScreen(
    importState: ImportUiState,
    googleState: GoogleSheetsUiState,
    onStartGoogleSignIn: (Activity, (PendingIntent) -> Unit) -> Unit,
    onGoogleConsentResult: (Int, Intent?) -> Unit,
    onSwitchGoogleAccount: (Activity, (PendingIntent) -> Unit) -> Unit,
    onSignOutGoogle: () -> Unit,
    onPrivateSheetInputChange: (String) -> Unit,
    onFetchPrivateMetadata: () -> Unit,
    onSelectWorksheet: (String) -> Unit,
    onLoadWorksheetPreview: () -> Unit,
    onSaveOptionalWebClientId: (String) -> Unit,
    onSheetUrlChange: (String) -> Unit,
    onFetchGoogleSheet: () -> Unit,
    onPickLocalCsv: (Uri) -> Unit,
    onPreviewSampleCsv: () -> Unit,
    onUpdateMapping: (CsvColumnMapping) -> Unit,
    onChangeDuplicatePolicy: (DuplicatePolicy) -> Unit,
    onConfirmImport: () -> Unit,
    onClearPreview: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickLocalCsv(uri)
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
                .testTag("import_screen_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionHeader(
                    title = "Google Sheet / CSV 匯入",
                    subtitle = "支援 Google 登入讀取私人試算表、已發布 CSV 連結與本機 CSV 檔案，共用欄位對應與去重驗證"
                )
            }

            // Source 0: Private Google Sheet via Google Account OAuth (spreadsheets.readonly)
            item {
                PrivateGoogleSheetCard(
                    googleState = googleState,
                    onStartSignIn = onStartGoogleSignIn,
                    onConsentResult = onGoogleConsentResult,
                    onSwitchAccount = onSwitchGoogleAccount,
                    onSignOut = onSignOutGoogle,
                    onPrivateSheetInputChange = onPrivateSheetInputChange,
                    onFetchMetadata = onFetchPrivateMetadata,
                    onSelectWorksheet = onSelectWorksheet,
                    onLoadWorksheetPreview = onLoadWorksheetPreview,
                    onSaveOptionalWebClientId = onSaveOptionalWebClientId,
                    onCopyFeedback = onCopyFeedback
                )
            }

            // Source 1: Published Google Sheet CSV Link & Source 2: Local CSV File Picker
            item {
                ResonCard(modifier = Modifier.testTag("import_source_card")) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "免登入匯入：已發布 CSV 連結／本機 CSV 檔",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        OutlinedTextField(
                            value = importState.sheetUrl,
                            onValueChange = onSheetUrlChange,
                            label = { Text("貼上 Google Sheet 已發布的 CSV 連結") },
                            placeholder = { Text("https://docs.google.com/spreadsheets/d/.../pub?output=csv") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_url_input")
                        )

                        EqualHeightButtonRow(horizontalSpacing = 10.dp) {
                            AdaptiveButton(
                                text = "下載並預覽",
                                onClick = onFetchGoogleSheet,
                                enabled = !importState.isLoading,
                                leadingIcon = Icons.Default.CloudDownload,
                                isLoading = importState.isLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChampagneGold,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("fetch_sheet_button")
                            )

                            AdaptiveOutlinedButton(
                                text = "選擇 CSV 檔",
                                onClick = {
                                    filePickerLauncher.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "*/*"))
                                },
                                enabled = !importState.isLoading,
                                leadingIcon = Icons.Default.FileOpen,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("pick_csv_file_button")
                            )
                        }

                        AdaptiveTextButton(
                            text = "用內建範本 CSV 立即試跑匯入預覽",
                            onClick = onPreviewSampleCsv,
                            textColor = AzureAccent,
                            leadingIcon = Icons.Default.Preview,
                            minFontSize = 10.sp,
                            modifier = Modifier.testTag("preview_template_csv_button")
                        )

                        if (!importState.errorMessage.isNullOrBlank()) {
                            Surface(
                                color = TaiwanGainRedContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = TaiwanGainRed, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = importState.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaiwanGainRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        importState.lastImportSummary?.let { sum ->
                            Surface(
                                color = TaiwanLossGreenContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("import_result_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TaiwanLossGreen, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val priceSummaryText = if (sum.updatedPriceCount > 0) {
                                        "、更新現價 ${sum.updatedPriceCount} 檔"
                                    } else ""
                                    Text(
                                        text = "上次匯入成功：新增 ${sum.importedCount} 筆、覆寫 ${sum.overwrittenCount} 筆、略過重複 ${sum.skippedDuplicateCount} 筆、錯誤略過 ${sum.skippedErrorCount} 筆$priceSummaryText。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaiwanLossGreen,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Step 2: Column Mapping + Validation Preview
            val preview = importState.preview
            if (preview != null) {
                item {
                    ColumnMappingAndOptionsCard(
                        preview = preview,
                        duplicatePolicy = importState.duplicatePolicy,
                        onUpdateMapping = onUpdateMapping,
                        onChangeDuplicatePolicy = onChangeDuplicatePolicy,
                        onConfirmImport = onConfirmImport,
                        onClearPreview = onClearPreview
                    )
                }

                item {
                    SectionHeader(
                        title = "資料預覽（共 ${preview.parsedRows.size} 列）",
                        subtitle = "有效 ${preview.validCount} 筆 ・ 重複 ${preview.duplicateCount} 筆 ・ 格式錯誤 ${preview.errorCount} 筆"
                    )
                }

                items(preview.parsedRows, key = { it.rowNumber }) { row ->
                    CsvPreviewRowCard(row = row)
                }
            }

            // Template Column Guide & Copyable Sample CSV
            item {
                ResonCard(modifier = Modifier.testTag("csv_template_guide_card")) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                Icon(Icons.Default.TableChart, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                AutoSizeText(
                                    text = "Google Sheet 範本格式說明",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    minFontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            AdaptiveTextButton(
                                text = "複製標題",
                                onClick = {
                                    copyToClipboard(context, "R.T.投資追蹤 欄位標題", "日期,代號,名稱,股數,價格,手續費,類型,備註")
                                    onCopyFeedback("已複製範本欄位標題列")
                                },
                                textColor = ChampagneGold,
                                leadingIcon = Icons.Default.ContentCopy,
                                modifier = Modifier.testTag("copy_headers_button")
                            )
                        }

                        Text(
                            text = "在 Google 試算表建立下列欄位後，點選「檔案 → 共用 → 發布到網路」，格式選擇「逗號分隔值 (.csv)」，將產生的連結貼回上方即可匯入。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        CsvImportEngine.TEMPLATE_COLUMN_GUIDE.forEach { (colName, desc) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                SingleLineBadge(
                                    text = colName,
                                    containerColor = BorderHairline.copy(alpha = 0.7f),
                                    contentColor = ChampagneGold,
                                    shape = RoundedCornerShape(6.dp),
                                    horizontalPadding = 8.dp,
                                    verticalPadding = 3.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AutoSizeText(
                                text = "範例 CSV 內容",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                minFontSize = 12.sp,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AdaptiveTextButton(
                                text = "複製範例 CSV",
                                onClick = {
                                    copyToClipboard(context, "R.T.投資追蹤 範例 CSV", CsvImportEngine.TEMPLATE_CSV_CONTENT)
                                    onCopyFeedback("已複製範例 CSV 內容，可直接貼入 Google 試算表")
                                },
                                textColor = ChampagneGold,
                                leadingIcon = Icons.Default.ContentCopy,
                                modifier = Modifier.testTag("copy_sample_csv_button")
                            )
                        }

                        Surface(
                            color = ObsidianBg,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = CsvImportEngine.TEMPLATE_CSV_CONTENT,
                                style = MonoNumberSmall,
                                color = TextSecondary,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ColumnMappingAndOptionsCard(
    preview: CsvPreviewResult,
    duplicatePolicy: DuplicatePolicy,
    onUpdateMapping: (CsvColumnMapping) -> Unit,
    onChangeDuplicatePolicy: (DuplicatePolicy) -> Unit,
    onConfirmImport: () -> Unit,
    onClearPreview: () -> Unit
) {
    val headers = preview.headers
    val m = preview.mapping

    ResonCard(
        borderColor = ChampagneGold.copy(alpha = 0.55f),
        modifier = Modifier.testTag("csv_mapping_preview_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    AutoSizeText(
                        text = "步驟 2：欄位對應與重複處理",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        minFontSize = 13.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "來源：${preview.sourceLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AdaptiveTextButton(
                    text = "取消預覽",
                    onClick = onClearPreview,
                    textColor = TextSecondary
                )
            }

            // Interactive column mapping chips
            Text(
                text = "若試算表欄位順序不同，可點選下方按鈕重新對應：",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MappingSelectorChip("日期", m.dateCol, headers) { onUpdateMapping(m.copy(dateCol = it)) }
                MappingSelectorChip("代號", m.symbolCol, headers) { onUpdateMapping(m.copy(symbolCol = it)) }
                MappingSelectorChip("名稱", m.nameCol, headers) { onUpdateMapping(m.copy(nameCol = it)) }
                MappingSelectorChip("股數", m.sharesCol, headers) { onUpdateMapping(m.copy(sharesCol = it)) }
                MappingSelectorChip("價格", m.priceCol, headers) { onUpdateMapping(m.copy(priceCol = it)) }
                MappingSelectorChip(
                    fieldLabel = "現價",
                    selectedCol = m.currentPriceCol,
                    headers = headers,
                    allowUnmapped = true,
                    unmappedLabel = "未提供",
                    modifier = Modifier.testTag("mapping_chip_current_price")
                ) { onUpdateMapping(m.copy(currentPriceCol = it)) }
                MappingSelectorChip("手續費", m.feeCol, headers) { onUpdateMapping(m.copy(feeCol = it)) }
                MappingSelectorChip("類型", m.typeCol, headers) { onUpdateMapping(m.copy(typeCol = it)) }
            }

            // Explicit current-price mapping confirmation indicator (always visible without horizontal scrolling)
            val currentPriceMapped = m.currentPriceCol in headers.indices
            Surface(
                color = if (currentPriceMapped) TaiwanLossGreenContainer.copy(alpha = 0.65f) else BorderHairline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("current_price_mapping_status")
            ) {
                Text(
                    text = if (currentPriceMapped) {
                        "現價欄對應：第 ${m.currentPriceCol + 1} 欄「${headers[m.currentPriceCol]}」（匯入買進或重複列時將同步更新持股參考現價）"
                    } else {
                        "現價欄對應：未提供（維持既有參考現價或預設成交價）"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (currentPriceMapped) TaiwanLossGreen else TextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            Text(
                text = "重複資料處理方式",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                DuplicatePolicy.entries.forEachIndexed { idx, policy ->
                    SegmentedButton(
                        selected = duplicatePolicy == policy,
                        onClick = { onChangeDuplicatePolicy(policy) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = DuplicatePolicy.entries.size),
                        modifier = Modifier
                            .heightIn(min = AdaptiveButtonMinHeight)
                            .testTag("dup_policy_${policy.name}")
                    ) {
                        SegmentedButtonLabel(policy.labelZh)
                    }
                }
            }

            // Validation Summary Chips
            EqualHeightButtonRow(horizontalSpacing = 8.dp) {
                SummaryPill(
                    text = "有效 ${preview.validCount}",
                    fg = TaiwanLossGreen,
                    bg = TaiwanLossGreenContainer,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                SummaryPill(
                    text = "重複 ${preview.duplicateCount}",
                    fg = WarningAmber,
                    bg = WarningAmberContainer,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                SummaryPill(
                    text = "錯誤 ${preview.errorCount}",
                    fg = TaiwanGainRed,
                    bg = TaiwanGainRedContainer,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            AdaptiveButton(
                text = "確認匯入 ${preview.validCount} 筆有效紀錄",
                onClick = onConfirmImport,
                enabled = preview.validCount > 0,
                leadingIcon = Icons.Default.CheckCircle,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBg),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_csv_import_button")
            )
        }
    }
}

@Composable
private fun MappingSelectorChip(
    fieldLabel: String,
    selectedCol: Int,
    headers: List<String>,
    allowUnmapped: Boolean = false,
    unmappedLabel: String = "未對應",
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val colTitle = if (selectedCol in headers.indices) headers[selectedCol] else unmappedLabel

    Box {
        AdaptiveFilterChip(
            selected = selectedCol in headers.indices,
            onClick = { expanded = true },
            label = "$fieldLabel → $colTitle",
            modifier = modifier
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            if (allowUnmapped) {
                DropdownMenuItem(
                    text = { Text("$unmappedLabel（不對應此欄）") },
                    onClick = {
                        onSelect(-1)
                        expanded = false
                    }
                )
            }
            headers.forEachIndexed { idx, headerName ->
                DropdownMenuItem(
                    text = { Text("第 ${idx + 1} 欄：$headerName") },
                    onClick = {
                        onSelect(idx)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun SummaryPill(
    text: String,
    fg: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            AutoSizeText(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                minFontSize = 10.sp,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CsvPreviewRowCard(row: CsvParsedRow) {
    val border = when {
        !row.isValid -> TaiwanGainRed.copy(alpha = 0.65f)
        row.isDuplicate -> WarningAmber.copy(alpha = 0.65f)
        else -> BorderHairline
    }

    ResonCard(
        borderColor = border,
        modifier = Modifier.testTag("csv_preview_row_${row.rowNumber}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "第 ${row.rowNumber} 列",
                    style = MonoNumberSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextSecondary
                )
                when {
                    !row.isValid -> {
                        SingleLineBadge(
                            text = "格式錯誤",
                            containerColor = TaiwanGainRedContainer,
                            contentColor = TaiwanGainRed,
                            leadingIcon = Icons.Default.ErrorOutline,
                            shape = RoundedCornerShape(6.dp),
                            horizontalPadding = 8.dp,
                            verticalPadding = 3.dp
                        )
                    }
                    row.isDuplicate -> {
                        SingleLineBadge(
                            text = "重複資料",
                            containerColor = WarningAmberContainer,
                            contentColor = WarningAmber,
                            leadingIcon = Icons.Default.Warning,
                            shape = RoundedCornerShape(6.dp),
                            horizontalPadding = 8.dp,
                            verticalPadding = 3.dp
                        )
                    }
                    else -> {
                        SingleLineBadge(
                            text = "可匯入",
                            containerColor = TaiwanLossGreenContainer,
                            contentColor = TaiwanLossGreen,
                            shape = RoundedCornerShape(6.dp),
                            horizontalPadding = 8.dp,
                            verticalPadding = 3.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val tx = row.transaction
            if (tx != null) {
                Text(
                    text = "${tx.date} ・ [${TransactionType.labelZh(tx.type)}] ${tx.symbol} ${tx.name}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${TwFormat.shares(tx.shares)} × ${TwFormat.price(tx.price)}（手續費 ${TwFormat.twd(tx.fee)}）",
                    style = MonoNumberSmall,
                    color = TextSecondary
                )
                row.currentPrice?.let { cp ->
                    Text(
                        text = if (row.isDuplicate) {
                            "現價 ${TwFormat.price(cp)}（重複交易略過，仍更新此現價）"
                        } else {
                            "現價 ${TwFormat.price(cp)}（匯入後更新參考現價）"
                        },
                        style = MonoNumberSmall,
                        color = ChampagneGold
                    )
                }
            } else {
                Text(
                    text = row.rawCells.joinToString(" | "),
                    style = MonoNumberSmall,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                row.errors.forEach { err ->
                    Text(
                        text = "• $err",
                        style = MaterialTheme.typography.bodySmall,
                        color = TaiwanGainRed
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
