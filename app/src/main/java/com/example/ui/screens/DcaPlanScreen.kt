package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DcaAllocationEntity
import com.example.data.local.DcaRecordEntity
import com.example.domain.model.TaiwanEtfCatalog
import com.example.ui.AppUiState
import com.example.ui.components.AdaptiveButton
import com.example.ui.components.AdaptiveOutlinedButton
import com.example.ui.components.AdaptiveTextButton
import com.example.ui.components.AutoShrinkNumberText
import com.example.ui.components.AutoSizeText
import com.example.ui.components.CumulativeDcaChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EqualHeightButtonRow
import com.example.ui.components.ResonCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SingleLineBadge
import com.example.ui.components.TwFormat
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDark
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TaiwanGainRed
import com.example.ui.theme.TaiwanGainRedContainer
import com.example.ui.theme.TaiwanLossGreen
import com.example.ui.theme.TaiwanLossGreenContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

private data class EditableAllocation(
    val symbol: String,
    val name: String,
    val percentText: String
)

@Composable
fun DcaPlanScreen(
    state: AppUiState,
    onSavePlan: (monthlyTarget: Double, dayOfMonth: Int, allocations: List<DcaAllocationEntity>) -> Unit,
    onExecuteMonthlyDca: (note: String) -> Unit,
    onDeleteDcaRecord: (yearMonth: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetText by remember {
        mutableStateOf(
            if (state.settings.hasDcaPlan && state.settings.monthlyTargetAmount > 0.0) {
                state.settings.monthlyTargetAmount.toLong().toString()
            } else ""
        )
    }
    var dayText by remember { mutableStateOf(state.settings.dcaDayOfMonth.toString()) }
    val editableAllocs = remember { mutableStateListOf<EditableAllocation>() }
    var planValidationError by remember { mutableStateOf<String?>(null) }

    var showAddAllocDialog by remember { mutableStateOf(false) }
    var showExecuteConfirm by remember { mutableStateOf(false) }
    var deletingRecord by remember { mutableStateOf<DcaRecordEntity?>(null) }

    LaunchedEffect(
        state.settings.hasDcaPlan,
        state.settings.monthlyTargetAmount,
        state.settings.dcaDayOfMonth,
        state.dcaAllocations
    ) {
        targetText = if (state.settings.hasDcaPlan && state.settings.monthlyTargetAmount > 0.0) {
            state.settings.monthlyTargetAmount.toLong().toString()
        } else ""
        dayText = state.settings.dcaDayOfMonth.toString()
        editableAllocs.clear()
        editableAllocs.addAll(
            state.dcaAllocations.map {
                EditableAllocation(
                    symbol = it.symbol,
                    name = it.name,
                    percentText = if (it.percentage % 1.0 == 0.0) it.percentage.toInt().toString() else it.percentage.toString()
                )
            }
        )
    }

    val totalPercent = editableAllocs.sumOf { it.percentText.toDoubleOrNull() ?: 0.0 }
    val isPercentValid = editableAllocs.isNotEmpty() && abs(totalPercent - 100.0) < 0.01
    val portfolio = state.portfolio

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("dca_screen_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionHeader(
                    title = "月投入（定期定額）計畫",
                    subtitle = "設定每月目標金額、扣款日與各 ETF 比例（合計須為 100%），並支援一鍵記帳"
                )
            }

            // Current Month Execution Progress Card
            item {
                ResonCard(
                    borderColor = ChampagneGold.copy(alpha = 0.5f),
                    modifier = Modifier.testTag("dca_current_month_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (!portfolio.hasDcaPlan) {
                            Text(
                                text = "尚未設定月投入計畫",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "請在下方填寫您的每月目標金額、扣款日，並配置 ETF 比例（合計 100%）後點選「儲存計畫」，即可開始追蹤本月達成進度。",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            if (portfolio.currentMonthInvested > 0.0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "本月已記錄一般買進：${TwFormat.twd(portfolio.currentMonthInvested)}（不含期初匯入）",
                                    style = MonoNumberSmall,
                                    color = ChampagneGold
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AutoSizeText(
                                    text = "${portfolio.currentYearMonth} 本月達成進度",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    minFontSize = 13.sp,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val pct = if (portfolio.monthlyTargetAmount > 0) {
                                    portfolio.currentMonthInvested / portfolio.monthlyTargetAmount * 100.0
                                } else 0.0
                                SingleLineBadge(
                                    text = if (pct >= 99.0) "本月已達標" else "進度 ${TwFormat.percent(pct)}",
                                    containerColor = if (pct >= 99.0) TaiwanLossGreenContainer else ChampagneGoldDark,
                                    contentColor = if (pct >= 99.0) TaiwanLossGreen else ChampagneGold
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    AutoSizeText(
                                        text = "本月已投入（不含期初）",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        minFontSize = 10.sp,
                                        maxLines = 1
                                    )
                                    AutoShrinkNumberText(
                                        text = TwFormat.twd(portfolio.currentMonthInvested),
                                        style = MonoNumberMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        minFontSize = 13.sp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AutoSizeText(
                                        text = "每月目標金額",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        minFontSize = 10.sp,
                                        maxLines = 1,
                                        textAlign = TextAlign.End
                                    )
                                    AutoShrinkNumberText(
                                        text = TwFormat.twd(portfolio.monthlyTargetAmount),
                                        style = MonoNumberMedium,
                                        color = ChampagneGold,
                                        minFontSize = 13.sp,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            LinearProgressIndicator(
                                progress = { portfolio.monthlyProgressRatio.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = ChampagneGold,
                                trackColor = BorderHairline
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            AdaptiveButton(
                                text = "一鍵將本月計畫記為已投入（自動產生交易）",
                                onClick = { showExecuteConfirm = true },
                                enabled = state.settings.hasDcaPlan &&
                                    state.settings.monthlyTargetAmount > 0.0 &&
                                    state.dcaAllocations.isNotEmpty() &&
                                    abs(state.dcaAllocations.sumOf { it.percentage } - 100.0) < 0.1,
                                leadingIcon = Icons.Default.PlayArrow,
                                minFontSize = 10.sp,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChampagneGold,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("execute_monthly_dca_button")
                            )
                        }
                    }
                }
            }

            // Cumulative Investment Chart Card
            item {
                ResonCard(modifier = Modifier.testTag("dca_cumulative_chart_card")) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "歷月投入與累計曲線",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val totalCum = state.dcaChartPoints.lastOrNull()?.cumulativeAmount ?: 0.0
                        Text(
                            text = "近期累計投入 ${TwFormat.twd(totalCum)}",
                            style = MonoNumberSmall,
                            color = ChampagneGold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (state.dcaChartPoints.isEmpty()) {
                            Text(
                                text = "尚無歷月買進資料，完成首次月投入後將自動繪製累計曲線。",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            CumulativeDcaChart(points = state.dcaChartPoints)
                        }
                    }
                }
            }

            // Plan Editor Card (Monthly Target, Day, and ETF Allocations with 100% validation)
            item {
                ResonCard(modifier = Modifier.testTag("dca_plan_editor_card")) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "月投入預算與 ETF 分配比例",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = targetText,
                                onValueChange = { targetText = it; planValidationError = null },
                                label = {
                                    AutoSizeText(
                                        text = "每月投入金額 (TWD)",
                                        minFontSize = 10.sp,
                                        maxLines = 1
                                    )
                                },
                                placeholder = { Text("請輸入金額") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("dca_target_amount_input")
                            )
                            OutlinedTextField(
                                value = dayText,
                                onValueChange = { dayText = it; planValidationError = null },
                                label = {
                                    AutoSizeText(
                                        text = "扣款日 (1-28)",
                                        minFontSize = 10.sp,
                                        maxLines = 1
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .testTag("dca_day_input")
                            )
                        }

                        // Validation status banner for 100% sum
                        Surface(
                            color = if (isPercentValid) TaiwanLossGreenContainer else TaiwanGainRedContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isPercentValid) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (isPercentValid) TaiwanLossGreen else TaiwanGainRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isPercentValid) "比例合計 100%，可儲存計畫"
                                    else "目前合計 ${TwFormat.percent(totalPercent)}（須剛好等於 100%）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isPercentValid) TaiwanLossGreen else TaiwanGainRed,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val targetBudget = targetText.toDoubleOrNull() ?: 0.0

                        editableAllocs.forEachIndexed { idx, alloc ->
                            val pctVal = alloc.percentText.toDoubleOrNull() ?: 0.0
                            val allocatedTwd = targetBudget * pctVal / 100.0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    AutoSizeText(
                                        text = "${alloc.symbol} ${alloc.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        minFontSize = 12.sp,
                                        maxLines = 1
                                    )
                                    AutoSizeText(
                                        text = "約 ${TwFormat.twd(allocatedTwd)} / 月",
                                        style = MonoNumberSmall,
                                        color = TextSecondary,
                                        minFontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                                OutlinedTextField(
                                    value = alloc.percentText,
                                    onValueChange = { newVal ->
                                        editableAllocs[idx] = alloc.copy(percentText = newVal)
                                        planValidationError = null
                                    },
                                    suffix = { Text("%") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .widthIn(min = 96.dp, max = 112.dp)
                                        .testTag("dca_alloc_pct_${alloc.symbol}")
                                )
                                IconButton(
                                    onClick = { editableAllocs.removeAt(idx) },
                                    modifier = Modifier.testTag("dca_remove_alloc_${alloc.symbol}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "移除 ${alloc.symbol} 分配",
                                        tint = TaiwanGainRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (planValidationError != null) {
                            Text(
                                text = planValidationError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = TaiwanGainRed
                            )
                        }

                        EqualHeightButtonRow(horizontalSpacing = 10.dp) {
                            AdaptiveOutlinedButton(
                                text = "加入 ETF",
                                onClick = { showAddAllocDialog = true },
                                leadingIcon = Icons.Default.Add,
                                iconSize = 16.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("dca_add_etf_button")
                            )
                            AdaptiveButton(
                                text = "儲存計畫",
                                onClick = {
                                    val target = targetText.trim().toDoubleOrNull()
                                    val day = dayText.trim().toIntOrNull()
                                    val mapped = editableAllocs.mapNotNull { item ->
                                        val p = item.percentText.trim().toDoubleOrNull()
                                        if (p != null && p > 0) DcaAllocationEntity(item.symbol, item.name, p) else null
                                    }
                                    val sum = mapped.sumOf { it.percentage }
                                    when {
                                        target == null || target <= 0.0 -> planValidationError = "每月投入金額須大於 0"
                                        day == null || day !in 1..28 -> planValidationError = "扣款日請輸入 1 到 28"
                                        mapped.isEmpty() -> planValidationError = "請至少配置一檔 ETF"
                                        abs(sum - 100.0) > 0.01 -> planValidationError = "所有 ETF 分配百分比合計必須等於 100%（目前 ${TwFormat.percent(sum)}）"
                                        else -> {
                                            planValidationError = null
                                            onSavePlan(target, day, mapped)
                                        }
                                    }
                                },
                                leadingIcon = Icons.Default.Save,
                                iconSize = 16.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("save_dca_plan_button")
                            )
                        }
                    }
                }
            }

            // Monthly History Records
            item {
                SectionHeader(
                    title = "歷月投入紀錄",
                    subtitle = "記錄每個月實際執行定期定額的達成狀況"
                )
            }

            if (state.dcaRecords.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "尚無歷月投入紀錄",
                        description = "設定好上方的月投入計畫後，點擊「一鍵將本月計畫記為已投入」，即可自動建立紀錄與買進交易。"
                    )
                }
            } else {
                items(state.dcaRecords, key = { it.yearMonth }) { record ->
                    DcaRecordCard(
                        record = record,
                        onDelete = { deletingRecord = record }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showAddAllocDialog) {
        AddDcaAllocationDialog(
            existingSymbols = editableAllocs.map { it.symbol.uppercase() }.toSet(),
            holdings = state.portfolio.holdings.map { it.symbol to it.name },
            onDismiss = { showAddAllocDialog = false },
            onAdd = { symbol, name, pct ->
                editableAllocs.add(EditableAllocation(symbol.uppercase(), name, pct.toString()))
                showAddAllocDialog = false
            }
        )
    }

    if (showExecuteConfirm) {
        val allocs = state.dcaAllocations
        val targetAmt = state.settings.monthlyTargetAmount
        AlertDialog(
            onDismissRequest = { showExecuteConfirm = false },
            title = { Text("執行 ${portfolio.currentYearMonth} 月投入計畫？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "系統將依各 ETF 最新手動參考價，將目標金額 ${TwFormat.twd(targetAmt)} 換算為股數並自動產生以下買進交易：",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    allocs.forEach { a ->
                        val budget = targetAmt * a.percentage / 100.0
                        Text(
                            text = "• ${a.symbol} ${a.name}：${a.percentage.toInt()}%（約 ${TwFormat.twd(budget)}）",
                            style = MonoNumberSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                AdaptiveButton(
                    text = "確認記為已投入",
                    onClick = {
                        showExecuteConfirm = false
                        onExecuteMonthlyDca("月投入計畫一鍵執行")
                    },
                    modifier = Modifier.testTag("confirm_execute_dca_button")
                )
            },
            dismissButton = {
                AdaptiveTextButton(text = "取消", onClick = { showExecuteConfirm = false })
            }
        )
    }

    deletingRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { deletingRecord = null },
            title = { Text("刪除 ${rec.yearMonth} 投入紀錄？") },
            text = { Text("僅會移除此月的定期定額達成紀錄，已產生的個別買賣交易仍會保留於「持股」明細中。") },
            confirmButton = {
                AdaptiveButton(
                    text = "確認刪除",
                    onClick = {
                        onDeleteDcaRecord(rec.yearMonth)
                        deletingRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TaiwanGainRed),
                    modifier = Modifier.testTag("confirm_delete_dca_record")
                )
            },
            dismissButton = {
                AdaptiveTextButton(text = "取消", onClick = { deletingRecord = null })
            }
        )
    }
}

@Composable
private fun DcaRecordCard(
    record: DcaRecordEntity,
    onDelete: () -> Unit
) {
    val pct = if (record.targetAmount > 0.0) (record.investedAmount / record.targetAmount * 100.0) else 0.0
    ResonCard(modifier = Modifier.testTag("dca_record_${record.yearMonth}")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = record.yearMonth,
                        style = MonoNumberSmall.copy(fontWeight = FontWeight.Bold),
                        color = ChampagneGold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AutoSizeText(
                        text = "執行日 ${record.executedDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        minFontSize = 10.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                AutoSizeText(
                    text = "實投 ${TwFormat.twd(record.investedAmount)} / 目標 ${TwFormat.twd(record.targetAmount)}（${TwFormat.percent(pct)}）",
                    style = MonoNumberSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    minFontSize = 10.sp,
                    maxLines = 2
                )
                if (record.note.isNotBlank()) {
                    Text(
                        text = record.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_dca_record_${record.yearMonth}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "刪除 ${record.yearMonth} 紀錄",
                    tint = TaiwanGainRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AddDcaAllocationDialog(
    existingSymbols: Set<String>,
    holdings: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onAdd: (symbol: String, name: String, pct: Int) -> Unit
) {
    val candidates = (holdings + TaiwanEtfCatalog.popularEtfs.map { it.symbol to it.name })
        .distinctBy { it.first.uppercase() }
        .filter { !existingSymbols.contains(it.first.uppercase()) }

    var symbol by remember { mutableStateOf(candidates.firstOrNull()?.first ?: "") }
    var name by remember { mutableStateOf(candidates.firstOrNull()?.second ?: "") }
    var pctText by remember { mutableStateOf("10") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("加入定期定額 ETF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = symbol,
                    onValueChange = {
                        symbol = it.uppercase()
                        TaiwanEtfCatalog.findBySymbol(it)?.let { k -> name = k.name }
                        err = null
                    },
                    label = { Text("ETF 代號*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ETF 名稱*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pctText,
                    onValueChange = { pctText = it; err = null },
                    label = { Text("分配比例 (%)*") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(err!!, color = TaiwanGainRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            AdaptiveButton(
                text = "加入",
                onClick = {
                    val s = symbol.trim().uppercase()
                    val p = pctText.trim().toIntOrNull()
                    when {
                        s.isEmpty() -> err = "請輸入 ETF 代號"
                        existingSymbols.contains(s) -> err = "此 ETF 已在計畫清單中"
                        p == null || p !in 1..100 -> err = "比例請輸入 1 到 100"
                        else -> onAdd(s, name.trim().ifBlank { s }, p)
                    }
                }
            )
        },
        dismissButton = {
            AdaptiveTextButton(text = "取消", onClick = onDismiss)
        }
    )
}
