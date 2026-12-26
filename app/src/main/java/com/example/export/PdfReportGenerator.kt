package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.domain.AppLanguage
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import com.example.domain.MonthlySummary
import java.io.FileOutputStream
import java.io.OutputStream

object PdfReportGenerator {

    fun buildSettlementPdf(summary: MonthlySummary, language: AppLanguage): PdfDocument {
        val document = PdfDocument()
        // A4 dimensions in points (72 dpi): 595 x 842
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val emerald = Color.parseColor("#047857")
        val emeraldBg = Color.parseColor("#ECFDF5")
        val rose = Color.parseColor("#E11D48")
        val roseBg = Color.parseColor("#FFF1F2")
        val slate900 = Color.parseColor("#0F172A")
        val slate600 = Color.parseColor("#475569")
        val slate200 = Color.parseColor("#E2E8F0")
        val slate50 = Color.parseColor("#F8FAFC")

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1FAE5")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald }
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate50 }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate200
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            textSize = 9.5f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            textSize = 10f
        }
        val cellRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }

        val monthName = MessDateUtils.formatMonthLabelFull(summary.monthKey, language)
        var y = margin

        // Top Banner
        val headerRect = RectF(margin, y, pageWidth - margin, y + 72f)
        canvas.drawRoundRect(headerRect, 10f, 10f, headerBgPaint)
        canvas.drawText(
            if (language == AppLanguage.BANGLA) "মেস হিসাব — মাসিক চূড়ান্ত রিপোর্ট" else "MessHisab — Monthly Settlement Report",
            margin + 18f,
            y + 32f,
            titlePaint
        )
        canvas.drawText(
            monthName,
            margin + 18f,
            y + 52f,
            subtitlePaint
        )
        y += 88f

        // 4 KPI Boxes
        val gap = 10f
        val kpiWidth = (contentWidth - gap * 3) / 4f
        val kpiHeight = 56f
        val kpis = listOf(
            (if (language == AppLanguage.BANGLA) "মিল রেট" else "Meal Rate") to MessFormatters.formatTakaExact(summary.mealRate, language),
            (if (language == AppLanguage.BANGLA) "মোট বাজার" else "Total Bazar") to MessFormatters.formatTakaExact(summary.totalBazarCost, language),
            (if (language == AppLanguage.BANGLA) "মোট মিল" else "Total Meals") to MessFormatters.formatMealCount(summary.totalMeals, language),
            (if (language == AppLanguage.BANGLA) "হাতে ক্যাশ" else "Cash in Hand") to MessFormatters.formatTakaExact(summary.cashInHand, language)
        )
        kpis.forEachIndexed { idx, (label, value) ->
            val left = margin + idx * (kpiWidth + gap)
            val rect = RectF(left, y, left + kpiWidth, y + kpiHeight)
            canvas.drawRoundRect(rect, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
            canvas.drawText(label, left + 10f, y + 20f, labelPaint)
            valuePaint.color = if (idx == 3 && summary.cashInHand < 0) rose else if (idx == 0) emerald else slate900
            canvas.drawText(value, left + 10f, y + 42f, valuePaint)
        }
        valuePaint.color = slate900
        y += kpiHeight + 22f

        // Table Header
        val colName = margin + 8f
        val colDeposit = margin + contentWidth * 0.42f
        val colMeals = margin + contentWidth * 0.57f
        val colCost = margin + contentWidth * 0.74f
        val colBalance = pageWidth - margin - 8f

        val headerRowRect = RectF(margin, y, pageWidth - margin, y + 28f)
        canvas.drawRoundRect(headerRowRect, 6f, 6f, cardBgPaint)
        canvas.drawLine(margin, y + 28f, pageWidth - margin, y + 28f, borderPaint)

        val hRight = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(if (language == AppLanguage.BANGLA) "সদস্য" else "Member", colName, y + 18f, tableHeaderPaint)
        canvas.drawText(if (language == AppLanguage.BANGLA) "জমা (৳)" else "Deposit", colDeposit, y + 18f, hRight)
        canvas.drawText(if (language == AppLanguage.BANGLA) "মিল" else "Meals", colMeals, y + 18f, hRight)
        canvas.drawText(if (language == AppLanguage.BANGLA) "মিল খরচ" else "Meal Cost", colCost, y + 18f, hRight)
        canvas.drawText(if (language == AppLanguage.BANGLA) "পাবে / দিবে" else "Pabe / Dibe", colBalance, y + 18f, hRight)
        y += 32f

        // Member Rows
        val rowHeight = 30f
        summary.settlements.forEach { s ->
            if (y + rowHeight > pageHeight - 90f) return@forEach
            val rowRect = RectF(margin, y, pageWidth - margin, y + rowHeight)
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (s.isReceivable) emeraldBg else roseBg
            }
            val pillRect = RectF(colCost + 10f, y + 5f, pageWidth - margin - 4f, y + rowHeight - 5f)
            canvas.drawRoundRect(pillRect, 4f, 4f, tintPaint)

            canvas.drawText(s.memberName.take(24), colName, y + 19f, cellPaint)
            canvas.drawText(MessFormatters.formatTakaExact(s.totalDeposit, language), colDeposit, y + 19f, cellRightPaint)
            canvas.drawText(MessFormatters.formatMealCount(s.totalMeals, language), colMeals, y + 19f, cellRightPaint)
            canvas.drawText(MessFormatters.formatTakaExact(s.mealCost, language), colCost, y + 19f, cellRightPaint)

            val statusPaint = Paint(cellRightPaint).apply {
                color = if (s.isReceivable) emerald else rose
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val tag = if (s.isReceivable) {
                if (language == AppLanguage.BANGLA) "পাবে " else "Pabe "
            } else {
                if (language == AppLanguage.BANGLA) "দিবে " else "Dibe "
            }
            canvas.drawText(
                "$tag${MessFormatters.formatSignedTaka(s.balance, language)}",
                colBalance,
                y + 19f,
                statusPaint
            )

            canvas.drawLine(margin, rowRect.bottom, pageWidth - margin, rowRect.bottom, borderPaint)
            y += rowHeight
        }

        // Totals Row
        y += 6f
        val totalsRect = RectF(margin, y, pageWidth - margin, y + 32f)
        canvas.drawRoundRect(totalsRect, 6f, 6f, cardBgPaint)
        canvas.drawRoundRect(totalsRect, 6f, 6f, borderPaint)
        canvas.drawText(if (language == AppLanguage.BANGLA) "সর্বমোট" else "Total", colName, y + 20f, tableHeaderPaint)
        canvas.drawText(MessFormatters.formatTakaExact(summary.totalDeposits, language), colDeposit, y + 20f, hRight)
        canvas.drawText(MessFormatters.formatMealCount(summary.totalMeals, language), colMeals, y + 20f, hRight)
        canvas.drawText(MessFormatters.formatTakaExact(summary.totalBazarCost, language), colCost, y + 20f, hRight)
        canvas.drawText(MessFormatters.formatSignedTaka(summary.cashInHand, language), colBalance, y + 20f, hRight)

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            textSize = 8.5f
        }
        canvas.drawText(
            "MessHisab — Bachelor Mess & Meal Management System • Generated on ${MessDateUtils.todayDateKey()}",
            margin,
            pageHeight - 24f,
            footerPaint
        )

        document.finishPage(page)
        return document
    }

    fun writePdfToStream(summary: MonthlySummary, language: AppLanguage, outputStream: OutputStream) {
        val pdf = buildSettlementPdf(summary, language)
        try {
            pdf.writeTo(outputStream)
        } finally {
            pdf.close()
        }
    }

    fun printSettlementReport(context: Context, summary: MonthlySummary, language: AppLanguage) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "MessHisab_${summary.monthKey}_Settlement"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        writePdfToStream(summary, language, out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
