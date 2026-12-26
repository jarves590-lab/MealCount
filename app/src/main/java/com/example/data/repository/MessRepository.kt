package com.example.data.repository

import com.example.data.local.BazarEntryEntity
import com.example.data.local.DepositEntity
import com.example.data.local.MealEntryEntity
import com.example.data.local.MemberEntity
import com.example.data.local.MessDao
import com.example.data.local.MessPreferences
import com.example.domain.AppLanguage
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class MessRepository(
    private val dao: MessDao,
    private val preferences: MessPreferences
) {
    val membersFlow: Flow<List<MemberEntity>> = dao.observeMembers()
    val languageFlow: Flow<AppLanguage> = preferences.languageFlow
    val selectedMonthFlow: Flow<String> = preferences.selectedMonthFlow
    val isSampleBannerVisibleFlow: Flow<Boolean> = preferences.isSampleBannerVisibleFlow

    fun observeMealsForMonth(monthKey: String): Flow<List<MealEntryEntity>> =
        dao.observeMealsForMonth(monthKey)

    fun observeBazarForMonth(monthKey: String): Flow<List<BazarEntryEntity>> =
        dao.observeBazarForMonth(monthKey)

    fun observeDepositsForMonth(monthKey: String): Flow<List<DepositEntity>> =
        dao.observeDepositsForMonth(monthKey)

    suspend fun setLanguage(language: AppLanguage) = preferences.setLanguage(language)

    suspend fun setSelectedMonth(monthKey: String) = preferences.setSelectedMonth(monthKey)

    suspend fun dismissSampleBanner() = preferences.setSampleBannerVisible(false)

    companion object {
        val DEFAULT_SEVEN_NAMES = listOf(
            "Dipu",
            "Bayzid",
            "Sajid",
            "Ononno",
            "Ayan",
            "Efte",
            "Sami"
        )
        private val LEGACY_SAMPLE_NAMES = setOf(
            "Tanvir Ahmed", "Rakib Hasan", "Sajidul Islam",
            "Mehedi Karim", "Nafis Rahman", "Fahim Chowdhury", "Ariful Haque",
            "Member 1", "Member 2", "Member 3", "Member 4", "Member 5", "Member 6", "Member 7"
        )
    }

    // --- Initial Neutral 7-Member Seeder ---
    suspend fun ensureInitialDataSeeded() {
        if (!preferences.hasSeededInitialData()) {
            if (dao.getMemberCount() == 0) {
                val neutralMembers = DEFAULT_SEVEN_NAMES.mapIndexed { idx, name ->
                    MemberEntity(name = name, phone = "", displayOrder = idx)
                }
                dao.insertMembers(neutralMembers)
                preferences.markInitialDataSeeded(isSampleActive = false)
                return
            } else {
                preferences.markInitialDataSeeded(isSampleActive = false)
            }
        }
        // Seamless one-time rename if device still has previous template sample names
        if (!preferences.hasAppliedCustom7Names()) {
            val currentMembers = dao.getAllMembersOnce()
            if (currentMembers.size == 7 && currentMembers.all { it.name in LEGACY_SAMPLE_NAMES }) {
                currentMembers.forEachIndexed { index, member ->
                    val newName = DEFAULT_SEVEN_NAMES[index]
                    dao.updateMember(member.copy(name = newName))
                    dao.updateShopperNameForMember(member.id, newName)
                }
            }
            preferences.markCustom7NamesApplied()
        }
    }

    private suspend fun seedRealisticSampleData() {
        val monthKey = MessDateUtils.currentMonthKey()
        val (year, month) = MessDateUtils.parseMonthKey(monthKey)
        val today = MessDateUtils.todayDateKey()
        val (_, _, todayDay) = MessDateUtils.parseDateKey(today)
        val maxDay = todayDay.coerceAtMost(MessDateUtils.daysInMonth(monthKey))

        val samplePhones = listOf(
            "01711-234501",
            "01819-445502",
            "01912-667703",
            "01615-889904",
            "01755-112205",
            "01822-334406",
            "01988-556607"
        )
        val sampleMembers = DEFAULT_SEVEN_NAMES.mapIndexed { idx, name ->
            MemberEntity(name = name, phone = samplePhones[idx], displayOrder = idx)
        }
        val memberIds = dao.insertMembers(sampleMembers)

        // Realistic installment deposits
        val initialDeposits = listOf(
            DepositEntity(monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 1), memberId = memberIds[0], amount = 3500.0, note = "1st Installment (Cash)"),
            DepositEntity(monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 1), memberId = memberIds[1], amount = 3000.0, note = "1st Installment (bKash)"),
            DepositEntity(monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 2), memberId = memberIds[2], amount = 3200.0, note = "1st Installment (Cash)"),
            DepositEntity(monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 2), memberId = memberIds[3], amount = 2500.0, note = "1st Installment (Nagad)"),
            DepositEntity(monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 3), memberId = memberIds[4], amount = 4000.0, note = "Full Month Advance"),
            DepositEntity(monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 3), memberId = memberIds[5], amount = 2800.0, note = "1st Installment (bKash)"),
            DepositEntity(monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 4), memberId = memberIds[6], amount = 3500.0, note = "1st Installment (Cash)")
        )
        dao.insertDeposits(initialDeposits)

        // Realistic bazar entries across the month up to today
        fun clampDay(d: Int) = MessDateUtils.formatDateKey(year, month, d.coerceAtMost(maxDay).coerceAtLeast(1))
        val bazarSpecs = listOf(
            Triple(1, 0, Triple(4250.0, "Miniket Rice 25kg, Soybean Oil 5L, Mosur Dal 3kg, Onion 5kg", false)),
            Triple(4, 1, Triple(2380.0, "Broiler Chicken 4kg, Potato 5kg, Eggs 30pcs, Ginger, Garlic", false)),
            Triple(8, 2, Triple(2640.0, "Rui Fish 3kg, Pangash 2kg, Green Chili, Spinach, Eggplant", false)),
            Triple(12, 3, Triple(3150.0, "Beef 2.5kg, Garam Masala, Turmeric, Tomatoes, Cucumber", true)),
            Triple(16, 4, Triple(2190.0, "Chicken 3.5kg, Eggs 30pcs, Cauliflower, Cabbage, Coriander", false)),
            Triple(20, 5, Triple(2820.0, "Miniket Rice 15kg, Oil 2L, Salt, Lentils, Hilsha & Telapia", false)),
            Triple(24, 6, Triple(1890.0, "Chicken 3kg, Vegetables, Potato 4kg, Onion 3kg, Oil 1L", true))
        )
        for ((day, memberIdx, detail) in bazarSpecs) {
            if (day <= maxDay || day == 1) {
                val (amount, notes, fromPocket) = detail
                dao.saveBazarWithOptionalAutoDeposit(
                    existingId = null,
                    monthKey = monthKey,
                    date = clampDay(day),
                    shopperId = memberIds[memberIdx],
                    shopperName = sampleMembers[memberIdx].name,
                    amount = amount,
                    notes = notes,
                    paidFromPersonalPocket = fromPocket
                )
            }
        }

        // Realistic daily meals (Lunch & Dinner) up to today
        val mealsToInsert = mutableListOf<MealEntryEntity>()
        for (d in 1..maxDay) {
            val dateStr = MessDateUtils.formatDateKey(year, month, d)
            for (idx in memberIds.indices) {
                val seed = (d * 13 + idx * 7) % 19
                val lunch = when {
                    seed == 0 -> 0.0
                    seed == 1 -> 0.5
                    seed == 17 && idx == 0 -> 2.0 // occasional guest meal
                    else -> 1.0
                }
                val dinner = when {
                    seed == 2 -> 0.0
                    seed == 3 -> 0.5
                    seed == 18 && idx == 2 -> 2.0
                    else -> 1.0
                }
                if (lunch > 0.0 || dinner > 0.0) {
                    mealsToInsert.add(
                        MealEntryEntity(
                            monthKey = monthKey,
                            date = dateStr,
                            memberId = memberIds[idx],
                            lunch = lunch,
                            dinner = dinner
                        )
                    )
                }
            }
        }
        dao.insertMeals(mealsToInsert)
    }

    // --- Reset / Start Fresh ---
    suspend fun clearSampleDataKeepMembers() {
        dao.clearTransactionsOnly()
        preferences.setSampleBannerVisible(false)
    }

    suspend fun startCompletelyFreshWithDefaultMembers() {
        val defaults = DEFAULT_SEVEN_NAMES.mapIndexed { idx, name ->
            MemberEntity(name = name, phone = "", displayOrder = idx)
        }
        dao.replaceAllData(
            members = defaults,
            meals = emptyList(),
            deposits = emptyList(),
            bazars = emptyList()
        )
        preferences.setSampleBannerVisible(false)
    }

    // --- Member Operations ---
    suspend fun addMember(name: String, phone: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existing = dao.getAllMembersOnce()
        val nextOrder = (existing.maxOfOrNull { it.displayOrder } ?: -1) + 1
        dao.insertMember(MemberEntity(name = trimmed, phone = phone.trim(), displayOrder = nextOrder))
    }

    suspend fun updateMember(member: MemberEntity) {
        val trimmed = member.name.trim()
        if (trimmed.isEmpty()) return
        dao.updateMember(member.copy(name = trimmed, phone = member.phone.trim()))
        dao.updateShopperNameForMember(member.id, trimmed)
    }

    suspend fun deleteMember(memberId: Long) {
        dao.deleteMemberById(memberId)
    }

    // --- Meal Operations ---
    suspend fun setMemberDailyMeal(date: String, memberId: Long, lunch: Double, dinner: Double) {
        val monthKey = MessDateUtils.monthKeyFromDate(date)
        dao.upsertMeal(
            monthKey = monthKey,
            date = date,
            memberId = memberId,
            lunch = MessFormatters.sanitizeMealValue(lunch),
            dinner = MessFormatters.sanitizeMealValue(dinner)
        )
    }

    suspend fun markAllFullDay(date: String, memberIds: List<Long>, value: Double = 1.0) {
        val monthKey = MessDateUtils.monthKeyFromDate(date)
        dao.markAllFullDay(monthKey, date, memberIds, MessFormatters.sanitizeMealValue(value))
    }

    // --- Bazar Operations ---
    suspend fun saveBazar(
        existingId: Long?,
        date: String,
        shopperId: Long?,
        shopperName: String,
        amount: Double,
        notes: String,
        paidFromPersonalPocket: Boolean
    ) {
        if (!amount.isFinite() || amount <= 0.0) return
        val monthKey = MessDateUtils.monthKeyFromDate(date)
        dao.saveBazarWithOptionalAutoDeposit(
            existingId = existingId,
            monthKey = monthKey,
            date = date,
            shopperId = shopperId,
            shopperName = shopperName.trim().ifEmpty { "Unknown" },
            amount = MessFormatters.round2(amount),
            notes = notes.trim(),
            paidFromPersonalPocket = paidFromPersonalPocket
        )
    }

    suspend fun deleteBazar(bazarId: Long) {
        dao.deleteBazarAndLinkedDeposit(bazarId)
    }

    // --- Deposit Operations ---
    suspend fun saveDeposit(
        existingId: Long?,
        date: String,
        memberId: Long,
        amount: Double,
        note: String
    ) {
        if (!amount.isFinite() || amount <= 0.0) return
        val monthKey = MessDateUtils.monthKeyFromDate(date)
        val existing = existingId?.let { dao.getDepositById(it) }
        val entity = DepositEntity(
            id = existing?.id ?: 0L,
            monthKey = monthKey,
            date = date,
            memberId = memberId,
            amount = MessFormatters.round2(amount),
            note = note.trim(),
            isAutoFromBazar = existing?.isAutoFromBazar ?: false
        )
        if (existing != null) {
            dao.updateDeposit(entity)
        } else {
            dao.insertDeposit(entity)
        }
    }

    suspend fun deleteDeposit(depositId: Long) {
        dao.deleteDepositSafely(depositId)
    }

    // --- JSON Backup Export / Import ---
    suspend fun exportBackupJson(): String {
        val members = dao.getAllMembersOnce()
        val meals = dao.getAllMealsOnce()
        val bazars = dao.getAllBazarOnce()
        val deposits = dao.getAllDepositsOnce()

        val root = JSONObject().apply {
            put("app", "MessHisab")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())

            put("members", JSONArray().apply {
                members.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("name", m.name)
                        put("phone", m.phone)
                        put("displayOrder", m.displayOrder)
                    })
                }
            })

            put("meals", JSONArray().apply {
                meals.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("monthKey", e.monthKey)
                        put("date", e.date)
                        put("memberId", e.memberId)
                        put("lunch", e.lunch)
                        put("dinner", e.dinner)
                    })
                }
            })

            put("deposits", JSONArray().apply {
                deposits.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("monthKey", d.monthKey)
                        put("date", d.date)
                        put("memberId", d.memberId)
                        put("amount", d.amount)
                        put("note", d.note)
                        put("isAutoFromBazar", d.isAutoFromBazar)
                    })
                }
            })

            put("bazars", JSONArray().apply {
                bazars.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("monthKey", b.monthKey)
                        put("date", b.date)
                        put("shopperId", b.shopperId ?: JSONObject.NULL)
                        put("shopperName", b.shopperName)
                        put("amount", b.amount)
                        put("notes", b.notes)
                        put("paidFromPersonalPocket", b.paidFromPersonalPocket)
                        put("linkedDepositId", b.linkedDepositId ?: JSONObject.NULL)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonString: String): Result<Int> {
        return runCatching {
            val root = JSONObject(jsonString)
            if (root.optString("app") != "MessHisab") {
                throw IllegalArgumentException("Not a valid MessHisab backup file.")
            }

            val membersArr = root.getJSONArray("members")
            val members = (0 until membersArr.length()).map { i ->
                val obj = membersArr.getJSONObject(i)
                MemberEntity(
                    id = obj.getLong("id"),
                    name = obj.getString("name").trim().ifEmpty { "Member ${i + 1}" },
                    phone = obj.optString("phone", ""),
                    displayOrder = obj.optInt("displayOrder", i)
                )
            }
            val validMemberIds = members.map { it.id }.toSet()

            val depositsArr = root.optJSONArray("deposits") ?: JSONArray()
            val deposits = (0 until depositsArr.length()).mapNotNull { i ->
                val obj = depositsArr.getJSONObject(i)
                val memberId = obj.getLong("memberId")
                val amount = obj.optDouble("amount", 0.0)
                if (memberId !in validMemberIds || !amount.isFinite() || amount <= 0.0) return@mapNotNull null
                val date = obj.getString("date")
                DepositEntity(
                    id = obj.getLong("id"),
                    monthKey = obj.optString("monthKey").ifBlank { MessDateUtils.monthKeyFromDate(date) },
                    date = date,
                    memberId = memberId,
                    amount = MessFormatters.round2(amount),
                    note = obj.optString("note", ""),
                    isAutoFromBazar = obj.optBoolean("isAutoFromBazar", false)
                )
            }

            val bazarsArr = root.optJSONArray("bazars") ?: JSONArray()
            val bazars = (0 until bazarsArr.length()).mapNotNull { i ->
                val obj = bazarsArr.getJSONObject(i)
                val amount = obj.optDouble("amount", 0.0)
                if (!amount.isFinite() || amount <= 0.0) return@mapNotNull null
                val date = obj.getString("date")
                val rawShopperId = if (obj.isNull("shopperId")) null else obj.optLong("shopperId")
                val validShopperId = rawShopperId?.takeIf { it in validMemberIds }
                val linkedDepId = if (obj.isNull("linkedDepositId")) null else obj.optLong("linkedDepositId")
                BazarEntryEntity(
                    id = obj.getLong("id"),
                    monthKey = obj.optString("monthKey").ifBlank { MessDateUtils.monthKeyFromDate(date) },
                    date = date,
                    shopperId = validShopperId,
                    shopperName = obj.optString("shopperName", "Unknown"),
                    amount = MessFormatters.round2(amount),
                    notes = obj.optString("notes", ""),
                    paidFromPersonalPocket = obj.optBoolean("paidFromPersonalPocket", false),
                    linkedDepositId = linkedDepId
                )
            }

            val mealsArr = root.optJSONArray("meals") ?: JSONArray()
            val meals = (0 until mealsArr.length()).mapNotNull { i ->
                val obj = mealsArr.getJSONObject(i)
                val memberId = obj.getLong("memberId")
                if (memberId !in validMemberIds) return@mapNotNull null
                val date = obj.getString("date")
                val lunch = MessFormatters.sanitizeMealValue(obj.optDouble("lunch", 0.0))
                val dinner = MessFormatters.sanitizeMealValue(obj.optDouble("dinner", 0.0))
                if (lunch <= 0.0 && dinner <= 0.0) return@mapNotNull null
                MealEntryEntity(
                    id = obj.getLong("id"),
                    monthKey = obj.optString("monthKey").ifBlank { MessDateUtils.monthKeyFromDate(date) },
                    date = date,
                    memberId = memberId,
                    lunch = lunch,
                    dinner = dinner
                )
            }

            dao.replaceAllData(members, meals, deposits, bazars)
            preferences.setSampleBannerVisible(false)
            members.size + meals.size + deposits.size + bazars.size
        }
    }
}
