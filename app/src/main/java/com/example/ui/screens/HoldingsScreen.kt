package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.domain.model.HoldingSummary
import com.example.domain.model.TaiwanEtfCatalog
import com.example.domain.model.todayIsoDateString
import com.example.ui.AppUiState
import com.example.ui.components.AdaptiveButton
import com.example.ui.components.AdaptiveButtonMinHeight
import com.example.ui.components.AdaptiveFilterChip
import com.example.ui.components.AdaptiveOutlinedButton
import com.example.ui.components.AdaptiveTextButton
import com.example.ui.components.AutoSizeText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EqualHeightButtonRow
import com.example.ui.components.ResonCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedButtonLabel
import com.example.ui.components.SingleLineBadge
import com.example.ui.components.TwFormat
import com.example.ui.theme.AzureAccent
import com.example.ui.theme.AzureDarkContainer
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

@Composable
fun HoldingsScreen(
    state: AppUiState,
    onSaveHolding: (symbol: String, name: String, category: String, manualPrice: Double, note: String) -> Unit,
    onUpdateManualPrice: (symbol: String, price: Double) -> Unit,
    onDeleteHolding: (symbol: String) -> Unit,
    onSaveTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = 持股, 1 = 交易與股利
    var filterSymbol by remember { mutableStateOf<String?>(null) }

    var showHoldingEditor by remember { mutableStateOf(false) }
    var editingHolding by remember { mutableStateOf<HoldingSummary?>(null) }
    var editingPriceHolding by remember { mutableStateOf<HoldingSummary?>(null) }
    var deletingHolding by remember { mutableStateOf<HoldingSummary?>(null) }

    var showTxEditor by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val filteredTransactions = remember(state.transactions, filterSymbol) {
        if (filterSymbol == null) state.transactions
        else state.transactions.filter { it.symbol.equals(filterSymbol, ignoreCase = true) }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("holdings_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "持股與交易管理",
                    subtitle = "自動計算加權平均成本、未實現損益與累計股利（離線本地儲存）"
                )
            }

            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holdings_tab_switcher")
                ) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier
                            .heightIn(min = AdaptiveButtonMinHeight)
                            .testTag("tab_holdings_list")
                    ) {
                        SegmentedButtonLabel("ETF 持股 (${state.portfolio.holdings.size})")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier
                            .heightIn(min = AdaptiveButtonMinHeight)
                            .testTag("tab_transactions_list")
                    ) {
                        SegmentedButtonLabel("交易與股利 (${state.transactions.size})")
                    }
                }
            }

            if (selectedTab == 0) {
                // Quick action buttons
                item {
                    EqualHeightButtonRow(horizontalSpacing = 10.dp) {
                        AdaptiveOutlinedButton(
                            text = "新增 ETF 標的",
                            onClick = {
                                editingHolding = null
                                showHoldingEditor = true
                            },
                            leadingIcon = Icons.Default.Add,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("add_etf_holding_button")
                        )
                        AdaptiveButton(
                            text = "記一筆買賣/股利",
                            onClick = {
                                editingTx = null
                                showTxEditor = true
                            },
                            leadingIcon = Icons.Default.ReceiptLong,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("add_transaction_top_button")
                        )
                    }
                }

                if (state.portfolio.holdings.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.ShowChart,
                            title = "目前尚未建立 ETF 持股",
                            description = "點擊上方「新增 ETF 標的」或「記一筆買賣/股利」，系統會自動建立持股卡片並計算成本與報酬率。"
                        )
                    }
                } else {
                    items(state.portfolio.holdings, key = { it.symbol }) { holding ->
                        HoldingDetailCard(
                            holding = holding,
                            onUpdatePrice = { editingPriceHolding = holding },
                            onEditHolding = {
                                editingHolding = holding
                                showHoldingEditor = true
                            },
                            onDeleteHolding = { deletingHolding = holding },
                            onViewTransactions = {
                                filterSymbol = holding.symbol
                                selectedTab = 1
                            }
                        )
                    }
                }
            } else {
                // Filter chips by ETF symbol
                if (state.portfolio.holdings.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AdaptiveFilterChip(
                                selected = filterSymbol == null,
                                onClick = { filterSymbol = null },
                                label = "全部 (${state.transactions.size})",
                                modifier = Modifier.testTag("tx_filter_all")
                            )
                            state.portfolio.holdings.forEach { h ->
                                AdaptiveFilterChip(
                                    selected = filterSymbol == h.symbol,
                                    onClick = { filterSymbol = h.symbol },
                                    label = h.symbol,
                                    modifier = Modifier.testTag("tx_filter_${h.symbol}")
                                )
                            }
                        }
                    }
                }

                if (filteredTransactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Payments,
                            title = "尚無符合條件的交易或股利紀錄",
                            description = "點擊右下角「+」按鈕新增買進、賣出或現金股利紀錄，系統將即時重算平均成本與報酬率。"
                        )
                    }
                } else {
                    items(filteredTransactions, key = { it.id }) { tx ->
                        TransactionCard(
                            tx = tx,
                            onEdit = {
                                editingTx = tx
                                showTxEditor = true
                            },
                            onDelete = { deletingTx = tx }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTx = null
                showTxEditor = true
            },
            containerColor = ChampagneGold,
            contentColor = ObsidianBg,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_transaction")
        ) {
            Icon(Icons.Default.Add, contentDescription = "新增交易或股利紀錄")
        }
    }

    if (showHoldingEditor) {
        HoldingEditorDialog(
            initial = editingHolding,
            onDismiss = { showHoldingEditor = false },
            onSave = { symbol, name, category, price, note ->
                onSaveHolding(symbol, name, category, price, note)
                showHoldingEditor = false
            }
        )
    }

    editingPriceHolding?.let { target ->
        QuickManualPriceDialog(
            holding = target,
            onDismiss = { editingPriceHolding = null },
            onConfirm = { newPrice ->
                onUpdateManualPrice(target.symbol, newPrice)
                editingPriceHolding = null
            }
        )
    }

    deletingHolding?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingHolding = null },
            title = { Text("刪除 ${target.symbol} ${target.name}？") },
            text = { Text("確定要刪除此 ETF 持股嗎？此標的底下的 ${target.transactionCount} 筆交易與股利紀錄也會一併移除且無法復原。") },
            confirmButton = {
                AdaptiveButton(
                    text = "確認刪除",
                    onClick = {
                        onDeleteHolding(target.symbol)
                        deletingHolding = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TaiwanGainRed),
                    modifier = Modifier.testTag("confirm_delete_holding_button")
                )
            },
            dismissButton = {
                AdaptiveTextButton(text = "取消", onClick = { deletingHolding = null })
            }
        )
    }

    if (showTxEditor) {
        TransactionEditorDialog(
            initial = editingTx,
            knownHoldings = state.portfolio.holdings,
            defaultSymbol = filterSymbol,
            onDismiss = { showTxEditor = false },
            onSave = { tx ->
                onSaveTransaction(tx)
                showTxEditor = false
            }
        )
    }

    deletingTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTx = null },
            title = { Text("刪除此筆${TransactionType.labelZh(tx.type)}紀錄？") },
            text = { Text("${tx.date} ・ ${tx.symbol} ${tx.name}\n刪除後將自動重新計算持股數量與平均成本。") },
            confirmButton = {
                AdaptiveButton(
                    text = "確認刪除",
                    onClick = {
                        onDeleteTransaction(tx.id)
                        deletingTx = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TaiwanGainRed),
                    modifier = Modifier.testTag("confirm_delete_tx_button")
                )
            },
            dismissButton = {
                AdaptiveTextButton(text = "取消", onClick = { deletingTx = null })
            }
        )
    }
}

@Composable
private fun HoldingDetailCard(
    holding: HoldingSummary,
    onUpdatePrice: () -> Unit,
    onEditHolding: () -> Unit,
    onDeleteHolding: () -> Unit,
    onViewTransactions: () -> Unit
) {
    ResonCard(
        modifier = Modifier
            .clickable(onClick = onViewTransactions)
            .testTag("holding_detail_card_${holding.symbol}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SingleLineBadge(
                    text = holding.symbol,
                    containerColor = ChampagneGoldDark,
                    contentColor = ChampagneGold,
                    textStyle = MonoNumberSmall.copy(fontWeight = FontWeight.Bold),
                    horizontalPadding = 8.dp,
                    verticalPadding = 4.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AutoSizeText(
                        text = holding.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        minFontSize = 13.sp,
                        maxLines = 1
                    )
                    AutoSizeText(
                        text = "${holding.category} ・ ${holding.transactionCount} 筆紀錄",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        minFontSize = 10.sp,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onUpdatePrice,
                    modifier = Modifier.testTag("holding_price_btn_${holding.symbol}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PriceChange,
                        contentDescription = "更新 ${holding.symbol} 手動參考價",
                        tint = ChampagneGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onEditHolding,
                    modifier = Modifier.testTag("holding_edit_btn_${holding.symbol}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "編輯 ${holding.symbol}",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDeleteHolding,
                    modifier = Modifier.testTag("holding_delete_btn_${holding.symbol}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "刪除 ${holding.symbol}",
                        tint = TaiwanGainRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricCol(
                    label = "持有股數",
                    value = TwFormat.shares(holding.shares),
                    modifier = Modifier.weight(1.0f)
                )
                MetricCol(
                    label = "平均成本",
                    value = TwFormat.price(holding.averageCost),
                    modifier = Modifier.weight(0.95f)
                )
                MetricCol(
                    label = "手動現價",
                    value = TwFormat.price(holding.manualPrice),
                    modifier = Modifier.weight(0.95f)
                )
                MetricCol(
                    label = "市值",
                    value = TwFormat.twd(holding.marketValue),
                    alignEnd = true,
                    modifier = Modifier.weight(1.2f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutoSizeText(
                    text = "累計股利 ${TwFormat.twd(holding.totalDividends)}",
                    style = MonoNumberSmall,
                    color = ChampagneGold,
                    minFontSize = 10.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(0.9f)
                )
                AutoSizeText(
                    text = "損益 ${TwFormat.twd(holding.unrealizedPnl, showSign = true)} (${TwFormat.percent(holding.returnRate, showSign = true)})",
                    style = MonoNumberSmall,
                    color = TwFormat.pnlColor(holding.unrealizedPnl),
                    minFontSize = 10.sp,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@Composable
private fun MetricCol(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        AutoSizeText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            minFontSize = 9.sp,
            maxLines = 1,
            textAlign = if (alignEnd) TextAlign.End else TextAlign.Start
        )
        Spacer(modifier = Modifier.height(2.dp))
        AutoSizeText(
            text = value,
            style = MonoNumberSmall,
            color = MaterialTheme.colorScheme.onSurface,
            minFontSize = 10.sp,
            maxLines = 1,
            textAlign = if (alignEnd) TextAlign.End else TextAlign.Start
        )
    }
}

@Composable
private fun TransactionCard(
    tx: TransactionEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (badgeColor, badgeBg) = when (tx.type.uppercase()) {
        TransactionType.BUY -> TaiwanGainRed to TaiwanGainRedContainer
        TransactionType.SELL -> TaiwanLossGreen to TaiwanLossGreenContainer
        else -> AzureAccent to AzureDarkContainer
    }
    val totalAmount = when (tx.type.uppercase()) {
        TransactionType.BUY -> tx.shares * tx.price + tx.fee
        TransactionType.SELL -> tx.shares * tx.price - tx.fee
        else -> (tx.shares * tx.price - tx.fee).coerceAtLeast(0.0)
    }

    ResonCard(modifier = Modifier.testTag("tx_card_${tx.id}")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SingleLineBadge(
                        text = TransactionType.labelZh(tx.type),
                        containerColor = badgeBg,
                        contentColor = badgeColor,
                        shape = RoundedCornerShape(6.dp),
                        horizontalPadding = 7.dp,
                        verticalPadding = 3.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AutoSizeText(
                        text = "${tx.symbol} ${tx.name}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        minFontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                AutoSizeText(
                    text = "${tx.date} ・ ${TwFormat.shares(tx.shares)} × ${TwFormat.price(tx.price)}（手續費 ${TwFormat.twd(tx.fee)}）",
                    style = MonoNumberSmall,
                    color = TextSecondary,
                    minFontSize = 10.sp,
                    maxLines = 2
                )
                if (tx.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                AutoSizeText(
                    text = TwFormat.twd(totalAmount),
                    style = MonoNumberSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeColor,
                    minFontSize = 11.sp,
                    maxLines = 1,
                    textAlign = TextAlign.End
                )
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("tx_edit_btn_${tx.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "編輯交易紀錄",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("tx_delete_btn_${tx.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "刪除交易紀錄",
                            tint = TaiwanGainRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldingEditorDialog(
    initial: HoldingSummary?,
    onDismiss: () -> Unit,
    onSave: (symbol: String, name: String, category: String, price: Double, note: String) -> Unit
) {
    var symbol by remember { mutableStateOf(initial?.symbol ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "市值型") }
    var priceText by remember { mutableStateOf(initial?.let { TwFormat.price(it.manualPrice) } ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增台股 ETF 標的" else "編輯 ${initial.symbol}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    Text("快速帶入常見台股 ETF：", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaiwanEtfCatalog.popularEtfs.take(6).forEach { etf ->
                            AdaptiveFilterChip(
                                selected = symbol.equals(etf.symbol, ignoreCase = true),
                                onClick = {
                                    symbol = etf.symbol
                                    name = etf.name
                                    category = etf.category
                                    priceText = TwFormat.price(etf.defaultPrice)
                                    errorMsg = null
                                },
                                label = etf.symbol
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = symbol,
                    onValueChange = {
                        symbol = it.uppercase()
                        TaiwanEtfCatalog.findBySymbol(it)?.let { known ->
                            if (name.isBlank()) name = known.name
                            category = known.category
                        }
                        errorMsg = null
                    },
                    enabled = initial == null,
                    label = { Text("ETF 代號（例如 0050）*") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_symbol_input")
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("ETF 名稱*") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_name_input")
                )

                Text("類型分類", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaiwanEtfCatalog.categories.forEach { cat ->
                        AdaptiveFilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = cat
                        )
                    }
                }

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it; errorMsg = null },
                    label = { Text("手動參考價 (TWD)*") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_price_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("備註（選填）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(text = errorMsg!!, color = TaiwanGainRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            AdaptiveButton(
                text = "儲存",
                onClick = {
                    val s = symbol.trim().uppercase()
                    val p = priceText.trim().toDoubleOrNull()
                    when {
                        s.isEmpty() -> errorMsg = "請輸入 ETF 代號"
                        name.trim().isEmpty() -> errorMsg = "請輸入 ETF 名稱"
                        p == null || p <= 0.0 -> errorMsg = "請輸入大於 0 的手動參考價"
                        else -> onSave(s, name.trim(), category, p, note.trim())
                    }
                },
                modifier = Modifier.testTag("save_holding_button")
            )
        },
        dismissButton = {
            AdaptiveTextButton(text = "取消", onClick = onDismiss)
        }
    )
}

@Composable
private fun TransactionEditorDialog(
    initial: TransactionEntity?,
    knownHoldings: List<HoldingSummary>,
    defaultSymbol: String?,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit
) {
    var type by remember { mutableStateOf(initial?.type ?: TransactionType.BUY) }
    var symbol by remember { mutableStateOf(initial?.symbol ?: defaultSymbol ?: knownHoldings.firstOrNull()?.symbol ?: "0050") }
    var name by remember {
        mutableStateOf(
            initial?.name
                ?: knownHoldings.firstOrNull { it.symbol == symbol }?.name
                ?: TaiwanEtfCatalog.findBySymbol(symbol)?.name
                ?: ""
        )
    }
    var date by remember { mutableStateOf(initial?.date ?: todayIsoDateString()) }
    var sharesText by remember {
        mutableStateOf(
            initial?.let { if (it.shares % 1.0 == 0.0) it.shares.toLong().toString() else it.shares.toString() } ?: ""
        )
    }
    var priceText by remember {
        mutableStateOf(
            initial?.let { TwFormat.price(it.price) }
                ?: knownHoldings.firstOrNull { it.symbol == symbol }?.let { TwFormat.price(it.manualPrice) }
                ?: ""
        )
    }
    var feeText by remember {
        mutableStateOf(initial?.let { if (it.fee % 1.0 == 0.0) it.fee.toLong().toString() else it.fee.toString() } ?: "1")
    }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val isDividend = type == TransactionType.DIVIDEND

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增交易／股利紀錄" else "編輯交易紀錄") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val types = listOf(TransactionType.BUY, TransactionType.SELL, TransactionType.DIVIDEND)
                    types.forEachIndexed { idx, t ->
                        SegmentedButton(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (t == TransactionType.DIVIDEND && feeText == "1") feeText = "10"
                                errorMsg = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = types.size),
                            modifier = Modifier
                                .heightIn(min = AdaptiveButtonMinHeight)
                                .testTag("tx_type_$t")
                        ) {
                            SegmentedButtonLabel(TransactionType.labelZh(t))
                        }
                    }
                }

                if (knownHoldings.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        knownHoldings.forEach { h ->
                            AdaptiveFilterChip(
                                selected = symbol.equals(h.symbol, ignoreCase = true),
                                onClick = {
                                    symbol = h.symbol
                                    name = h.name
                                    if (!isDividend) priceText = TwFormat.price(h.manualPrice)
                                    else sharesText = if (h.shares > 0) h.shares.toLong().toString() else "1"
                                },
                                label = h.symbol
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = symbol,
                        onValueChange = {
                            symbol = it.uppercase()
                            val match = knownHoldings.firstOrNull { h -> h.symbol.equals(it, ignoreCase = true) }
                                ?: TaiwanEtfCatalog.findBySymbol(it)?.let { k ->
                                    HoldingSummary(k.symbol, k.name, k.category, k.defaultPrice, 0L, false, "", 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0)
                                }
                            if (match != null) name = match.name
                            errorMsg = null
                        },
                        label = { Text("代號*") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("tx_symbol_input")
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("名稱*") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("tx_name_input")
                    )
                }

                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it; errorMsg = null },
                    label = { Text("日期 (YYYY-MM-DD)*") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_date_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sharesText,
                        onValueChange = { sharesText = it; errorMsg = null },
                        label = {
                            AutoSizeText(
                                text = if (isDividend) "領息股數*" else "股數*",
                                minFontSize = 10.sp,
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_shares_input")
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it; errorMsg = null },
                        label = {
                            AutoSizeText(
                                text = if (isDividend) "每股股利*" else "成交價*",
                                minFontSize = 10.sp,
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_price_input")
                    )
                }

                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it; errorMsg = null },
                    label = { Text(if (isDividend) "匯費 / 扣費 (TWD)" else "手續費 / 稅費 (TWD)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_fee_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("備註（選填）") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_note_input")
                )

                if (errorMsg != null) {
                    Text(text = errorMsg!!, color = TaiwanGainRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            AdaptiveButton(
                text = "儲存",
                onClick = {
                    val s = symbol.trim().uppercase()
                    val d = date.trim().replace("/", "-")
                    val dateOk = Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(d)
                    val sh = sharesText.trim().toDoubleOrNull()
                    val pr = priceText.trim().toDoubleOrNull()
                    val fe = feeText.trim().ifBlank { "0" }.toDoubleOrNull()

                    when {
                        s.isEmpty() -> errorMsg = "請輸入 ETF 代號"
                        !dateOk -> errorMsg = "日期格式需為 YYYY-MM-DD（例如 2026-12-19）"
                        sh == null || sh <= 0.0 -> errorMsg = "股數須為大於 0 的數字"
                        pr == null || pr <= 0.0 -> errorMsg = if (isDividend) "每股股利須大於 0" else "成交價須大於 0"
                        fe == null || fe < 0.0 -> errorMsg = "手續費不可為負數"
                        else -> onSave(
                            TransactionEntity(
                                id = initial?.id ?: 0L,
                                symbol = s,
                                name = name.trim().ifBlank { TaiwanEtfCatalog.findBySymbol(s)?.name ?: s },
                                type = type,
                                date = d,
                                shares = sh,
                                price = pr,
                                fee = fe,
                                note = note.trim(),
                                isSample = false
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_tx_button")
            )
        },
        dismissButton = {
            AdaptiveTextButton(text = "取消", onClick = onDismiss)
        }
    )
}
