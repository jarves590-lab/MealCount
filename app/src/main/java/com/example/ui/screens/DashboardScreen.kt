package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import com.example.ui.components.BazarOverTimeChartCard
import com.example.ui.components.DepositsVsMealCostChartCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MealShareChartCard
import com.example.ui.components.MemberAvatarInitial
import com.example.ui.components.MessCard
import com.example.ui.components.SettlementBadge
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMessColors
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.viewmodel.MessUiState

@Composable
fun DashboardScreen(
    uiState: MessUiState,
    onQuickAddBazar: () -> Unit,
    onQuickAddDeposit: () -> Unit,
    onLogTodayMeals: () -> Unit,
    onMemberClick: (Long) -> Unit,
    onOpenMembersSheet: () -> Unit,
    onOpenStartFreshDialog: () -> Unit,
    onDismissSampleBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val summary = uiState.summary
    val lang = uiState.language

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Optional Sample Data Banner with one-tap Start Fresh
            if (uiState.isSampleBannerVisible) {
                item(key = "sample_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.sampleBannerTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = strings.sampleBannerSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                FilledTonalButton(
                                    onClick = onOpenStartFreshDialog,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("clear_sample_data_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.RestartAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.clearSampleData)
                                }
                            }
                            IconButton(
                                onClick = onDismissSampleBanner,
                                modifier = Modifier.testTag("dismiss_sample_banner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dismiss sample banner",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Hero Meal Rate & Cash Overview Card
            item(key = "hero_banner") {
                val heroStart = messColors.heroStart
                val heroEnd = messColors.heroEnd
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(heroStart, heroEnd)))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.06f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.92f, size.height * 0.15f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.04f),
                                radius = size.height * 0.55f,
                                center = Offset(size.width * 0.12f, size.height * 0.95f)
                            )
                        }
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = MessDateUtils.formatMonthLabelFull(uiState.selectedMonthKey, lang),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFD1FAE5)
                                )
                                Text(
                                    text = strings.mealRate,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Group,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${uiState.members.size}",
                                        style = MonoNumberSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = MessFormatters.formatTakaExact(summary.mealRate, lang),
                                style = MonoNumberLarge.copy(fontSize = MaterialTheme.typography.displaySmall.fontSize),
                                color = Color.White
                            )
                            Text(
                                text = strings.perMeal,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFA7F3D0),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.13f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = strings.sevenMembersTotalGiven,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD1FAE5)
                                    )
                                    Text(
                                        text = MessFormatters.formatTakaExact(summary.totalDeposits, lang),
                                        style = MonoNumberMedium,
                                        color = Color.White
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = strings.totalMeals,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD1FAE5)
                                    )
                                    Text(
                                        text = MessFormatters.formatMealCount(summary.totalMeals, lang),
                                        style = MonoNumberMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4 KPI Cards (2x2 Grid)
            item(key = "kpi_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = strings.mealRate,
                            value = MessFormatters.formatTakaExact(summary.mealRate, lang),
                            subtitle = strings.perMeal,
                            icon = Icons.Filled.TrendingUp,
                            accentColor = MaterialTheme.colorScheme.primary,
                            accentContainer = MaterialTheme.colorScheme.primaryContainer,
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = strings.totalBazar,
                            value = MessFormatters.formatTaka(summary.totalBazarCost, false, lang),
                            subtitle = "${uiState.monthBazars.size} ${strings.entriesCountSuffix}",
                            icon = Icons.Filled.ShoppingBasket,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = strings.totalMeals,
                            value = MessFormatters.formatMealCount(summary.totalMeals, lang),
                            subtitle = strings.navMeals,
                            icon = Icons.Filled.Restaurant,
                            accentColor = messColors.mealAccent,
                            accentContainer = messColors.mealContainer,
                            modifier = Modifier.weight(1f)
                        )
                        val cashPositive = summary.cashInHand >= -0.004
                        KpiMetricCard(
                            title = strings.cashInHand,
                            value = MessFormatters.formatTaka(summary.cashInHand, false, lang),
                            subtitle = strings.messFund,
                            icon = Icons.Filled.AccountBalanceWallet,
                            accentColor = if (cashPositive) messColors.pabeText else messColors.dibeText,
                            accentContainer = if (cashPositive) messColors.pabeContainer else messColors.dibeContainer,
                            valueColor = if (cashPositive) messColors.pabeText else messColors.dibeText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Action Buttons
            item(key = "quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.quickActions,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onQuickAddBazar,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_bazar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.addBazarAction,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onQuickAddDeposit,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_deposit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Savings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.addDepositAction,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onLogTodayMeals,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("log_today_meals_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Restaurant,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.logTodayMealsAction, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Member Quick Summary Table Card (Clickable -> Individual Member Hishab)
            item(key = "summary_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.individualAccountsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.tapMemberForDetails,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenMembersSheet)
                                .testTag("dashboard_manage_members_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Group,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.manageMembers,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Quick 7-Member Pill Strip (Dipu, Bayzid, Sajid, Ononno, Ayan, Efte, Sami)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(summary.settlements, key = { _, s -> "pill_${s.memberId}" }) { idx, s ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, messColors.cardBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onMemberClick(s.memberId) }
                                    .testTag("dashboard_member_pill_${s.memberId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    MemberAvatarInitial(
                                        name = s.memberName,
                                        index = idx,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = s.memberName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val isNeutral = kotlin.math.abs(s.balance) < 0.005
                                        Text(
                                            text = if (isNeutral) {
                                                MessFormatters.formatTakaExact(0.0, lang)
                                            } else {
                                                MessFormatters.formatSignedTaka(s.balance, lang)
                                            },
                                            style = MonoNumberSmall,
                                            color = when {
                                                isNeutral -> MaterialTheme.colorScheme.onSurfaceVariant
                                                s.isReceivable -> messColors.pabeText
                                                else -> messColors.dibeText
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "summary_table") {
                MessCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        summary.settlements.forEachIndexed { idx, s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMemberClick(s.memberId) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("dashboard_member_row_${s.memberId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MemberAvatarInitial(name = s.memberName, index = idx)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = s.memberName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${strings.colDeposit}: ${MessFormatters.formatTaka(s.totalDeposit, false, lang)}",
                                            style = MonoNumberSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${strings.colMeals}: ${MessFormatters.formatMealCount(s.totalMeals, lang)}",
                                            style = MonoNumberSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${strings.colCost}: ${MessFormatters.formatTakaExact(s.mealCost, lang)}",
                                        style = MonoNumberSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                SettlementBadge(
                                    balance = s.balance,
                                    isReceivable = s.isReceivable,
                                    language = lang,
                                    compact = true
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (idx < summary.settlements.lastIndex) {
                                HorizontalDivider(
                                    color = messColors.cardBorder,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Charts
            item(key = "chart_deposits_vs_cost") {
                DepositsVsMealCostChartCard(
                    settlements = summary.settlements,
                    language = lang
                )
            }

            item(key = "chart_bazar") {
                BazarOverTimeChartCard(
                    points = summary.dailyBazarPoints,
                    language = lang
                )
            }

            item(key = "chart_meals") {
                MealShareChartCard(
                    shares = summary.mealShares,
                    language = lang
                )
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
