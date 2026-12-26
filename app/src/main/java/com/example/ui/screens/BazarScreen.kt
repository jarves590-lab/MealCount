package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BazarEntryEntity
import com.example.data.local.MemberEntity
import com.example.domain.AppLanguage
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import com.example.ui.components.DayOfMonthPickerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MessCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMessColors
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.viewmodel.MessUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BazarScreen(
    uiState: MessUiState,
    onQuickSaveBazar: (
        date: String,
        shopperId: Long?,
        shopperName: String,
        amount: Double,
        notes: String,
        paidFromPersonalPocket: Boolean
    ) -> Unit,
    onEditBazarClick: (BazarEntryEntity) -> Unit,
    onDeleteBazar: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val lang = uiState.language

    // Inline Bazar Cost Logging Form state
    var formDate by remember(uiState.selectedMonthKey) {
        mutableStateOf(MessDateUtils.defaultDateForMonth(uiState.selectedMonthKey))
    }
    var selectedBuyerId by remember(uiState.members) {
        mutableStateOf(uiState.members.firstOrNull()?.id)
    }
    var useCustomBuyer by remember { mutableStateOf(false) }
    var customBuyerName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var paidFromPersonalPocket by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    var customBuyerError by remember { mutableStateOf(false) }
    var showFormDatePicker by remember { mutableStateOf(false) }

    // History Filter & Delete Dialog state
    var filterBuyerName by remember(uiState.selectedMonthKey) { mutableStateOf<String?>(null) }
    var deletingEntry by remember { mutableStateOf<BazarEntryEntity?>(null) }

    // Ensure selectedBuyerId stays valid when members load
    LaunchedEffect(uiState.members) {
        if (!useCustomBuyer && (selectedBuyerId == null || uiState.members.none { it.id == selectedBuyerId })) {
            selectedBuyerId = uiState.members.firstOrNull()?.id
        }
    }

    val buyerTotals = remember(uiState.monthBazars) {
        uiState.monthBazars
            .groupBy { it.shopperName }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
    }

    val filteredBazars = remember(uiState.monthBazars, filterBuyerName) {
        val activeFilter = filterBuyerName
        if (activeFilter == null) {
            uiState.monthBazars
        } else {
            uiState.monthBazars.filter { it.shopperName == activeFilter }
        }
    }

    if (showFormDatePicker) {
        DayOfMonthPickerDialog(
            selectedDateKey = formDate,
            language = lang,
            onSelectDate = { formDate = it },
            onDismiss = { showFormDatePicker = false }
        )
    }

    deletingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingEntry = null },
            title = { Text(strings.confirmDelete) },
            text = {
                Text("${entry.shopperName} — ${MessFormatters.formatTakaExact(entry.amount, lang)}")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteBazar(entry.id)
                        deletingEntry = null
                    },
                    modifier = Modifier.testTag("confirm_delete_bazar_button")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEntry = null }) {
                    Text(strings.cancel)
                }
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live Mess Bazar Cost & Impact Banner (Updates Instantly on Save)
            item(key = "bazar_live_summary_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(messColors.heroStart, messColors.heroEnd)))
                        .padding(16.dp)
                        .testTag("bazar_live_total_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.monthlyBazarTotal,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFD1FAE5)
                                )
                                Text(
                                    text = MessFormatters.formatTakaExact(uiState.summary.totalBazarCost, lang),
                                    style = MonoNumberLarge.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize),
                                    color = Color.White,
                                    modifier = Modifier.testTag("bazar_total_cost_value")
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${uiState.monthBazars.size} ${strings.entriesCountSuffix}",
                                    style = MonoNumberSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.13f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = strings.mealRate,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD1FAE5)
                                    )
                                    Text(
                                        text = "${MessFormatters.formatTakaExact(uiState.summary.mealRate, lang)} ${strings.perMeal}",
                                        style = MonoNumberMedium,
                                        color = Color.White
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = strings.cashInHand,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD1FAE5)
                                    )
                                    Text(
                                        text = MessFormatters.formatSignedTaka(uiState.summary.cashInHand, lang),
                                        style = MonoNumberMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Dedicated Inline Daily Bazar Logging Card
            item(key = "bazar_inline_log_form") {
                MessCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bazar_inline_form_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddShoppingCart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = strings.logDailyBazarTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Date Stepper & Calendar Picker
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { formDate = MessDateUtils.shiftDate(formDate, -1) },
                                modifier = Modifier.testTag("bazar_inline_prev_day")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.cd_previous_day)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = messColors.subtleSurface,
                                border = BorderStroke(1.dp, messColors.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showFormDatePicker = true }
                                    .testTag("bazar_inline_date_picker")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = MessDateUtils.formatDateFriendly(formDate, lang),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(
                                onClick = { formDate = MessDateUtils.shiftDate(formDate, 1) },
                                modifier = Modifier.testTag("bazar_inline_next_day")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.cd_next_day)
                                )
                            }
                        }

                        // Buyer Selector (7 Members + Custom option)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.buyerNameLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                uiState.members.forEach { member ->
                                    val selected = !useCustomBuyer && selectedBuyerId == member.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            useCustomBuyer = false
                                            selectedBuyerId = member.id
                                            customBuyerError = false
                                        },
                                        leadingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        label = { Text(member.name) },
                                        modifier = Modifier.testTag("bazar_inline_buyer_${member.id}")
                                    )
                                }
                                FilterChip(
                                    selected = useCustomBuyer,
                                    onClick = {
                                        useCustomBuyer = true
                                        paidFromPersonalPocket = false
                                    },
                                    label = { Text(strings.customBuyerLabel) },
                                    modifier = Modifier.testTag("bazar_inline_buyer_custom")
                                )
                            }

                            if (useCustomBuyer) {
                                OutlinedTextField(
                                    value = customBuyerName,
                                    onValueChange = {
                                        customBuyerName = it.take(60)
                                        customBuyerError = false
                                    },
                                    label = { Text(strings.buyerNameLabel) },
                                    placeholder = { Text(strings.customBuyerPlaceholder) },
                                    isError = customBuyerError,
                                    supportingText = if (customBuyerError) {
                                        { Text(strings.requiredFieldError) }
                                    } else null,
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bazar_inline_custom_buyer_input")
                                )
                            }
                        }

                        // Amount (৳) + Quick Add BDT Chips
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { input ->
                                    val filtered = input.filter { it.isDigit() || it == '.' }
                                    if (filtered.count { it == '.' } <= 1) {
                                        amountText = filtered
                                        amountError = false
                                    }
                                },
                                label = { Text(strings.amountTakaLabel) },
                                prefix = { Text("৳ ", style = MonoNumberMedium) },
                                isError = amountError,
                                supportingText = if (amountError) {
                                    { Text(strings.invalidAmountError) }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bazar_inline_amount_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(100, 500, 1000, 2000).forEach { increment ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = messColors.subtleSurface,
                                        border = BorderStroke(1.dp, messColors.cardBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                val current = amountText.toDoubleOrNull() ?: 0.0
                                                val next = current + increment
                                                amountText = if (next % 1.0 == 0.0) next.toInt().toString() else next.toString()
                                                amountError = false
                                            }
                                            .testTag("bazar_quick_amount_$increment")
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "+৳${if (lang == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(increment.toString()) else increment}",
                                                style = MonoNumberSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Item Details / Notes
                        OutlinedTextField(
                            value = notesText,
                            onValueChange = { notesText = it.take(240) },
                            label = { Text(strings.itemDetailsLabel) },
                            placeholder = { Text(strings.itemDetailsPlaceholder) },
                            minLines = 1,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bazar_inline_notes_input")
                        )

                        // Personal Pocket vs Mess Cash Fund Toggle (enabled when a mess member is selected)
                        if (!useCustomBuyer && selectedBuyerId != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (paidFromPersonalPocket) messColors.pabeContainer else messColors.subtleSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (paidFromPersonalPocket) messColors.pabeBorder else messColors.cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { paidFromPersonalPocket = !paidFromPersonalPocket }
                                    .testTag("bazar_inline_personal_pocket_toggle")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = paidFromPersonalPocket,
                                        onCheckedChange = { paidFromPersonalPocket = it }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (paidFromPersonalPocket) strings.paidPersonalPocketTitle else strings.paidMessCashTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (paidFromPersonalPocket) messColors.pabeText else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (paidFromPersonalPocket) strings.paidPersonalPocketSub else strings.paidMessCashSub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Primary Submit CTA
                        Button(
                            onClick = {
                                val validAmount = MessFormatters.parseSafePositiveAmount(amountText)
                                if (validAmount == null) {
                                    amountError = true
                                    return@Button
                                }
                                val shopperId: Long?
                                val shopperName: String
                                if (useCustomBuyer) {
                                    val trimmedBuyer = customBuyerName.trim()
                                    if (trimmedBuyer.isEmpty()) {
                                        customBuyerError = true
                                        return@Button
                                    }
                                    shopperId = null
                                    shopperName = trimmedBuyer
                                } else {
                                    val member = uiState.members.firstOrNull { it.id == selectedBuyerId }
                                    shopperId = member?.id
                                    shopperName = member?.name ?: "Unknown"
                                }

                                onQuickSaveBazar(
                                    formDate,
                                    shopperId,
                                    shopperName,
                                    validAmount,
                                    notesText,
                                    paidFromPersonalPocket && shopperId != null
                                )
                                amountText = ""
                                notesText = ""
                                if (useCustomBuyer) customBuyerName = ""
                                paidFromPersonalPocket = false
                                onShowMessage(strings.bazarSavedSuccess)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("bazar_inline_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.saveBazarButton,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. History Header + Per-Buyer Filter Strip
            if (uiState.monthBazars.isNotEmpty()) {
                item(key = "bazar_history_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.bazarHistoryTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${filteredBazars.size} ${strings.entriesCountSuffix}",
                                style = MonoNumberSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (buyerTotals.size > 1) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item(key = "filter_all") {
                                    FilterChip(
                                        selected = filterBuyerName == null,
                                        onClick = { filterBuyerName = null },
                                        label = {
                                            Text("${strings.allBuyersFilter} (${MessFormatters.formatTaka(uiState.summary.totalBazarCost, false, lang)})")
                                        },
                                        modifier = Modifier.testTag("bazar_filter_all")
                                    )
                                }
                                items(buyerTotals, key = { "filter_${it.key}" }) { (buyer, total) ->
                                    FilterChip(
                                        selected = filterBuyerName == buyer,
                                        onClick = {
                                            filterBuyerName = if (filterBuyerName == buyer) null else buyer
                                        },
                                        label = {
                                            Text("$buyer (${MessFormatters.formatTaka(total, false, lang)})")
                                        },
                                        modifier = Modifier.testTag("bazar_filter_$buyer")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Chronological List of Recorded Bazar Entries
            if (filteredBazars.isEmpty()) {
                item(key = "bazar_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.ShoppingBasket,
                        title = strings.noBazarYet,
                        subtitle = strings.noBazarTip
                    )
                }
            } else {
                items(filteredBazars, key = { it.id }) { entry ->
                    MessCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bazar_item_${entry.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = messColors.subtleSurface
                                    ) {
                                        Text(
                                            text = MessDateUtils.formatDayShort(entry.date, lang),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = entry.shopperName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = MessFormatters.formatTakaExact(entry.amount, lang),
                                    style = MonoNumberMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (entry.notes.isNotBlank()) {
                                Text(
                                    text = entry.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider(color = messColors.cardBorder.copy(alpha = 0.6f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (entry.paidFromPersonalPocket) messColors.pabeContainer else messColors.subtleSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (entry.paidFromPersonalPocket) messColors.pabeBorder else messColors.cardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (entry.paidFromPersonalPocket) Icons.Filled.Wallet else Icons.Filled.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = if (entry.paidFromPersonalPocket) messColors.pabeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (entry.paidFromPersonalPocket) strings.personalPocketBadge else strings.messCashBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (entry.paidFromPersonalPocket) messColors.pabeText else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onEditBazarClick(entry) },
                                        modifier = Modifier.testTag("edit_bazar_${entry.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = stringResource(R.string.cd_edit_entry),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingEntry = entry },
                                        modifier = Modifier.testTag("delete_bazar_${entry.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = stringResource(R.string.cd_delete_entry),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "bazar_bottom_spacer") {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditBazarSheet(
    existing: BazarEntryEntity?,
    defaultDate: String,
    members: List<MemberEntity>,
    language: AppLanguage,
    preselectedShopperId: Long? = null,
    onSave: (
        existingId: Long?,
        date: String,
        shopperId: Long?,
        shopperName: String,
        amount: Double,
        notes: String,
        paidFromPersonalPocket: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedDate by remember(existing, defaultDate) { mutableStateOf(existing?.date ?: defaultDate) }
    var selectedShopperId by remember(existing, members, preselectedShopperId) {
        mutableStateOf(existing?.shopperId ?: preselectedShopperId ?: members.firstOrNull()?.id)
    }
    var amountText by remember(existing) {
        mutableStateOf(existing?.let { if (it.amount % 1.0 == 0.0) it.amount.toInt().toString() else it.amount.toString() } ?: "")
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var paidFromPersonalPocket by remember(existing) { mutableStateOf(existing?.paidFromPersonalPocket ?: false) }
    var amountError by remember { mutableStateOf(false) }
    var showDateDialog by remember { mutableStateOf(false) }

    if (showDateDialog) {
        DayOfMonthPickerDialog(
            selectedDateKey = selectedDate,
            language = language,
            onSelectDate = { selectedDate = it },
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing != null) strings.editBazarEntry else strings.addBazarEntry,
                style = MaterialTheme.typography.headlineSmall
            )

            // Date Picker Field
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showDateDialog = true }
                    .testTag("bazar_form_date_picker")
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

            // Shopper Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.shopperLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    members.forEach { member ->
                        FilterChip(
                            selected = selectedShopperId == member.id,
                            onClick = { selectedShopperId = member.id },
                            label = { Text(member.name) },
                            modifier = Modifier.testTag("bazar_shopper_chip_${member.id}")
                        )
                    }
                }
            }

            // Amount Input
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) {
                        amountText = filtered
                        amountError = false
                    }
                },
                label = { Text(strings.amountTakaLabel) },
                prefix = { Text("৳ ", style = MonoNumberMedium) },
                isError = amountError,
                supportingText = if (amountError) {
                    { Text(strings.invalidAmountError) }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bazar_amount_input")
            )

            // Item Details / Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(strings.itemDetailsLabel) },
                placeholder = { Text(strings.itemDetailsPlaceholder) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bazar_notes_input")
            )

            // Payment Source Toggle Card (Prevents Double Counting)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (paidFromPersonalPocket) messColors.pabeContainer else messColors.subtleSurface,
                border = BorderStroke(
                    1.dp,
                    if (paidFromPersonalPocket) messColors.pabeBorder else messColors.cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { paidFromPersonalPocket = !paidFromPersonalPocket }
                    .testTag("bazar_personal_pocket_checkbox_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = paidFromPersonalPocket,
                        onCheckedChange = { paidFromPersonalPocket = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (paidFromPersonalPocket) strings.paidPersonalPocketTitle else strings.paidMessCashTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (paidFromPersonalPocket) messColors.pabeText else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (paidFromPersonalPocket) strings.paidPersonalPocketSub else strings.paidMessCashSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Save / Cancel Buttons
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
                        val validAmount = MessFormatters.parseSafePositiveAmount(amountText)
                        if (validAmount == null) {
                            amountError = true
                            return@Button
                        }
                        val shopper = members.firstOrNull { it.id == selectedShopperId }
                        onSave(
                            existing?.id,
                            selectedDate,
                            shopper?.id,
                            shopper?.name ?: existing?.shopperName ?: "Unknown",
                            validAmount,
                            notes,
                            paidFromPersonalPocket
                        )
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("bazar_save_button")
                ) {
                    Text(strings.save)
                }
            }
        }
    }
}
