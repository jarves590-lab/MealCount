package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MealEntryEntity
import com.example.data.local.MemberEntity
import com.example.domain.AppLanguage
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import com.example.ui.components.DayOfMonthPickerDialog
import com.example.ui.components.MemberAvatarInitial
import com.example.ui.components.MessCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMessColors
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.viewmodel.MessUiState
import kotlin.math.abs

private val QUICK_MEAL_VALUES = listOf(0.0, 0.5, 1.0, 2.0, 3.0)

@Composable
fun MealsScreen(
    uiState: MessUiState,
    onSelectDate: (String) -> Unit,
    onShiftDate: (Int) -> Unit,
    onUpdateMeal: (date: String, memberId: Long, lunch: Double, dinner: Double) -> Unit,
    onMarkAllFullDay: (date: String, value: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Daily Entry, 1 = Monthly Matrix
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        DayOfMonthPickerDialog(
            selectedDateKey = uiState.selectedMealDate,
            language = uiState.language,
            onSelectDate = onSelectDate,
            onDismiss = { showDatePicker = false }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
        ) {
            // Segmented Mode Switcher: Daily Entry | Monthly Matrix
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = viewMode == 0,
                    onClick = { viewMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Today,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("meals_mode_daily_tab")
                ) {
                    Text(strings.dailyEntryTab, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = viewMode == 1,
                    onClick = { viewMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.GridOn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("meals_mode_matrix_tab")
                ) {
                    Text(strings.monthlyMatrixTab, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (viewMode == 0) {
                DailyMealEntryContent(
                    uiState = uiState,
                    onOpenDatePicker = { showDatePicker = true },
                    onShiftDate = onShiftDate,
                    onUpdateMeal = onUpdateMeal,
                    onMarkAllFullDay = onMarkAllFullDay
                )
            } else {
                MonthlyMealMatrixContent(
                    monthKey = uiState.selectedMonthKey,
                    members = uiState.members,
                    monthMeals = uiState.monthMeals,
                    language = uiState.language,
                    onPickDateToEdit = { dateKey ->
                        onSelectDate(dateKey)
                        viewMode = 0
                    }
                )
            }
        }
    }
}

@Composable
private fun DailyMealEntryContent(
    uiState: MessUiState,
    onOpenDatePicker: () -> Unit,
    onShiftDate: (Int) -> Unit,
    onUpdateMeal: (date: String, memberId: Long, lunch: Double, dinner: Double) -> Unit,
    onMarkAllFullDay: (date: String, value: Double) -> Unit
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val lang = uiState.language
    val selectedDate = uiState.selectedMealDate

    val todayEntriesByMember = remember(uiState.monthMeals, selectedDate) {
        uiState.monthMeals
            .filter { it.date == selectedDate }
            .associateBy { it.memberId }
    }

    val dayLunchTotal = todayEntriesByMember.values.sumOf { it.lunch }
    val dayDinnerTotal = todayEntriesByMember.values.sumOf { it.dinner }
    val dayGrandTotal = dayLunchTotal + dayDinnerTotal

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Date Selector Card
        item(key = "date_nav") {
            MessCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { onShiftDate(-1) },
                            modifier = Modifier.testTag("meal_prev_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_previous_day)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenDatePicker)
                                .testTag("meal_date_picker_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = MessDateUtils.formatDateFriendly(selectedDate, lang),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { onShiftDate(1) },
                            modifier = Modifier.testTag("meal_next_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_next_day)
                            )
                        }
                    }

                    // One-tap Mark All 1 (Full Day) + Clear Day
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onMarkAllFullDay(selectedDate, 1.0) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mark_all_full_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.markAllOneFullDay, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onMarkAllFullDay(selectedDate, 0.0) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("reset_day_meals_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CleaningServices,
                                contentDescription = strings.resetDayZero,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Live Day Total Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(messColors.subtleSurface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.todayTotalMeals}: ${MessFormatters.formatMealCount(dayGrandTotal, lang)}",
                            style = MonoNumberMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${strings.lunchLabel.substringBefore(" ")}: ${MessFormatters.formatMealCount(dayLunchTotal, lang)}  •  ${strings.dinnerLabel.substringBefore(" ")}: ${MessFormatters.formatMealCount(dayDinnerTotal, lang)}",
                            style = MonoNumberSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Per-Member Lunch & Dinner Controls
        itemsIndexed(uiState.members, key = { _, m -> m.id }) { idx, member ->
            val entry = todayEntriesByMember[member.id]
            val lunch = entry?.lunch ?: 0.0
            val dinner = entry?.dinner ?: 0.0
            val memberDayTotal = lunch + dinner

            MessCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meal_member_card_${member.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            MemberAvatarInitial(name = member.name, index = idx)
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (memberDayTotal > 0.0) messColors.pabeContainer else messColors.subtleSurface
                        ) {
                            Text(
                                text = "${MessFormatters.formatMealCount(memberDayTotal, lang)} ${strings.colMeals}",
                                style = MonoNumberSmall,
                                color = if (memberDayTotal > 0.0) messColors.pabeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    MealSlotRow(
                        label = strings.lunchLabel,
                        icon = Icons.Filled.WbSunny,
                        iconTint = messColors.mealAccent,
                        value = lunch,
                        language = lang,
                        testTagPrefix = "lunch_${member.id}",
                        onValueChange = { newVal ->
                            onUpdateMeal(selectedDate, member.id, newVal, dinner)
                        }
                    )

                    HorizontalDivider(color = messColors.cardBorder)

                    MealSlotRow(
                        label = strings.dinnerLabel,
                        icon = Icons.Filled.NightsStay,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        value = dinner,
                        language = lang,
                        testTagPrefix = "dinner_${member.id}",
                        onValueChange = { newVal ->
                            onUpdateMeal(selectedDate, member.id, lunch, newVal)
                        }
                    )
                }
            }
        }

        item(key = "meals_bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MealSlotRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    value: Double,
    language: AppLanguage,
    testTagPrefix: String,
    onValueChange: (Double) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // - / value / + stepper with 48dp IconButton targets
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onValueChange((value - 0.5).coerceAtLeast(0.0)) },
                    enabled = value > 0.0,
                    modifier = Modifier.testTag("${testTagPrefix}_dec")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = stringResource(R.string.cd_decrease_meal),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = MessFormatters.formatMealCount(value, language),
                    style = MonoNumberMedium,
                    color = if (value > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(38.dp)
                )
                IconButton(
                    onClick = { onValueChange((value + 0.5).coerceAtMost(20.0)) },
                    modifier = Modifier.testTag("${testTagPrefix}_inc")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.cd_increase_meal),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Quick Tap Pills: 0, 0.5, 1, 2, 3
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_MEAL_VALUES.forEach { preset ->
                val isSelected = abs(value - preset) < 0.01
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { onValueChange(preset) }
                        .testTag("${testTagPrefix}_pill_$preset"),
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
private fun MonthlyMealMatrixContent(
    monthKey: String,
    members: List<MemberEntity>,
    monthMeals: List<MealEntryEntity>,
    language: AppLanguage,
    onPickDateToEdit: (String) -> Unit
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val (year, month) = MessDateUtils.parseMonthKey(monthKey)
    val daysCount = MessDateUtils.daysInMonth(monthKey)
    val hScrollState = rememberScrollState()

    val mealsMap = remember(monthMeals) {
        monthMeals.associateBy { it.date to it.memberId }
    }
    val memberTotals = remember(monthMeals, members) {
        members.associate { m ->
            m.id to monthMeals.filter { it.memberId == m.id }.sumOf { it.lunch + it.dinner }
        }
    }
    val grandTotal = memberTotals.values.sum()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = strings.tapRowToEdit,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MessCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Row (Sticky Left Date + Scrollable Member Names + Day Total)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(messColors.subtleSurface)
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.dateCol,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(56.dp)
                    )
                    Row(modifier = Modifier.horizontalScroll(hScrollState)) {
                        members.forEach { member ->
                            Text(
                                text = member.name.substringBefore(" "),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .width(64.dp)
                                    .padding(horizontal = 2.dp)
                            )
                        }
                        Text(
                            text = strings.totalCol,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(64.dp)
                        )
                    }
                }
                HorizontalDivider(color = messColors.cardBorder)

                // Days 1..daysCount
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(daysCount, key = { it + 1 }) { index ->
                        val day = index + 1
                        val dateKey = MessDateUtils.formatDateKey(year, month, day)
                        val dayTotal = members.sumOf { m ->
                            val e = mealsMap[dateKey to m.id]
                            (e?.lunch ?: 0.0) + (e?.dinner ?: 0.0)
                        }
                        val rowBg = if (day % 2 == 0) MaterialTheme.colorScheme.surface else messColors.subtleSurface.copy(alpha = 0.4f)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(rowBg)
                                .clickable { onPickDateToEdit(dateKey) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (language == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(day.toString()) else day.toString(),
                                style = MonoNumberSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(56.dp)
                            )
                            Row(modifier = Modifier.horizontalScroll(hScrollState)) {
                                members.forEach { member ->
                                    val entry = mealsMap[dateKey to member.id]
                                    val sum = (entry?.lunch ?: 0.0) + (entry?.dinner ?: 0.0)
                                    Text(
                                        text = if (sum > 0.0) MessFormatters.formatMealCount(sum, language) else "—",
                                        style = MonoNumberSmall,
                                        color = if (sum > 0.0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(64.dp)
                                    )
                                }
                                Text(
                                    text = if (dayTotal > 0.0) MessFormatters.formatMealCount(dayTotal, language) else "0",
                                    style = MonoNumberSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dayTotal > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(64.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = messColors.cardBorder.copy(alpha = 0.5f))
                    }
                }

                // Sticky Totals Footer
                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.totalCol,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(56.dp)
                    )
                    Row(modifier = Modifier.horizontalScroll(hScrollState)) {
                        members.forEach { member ->
                            val total = memberTotals[member.id] ?: 0.0
                            Text(
                                text = MessFormatters.formatMealCount(total, language),
                                style = MonoNumberSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(64.dp)
                            )
                        }
                        Text(
                            text = MessFormatters.formatMealCount(grandTotal, language),
                            style = MonoNumberSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(64.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}
