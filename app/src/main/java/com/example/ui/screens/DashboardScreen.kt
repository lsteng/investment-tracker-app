package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.HoldingSummary
import com.example.ui.AppUiState
import com.example.ui.components.AdaptiveButton
import com.example.ui.components.AdaptiveFilterChip
import com.example.ui.components.AdaptiveOutlinedButton
import com.example.ui.components.AdaptiveTextButton
import com.example.ui.components.AllocationBarChart
import com.example.ui.components.AllocationDonutChart
import com.example.ui.components.AutoShrinkNumberText
import com.example.ui.components.AutoSizeText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EqualHeightButtonRow
import com.example.ui.components.PnlBadge
import com.example.ui.components.ResonCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SingleLineBadge
import com.example.ui.components.TwFormat
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDark
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer

@Composable
fun DashboardScreen(
    state: AppUiState,
    onUpdateManualPrice: (symbol: String, price: Double) -> Unit,
    onClearSampleData: () -> Unit,
    onReloadSampleData: () -> Unit,
    onNavigateToHoldings: () -> Unit,
    onNavigateToDca: () -> Unit,
    modifier: Modifier = Modifier
) {
    val portfolio = state.portfolio
    var useDonutChart by remember { mutableStateOf(true) }
    var editingPriceHolding by remember { mutableStateOf<HoldingSummary?>(null) }
    var showClearSampleConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Brand Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(ChampagneGold)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "R.T.",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "投資追蹤",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "台股 ETF 資產與定期定額儀表板（手動參考價・紅漲綠跌）",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Sample data notice banner (clearly labeled!)
            if (portfolio.hasSampleData) {
                item {
                    ResonCard(
                        containerColor = WarningAmberContainer,
                        borderColor = WarningAmber.copy(alpha = 0.45f),
                        modifier = Modifier.testTag("sample_data_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "範例資料提示",
                                        tint = WarningAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AutoSizeText(
                                        text = "目前顯示「範例資料」",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WarningAmber,
                                        minFontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                AdaptiveTextButton(
                                    text = "清除範例",
                                    onClick = { showClearSampleConfirm = true },
                                    textColor = ChampagneGold,
                                    minFontSize = 10.sp,
                                    modifier = Modifier.testTag("clear_sample_data_button")
                                )
                            }
                            Text(
                                text = "內建 0050、006208、0056、00878、00919 示範部位，市價為手動參考價（非即時報價）。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Hero Portfolio Asset Card with generated texture background
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .testTag("hero_portfolio_card")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_dashboard_hero_bg_1797744275630),
                        contentDescription = "資產總覽背景",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ObsidianBg.copy(alpha = 0.45f),
                                        ObsidianBg.copy(alpha = 0.84f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AutoSizeText(
                                text = "總資產市值 (TWD)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary,
                                minFontSize = 11.sp,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            SingleLineBadge(
                                text = "手動更新價格",
                                containerColor = ChampagneGoldDark.copy(alpha = 0.85f),
                                contentColor = ChampagneGold,
                                shape = RoundedCornerShape(999.dp),
                                horizontalPadding = 10.dp,
                                verticalPadding = 4.dp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        AutoShrinkNumberText(
                            text = TwFormat.twd(portfolio.totalMarketValue),
                            style = MonoNumberLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            minFontSize = 20.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        PnlBadge(
                            amount = portfolio.totalUnrealizedPnl,
                            returnRate = portfolio.totalReturnRate
                        )

                        Spacer(modifier = Modifier.height(18.dp))
                        EqualHeightButtonRow(horizontalSpacing = 12.dp) {
                            HeroMetricItem(
                                label = "總投入成本",
                                value = TwFormat.twd(portfolio.totalCost),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            HeroMetricItem(
                                label = "累計現金股利",
                                value = TwFormat.twd(portfolio.totalDividends),
                                valueColor = ChampagneGold,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }

            // Monthly DCA Progress Card
            item {
                ResonCard(modifier = Modifier.testTag("dashboard_monthly_progress_card")) {
                    Column(modifier = Modifier.padding(16.dp)) {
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
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = "月投入進度",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AutoSizeText(
                                    text = if (portfolio.hasDcaPlan) {
                                        "本月投入進度 (${portfolio.currentYearMonth})"
                                    } else {
                                        "月投入計畫"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    minFontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            AdaptiveTextButton(
                                text = if (portfolio.hasDcaPlan) "管理計畫" else "設定計畫",
                                onClick = onNavigateToDca,
                                textColor = ChampagneGold,
                                modifier = Modifier.testTag("dashboard_go_dca_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (!portfolio.hasDcaPlan) {
                            Text(
                                text = "尚未設定月投入計畫",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "設定每月目標金額、扣款日與 ETF 分配比例後，系統將自動追蹤本月投入達成率（期初持股匯入不計入月投入）。",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            if (portfolio.currentMonthInvested > 0.0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                AutoSizeText(
                                    text = "本月已記錄一般買進：${TwFormat.twd(portfolio.currentMonthInvested)}（不含期初匯入）",
                                    style = MonoNumberSmall,
                                    color = ChampagneGold,
                                    minFontSize = 11.sp,
                                    maxLines = 2
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            AdaptiveOutlinedButton(
                                text = "前往設定月投入計畫",
                                onClick = onNavigateToDca,
                                modifier = Modifier.testTag("dashboard_setup_dca_button")
                            )
                        } else {
                            val pct = if (portfolio.monthlyTargetAmount > 0.0) {
                                (portfolio.currentMonthInvested / portfolio.monthlyTargetAmount * 100.0)
                            } else 0.0

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AutoShrinkNumberText(
                                    text = TwFormat.twd(portfolio.currentMonthInvested),
                                    style = MonoNumberMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    minFontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                AutoSizeText(
                                    text = TwFormat.percent(pct),
                                    style = MonoNumberMedium,
                                    color = if (pct >= 100.0) ChampagneGold else MaterialTheme.colorScheme.secondary,
                                    minFontSize = 13.sp,
                                    maxLines = 1,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.55f, fill = false)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "月目標 ${TwFormat.twd(portfolio.monthlyTargetAmount)}（每月 ${state.settings.dcaDayOfMonth} 號扣款・不含期初匯入）",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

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
                        }
                    }
                }
            }

            // Asset Allocation Chart Card
            if (portfolio.holdings.any { it.marketValue > 0.0 }) {
                item {
                    val allocationCategoryText = remember(portfolio.categoryBreakdown) {
                        val breakdown = portfolio.categoryBreakdown
                        when {
                            breakdown.isEmpty() -> null
                            breakdown.size == 1 && breakdown.first().first == "未分類" ->
                                "未分類 ${TwFormat.percent(breakdown.first().second)}（可至持股頁設定 ETF 分類）"
                            else -> breakdown.joinToString(" ・ ") { (cat, pct) ->
                                "$cat ${TwFormat.percent(pct)}"
                            }
                        }
                    }
                    ResonCard(modifier = Modifier.testTag("allocation_chart_card")) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AutoSizeText(
                                    text = "資產配置分布",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    minFontSize = 13.sp,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AdaptiveFilterChip(
                                        selected = useDonutChart,
                                        onClick = { useDonutChart = true },
                                        label = "圓餅",
                                        leadingIcon = Icons.Default.DonutLarge,
                                        leadingIconDescription = "圓餅圖",
                                        modifier = Modifier.testTag("chart_toggle_donut")
                                    )
                                    AdaptiveFilterChip(
                                        selected = !useDonutChart,
                                        onClick = { useDonutChart = false },
                                        label = "長條",
                                        leadingIcon = Icons.Default.BarChart,
                                        leadingIconDescription = "長條圖",
                                        modifier = Modifier.testTag("chart_toggle_bar")
                                    )
                                }
                            }
                            if (!allocationCategoryText.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = allocationCategoryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            if (useDonutChart) {
                                AllocationDonutChart(
                                    holdings = portfolio.holdings,
                                    totalMarketValue = portfolio.totalMarketValue
                                )
                            } else {
                                AllocationBarChart(holdings = portfolio.holdings)
                            }
                        }
                    }
                }
            }

            // Holdings list section
            item {
                SectionHeader(
                    title = "持股清單",
                    subtitle = "點選價格圖示可隨時手動更新最新收盤參考價",
                    trailing = {
                        AdaptiveTextButton(
                            text = "管理交易",
                            onClick = onNavigateToHoldings,
                            textColor = ChampagneGold,
                            modifier = Modifier.testTag("dashboard_view_all_holdings")
                        )
                    }
                )
            }

            if (portfolio.holdings.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "尚無台股 ETF 持股",
                        description = "您可以新增第一筆台股 ETF 持股與交易，或先載入內建範例資料體驗完整追蹤功能。",
                        action = {
                            EqualHeightButtonRow(horizontalSpacing = 10.dp) {
                                AdaptiveButton(
                                    text = "新增持股",
                                    onClick = onNavigateToHoldings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("empty_add_holding_button")
                                )
                                AdaptiveOutlinedButton(
                                    text = "載入範例",
                                    onClick = onReloadSampleData,
                                    leadingIcon = Icons.Default.Refresh,
                                    iconSize = 16.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("empty_reload_sample_button")
                                )
                            }
                        }
                    )
                }
            } else {
                items(portfolio.holdings, key = { it.symbol }) { item ->
                    DashboardHoldingCard(
                        holding = item,
                        onEditPriceClick = { editingPriceHolding = item },
                        onCardClick = onNavigateToHoldings
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Manual Price Update Dialog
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

    // Clear Sample Data Confirmation Dialog
    if (showClearSampleConfirm) {
        AlertDialog(
            onDismissRequest = { showClearSampleConfirm = false },
            icon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = WarningAmber) },
            title = { Text("清除所有範例資料？") },
            text = { Text("此操作僅會移除標記為「範例資料」的示範 ETF 與交易紀錄，不會影響您自行新增或匯入的個人資料。") },
            confirmButton = {
                AdaptiveButton(
                    text = "確認清除",
                    onClick = {
                        showClearSampleConfirm = false
                        onClearSampleData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber, contentColor = ObsidianBg),
                    modifier = Modifier.testTag("confirm_clear_sample_button")
                )
            },
            dismissButton = {
                AdaptiveTextButton(
                    text = "取消",
                    onClick = { showClearSampleConfirm = false }
                )
            }
        )
    }
}

@Composable
private fun HeroMetricItem(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onBackground,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = ElevatedCardSurface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderHairline.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            AutoSizeText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                minFontSize = 10.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            AutoShrinkNumberText(
                text = value,
                style = MonoNumberSmall.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                minFontSize = 10.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DashboardHoldingCard(
    holding: HoldingSummary,
    onEditPriceClick: () -> Unit,
    onCardClick: () -> Unit
) {
    ResonCard(
        modifier = Modifier
            .clickable(onClick = onCardClick)
            .testTag("dashboard_holding_card_${holding.symbol}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AutoSizeText(
                                text = holding.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                minFontSize = 13.sp,
                                maxLines = 1,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (holding.isSample) {
                                Spacer(modifier = Modifier.width(6.dp))
                                SingleLineBadge(
                                    text = "範例",
                                    containerColor = WarningAmberContainer,
                                    contentColor = WarningAmber,
                                    shape = RoundedCornerShape(4.dp),
                                    horizontalPadding = 6.dp,
                                    verticalPadding = 2.dp
                                )
                            }
                        }
                        AutoSizeText(
                            text = "${holding.category} ・ 權重 ${TwFormat.percent(holding.weightPercent)} ・ ${TwFormat.shares(holding.shares)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            minFontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }

                IconButton(
                    onClick = onEditPriceClick,
                    modifier = Modifier.testTag("edit_price_button_${holding.symbol}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "手動更新 ${holding.symbol} 價格",
                        tint = ChampagneGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1.05f)) {
                    AutoSizeText(
                        text = "現價 ${TwFormat.price(holding.manualPrice)} / 均價 ${TwFormat.price(holding.averageCost)}",
                        style = MonoNumberSmall,
                        color = TextSecondary,
                        minFontSize = 10.sp,
                        maxLines = 1
                    )
                    AutoSizeText(
                        text = "更新於 ${TwFormat.shortTime(holding.priceUpdatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        minFontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(0.95f)
                ) {
                    AutoShrinkNumberText(
                        text = TwFormat.twd(holding.marketValue),
                        style = MonoNumberSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        minFontSize = 10.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AutoShrinkNumberText(
                        text = "${TwFormat.twd(holding.unrealizedPnl, showSign = true)} (${TwFormat.percent(holding.returnRate, showSign = true)})",
                        style = MonoNumberSmall,
                        color = TwFormat.pnlColor(holding.unrealizedPnl),
                        minFontSize = 10.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun QuickManualPriceDialog(
    holding: HoldingSummary,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var priceText by remember(holding.symbol) { mutableStateOf(TwFormat.price(holding.manualPrice)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手動更新參考價：${holding.symbol}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${holding.name}（目前均價 ${TwFormat.price(holding.averageCost)}）。本 App 不連線即時報價，請依券商或交易所收盤價手動維護。",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        errorMsg = null
                    },
                    label = { Text("最新參考價 (TWD)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_price_input")
                )
            }
        },
        confirmButton = {
            AdaptiveButton(
                text = "更新價格",
                onClick = {
                    val value = priceText.trim().toDoubleOrNull()
                    if (value == null || value <= 0.0) {
                        errorMsg = "請輸入大於 0 的有效價格"
                    } else {
                        onConfirm(value)
                    }
                },
                modifier = Modifier.testTag("confirm_manual_price_button")
            )
        },
        dismissButton = {
            AdaptiveTextButton(text = "取消", onClick = onDismiss)
        }
    )
}
