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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DepositEntity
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

@Composable
fun DepositsScreen(
    uiState: MessUiState,
    onAddDepositClick: () -> Unit,
    onEditDepositClick: (DepositEntity) -> Unit,
    onDeleteDeposit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val lang = uiState.language
    val membersById = remember(uiState.members) { uiState.members.associateBy { it.id } }
    var deletingDeposit by remember { mutableStateOf<DepositEntity?>(null) }

    deletingDeposit?.let { entry ->
        val memberName = membersById[entry.memberId]?.name ?: "Member"
        AlertDialog(
            onDismissRequest = { deletingDeposit = null },
            title = { Text(strings.confirmDelete) },
            text = {
                Text("$memberName — ${MessFormatters.formatTakaExact(entry.amount, lang)}")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDeposit(entry.id)
                        deletingDeposit = null
                    },
                    modifier = Modifier.testTag("confirm_delete_deposit_button")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingDeposit = null }) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Total Monthly Deposits Header
            item(key = "deposits_header_card") {
                MessCard(
                    containerColor = messColors.pabeContainer,
                    borderColor = messColors.pabeBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = strings.totalDeposits,
                                style = MaterialTheme.typography.labelLarge,
                                color = messColors.pabeText
                            )
                            Text(
                                text = MessFormatters.formatTakaExact(uiState.summary.totalDeposits, lang),
                                style = MonoNumberLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.monthDeposits.size} ${strings.entriesCountSuffix}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onAddDepositClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("deposits_add_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addDepositEntry)
                        }
                    }
                }
            }

            // Per-Member Deposit Progress Bars
            item(key = "per_member_deposit_summary") {
                val maxMemberDeposit = (uiState.summary.settlements.maxOfOrNull { it.totalDeposit } ?: 1.0).coerceAtLeast(1.0)
                MessCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.perMemberDeposits,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        uiState.summary.settlements.forEach { s ->
                            val fraction = (s.totalDeposit / maxMemberDeposit).toFloat().coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = s.memberName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = MessFormatters.formatTakaExact(s.totalDeposit, lang),
                                        style = MonoNumberSmall,
                                        color = if (s.totalDeposit > 0.0) messColors.pabeText else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(messColors.subtleSurface)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Transaction History Header
            item(key = "deposit_history_title") {
                Text(
                    text = strings.transactionHistory,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (uiState.monthDeposits.isEmpty()) {
                item(key = "deposits_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.Savings,
                        title = strings.noDepositsYet,
                        subtitle = strings.noDepositsTip
                    )
                }
            } else {
                items(uiState.monthDeposits, key = { it.id }) { dep ->
                    val memberName = membersById[dep.memberId]?.name ?: "Member"
                    MessCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deposit_item_${dep.id}")
                    ) {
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = messColors.subtleSurface
                                    ) {
                                        Text(
                                            text = MessDateUtils.formatDayShort(dep.date, lang),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = memberName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "+${MessFormatters.formatTakaExact(dep.amount, lang)}",
                                    style = MonoNumberMedium,
                                    color = messColors.pabeText
                                )
                                Row {
                                    IconButton(
                                        onClick = { onEditDepositClick(dep) },
                                        modifier = Modifier.testTag("edit_deposit_${dep.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = stringResource(R.string.cd_edit_entry),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingDeposit = dep },
                                        modifier = Modifier.testTag("delete_deposit_${dep.id}")
                                    ) {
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

            item(key = "deposits_bottom_spacer") {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditDepositSheet(
    existing: DepositEntity?,
    defaultDate: String,
    members: List<MemberEntity>,
    language: AppLanguage,
    preselectedMemberId: Long? = null,
    onSave: (
        existingId: Long?,
        date: String,
        memberId: Long,
        amount: Double,
        note: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedDate by remember(existing, defaultDate) { mutableStateOf(existing?.date ?: defaultDate) }
    var selectedMemberId by remember(existing, members, preselectedMemberId) {
        mutableStateOf(existing?.memberId ?: preselectedMemberId ?: members.firstOrNull()?.id ?: 0L)
    }
    var amountText by remember(existing) {
        mutableStateOf(existing?.let { if (it.amount % 1.0 == 0.0) it.amount.toInt().toString() else it.amount.toString() } ?: "")
    }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var amountError by remember { mutableStateOf(false) }
    var showDateDialog by remember { mutableStateOf(false) }

    val quickNotes = listOf("1st Installment", "2nd Installment", "bKash", "Nagad", "Cash")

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
                text = if (existing != null) strings.editDepositEntry else strings.addDepositEntry,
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
                    .testTag("deposit_form_date_picker")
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

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.memberLabel,
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    members.forEach { member ->
                        FilterChip(
                            selected = selectedMemberId == member.id,
                            onClick = { selectedMemberId = member.id },
                            label = { Text(member.name) },
                            modifier = Modifier.testTag("deposit_member_chip_${member.id}")
                        )
                    }
                }
            }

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
                    .testTag("deposit_amount_input")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.noteLabel) },
                placeholder = { Text(strings.notePlaceholder) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deposit_note_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickNotes.forEach { preset ->
                    AssistChip(
                        onClick = {
                            note = if (note.isBlank()) preset else "$note ($preset)"
                        },
                        label = { Text(preset) }
                    )
                }
            }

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
                        if (validAmount == null || selectedMemberId == 0L) {
                            amountError = true
                            return@Button
                        }
                        onSave(existing?.id, selectedDate, selectedMemberId, validAmount, note)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("deposit_save_button")
                ) {
                    Text(strings.save)
                }
            }
        }
    }
}
