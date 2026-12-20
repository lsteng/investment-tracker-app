package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.widthIn
import com.example.domain.model.HoldingSummary
import com.example.domain.model.MonthlyDcaChartPoint
import com.example.ui.theme.AzureAccent
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.theme.TaiwanGainRed
import com.example.ui.theme.TaiwanGainRedContainer
import com.example.ui.theme.TaiwanLossGreen
import com.example.ui.theme.TaiwanLossGreenContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object TwFormat {
    private val intFormat = NumberFormat.getNumberInstance(Locale.TAIWAN)

    fun twd(amount: Double, showSign: Boolean = false): String {
        val rounded = amount.roundToLong()
        val absFormatted = intFormat.format(abs(rounded))
        return when {
            rounded < 0 -> "-NT$$absFormatted"
            showSign && rounded > 0 -> "+NT$$absFormatted"
            else -> "NT$$absFormatted"
        }
    }

    fun price(value: Double): String {
        return if (value == value.roundToLong().toDouble()) {
            "%.1f".format(Locale.US, value)
        } else {
            "%.2f".format(Locale.US, value)
        }
    }

    fun shares(value: Double): String {
        return if (abs(value - value.roundToLong()) < 1e-4) {
            "${intFormat.format(value.roundToLong())} 股"
        } else {
            "%.2f 股".format(Locale.US, value)
        }
    }

    fun percent(value: Double, showSign: Boolean = false): String {
        return if (showSign) "%+.2f%%".format(Locale.US, value)
        else "%.1f%%".format(Locale.US, value)
    }

    fun shortTime(epochMillis: Long): String {
        return SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).format(Date(epochMillis))
    }

    /** Taiwan convention: positive = Red, negative = Green */
    fun pnlColor(value: Double): Color = when {
        value > 0.0001 -> TaiwanGainRed
        value < -0.0001 -> TaiwanLossGreen
        else -> TextSecondary
    }

    fun pnlContainerColor(value: Double): Color = when {
        value > 0.0001 -> TaiwanGainRedContainer
        value < -0.0001 -> TaiwanLossGreenContainer
        else -> Color(0x1F94A3B8)
    }
}

@Composable
fun ResonCard(
    modifier: Modifier = Modifier,
    containerColor: Color = ElevatedCardSurface,
    borderColor: Color = BorderHairline,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Displays numeric currency/percentage values cleanly on one line by shrinking font size down to
 * [minFontSize] when space is tight; if still wider at [minFontSize], allows wrapping up to 2 lines
 * instead of truncating digits with an ellipsis.
 */
@Composable
fun AutoShrinkNumberText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 10.sp,
    textAlign: TextAlign? = null,
    allowFallbackWrap: Boolean = true
) {
    var fontSize by remember(text, style.fontSize) { mutableStateOf(style.fontSize) }
    var useFallbackWrap by remember(text, style.fontSize) { mutableStateOf(false) }
    var readyToDraw by remember(text, style.fontSize) { mutableStateOf(false) }

    Text(
        text = text,
        style = style.copy(fontSize = fontSize),
        color = color,
        textAlign = textAlign,
        maxLines = if (useFallbackWrap) 2 else 1,
        softWrap = useFallbackWrap,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            if (!useFallbackWrap && result.didOverflowWidth) {
                val nextSize = fontSize.value * 0.9f
                if (nextSize >= minFontSize.value) {
                    fontSize = nextSize.sp
                } else if (allowFallbackWrap) {
                    fontSize = minFontSize
                    useFallbackWrap = true
                    readyToDraw = true
                } else {
                    fontSize = minFontSize
                    readyToDraw = true
                }
            } else {
                readyToDraw = true
            }
        },
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        }
    )
}

@Composable
fun PnlBadge(
    amount: Double,
    returnRate: Double,
    modifier: Modifier = Modifier
) {
    val fg = TwFormat.pnlColor(amount)
    val bg = TwFormat.pnlContainerColor(amount)
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        AutoShrinkNumberText(
            text = "${TwFormat.twd(amount, showSign = true)} (${TwFormat.percent(returnRate, showSign = true)})",
            style = MonoNumberSmall,
            color = fg,
            minFontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    ResonCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ChampagneGold.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = ChampagneGold,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(16.dp))
                action()
            }
        }
    }
}

@Composable
fun AllocationDonutChart(
    holdings: List<HoldingSummary>,
    totalMarketValue: Double,
    modifier: Modifier = Modifier
) {
    val active = holdings.filter { it.marketValue > 0.0 }
    if (active.isEmpty()) return

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier.size(144.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(144.dp)) {
                val strokeWidth = 22.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                var startAngle = -90f
                val gapDegrees = if (active.size > 1) 2.5f else 0f

                active.forEachIndexed { index, item ->
                    val sweep = (item.weightPercent / 100.0 * 360.0).toFloat()
                    val drawSweep = (sweep - gapDegrees).coerceAtLeast(1.5f)
                    drawArc(
                        color = ChartPalette[index % ChartPalette.size],
                        startAngle = startAngle,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 94.dp)
            ) {
                Text(
                    text = "${active.size} 檔 ETF",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                AutoShrinkNumberText(
                    text = TwFormat.twd(totalMarketValue),
                    style = MonoNumberSmall,
                    color = TextSecondary,
                    minFontSize = 9.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            active.take(6).forEachIndexed { index, item ->
                val swatch = ChartPalette[index % ChartPalette.size]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(swatch)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${item.symbol} ${item.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = TwFormat.percent(item.weightPercent),
                        style = MonoNumberSmall,
                        color = ChampagneGold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun AllocationBarChart(
    holdings: List<HoldingSummary>,
    modifier: Modifier = Modifier
) {
    val active = holdings.filter { it.marketValue > 0.0 }
    if (active.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        active.forEachIndexed { index, item ->
            val color = ChartPalette[index % ChartPalette.size]
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${item.symbol} ${item.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${TwFormat.twd(item.marketValue)} (${TwFormat.percent(item.weightPercent)})",
                        style = MonoNumberSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(BorderHairline.copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = (item.weightPercent / 100.0).toFloat().coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color)
                    )
                }
            }
        }
    }
}

@Composable
fun CumulativeDcaChart(
    points: List<MonthlyDcaChartPoint>,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return

    val maxCumulative = (points.maxOfOrNull { it.cumulativeAmount } ?: 1.0).coerceAtLeast(1.0)
    val maxMonthly = (points.maxOfOrNull { maxOf(it.monthlyAmount, it.targetAmount) } ?: 1.0).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(AzureAccent.copy(alpha = 0.75f))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("單月投入", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ChampagneGold)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("累計投入曲線", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
        ) {
            val leftPad = 8.dp.toPx()
            val rightPad = 8.dp.toPx()
            val topPad = 14.dp.toPx()
            val bottomPad = 12.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            // Subtle horizontal guide lines
            for (step in 0..3) {
                val y = topPad + chartH * (step / 3f)
                drawLine(
                    color = BorderHairline.copy(alpha = 0.55f),
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val count = points.size
            val slotW = chartW / count
            val barW = (slotW * 0.42f).coerceIn(10.dp.toPx(), 28.dp.toPx())

            val linePath = Path()
            val dotCenters = mutableListOf<Offset>()

            points.forEachIndexed { idx, pt ->
                val cx = leftPad + slotW * idx + slotW / 2f

                // Monthly bar (scaled to 65% max height so cumulative line stays clear above)
                val barRatio = (pt.monthlyAmount / maxMonthly).toFloat().coerceIn(0f, 1f)
                val barH = chartH * 0.62f * barRatio
                val barTop = topPad + chartH - barH
                drawRoundRect(
                    color = AzureAccent.copy(alpha = 0.52f),
                    topLeft = Offset(cx - barW / 2f, barTop),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )

                // Cumulative line point
                val cumRatio = (pt.cumulativeAmount / maxCumulative).toFloat().coerceIn(0f, 1f)
                val py = topPad + chartH * (1f - cumRatio * 0.92f)
                val offset = Offset(cx, py)
                dotCenters.add(offset)
                if (idx == 0) linePath.moveTo(cx, py) else linePath.lineTo(cx, py)
            }

            if (points.size >= 2) {
                drawPath(
                    path = linePath,
                    color = ChampagneGold,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            dotCenters.forEach { center ->
                drawCircle(color = ChampagneGold, radius = 4.dp.toPx(), center = center)
                drawCircle(color = ElevatedCardSurface, radius = 1.8.dp.toPx(), center = center)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}
