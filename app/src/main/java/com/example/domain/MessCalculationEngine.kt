package com.example.domain

import com.example.data.local.BazarEntryEntity
import com.example.data.local.DepositEntity
import com.example.data.local.MealEntryEntity
import com.example.data.local.MemberEntity

object MessCalculationEngine {

    fun calculateMonthlySummary(
        monthKey: String,
        members: List<MemberEntity>,
        meals: List<MealEntryEntity>,
        bazars: List<BazarEntryEntity>,
        deposits: List<DepositEntity>
    ): MonthlySummary {
        val monthMeals = meals.filter { it.monthKey == monthKey }
        val monthBazars = bazars.filter { it.monthKey == monthKey }
        val monthDeposits = deposits.filter { it.monthKey == monthKey }

        val totalBazarCost = MessFormatters.round2(
            monthBazars.sumOf { if (it.amount.isFinite() && it.amount > 0.0) it.amount else 0.0 }
        )
        val totalDeposits = MessFormatters.round2(
            monthDeposits.sumOf { if (it.amount.isFinite() && it.amount > 0.0) it.amount else 0.0 }
        )
        val cashInHand = MessFormatters.round2(totalDeposits - totalBazarCost)

        val totalMeals = MessFormatters.round2(
            monthMeals.sumOf { entry ->
                val l = if (entry.lunch.isFinite() && entry.lunch >= 0.0) entry.lunch else 0.0
                val d = if (entry.dinner.isFinite() && entry.dinner >= 0.0) entry.dinner else 0.0
                l + d
            }
        )

        val rawMealRate = if (totalMeals > 0.0) totalBazarCost / totalMeals else 0.0
        val roundedMealRate = MessFormatters.round2(rawMealRate)

        val mealsByMember = monthMeals.groupBy { it.memberId }
        val depositsByMember = monthDeposits.groupBy { it.memberId }

        val settlements = members.map { member ->
            val mMeals = mealsByMember[member.id].orEmpty()
            val lunchSum = MessFormatters.round2(mMeals.sumOf { it.lunch.coerceAtLeast(0.0) })
            val dinnerSum = MessFormatters.round2(mMeals.sumOf { it.dinner.coerceAtLeast(0.0) })
            val memberTotalMeals = MessFormatters.round2(lunchSum + dinnerSum)
            val memberMealCost = MessFormatters.round2(memberTotalMeals * rawMealRate)
            val memberTotalDeposit = MessFormatters.round2(
                depositsByMember[member.id].orEmpty().sumOf { it.amount.coerceAtLeast(0.0) }
            )
            val balance = MessFormatters.round2(memberTotalDeposit - memberMealCost)
            val isReceivable = balance >= -0.004

            MemberSettlement(
                memberId = member.id,
                memberName = member.name,
                phone = member.phone,
                totalDeposit = memberTotalDeposit,
                totalMeals = memberTotalMeals,
                lunchMeals = lunchSum,
                dinnerMeals = dinnerSum,
                mealCost = memberMealCost,
                balance = if (balance in -0.004..0.004) 0.0 else balance,
                isReceivable = isReceivable
            )
        }

        val dailyBazarPoints = monthBazars
            .groupBy { it.date }
            .entries
            .sortedBy { it.key }
            .map { (date, entries) ->
                val (_, _, day) = MessDateUtils.parseDateKey(date)
                DailyBazarPoint(
                    date = date,
                    dayOfMonth = day,
                    amount = MessFormatters.round2(entries.sumOf { it.amount.coerceAtLeast(0.0) })
                )
            }

        val mealShares = settlements.map { s ->
            val pct = if (totalMeals > 0.0) ((s.totalMeals / totalMeals) * 100.0).toFloat() else 0f
            MemberMealShare(
                memberId = s.memberId,
                memberName = s.memberName,
                totalMeals = s.totalMeals,
                percentage = pct
            )
        }

        return MonthlySummary(
            monthKey = monthKey,
            totalBazarCost = totalBazarCost,
            totalDeposits = totalDeposits,
            cashInHand = cashInHand,
            totalMeals = totalMeals,
            mealRate = roundedMealRate,
            rawMealRate = rawMealRate,
            settlements = settlements,
            dailyBazarPoints = dailyBazarPoints,
            mealShares = mealShares
        )
    }

    fun generateWhatsAppSummary(summary: MonthlySummary, language: AppLanguage): String {
        val monthTitle = MessDateUtils.formatMonthLabelFull(summary.monthKey, language)
        val sb = StringBuilder()

        if (language == AppLanguage.BANGLA) {
            sb.appendLine("*মেস হিসাব — $monthTitle*")
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.appendLine("মোট বাজার খরচ: ${MessFormatters.formatTakaExact(summary.totalBazarCost, language)}")
            sb.appendLine("মোট জমা (Joma): ${MessFormatters.formatTakaExact(summary.totalDeposits, language)}")
            sb.appendLine("হাতে ক্যাশ: ${MessFormatters.formatTakaExact(summary.cashInHand, language)}")
            sb.appendLine("মোট মিল: ${MessFormatters.formatMealCount(summary.totalMeals, language)}")
            sb.appendLine("*মিল রেট: ${MessFormatters.formatTakaExact(summary.mealRate, language)} / মিল*")
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.appendLine("*সদস্যভিত্তিক হিসাব:*")
            summary.settlements.forEachIndexed { index, s ->
                val statusLabel = if (s.isReceivable) "পাবে (Pabe)" else "দিবে (Dibe)"
                val icon = if (s.isReceivable) "✅" else "🔴"
                val num = MessDateUtils.toBanglaDigits((index + 1).toString())
                sb.appendLine(
                    "$num. *${s.memberName}*"
                )
                sb.appendLine(
                    "   জমা: ${MessFormatters.formatTaka(s.totalDeposit, false, language)} | মিল: ${MessFormatters.formatMealCount(s.totalMeals, language)} | খরচ: ${MessFormatters.formatTakaExact(s.mealCost, language)}"
                )
                sb.appendLine(
                    "   $icon $statusLabel: *${MessFormatters.formatSignedTaka(s.balance, language)}*"
                )
            }
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.append("_MessHisab অ্যাপ থেকে তৈরি_")
        } else {
            sb.appendLine("*MessHisab — $monthTitle Settlement*")
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.appendLine("Total Bazar: ${MessFormatters.formatTakaExact(summary.totalBazarCost)}")
            sb.appendLine("Total Deposits (Joma): ${MessFormatters.formatTakaExact(summary.totalDeposits)}")
            sb.appendLine("Cash in Hand: ${MessFormatters.formatTakaExact(summary.cashInHand)}")
            sb.appendLine("Total Meals: ${MessFormatters.formatMealCount(summary.totalMeals)}")
            sb.appendLine("*Meal Rate: ${MessFormatters.formatTakaExact(summary.mealRate)} / meal*")
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.appendLine("*Member Settlement:*")
            summary.settlements.forEachIndexed { index, s ->
                val statusLabel = if (s.isReceivable) "Pabe" else "Dibe"
                val icon = if (s.isReceivable) "✅" else "🔴"
                sb.appendLine("${index + 1}. *${s.memberName}*")
                sb.appendLine(
                    "   Joma: ${MessFormatters.formatTaka(s.totalDeposit)} | Meals: ${MessFormatters.formatMealCount(s.totalMeals)} | Cost: ${MessFormatters.formatTakaExact(s.mealCost)}"
                )
                sb.appendLine(
                    "   $icon $statusLabel: *${MessFormatters.formatSignedTaka(s.balance)}*"
                )
            }
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.append("_Generated via MessHisab_")
        }

        return sb.toString()
    }

    fun generateIndividualMemberSummary(
        settlement: MemberSettlement,
        summary: MonthlySummary,
        memberDeposits: List<DepositEntity>,
        memberBazars: List<BazarEntryEntity>,
        language: AppLanguage
    ): String {
        val monthTitle = MessDateUtils.formatMonthLabelFull(summary.monthKey, language)
        val sb = StringBuilder()

        if (language == AppLanguage.BANGLA) {
            sb.appendLine("*${settlement.memberName} — ব্যক্তিগত মেস হিসাব*")
            sb.appendLine("মাস: $monthTitle")
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.appendLine("মিল রেট: ${MessFormatters.formatTakaExact(summary.mealRate, language)} / মিল")
            sb.appendLine("মোট মিল: ${MessFormatters.formatMealCount(settlement.totalMeals, language)} (দুপুর ${MessFormatters.formatMealCount(settlement.lunchMeals, language)} + রাত ${MessFormatters.formatMealCount(settlement.dinnerMeals, language)})")
            sb.appendLine("মিল খরচ: ${MessFormatters.formatTakaExact(settlement.mealCost, language)}")
            sb.appendLine("মোট জমা (Joma): ${MessFormatters.formatTakaExact(settlement.totalDeposit, language)}")
            val status = if (settlement.isReceivable) "✅ পাবে (Pabe)" else "🔴 দিবে (Dibe)"
            sb.appendLine("*চূড়ান্ত হিসাব — $status: ${MessFormatters.formatSignedTaka(settlement.balance, language)}*")
            if (memberDeposits.isNotEmpty()) {
                sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
                sb.appendLine("*জমার বিবরণ:*")
                memberDeposits.forEach { d ->
                    val note = if (d.note.isNotBlank()) " (${d.note})" else ""
                    sb.appendLine("• ${MessDateUtils.formatDayShort(d.date, language)}: ${MessFormatters.formatTakaExact(d.amount, language)}$note")
                }
            }
            if (memberBazars.isNotEmpty()) {
                val bazarSum = MessFormatters.round2(memberBazars.sumOf { it.amount })
                sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
                sb.appendLine("*বাজার করেছেন (${memberBazars.size} বার — মোট ${MessFormatters.formatTakaExact(bazarSum, language)}):*")
                memberBazars.forEach { b ->
                    val tag = if (b.paidFromPersonalPocket) "নিজ পকেট" else "মেস ফান্ড"
                    sb.appendLine("• ${MessDateUtils.formatDayShort(b.date, language)}: ${MessFormatters.formatTakaExact(b.amount, language)} [$tag]")
                }
            }
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.append("_MessHisab অ্যাপ থেকে তৈরি_")
        } else {
            sb.appendLine("*${settlement.memberName} — Individual Mess Hisab*")
            sb.appendLine("Month: $monthTitle")
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.appendLine("Meal Rate: ${MessFormatters.formatTakaExact(summary.mealRate)} / meal")
            sb.appendLine("Total Meals: ${MessFormatters.formatMealCount(settlement.totalMeals)} (Lunch ${MessFormatters.formatMealCount(settlement.lunchMeals)} + Dinner ${MessFormatters.formatMealCount(settlement.dinnerMeals)})")
            sb.appendLine("Meal Cost: ${MessFormatters.formatTakaExact(settlement.mealCost)}")
            sb.appendLine("Total Deposit (Joma): ${MessFormatters.formatTakaExact(settlement.totalDeposit)}")
            val status = if (settlement.isReceivable) "✅ Pabe (Receivable)" else "🔴 Dibe (Payable)"
            sb.appendLine("*Final Balance — $status: ${MessFormatters.formatSignedTaka(settlement.balance)}*")
            if (memberDeposits.isNotEmpty()) {
                sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
                sb.appendLine("*Deposit History:*")
                memberDeposits.forEach { d ->
                    val note = if (d.note.isNotBlank()) " (${d.note})" else ""
                    sb.appendLine("• ${MessDateUtils.formatDayShort(d.date, AppLanguage.ENGLISH)}: ${MessFormatters.formatTakaExact(d.amount)}$note")
                }
            }
            if (memberBazars.isNotEmpty()) {
                val bazarSum = MessFormatters.round2(memberBazars.sumOf { it.amount })
                sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
                sb.appendLine("*Bazar Shopped (${memberBazars.size} trips — Total ${MessFormatters.formatTakaExact(bazarSum)}):*")
                memberBazars.forEach { b ->
                    val tag = if (b.paidFromPersonalPocket) "Personal Pocket" else "Mess Fund"
                    sb.appendLine("• ${MessDateUtils.formatDayShort(b.date, AppLanguage.ENGLISH)}: ${MessFormatters.formatTakaExact(b.amount)} [$tag]")
                }
            }
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
            sb.append("_Generated via MessHisab_")
        }
        return sb.toString()
    }
}
