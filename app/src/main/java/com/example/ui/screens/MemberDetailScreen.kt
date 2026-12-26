package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BazarEntryEntity
import com.example.data.local.DepositEntity
import com.example.data.local.MealEntryEntity
import com.example.domain.AppLanguage
import com.example.domain.MessCalculationEngine
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import com.example.ui.components.DayOfMonthPickerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MemberAvatarInitial
import com.example.ui.components.MessCard
import com.example.ui.components.SettlementBadge
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMessColors
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.viewmodel.MessUiState
import kotlin.math.abs

private val MEMBER_MEAL_PRESETS = listOf(0.0, 0.5, 1.0, 2.0, 3.0)

@Composable
fun MemberDetailScreen(
    memberId: Long,
    uiState: MessUiState,
    onSelectMember: (Long) -> Unit,
    onBack: () -> Unit,
    onSaveMemberMeal: (date: String, memberId: Long, lunch: Double, dinner: Double) -> Unit,
    onAddDepositForMember: (Long) -> Unit,
    onEditDeposit: (DepositEntity) -> Unit,
    onDeleteDeposit: (Long) -> Unit,
    onAddBazarForMember: (Long) -> Unit,
    onEditBazar: (BazarEntryEntity) -> Unit,
    onDeleteBazar: (Long) -> Unit,
    onJumpToMealDate: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val lang = uiState.language

    val memberIndex = uiState.members.indexOfFirst { it.id == memberId }.coerceAtLeast(0)
    val member = uiState.members.firstOrNull { it.id == memberId } ?: uiState.members.firstOrNull() ?: return
    val settlement = uiState.summary.settlements.firstOrNull { it.memberId == member.id } ?: return

    val memberMeals = remember(uiState.monthMeals, member.id) {
        uiState.monthMeals
            .filter { it.memberId == member.id }
            .sortedByDescending { it.date }
    }
    val memberDeposits = remember(uiState.monthDeposits, member.id) {
        uiState.monthDeposits
            .filter { it.memberId == member.id }
            .sortedByDescending { it.date }
    }
    val memberBazars = remember(uiState.monthBazars, member.id) {
        uiState.monthBazars
            .filter { it.shopperId == member.id }
            .sortedByDescending { it.date }
    }

    val personalSlipText = remember(settlement, uiState.summary, memberDeposits, memberBazars, lang) {
        MessCalculationEngine.generateIndividualMemberSummary(
            settlement = settlement,
            summary = uiState.summary,
            memberDeposits = memberDeposits,
            memberBazars = memberBazars,
            language = lang
        )
    }

    var activeSection by remember { mutableIntStateOf(0) } // 0 = Meals, 1 = Deposits/Taka, 2 = Bazar
    var showAddMealSheet by remember { mutableStateOf(false) }
    var editingMealDate by remember { mutableStateOf<String?>(null) }

    if (showAddMealSheet) {
        val targetDate = editingMealDate ?: MessDateUtils.defaultDateForMonth(uiState.selectedMonthKey)
        AddEditMemberMealSheet(
            memberName = member.name,
            initialDate = targetDate,
            memberMeals = memberMeals,
            language = lang,
            onSave = { date, lunch, dinner ->
                onSaveMemberMeal(date, member.id, lunch, dinner)
            },
            onDismiss = {
                showAddMealSheet = false
                editingMealDate = null
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Back Bar & Member Title
            item(key = "member_detail_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("member_detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        MemberAvatarInitial(name = member.name, index = memberIndex)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${strings.individualLedgerTitle} • ${MessDateUtils.formatMonthLabelShort(uiState.selectedMonthKey, lang)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, personalSlipText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, strings.shareToApps))
                        },
                        modifier = Modifier.testTag("member_detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.cd_share_summary),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 7-Member Quick Switcher Row (Dipu, Bayzid, Sajid, Ononno, Ayan, Efte, Sami)
            item(key = "member_switcher_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(uiState.members, key = { _, m -> m.id }) { _, m ->
                        FilterChip(
                            selected = m.id == member.id,
                            onClick = { onSelectMember(m.id) },
                            label = {
                                Text(
                                    text = m.name,
                                    fontWeight = if (m.id == member.id) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("member_switcher_chip_${m.id}")
                        )
                    }
                }
            }

            // 4 Individual KPI Cards (Tk Given, Meals Count, Meal Cost, Pabe/Dibe)
            item(key = "member_4_kpis") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiMetricCard(
                            title = strings.totalGivenShort,
                            value = MessFormatters.formatTaka(settlement.totalDeposit, false, lang),
                            subtitle = "${memberDeposits.size} ${strings.entriesCountSuffix}",
                            icon = Icons.Filled.Savings,
                            accentColor = messColors.pabeText,
                            accentContainer = messColors.pabeContainer,
                            valueColor = messColors.pabeText,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = strings.mealsCountShort,
                            value = MessFormatters.formatMealCount(settlement.totalMeals, lang),
                            subtitle = "${strings.lunchLabel.substringBefore(" ")} ${MessFormatters.formatMealCount(settlement.lunchMeals, lang)} · ${strings.dinnerLabel.substringBefore(" ")} ${MessFormatters.formatMealCount(settlement.dinnerMeals, lang)}",
                            icon = Icons.Filled.Restaurant,
                            accentColor = messColors.mealAccent,
                            accentContainer = messColors.mealContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiMetricCard(
                            title = strings.colCost,
                            value = MessFormatters.formatTakaExact(settlement.mealCost, lang),
                            subtitle = "${strings.mealRate}: ${MessFormatters.formatTakaExact(uiState.summary.mealRate, lang)}",
                            icon = Icons.Filled.TrendingUp,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = if (settlement.isReceivable) strings.pabeShort else strings.dibeShort,
                            value = MessFormatters.formatSignedTaka(settlement.balance, lang),
                            subtitle = if (settlement.isReceivable) strings.pabeBadge else strings.dibeBadge,
                            icon = Icons.Filled.AccountBalanceWallet,
                            accentColor = if (settlement.isReceivable) messColors.pabeText else messColors.dibeText,
                            accentContainer = if (settlement.isReceivable) messColors.pabeContainer else messColors.dibeContainer,
                            valueColor = if (settlement.isReceivable) messColors.pabeText else messColors.dibeText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Individual Monthly Formula Card
            item(key = "member_formula_card") {
                val bannerBorder = if (settlement.isReceivable) messColors.pabeBorder else messColors.dibeBorder
                MessCard(
                    borderColor = bannerBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FormulaRow(
                            label = strings.mealRate,
                            value = "${MessFormatters.formatTakaExact(uiState.summary.mealRate, lang)} ${strings.perMeal}",
                            valueHighlight = true
                        )
                        FormulaRow(
                            label = strings.mealCostFormulaLabel,
                            value = "${MessFormatters.formatMealCount(settlement.totalMeals, lang)} × ${MessFormatters.formatTakaExact(uiState.summary.mealRate, lang)} = ${MessFormatters.formatTakaExact(settlement.mealCost, lang)}"
                        )
                        FormulaRow(
                            label = strings.totalDeposits,
                            value = MessFormatters.formatTakaExact(settlement.totalDeposit, lang),
                            valueColor = messColors.pabeText
                        )
                        val bazarDoneTotal = remember(memberBazars) { memberBazars.sumOf { it.amount } }
                        FormulaRow(
                            label = strings.totalBazarShoppedLabel,
                            value = "${MessFormatters.formatTakaExact(bazarDoneTotal, lang)} (${memberBazars.size})"
                        )
                    }
                }
            }

            // Quick Personal Action Buttons: + Add Meal | + Add Deposit | + Add Bazar | Copy Personal Slip
            item(key = "member_quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                editingMealDate = null
                                showAddMealSheet = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("member_detail_add_meal_button")
                        ) {
                            Icon(Icons.Filled.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(strings.addMealAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { onAddDepositForMember(member.id) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("member_detail_add_deposit_button")
                        ) {
                            Icon(Icons.Filled.Savings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(strings.addDepositAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onAddBazarForMember(member.id) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("member_detail_add_bazar_button")
                        ) {
                            Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(strings.addBazarAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("${member.name} MessHisab", personalSlipText))
                                onShowMessage(strings.personalSlipCopied)
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("member_detail_copy_slip_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(strings.copyPersonalSlip, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // 3-Tab Segmented Switcher: Meals | Taka / Joma | Bazar
            item(key = "member_section_tabs") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = activeSection == 0,
                        onClick = { activeSection = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                        modifier = Modifier.testTag("member_tab_meals")
                    ) {
                        Text("${strings.tabMealsLog} (${memberMeals.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = activeSection == 1,
                        onClick = { activeSection = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                        modifier = Modifier.testTag("member_tab_deposits")
                    ) {
                        Text("${strings.tabDepositsLog} (${memberDeposits.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = activeSection == 2,
                        onClick = { activeSection = 2 },
                        shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                        modifier = Modifier.testTag("member_tab_bazar")
                    ) {
                        Text("${strings.tabBazarShopped} (${memberBazars.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Tab Content
            when (activeSection) {
                0 -> {
                    if (memberMeals.isEmpty()) {
                        item(key = "empty_member_meals") {
                            EmptyStateCard(
                                icon = Icons.Filled.Restaurant,
                                title = strings.noMemberMealsYet,
                                subtitle = strings.tapRowToEdit
                            )
                        }
                    } else {
                        items(memberMeals, key = { "meal_${it.id}" }) { meal ->
                            val dayTotal = meal.lunch + meal.dinner
                            MessCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        editingMealDate = meal.date
                                        showAddMealSheet = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = MessDateUtils.formatDateFriendly(meal.date, lang),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.WbSunny,
                                                    contentDescription = null,
                                                    tint = messColors.mealAccent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${strings.lunchLabel.substringBefore(" ")}: ${MessFormatters.formatMealCount(meal.lunch, lang)}",
                                                    style = MonoNumberSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.NightsStay,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${strings.dinnerLabel.substringBefore(" ")}: ${MessFormatters.formatMealCount(meal.dinner, lang)}",
                                                    style = MonoNumberSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = messColors.pabeContainer,
                                            border = BorderStroke(1.dp, messColors.pabeBorder)
                                        ) {
                                            Text(
                                                text = "${MessFormatters.formatMealCount(dayTotal, lang)} ${strings.colMeals}",
                                                style = MonoNumberSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = messColors.pabeText,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                        IconButton(onClick = { onJumpToMealDate(meal.date) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = stringResource(R.string.cd_edit_entry),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (memberDeposits.isEmpty()) {
                        item(key = "empty_member_deposits") {
                            EmptyStateCard(
                                icon = Icons.Filled.Savings,
                                title = strings.noMemberDepositsYet,
                                subtitle = strings.noDepositsTip
                            )
                        }
                    } else {
                        items(memberDeposits, key = { "dep_${it.id}" }) { dep ->
                            MessCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = MessDateUtils.formatDateFriendly(dep.date, lang),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (dep.isAutoFromBazar) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = messColors.pabeContainer,
                                                    border = BorderStroke(1.dp, messColors.pabeBorder)
                                                ) {
                                                    Text(
                                                        text = strings.autoFromBazarBadge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = messColors.pabeText,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (dep.note.isNotBlank()) {
                                                Text(
                                                    text = dep.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "+${MessFormatters.formatTakaExact(dep.amount, lang)}",
                                            style = MonoNumberMedium,
                                            color = messColors.pabeText
                                        )
                                        Row {
                                            IconButton(onClick = { onEditDeposit(dep) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = stringResource(R.string.cd_edit_entry),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            IconButton(onClick = { onDeleteDeposit(dep.id) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = stringResource(R.string.cd_delete_entry),
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (memberBazars.isEmpty()) {
                        item(key = "empty_member_bazar") {
                            EmptyStateCard(
                                icon = Icons.Filled.ShoppingBasket,
                                title = strings.noMemberBazarYet,
                                subtitle = strings.noBazarTip
                            )
                        }
                    } else {
                        items(memberBazars, key = { "baz_${it.id}" }) { bazar ->
                            MessCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = MessDateUtils.formatDateFriendly(bazar.date, lang),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = MessFormatters.formatTakaExact(bazar.amount, lang),
                                            style = MonoNumberMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (bazar.notes.isNotBlank()) {
                                        Text(
                                            text = bazar.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (bazar.paidFromPersonalPocket) messColors.pabeContainer else messColors.subtleSurface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (bazar.paidFromPersonalPocket) messColors.pabeBorder else messColors.cardBorder
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (bazar.paidFromPersonalPocket) Icons.Filled.Wallet else Icons.Filled.AccountBalanceWallet,
                                                    contentDescription = null,
                                                    tint = if (bazar.paidFromPersonalPocket) messColors.pabeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (bazar.paidFromPersonalPocket) strings.personalPocketBadge else strings.messCashBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (bazar.paidFromPersonalPocket) messColors.pabeText else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row {
                                            IconButton(onClick = { onEditBazar(bazar) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = stringResource(R.string.cd_edit_entry),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            IconButton(onClick = { onDeleteBazar(bazar.id) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = stringResource(R.string.cd_delete_entry),
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "member_detail_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditMemberMealSheet(
    memberName: String,
    initialDate: String,
    memberMeals: List<MealEntryEntity>,
    language: AppLanguage,
    onSave: (date: String, lunch: Double, dinner: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val mealsByDate = remember(memberMeals) { memberMeals.associateBy { it.date } }

    var selectedDate by remember(initialDate) { mutableStateOf(initialDate) }
    var lunch by remember(selectedDate, mealsByDate) {
        mutableDoubleStateOf(mealsByDate[selectedDate]?.lunch ?: 1.0)
    }
    var dinner by remember(selectedDate, mealsByDate) {
        mutableDoubleStateOf(mealsByDate[selectedDate]?.dinner ?: 1.0)
    }
    var showDateDialog by remember { mutableStateOf(false) }

    if (showDateDialog) {
        DayOfMonthPickerDialog(
            selectedDateKey = selectedDate,
            language = language,
            onSelectDate = { newDate ->
                selectedDate = newDate
                val existing = mealsByDate[newDate]
                lunch = existing?.lunch ?: 1.0
                dinner = existing?.dinner ?: 1.0
            },
            onDismiss = { showDateDialog = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "${strings.logMealForMemberTitle} — $memberName",
                style = MaterialTheme.typography.headlineSmall
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showDateDialog = true }
                    .testTag("member_meal_sheet_date_picker")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = strings.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = MessDateUtils.formatDateFriendly(selectedDate, language),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            SingleMealPickerBlock(
                label = strings.lunchLabel,
                value = lunch,
                language = language,
                onChange = { lunch = it }
            )

            SingleMealPickerBlock(
                label = strings.dinnerLabel,
                value = dinner,
                language = language,
                onChange = { dinner = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        onSave(selectedDate, lunch, dinner)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("member_meal_sheet_save_button")
                ) {
                    Text(strings.save)
                }
            }
        }
    }
}

@Composable
private fun SingleMealPickerBlock(
    label: String,
    value: Double,
    language: AppLanguage,
    onChange: (Double) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onChange((value - 0.5).coerceAtLeast(0.0)) },
                    enabled = value > 0.0
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.cd_decrease_meal))
                }
                Text(
                    text = MessFormatters.formatMealCount(value, language),
                    style = MonoNumberMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(38.dp)
                )
                IconButton(onClick = { onChange((value + 0.5).coerceAtMost(20.0)) }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_increase_meal))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MEMBER_MEAL_PRESETS.forEach { preset ->
                val isSelected = abs(value - preset) < 0.01
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { onChange(preset) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = MessFormatters.formatMealCount(preset, language),
                        style = MonoNumberSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun FormulaRow(
    label: String,
    value: String,
    valueHighlight: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MonoNumberSmall,
            fontWeight = if (valueHighlight || valueColor != null) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor ?: if (valueHighlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
