package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.MessCalculationEngine
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import com.example.export.PdfReportGenerator
import com.example.ui.components.DepositsVsMealCostChartCard
import com.example.ui.components.MessCard
import com.example.ui.components.SettlementBadge
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMessColors
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.ui.viewmodel.MessUiState
import kotlin.math.abs

@Composable
fun ReportScreen(
    uiState: MessUiState,
    onMemberClick: (Long) -> Unit,
    onExportJsonClick: () -> Unit,
    onImportJsonClick: () -> Unit,
    onSavePdfClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val summary = uiState.summary
    val lang = uiState.language

    val formattedSummary = remember(summary, lang) {
        MessCalculationEngine.generateWhatsAppSummary(summary, lang)
    }
    val totalReceivable = remember(summary.settlements) {
        MessFormatters.round2(summary.settlements.filter { it.balance > 0.0 }.sumOf { it.balance })
    }
    val totalPayable = remember(summary.settlements) {
        MessFormatters.round2(summary.settlements.filter { it.balance < 0.0 }.sumOf { abs(it.balance) })
    }
    var showPreview by remember { mutableStateOf(false) }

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
            // 1. Complete Month-End 7-Member Combined Settlement Sheet (FIRST!)
            item(key = "settlement_sheet") {
                MessCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Sheet Header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = strings.monthEndSummaryTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = MessDateUtils.formatMonthLabelFull(summary.monthKey, lang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                        }

                        // Month-End Combined Totals Grid (7 Members Total Given, Total Bazar, Total Meals, Meal Rate)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(messColors.subtleSurface)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ReportStatItem(
                                    label = strings.sevenMembersTotalGiven,
                                    value = MessFormatters.formatTakaExact(summary.totalDeposits, lang),
                                    valueColor = messColors.pabeText,
                                    modifier = Modifier.weight(1f)
                                )
                                ReportStatItem(
                                    label = strings.totalBazar,
                                    value = MessFormatters.formatTakaExact(summary.totalBazarCost, lang),
                                    alignEnd = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(color = messColors.cardBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ReportStatItem(
                                    label = strings.totalMeals,
                                    value = MessFormatters.formatMealCount(summary.totalMeals, lang),
                                    modifier = Modifier.weight(1f)
                                )
                                ReportStatItem(
                                    label = strings.mealRate,
                                    value = "${MessFormatters.formatTakaExact(summary.mealRate, lang)} ${strings.perMeal}",
                                    valueColor = MaterialTheme.colorScheme.primary,
                                    alignEnd = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(color = messColors.cardBorder)

                        // Each Member's Separate Row (Tk Given, Meals Count, Meal Cost, Pabe/Dibe)
                        summary.settlements.forEachIndexed { idx, s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMemberClick(s.memberId) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("report_member_row_${s.memberId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${s.memberName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${strings.totalGivenShort}: ${MessFormatters.formatTakaExact(s.totalDeposit, lang)}",
                                        style = MonoNumberSmall,
                                        color = messColors.pabeText
                                    )
                                    Text(
                                        text = "${strings.mealsCountShort}: ${MessFormatters.formatMealCount(s.totalMeals, lang)}  •  ${strings.colCost}: ${MessFormatters.formatTakaExact(s.mealCost, lang)}",
                                        style = MonoNumberSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                SettlementBadge(
                                    balance = s.balance,
                                    isReceivable = s.isReceivable,
                                    language = lang,
                                    compact = false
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

                        // Grand Total Verification Footer
                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.grandTotal,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${strings.cashInHand}: ${MessFormatters.formatSignedTaka(summary.cashInHand, lang)}",
                                    style = MonoNumberMedium,
                                    color = if (summary.cashInHand >= -0.004) messColors.pabeText else messColors.dibeText
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${strings.totalReceivableLabel}: +${MessFormatters.formatTakaExact(totalReceivable, lang)}",
                                    style = MonoNumberSmall,
                                    color = messColors.pabeText
                                )
                                Text(
                                    text = "${strings.totalPayableLabel}: -${MessFormatters.formatTakaExact(totalPayable, lang)}",
                                    style = MonoNumberSmall,
                                    color = messColors.dibeText
                                )
                            }
                        }
                    }
                }
            }

            // 1.5. Visual Comparison Chart: Total Deposits vs Meal Cost per Member
            item(key = "report_deposits_vs_cost_chart") {
                DepositsVsMealCostChartCard(
                    settlements = summary.settlements,
                    language = lang
                )
            }

            // 2. Action Hub Card (WhatsApp Copy, Share, Print/PDF, Export/Import JSON)
            item(key = "share_backup_hub") {
                MessCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.shareAndBackupTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("MessHisab Summary", formattedSummary))
                                onShowMessage(strings.copiedToClipboard)
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("copy_whatsapp_summary_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.copyWhatsAppSummary, fontWeight = FontWeight.SemiBold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, formattedSummary)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, strings.shareToApps))
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_summary_intent_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.shareToApps, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    PdfReportGenerator.printSettlementReport(context, summary, lang)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("print_pdf_button")
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.printOrSavePdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        OutlinedButton(
                            onClick = onSavePdfClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_pdf_file_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.savePdfFile)
                        }

                        HorizontalDivider(color = messColors.cardBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExportJsonClick,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_json_backup_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportJsonBackup, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onImportJsonClick,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_json_backup_button")
                            ) {
                                Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.importJsonBackup, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 3. Expandable WhatsApp Text Preview
            item(key = "whatsapp_preview_card") {
                MessCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPreview = !showPreview }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.previewSummaryTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = if (showPreview) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = showPreview) {
                            Column {
                                HorizontalDivider(color = messColors.cardBorder)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(messColors.subtleSurface)
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = formattedSummary,
                                        style = MonoNumberSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "report_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ReportStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
    alignEnd: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoNumberMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
