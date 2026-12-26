package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AppLanguage
import com.example.domain.DailyBazarPoint
import com.example.domain.MemberMealShare
import com.example.domain.MemberSettlement
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMessColors
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MessCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalMessColors.current.cardBorder,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        content()
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    accentContainer: Color,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    MessCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MonoNumberLarge,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SettlementBadge(
    balance: Double,
    isReceivable: Boolean,
    language: AppLanguage,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val isNeutral = kotlin.math.abs(balance) < 0.005
    val bg = when {
        isNeutral -> messColors.subtleSurface
        isReceivable -> messColors.pabeContainer
        else -> messColors.dibeContainer
    }
    val fg = when {
        isNeutral -> MaterialTheme.colorScheme.onSurfaceVariant
        isReceivable -> messColors.pabeText
        else -> messColors.dibeText
    }
    val border = when {
        isNeutral -> messColors.cardBorder
        isReceivable -> messColors.pabeBorder
        else -> messColors.dibeBorder
    }
    val label = when {
        isNeutral -> strings.neutralShort
        isReceivable -> if (compact) strings.pabeShort else strings.pabeBadge
        else -> if (compact) strings.dibeShort else strings.dibeBadge
    }
    val amountText = if (isNeutral) {
        MessFormatters.formatTakaExact(0.0, language)
    } else {
        MessFormatters.formatSignedTaka(balance, language)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = amountText,
                style = MonoNumberMedium,
                color = fg,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MemberAvatarInitial(
    name: String,
    index: Int,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        Color(0xFF047857),
        Color(0xFF0F766E),
        Color(0xFF0369A1),
        Color(0xFFD97706),
        Color(0xFF7C3AED),
        Color(0xFFBE123C),
        Color(0xFF4338CA)
    )
    val bg = palette[index % palette.size]
    val initials = remember(name) {
        name.trim()
            .split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "M" }
    }
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge,
            color = bg,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    MessCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun BazarOverTimeChartCard(
    points: List<DailyBazarPoint>,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val gridColor = LocalMessColors.current.cardBorder

    MessCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.bazarOverTimeChart,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (points.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.noBazarYet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val maxVal = (points.maxOfOrNull { it.amount } ?: 1.0).coerceAtLeast(1.0)
                val displayPoints = points.takeLast(10)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                ) {
                    val chartHeight = size.height - 8.dp.toPx()
                    val stepY = chartHeight / 3f
                    for (i in 0..3) {
                        val y = i * stepY
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val count = displayPoints.size
                    val slotWidth = size.width / count.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.56f).coerceIn(10.dp.toPx(), 32.dp.toPx())

                    displayPoints.forEachIndexed { idx, pt ->
                        val ratio = (pt.amount / maxVal).toFloat().coerceIn(0.06f, 1f)
                        val barH = chartHeight * ratio
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = chartHeight - barH
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(primary, secondary)),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    displayPoints.forEach { pt ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = MessDateUtils.formatDayShort(pt.date, language).substringBefore(" "),
                                style = MonoNumberSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = MessFormatters.formatTaka(pt.amount, false, language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MealShareChartCard(
    shares: List<MemberMealShare>,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val trackColor = LocalMessColors.current.subtleSurface
    val barColors = listOf(
        Color(0xFF047857),
        Color(0xFF0F766E),
        Color(0xFF0284C7),
        Color(0xFFD97706),
        Color(0xFF7C3AED),
        Color(0xFFE11D48),
        Color(0xFF4F46E5)
    )

    MessCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.mealShareChart,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            val total = shares.sumOf { it.totalMeals }
            if (shares.isEmpty() || total <= 0.0) {
                Text(
                    text = if (language == AppLanguage.BANGLA) "এখনো কোনো মিল এন্ট্রি নেই" else "No meals logged this month yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxMeals = shares.maxOf { it.totalMeals }.coerceAtLeast(1.0)
                shares.forEachIndexed { idx, share ->
                    val fraction = (share.totalMeals / maxMeals).toFloat().coerceIn(0f, 1f)
                    val barColor = barColors[idx % barColors.size]
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = share.memberName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${MessFormatters.formatMealCount(share.totalMeals, language)} (${share.percentage.roundToInt()}%)",
                                style = MonoNumberSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(trackColor)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DepositsVsMealCostChartCard(
    settlements: List<MemberSettlement>,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val depositTop = messColors.pabeText
    val depositBottom = MaterialTheme.colorScheme.primary
    val costTop = messColors.dibeText
    val costBottom = MaterialTheme.colorScheme.tertiary
    val gridColor = messColors.cardBorder
    val highlightFill = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)

    var selectedMemberId by remember(settlements.map { it.memberId }) { mutableStateOf<Long?>(null) }
    val animProgress = remember { Animatable(0f) }

    val hasAnyValues = remember(settlements) {
        settlements.any { it.totalDeposit > 0.0 || it.mealCost > 0.0 }
    }

    LaunchedEffect(settlements) {
        animProgress.snapTo(0.15f)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    MessCard(modifier = modifier.fillMaxWidth().testTag("deposits_vs_meal_cost_chart_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Color Legend
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.depositsVsMealCostChart,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendDot(color = depositTop, label = strings.colDeposit)
                    ChartLegendDot(color = costTop, label = strings.colCost)
                }
            }

            if (settlements.isEmpty() || !hasAnyValues) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.noDepositOrCostChartEmpty,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val rawMax = settlements.maxOf { max(it.totalDeposit, it.mealCost) }.coerceAtLeast(100.0)
                val niceMax = computeNiceChartMax(rawMax)
                val yTicks = listOf(niceMax, niceMax * 2.0 / 3.0, niceMax / 3.0, 0.0)
                val selectedSettlement = settlements.firstOrNull { it.memberId == selectedMemberId }

                // Interactive Recharts-style Tooltip Card
                AnimatedVisibility(visible = selectedSettlement != null) {
                    selectedSettlement?.let { s ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = messColors.subtleSurface,
                            border = BorderStroke(1.dp, messColors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chart_tooltip_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "${s.memberName} (${MessFormatters.formatMealCount(s.totalMeals, language)} ${strings.mealsCountShort})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(
                                            text = "${strings.colDeposit}: ${MessFormatters.formatTakaExact(s.totalDeposit, language)}",
                                            style = MonoNumberSmall,
                                            color = depositTop,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${strings.colCost}: ${MessFormatters.formatTakaExact(s.mealCost, language)}",
                                            style = MonoNumberSmall,
                                            color = costTop,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                SettlementBadge(
                                    balance = s.balance,
                                    isReceivable = s.isReceivable,
                                    language = language,
                                    compact = true
                                )
                            }
                        }
                    }
                }

                // Chart Body: Left Y-Axis + Scrollable/Fitted Grouped Bar Plot
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    // Y-Axis Ticks Column
                    Column(
                        modifier = Modifier
                            .width(46.dp)
                            .height(168.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        yTicks.forEach { tick ->
                            Text(
                                text = formatCompactAxisTaka(tick, language),
                                style = MonoNumberSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                    }

                    // Plot + X-Axis Labels
                    BoxWithConstraints(modifier = Modifier.weight(1f)) {
                        val minSlotWidth = 46.dp
                        val needsScroll = (minSlotWidth * settlements.size) > maxWidth
                        val plotWidth = if (needsScroll) minSlotWidth * settlements.size else maxWidth
                        val scrollModifier = if (needsScroll) {
                            Modifier.horizontalScroll(rememberScrollState())
                        } else {
                            Modifier
                        }

                        Column(modifier = scrollModifier.width(plotWidth)) {
                            val progress = animProgress.value
                            Canvas(
                                modifier = Modifier
                                    .width(plotWidth)
                                    .height(168.dp)
                                    .pointerInput(settlements) {
                                        detectTapGestures { offset ->
                                            if (settlements.isEmpty() || size.width <= 0) return@detectTapGestures
                                            val slotW = size.width.toFloat() / settlements.size
                                            val idx = (offset.x / slotW).toInt().coerceIn(0, settlements.lastIndex)
                                            val tappedId = settlements[idx].memberId
                                            selectedMemberId = if (selectedMemberId == tappedId) null else tappedId
                                        }
                                    }
                                    .testTag("deposits_vs_meal_cost_canvas")
                            ) {
                                val topPad = 6.dp.toPx()
                                val bottomPad = 6.dp.toPx()
                                val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                                // 4 Horizontal Dashed Gridlines
                                for (i in 0..3) {
                                    val y = topPad + (chartHeight / 3f) * i
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = if (i == 3) 1.2.dp.toPx() else 0.9.dp.toPx(),
                                        pathEffect = if (i == 3) null else dashEffect
                                    )
                                }

                                val count = settlements.size.coerceAtLeast(1)
                                val slotWidth = size.width / count
                                val pairGap = 3.dp.toPx()
                                val barWidth = ((slotWidth * 0.68f - pairGap) / 2f)
                                    .coerceIn(7.dp.toPx(), 18.dp.toPx())
                                val groupWidth = barWidth * 2f + pairGap
                                val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                val baselineY = topPad + chartHeight

                                settlements.forEachIndexed { idx, s ->
                                    val slotLeft = idx * slotWidth
                                    val isSelected = selectedMemberId == s.memberId

                                    if (isSelected) {
                                        drawRoundRect(
                                            color = highlightFill,
                                            topLeft = Offset(slotLeft + 2.dp.toPx(), topPad),
                                            size = Size((slotWidth - 4.dp.toPx()).coerceAtLeast(1f), chartHeight),
                                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                        )
                                    }

                                    val groupStart = slotLeft + (slotWidth - groupWidth) / 2f

                                    // Left Bar: Total Deposit
                                    val depRatio = ((s.totalDeposit / niceMax).toFloat() * progress).coerceIn(0f, 1f)
                                    val depH = if (s.totalDeposit > 0.0) (chartHeight * depRatio).coerceAtLeast(3.dp.toPx()) else 0f
                                    if (depH > 0f) {
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(listOf(depositTop, depositBottom)),
                                            topLeft = Offset(groupStart, baselineY - depH),
                                            size = Size(barWidth, depH),
                                            cornerRadius = corner
                                        )
                                    }

                                    // Right Bar: Total Meal Cost
                                    val costRatio = ((s.mealCost / niceMax).toFloat() * progress).coerceIn(0f, 1f)
                                    val costH = if (s.mealCost > 0.0) (chartHeight * costRatio).coerceAtLeast(3.dp.toPx()) else 0f
                                    if (costH > 0f) {
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(listOf(costTop, costBottom)),
                                            topLeft = Offset(groupStart + barWidth + pairGap, baselineY - costH),
                                            size = Size(barWidth, costH),
                                            cornerRadius = corner
                                        )
                                    }
                                }
                            }

                            // X-Axis Member Labels (tappable with >= 48dp accessible height)
                            Row(
                                modifier = Modifier.width(plotWidth),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                settlements.forEach { s ->
                                    val isSelected = selectedMemberId == s.memberId
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                selectedMemberId = if (isSelected) null else s.memberId
                                            }
                                            .testTag("chart_member_label_${s.memberId}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = s.memberName.substringBefore(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = strings.tapBarToInspect,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun computeNiceChartMax(rawMax: Double): Double {
    val step = when {
        rawMax <= 600.0 -> 200.0
        rawMax <= 1500.0 -> 300.0
        rawMax <= 3000.0 -> 500.0
        rawMax <= 6000.0 -> 1000.0
        rawMax <= 15000.0 -> 2500.0
        else -> 5000.0
    }
    return ceil(rawMax / step) * step
}

private fun formatCompactAxisTaka(amount: Double, language: AppLanguage): String {
    val formatted = when {
        amount <= 0.0 -> "0"
        amount >= 1000.0 -> {
            val k = amount / 1000.0
            if (k % 1.0 == 0.0) "${k.roundToInt()}k" else String.format(java.util.Locale.US, "%.1fk", k)
        }
        else -> amount.roundToInt().toString()
    }
    val localized = if (language == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(formatted) else formatted
    return "৳$localized"
}

@Composable
fun MonthPickerDialog(
    currentMonthKey: String,
    language: AppLanguage,
    onSelectMonth: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val (initialYear, initialMonth) = MessDateUtils.parseMonthKey(currentMonthKey)
    var year by remember { mutableIntStateOf(initialYear) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.pickMonthTitle, style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { year -= 1 },
                        modifier = Modifier.testTag("month_picker_prev_year")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Text(
                        text = if (language == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(year.toString()) else year.toString(),
                        style = MonoNumberMedium
                    )
                    IconButton(
                        onClick = { year += 1 },
                        modifier = Modifier.testTag("month_picker_next_year")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
            }
        },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(220.dp)
            ) {
                items((1..12).toList()) { m ->
                    val key = MessDateUtils.formatMonthKey(year, m)
                    val isSelected = year == initialYear && m == initialMonth
                    val label = MessDateUtils.formatMonthLabelShort(key, language).substringBefore(" ")
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectMonth(key)
                                onDismiss()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun DayOfMonthPickerDialog(
    selectedDateKey: String,
    language: AppLanguage,
    onSelectDate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val (year, month, selectedDay) = MessDateUtils.parseDateKey(selectedDateKey)
    val monthKey = MessDateUtils.formatMonthKey(year, month)
    val daysCount = MessDateUtils.daysInMonth(monthKey)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.pickDateTitle, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = MessDateUtils.formatMonthLabelFull(monthKey, language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.height(280.dp)
            ) {
                items((1..daysCount).toList()) { day ->
                    val isSelected = day == selectedDay
                    val label = if (language == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(day.toString()) else day.toString()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectDate(MessDateUtils.formatDateKey(year, month, day))
                                onDismiss()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MonoNumberMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
