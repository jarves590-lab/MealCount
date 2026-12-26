package com.example.data.remote

import com.example.data.local.BazarEntryEntity
import com.example.data.local.DepositEntity
import com.example.data.local.MealEntryEntity
import com.example.data.local.MemberEntity
import com.example.data.local.MessPreferences
import com.example.domain.AppLanguage
import com.example.domain.MessDateUtils
import com.example.domain.MessFormatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Collections

data class MessHouseInfo(
    val id: String,
    val name: String,
    val joinCode: String,
    val ownerId: String,
    val memberUids: List<String>,
    val isSampleActive: Boolean
)

data class HouseRosterData(
    val members: List<MemberEntity>,
    val monthKeys: List<String>
)

data class MonthLedgerData(
    val monthKey: String,
    val meals: List<MealEntryEntity>,
    val bazars: List<BazarEntryEntity>,
    val deposits: List<DepositEntity>,
    val existsInCloud: Boolean
)

class FirestoreMessRepository(
    private val db: FirebaseFirestore,
    private val preferences: MessPreferences
) {
    val languageFlow: Flow<AppLanguage> = preferences.languageFlow
    val selectedMonthFlow: Flow<String> = preferences.selectedMonthFlow

    private val knownExistingMonths = Collections.synchronizedSet(mutableSetOf<String>())
    private val knownRegisteredMonthKeys = Collections.synchronizedSet(mutableSetOf<String>())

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
        private const val JOIN_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val secureRandom = SecureRandom()
    }

    suspend fun setLanguage(language: AppLanguage) = preferences.setLanguage(language)

    suspend fun setSelectedMonth(monthKey: String) = preferences.setSelectedMonth(monthKey)

    suspend fun hasAppliedNeutralResetV1(): Boolean = preferences.hasAppliedNeutralResetV1()

    suspend fun markNeutralResetV1Applied() = preferences.markNeutralResetV1Applied()

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in to sync mess data.")

    // --- User Profile & House Discovery ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName ?: user.email?.substringBefore("@") ?: "Roommate")
                    .trim()
                    .ifEmpty { "Roommate" }
                    .take(80)
                val safeEmail = user.email?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeActiveHouseId(uid: String): Flow<String?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap -> snap.getString("activeHouseId")?.takeIf { it.isNotBlank() } }

    fun observeUserHouses(uid: String): Flow<List<MessHouseInfo>> =
        db.collection("houses")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc -> parseHouse(doc) }
                    .sortedBy { it.name.lowercase() }
            }

    suspend fun setActiveHouse(houseId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (snap.exists()) {
                userRef.update(
                    mapOf(
                        "activeHouseId" to houseId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val currentUser = Firebase.auth.currentUser
                val safeName = (currentUser?.displayName ?: "Roommate").trim().ifEmpty { "Roommate" }.take(80)
                val safeEmail = currentUser?.email?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "activeHouseId" to houseId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Create / Join / Manage Mess Houses ---

    private fun generateJoinCode(length: Int = 6): String =
        buildString(length) {
            repeat(length) {
                append(JOIN_CODE_ALPHABET[secureRandom.nextInt(JOIN_CODE_ALPHABET.length)])
            }
        }

    suspend fun createHouseWithSeed(
        houseName: String,
        seedSampleData: Boolean
    ): Result<MessHouseInfo> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = houseName.trim().ifEmpty { "Dipu – Sami Mess" }.take(60)
        val joinCode = generateJoinCode(6)
        val houseId = "house_${System.currentTimeMillis()}_${joinCode.lowercase()}"
        val housePath = "houses/$houseId"

        return try {
            // 1. Create the parent house document first so subcollection security rules see it via exists()/get()
            val housePayload = mapOf(
                "name" to cleanName,
                "joinCode" to joinCode,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "isSampleActive" to seedSampleData,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("houses").document(houseId).set(housePayload).await()

            // 2. Seed invite lookup, 7-member roster, and optional sample month data in a batch
            val currentMonthKey = MessDateUtils.currentMonthKey()
            val seedBundle = buildDefaultHouseSeed(currentMonthKey, seedSampleData)
            val batch = db.batch()

            val inviteRef = db.collection("house_invites").document(joinCode)
            batch.set(
                inviteRef,
                mapOf(
                    "houseId" to houseId,
                    "houseName" to cleanName,
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val rosterRef = db.collection("houses").document(houseId)
                .collection("roster").document("current")
            val trackedMonths = if (seedSampleData) listOf(currentMonthKey) else emptyList()
            batch.set(
                rosterRef,
                mapOf(
                    "members" to seedBundle.members.map { memberToMap(it) },
                    "monthKeys" to trackedMonths,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (seedSampleData) {
                val monthRef = db.collection("houses").document(houseId)
                    .collection("months").document(currentMonthKey)
                batch.set(
                    monthRef,
                    mapOf(
                        "monthKey" to currentMonthKey,
                        "meals" to seedBundle.meals.associate { mealMapKey(it.date, it.memberId) to mealToMap(it) },
                        "bazars" to seedBundle.bazars.associate { bazarMapKey(it.id) to bazarToMap(it) },
                        "deposits" to seedBundle.deposits.associate { depositMapKey(it.id) to depositToMap(it) },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                knownExistingMonths.add("$houseId/$currentMonthKey")
                knownRegisteredMonthKeys.add("$houseId/$currentMonthKey")
            }

            batch.commit().await()

            // 3. Persist activeHouseId on user profile
            setActiveHouse(houseId)

            Result.success(
                MessHouseInfo(
                    id = houseId,
                    name = cleanName,
                    joinCode = joinCode,
                    ownerId = uid,
                    memberUids = listOf(uid),
                    isSampleActive = seedSampleData
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, housePath)
            Result.failure(e)
        }
    }

    suspend fun joinHouseByCode(
        rawCode: String,
        alreadyJoinedHouseIds: Set<String>
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val code = rawCode.trim().uppercase().replace(" ", "").replace("-", "")
        if (!Regex("^[A-Z0-9]{4,12}$").matches(code)) {
            return Result.failure(IllegalArgumentException("INVALID_CODE"))
        }

        val invitePath = "house_invites/$code"
        return try {
            val inviteSnap = db.collection("house_invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("CODE_NOT_FOUND"))
            }
            val houseId = inviteSnap.getString("houseId")
                ?: return Result.failure(IllegalArgumentException("CODE_NOT_FOUND"))
            val houseName = inviteSnap.getString("houseName") ?: "MessHisab House"

            if (houseId !in alreadyJoinedHouseIds) {
                val houseRef = db.collection("houses").document(houseId)
                try {
                    houseRef.update(
                        mapOf(
                            "memberUids" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (e: FirebaseFirestoreException) {
                    // Check if user is actually already a member (e.g. local list slightly stale)
                    val verifySnap = runCatching { houseRef.get().await() }.getOrNull()
                    val members = (verifySnap?.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    if (uid !in members) {
                        throw e
                    }
                }
            }

            setActiveHouse(houseId)
            Result.success(houseName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, invitePath)
            Result.failure(e)
        }
    }

    suspend fun renameHouse(houseId: String, newName: String): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val trimmed = newName.trim().take(60)
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Name is required"))
        val path = "houses/$houseId"
        return try {
            db.collection("houses").document(houseId)
                .update(
                    mapOf(
                        "name" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun dismissSampleBanner(houseId: String): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "houses/$houseId"
        return try {
            db.collection("houses").document(houseId)
                .update(
                    mapOf(
                        "isSampleActive" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Observations ---

    fun observeRoster(houseId: String): Flow<HouseRosterData> =
        db.collection("houses").document(houseId)
            .collection("roster").document("current")
            .snapshots()
            .map { snap -> parseRoster(snap, houseId) }

    fun observeMonthLedger(houseId: String, monthKey: String): Flow<MonthLedgerData> =
        db.collection("houses").document(houseId)
            .collection("months").document(monthKey)
            .snapshots()
            .map { snap ->
                val cacheKey = "$houseId/$monthKey"
                if (snap.exists()) {
                    knownExistingMonths.add(cacheKey)
                } else {
                    knownExistingMonths.remove(cacheKey)
                }
                parseMonthLedger(snap, monthKey)
            }

    // --- Member Operations (Synced Live to All 7 Phones) ---

    suspend fun addMember(
        houseId: String,
        currentMembers: List<MemberEntity>,
        name: String,
        phone: String
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val trimmed = name.trim().take(60)
        if (trimmed.isEmpty() || currentMembers.size >= 25) return Result.success(Unit)
        val nextId = maxOf((currentMembers.maxOfOrNull { it.id } ?: 0L) + 1L, System.currentTimeMillis())
        val nextOrder = (currentMembers.maxOfOrNull { it.displayOrder } ?: -1) + 1
        val updated = currentMembers + MemberEntity(
            id = nextId,
            name = trimmed,
            phone = phone.trim().take(30),
            displayOrder = nextOrder
        )
        return updateRosterMembers(houseId, updated)
    }

    suspend fun updateMember(
        houseId: String,
        currentMembers: List<MemberEntity>,
        updatedMember: MemberEntity,
        currentMonthBazars: List<BazarEntryEntity>,
        currentMonthKey: String
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val trimmed = updatedMember.name.trim().take(60)
        if (trimmed.isEmpty()) return Result.success(Unit)
        val clean = updatedMember.copy(name = trimmed, phone = updatedMember.phone.trim().take(30))
        val updatedList = currentMembers.map { if (it.id == clean.id) clean else it }
        val rosterRes = updateRosterMembers(houseId, updatedList)
        if (rosterRes.isFailure) return rosterRes

        // Keep shopperName in current month bazars aligned
        val affectedBazars = currentMonthBazars.filter { it.shopperId == clean.id && it.shopperName != clean.name }
        if (affectedBazars.isNotEmpty() && "$houseId/$currentMonthKey" in knownExistingMonths) {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            affectedBazars.forEach { b ->
                updates["bazars.${bazarMapKey(b.id)}"] = bazarToMap(b.copy(shopperName = clean.name))
            }
            runCatching {
                db.collection("houses").document(houseId)
                    .collection("months").document(currentMonthKey)
                    .update(updates)
                    .await()
            }
        }
        return Result.success(Unit)
    }

    suspend fun deleteMember(
        houseId: String,
        currentMembers: List<MemberEntity>,
        memberId: Long
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val updated = currentMembers.filterNot { it.id == memberId }
        return updateRosterMembers(houseId, updated)
    }

    private suspend fun updateRosterMembers(
        houseId: String,
        members: List<MemberEntity>
    ): Result<Unit> {
        val path = "houses/$houseId/roster/current"
        return try {
            val rosterRef = db.collection("houses").document(houseId)
                .collection("roster").document("current")
            val memberMaps = members.map { memberToMap(it) }
            try {
                rosterRef.update(
                    mapOf(
                        "members" to memberMaps,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    rosterRef.set(
                        mapOf(
                            "members" to memberMaps,
                            "monthKeys" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Meal Operations (Concurrent Dot-Notation Updates) ---

    suspend fun setMemberDailyMeal(
        houseId: String,
        date: String,
        memberId: Long,
        lunch: Double,
        dinner: Double
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val monthKey = MessDateUtils.monthKeyFromDate(date)
        val cleanLunch = MessFormatters.sanitizeMealValue(lunch)
        val cleanDinner = MessFormatters.sanitizeMealValue(dinner)
        val mealKey = mealMapKey(date, memberId)
        val path = "houses/$houseId/months/$monthKey"

        return try {
            if (cleanLunch == 0.0 && cleanDinner == 0.0) {
                if ("$houseId/$monthKey" in knownExistingMonths) {
                    db.collection("houses").document(houseId)
                        .collection("months").document(monthKey)
                        .update(
                            mapOf(
                                "meals.$mealKey" to FieldValue.delete(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
                return Result.success(Unit)
            }

            val entry = MealEntryEntity(
                id = stableMealId(date, memberId),
                monthKey = monthKey,
                date = date,
                memberId = memberId,
                lunch = cleanLunch,
                dinner = cleanDinner
            )
            val entryMap = mealToMap(entry)
            upsertMonthDotUpdates(
                houseId = houseId,
                monthKey = monthKey,
                dotUpdates = mapOf("meals.$mealKey" to entryMap),
                initialMeals = mapOf(mealKey to entryMap)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllFullDay(
        houseId: String,
        date: String,
        memberIds: List<Long>,
        value: Double = 1.0
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (memberIds.isEmpty()) return Result.success(Unit)
        val monthKey = MessDateUtils.monthKeyFromDate(date)
        val clean = MessFormatters.sanitizeMealValue(value)
        val path = "houses/$houseId/months/$monthKey"

        return try {
            if (clean == 0.0) {
                if ("$houseId/$monthKey" in knownExistingMonths) {
                    val deletes = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                    memberIds.forEach { memberId ->
                        deletes["meals.${mealMapKey(date, memberId)}"] = FieldValue.delete()
                    }
                    db.collection("houses").document(houseId)
                        .collection("months").document(monthKey)
                        .update(deletes)
                        .await()
                }
                return Result.success(Unit)
            }

            val dotUpdates = mutableMapOf<String, Any>()
            val initialMeals = mutableMapOf<String, Map<String, Any>>()
            memberIds.forEach { memberId ->
                val mealKey = mealMapKey(date, memberId)
                val entry = MealEntryEntity(
                    id = stableMealId(date, memberId),
                    monthKey = monthKey,
                    date = date,
                    memberId = memberId,
                    lunch = clean,
                    dinner = clean
                )
                val mMap = mealToMap(entry)
                dotUpdates["meals.$mealKey"] = mMap
                initialMeals[mealKey] = mMap
            }
            upsertMonthDotUpdates(
                houseId = houseId,
                monthKey = monthKey,
                dotUpdates = dotUpdates,
                initialMeals = initialMeals
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Bazar Operations (Atomic Personal-Pocket <-> Auto-Deposit Sync) ---

    suspend fun saveBazar(
        houseId: String,
        existingBazar: BazarEntryEntity?,
        date: String,
        shopperId: Long?,
        shopperName: String,
        amount: Double,
        notes: String,
        paidFromPersonalPocket: Boolean
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (!amount.isFinite() || amount <= 0.0) return Result.success(Unit)

        val monthKey = MessDateUtils.monthKeyFromDate(date)
        val roundedAmount = MessFormatters.round2(amount)
        val cleanShopper = shopperName.trim().ifEmpty { "Unknown" }.take(60)
        val cleanNotes = notes.trim().take(240)
        val path = "houses/$houseId/months/$monthKey"

        return try {
            // If editing and date moved to a different month, clean up the old month first
            if (existingBazar != null && existingBazar.monthKey != monthKey) {
                deleteBazar(houseId, existingBazar)
            }

            val bazarId = existingBazar?.id ?: System.currentTimeMillis()
            val shouldLinkDeposit = paidFromPersonalPocket && shopperId != null
            val linkedDepositId = if (shouldLinkDeposit) {
                existingBazar?.linkedDepositId ?: (bazarId + 1L)
            } else {
                null
            }

            val bazarEntity = BazarEntryEntity(
                id = bazarId,
                monthKey = monthKey,
                date = date,
                shopperId = shopperId,
                shopperName = cleanShopper,
                amount = roundedAmount,
                notes = cleanNotes,
                paidFromPersonalPocket = shouldLinkDeposit,
                linkedDepositId = linkedDepositId
            )
            val bKey = bazarMapKey(bazarId)
            val bMap = bazarToMap(bazarEntity)

            val dotUpdates = mutableMapOf<String, Any>("bazars.$bKey" to bMap)
            val initialBazars = mapOf(bKey to bMap)
            val initialDeposits = mutableMapOf<String, Map<String, Any>>()

            if (shouldLinkDeposit && shopperId != null && linkedDepositId != null) {
                val autoNote = if (cleanNotes.isNotBlank()) {
                    "Bazar (Personal): ${cleanNotes.take(40)}"
                } else {
                    "Bazar (Personal Pocket)"
                }
                val depEntity = DepositEntity(
                    id = linkedDepositId,
                    monthKey = monthKey,
                    date = date,
                    memberId = shopperId,
                    amount = roundedAmount,
                    note = autoNote,
                    isAutoFromBazar = true
                )
                val dKey = depositMapKey(linkedDepositId)
                val dMap = depositToMap(depEntity)
                dotUpdates["deposits.$dKey"] = dMap
                initialDeposits[dKey] = dMap
            } else if (existingBazar?.linkedDepositId != null && existingBazar.monthKey == monthKey) {
                // Previously had an auto-deposit in this month, now switched to Mess Cash Fund
                dotUpdates["deposits.${depositMapKey(existingBazar.linkedDepositId)}"] = FieldValue.delete()
            }

            upsertMonthDotUpdates(
                houseId = houseId,
                monthKey = monthKey,
                dotUpdates = dotUpdates,
                initialBazars = initialBazars,
                initialDeposits = initialDeposits
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBazar(houseId: String, bazar: BazarEntryEntity): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "houses/$houseId/months/${bazar.monthKey}"
        return try {
            val updates = mutableMapOf<String, Any>(
                "bazars.${bazarMapKey(bazar.id)}" to FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            bazar.linkedDepositId?.let { depId ->
                updates["deposits.${depositMapKey(depId)}"] = FieldValue.delete()
            }
            db.collection("houses").document(houseId)
                .collection("months").document(bazar.monthKey)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Deposit Operations ---

    suspend fun saveDeposit(
        houseId: String,
        existingDeposit: DepositEntity?,
        date: String,
        memberId: Long,
        amount: Double,
        note: String
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (!amount.isFinite() || amount <= 0.0) return Result.success(Unit)
        val monthKey = MessDateUtils.monthKeyFromDate(date)
        val path = "houses/$houseId/months/$monthKey"

        return try {
            if (existingDeposit != null && existingDeposit.monthKey != monthKey) {
                deleteDeposit(houseId, existingDeposit, emptyList())
            }
            val depId = existingDeposit?.id ?: System.currentTimeMillis()
            val entity = DepositEntity(
                id = depId,
                monthKey = monthKey,
                date = date,
                memberId = memberId,
                amount = MessFormatters.round2(amount),
                note = note.trim().take(160),
                isAutoFromBazar = existingDeposit?.isAutoFromBazar ?: false
            )
            val dKey = depositMapKey(depId)
            val dMap = depositToMap(entity)
            upsertMonthDotUpdates(
                houseId = houseId,
                monthKey = monthKey,
                dotUpdates = mapOf("deposits.$dKey" to dMap),
                initialDeposits = mapOf(dKey to dMap)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDeposit(
        houseId: String,
        deposit: DepositEntity,
        monthBazars: List<BazarEntryEntity>
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "houses/$houseId/months/${deposit.monthKey}"
        return try {
            val updates = mutableMapOf<String, Any>(
                "deposits.${depositMapKey(deposit.id)}" to FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Unlink any bazar that was pointing to this auto-deposit
            monthBazars.filter { it.linkedDepositId == deposit.id }.forEach { bazar ->
                updates["bazars.${bazarMapKey(bazar.id)}"] = bazarToMap(
                    bazar.copy(paidFromPersonalPocket = false, linkedDepositId = null)
                )
            }
            db.collection("houses").document(houseId)
                .collection("months").document(deposit.monthKey)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Reset / Start Fresh ---

    suspend fun clearSampleDataKeepMembers(
        houseId: String,
        trackedMonthKeys: List<String>,
        selectedMonthKey: String
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "houses/$houseId"
        return try {
            val monthsToClear = (trackedMonthKeys + selectedMonthKey).distinct()
            val batch = db.batch()
            monthsToClear.forEach { mk ->
                batch.delete(
                    db.collection("houses").document(houseId).collection("months").document(mk)
                )
                knownExistingMonths.remove("$houseId/$mk")
                knownRegisteredMonthKeys.remove("$houseId/$mk")
            }
            batch.update(
                db.collection("houses").document(houseId).collection("roster").document("current"),
                mapOf(
                    "monthKeys" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("houses").document(houseId),
                mapOf(
                    "isSampleActive" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun startCompletelyFreshWithDefaultMembers(
        houseId: String,
        trackedMonthKeys: List<String>,
        selectedMonthKey: String
    ): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "houses/$houseId"
        return try {
            val defaults = DEFAULT_SEVEN_NAMES.mapIndexed { idx, name ->
                MemberEntity(id = (idx + 1).toLong(), name = name, phone = "", displayOrder = idx)
            }
            val monthsToClear = (trackedMonthKeys + selectedMonthKey).distinct()
            val batch = db.batch()
            monthsToClear.forEach { mk ->
                batch.delete(
                    db.collection("houses").document(houseId).collection("months").document(mk)
                )
                knownExistingMonths.remove("$houseId/$mk")
                knownRegisteredMonthKeys.remove("$houseId/$mk")
            }
            batch.update(
                db.collection("houses").document(houseId).collection("roster").document("current"),
                mapOf(
                    "members" to defaults.map { memberToMap(it) },
                    "monthKeys" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("houses").document(houseId),
                mapOf(
                    "isSampleActive" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- JSON Backup Export / Import (Compatible with MessHisab v1 JSON format) ---

    suspend fun exportBackupJson(
        houseId: String,
        members: List<MemberEntity>,
        trackedMonthKeys: List<String>,
        selectedMonthKey: String
    ): String {
        val allMeals = mutableListOf<MealEntryEntity>()
        val allBazars = mutableListOf<BazarEntryEntity>()
        val allDeposits = mutableListOf<DepositEntity>()

        val monthKeys = (trackedMonthKeys + selectedMonthKey).distinct().sorted()
        for (mk in monthKeys) {
            val snap = runCatching {
                db.collection("houses").document(houseId)
                    .collection("months").document(mk)
                    .get().await()
            }.getOrNull()
            if (snap != null && snap.exists()) {
                val parsed = parseMonthLedger(snap, mk)
                allMeals.addAll(parsed.meals)
                allBazars.addAll(parsed.bazars)
                allDeposits.addAll(parsed.deposits)
            }
        }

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
                allMeals.forEach { e ->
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
                allDeposits.forEach { d ->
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
                allBazars.forEach { b ->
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

    suspend fun importBackupJson(
        houseId: String,
        jsonString: String,
        existingMonthKeys: List<String>
    ): Result<Int> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "houses/$houseId"
        return try {
            val root = JSONObject(jsonString)
            if (root.optString("app") != "MessHisab") {
                return Result.failure(IllegalArgumentException("Not a valid MessHisab backup file."))
            }

            val membersArr = root.getJSONArray("members")
            val members = (0 until membersArr.length()).map { i ->
                val obj = membersArr.getJSONObject(i)
                MemberEntity(
                    id = obj.getLong("id"),
                    name = obj.getString("name").trim().ifEmpty { "Member ${i + 1}" }.take(60),
                    phone = obj.optString("phone", "").take(30),
                    displayOrder = obj.optInt("displayOrder", i)
                )
            }.take(25)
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
                    note = obj.optString("note", "").take(160),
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
                    shopperName = obj.optString("shopperName", "Unknown").take(60),
                    amount = MessFormatters.round2(amount),
                    notes = obj.optString("notes", "").take(240),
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

            val importedMonthKeys = (
                meals.map { it.monthKey } +
                    bazars.map { it.monthKey } +
                    deposits.map { it.monthKey }
                ).distinct().filter { Regex("^\\d{4}-\\d{2}$").matches(it) }.take(60)

            // Clear old months not in import, write imported months cleanly
            val mealsByMonth = meals.groupBy { it.monthKey }
            val bazarsByMonth = bazars.groupBy { it.monthKey }
            val depositsByMonth = deposits.groupBy { it.monthKey }

            val batch = db.batch()
            existingMonthKeys.forEach { oldMk ->
                batch.delete(
                    db.collection("houses").document(houseId).collection("months").document(oldMk)
                )
                knownExistingMonths.remove("$houseId/$oldMk")
            }
            batch.commit().await()

            val writeBatch = db.batch()
            writeBatch.update(
                db.collection("houses").document(houseId).collection("roster").document("current"),
                mapOf(
                    "members" to members.map { memberToMap(it) },
                    "monthKeys" to importedMonthKeys,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            writeBatch.update(
                db.collection("houses").document(houseId),
                mapOf(
                    "isSampleActive" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            importedMonthKeys.forEach { mk ->
                val monthRef = db.collection("houses").document(houseId)
                    .collection("months").document(mk)
                writeBatch.set(
                    monthRef,
                    mapOf(
                        "monthKey" to mk,
                        "meals" to (mealsByMonth[mk].orEmpty().associate { mealMapKey(it.date, it.memberId) to mealToMap(it) }),
                        "bazars" to (bazarsByMonth[mk].orEmpty().associate { bazarMapKey(it.id) to bazarToMap(it) }),
                        "deposits" to (depositsByMonth[mk].orEmpty().associate { depositMapKey(it.id) to depositToMap(it) }),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                knownExistingMonths.add("$houseId/$mk")
                knownRegisteredMonthKeys.add("$houseId/$mk")
            }
            writeBatch.commit().await()

            Result.success(members.size + meals.size + deposits.size + bazars.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Internal Helpers ---

    private suspend fun upsertMonthDotUpdates(
        houseId: String,
        monthKey: String,
        dotUpdates: Map<String, Any>,
        initialMeals: Map<String, Map<String, Any>> = emptyMap(),
        initialBazars: Map<String, Map<String, Any>> = emptyMap(),
        initialDeposits: Map<String, Map<String, Any>> = emptyMap()
    ) {
        val cacheKey = "$houseId/$monthKey"
        val monthRef = db.collection("houses").document(houseId)
            .collection("months").document(monthKey)

        val updatePayload = HashMap<String, Any>(dotUpdates.size + 1).apply {
            putAll(dotUpdates)
            put("updatedAt", FieldValue.serverTimestamp())
        }

        if (cacheKey in knownExistingMonths) {
            try {
                monthRef.update(updatePayload).await()
                ensureMonthKeyRegistered(houseId, monthKey)
                return
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                    throw e
                }
                knownExistingMonths.remove(cacheKey)
            }
        }

        // Document doesn't exist yet -> create it; if another phone raced to create it, fall back to update
        try {
            monthRef.set(
                mapOf(
                    "monthKey" to monthKey,
                    "meals" to initialMeals,
                    "bazars" to initialBazars,
                    "deposits" to initialDeposits,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            knownExistingMonths.add(cacheKey)
        } catch (e: FirebaseFirestoreException) {
            // If another phone created the doc concurrently, createdAt immutability rejects set() -> use update()
            monthRef.update(updatePayload).await()
            knownExistingMonths.add(cacheKey)
        }
        ensureMonthKeyRegistered(houseId, monthKey)
    }

    private suspend fun ensureMonthKeyRegistered(houseId: String, monthKey: String) {
        val regKey = "$houseId/$monthKey"
        if (regKey in knownRegisteredMonthKeys) return
        runCatching {
            db.collection("houses").document(houseId)
                .collection("roster").document("current")
                .update(
                    mapOf(
                        "monthKeys" to FieldValue.arrayUnion(monthKey),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            knownRegisteredMonthKeys.add(regKey)
        }
    }

    private fun mealMapKey(date: String, memberId: Long): String = "${date}__${memberId}"
    private fun bazarMapKey(id: Long): String = "b_$id"
    private fun depositMapKey(id: Long): String = "d_$id"

    private fun stableMealId(date: String, memberId: Long): Long {
        val dateNum = date.replace("-", "").toLongOrNull() ?: 20260101L
        return dateNum * 1000L + (memberId % 1000L)
    }

    private fun memberToMap(m: MemberEntity): Map<String, Any> = mapOf(
        "id" to m.id,
        "name" to m.name,
        "phone" to m.phone,
        "displayOrder" to m.displayOrder
    )

    private fun mealToMap(e: MealEntryEntity): Map<String, Any> = mapOf(
        "id" to e.id,
        "date" to e.date,
        "memberId" to e.memberId,
        "lunch" to e.lunch,
        "dinner" to e.dinner
    )

    private fun bazarToMap(b: BazarEntryEntity): Map<String, Any> = buildMap {
        put("id", b.id)
        put("date", b.date)
        b.shopperId?.let { put("shopperId", it) }
        put("shopperName", b.shopperName)
        put("amount", b.amount)
        put("notes", b.notes)
        put("paidFromPersonalPocket", b.paidFromPersonalPocket)
        b.linkedDepositId?.let { put("linkedDepositId", it) }
    }

    private fun depositToMap(d: DepositEntity): Map<String, Any> = mapOf(
        "id" to d.id,
        "date" to d.date,
        "memberId" to d.memberId,
        "amount" to d.amount,
        "note" to d.note,
        "isAutoFromBazar" to d.isAutoFromBazar
    )

    private fun parseHouse(doc: DocumentSnapshot): MessHouseInfo? {
        if (!doc.exists()) return null
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val joinCode = (data["joinCode"] as? String) ?: return null
        val ownerId = (data["ownerId"] as? String) ?: return null
        val memberUids = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val isSampleActive = (data["isSampleActive"] as? Boolean) ?: false
        return MessHouseInfo(
            id = doc.id,
            name = name,
            joinCode = joinCode,
            ownerId = ownerId,
            memberUids = memberUids,
            isSampleActive = isSampleActive
        )
    }

    private fun parseRoster(doc: DocumentSnapshot, houseId: String): HouseRosterData {
        if (!doc.exists()) return HouseRosterData(emptyList(), emptyList())
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return HouseRosterData(emptyList(), emptyList())

        val rawMembers = data["members"] as? List<*> ?: emptyList<Any>()
        val members = rawMembers.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val id = (m["id"] as? Number)?.toLong() ?: (idx + 1).toLong()
            val name = (m["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
            val phone = (m["phone"] as? String) ?: ""
            val displayOrder = (m["displayOrder"] as? Number)?.toInt() ?: idx
            MemberEntity(id = id, name = name, phone = phone, displayOrder = displayOrder)
        }.sortedWith(compareBy<MemberEntity> { it.displayOrder }.thenBy { it.id })

        val monthKeys = (data["monthKeys"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        monthKeys.forEach { mk -> knownRegisteredMonthKeys.add("$houseId/$mk") }

        return HouseRosterData(members = members, monthKeys = monthKeys)
    }

    private fun parseMonthLedger(doc: DocumentSnapshot, monthKey: String): MonthLedgerData {
        if (!doc.exists()) {
            return MonthLedgerData(monthKey, emptyList(), emptyList(), emptyList(), existsInCloud = false)
        }
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return MonthLedgerData(monthKey, emptyList(), emptyList(), emptyList(), existsInCloud = true)

        val mealsMap = data["meals"] as? Map<*, *> ?: emptyMap<Any, Any>()
        val meals = mealsMap.values.mapNotNull { raw ->
            val m = raw as? Map<*, *> ?: return@mapNotNull null
            val date = m["date"] as? String ?: return@mapNotNull null
            val memberId = (m["memberId"] as? Number)?.toLong() ?: return@mapNotNull null
            val id = (m["id"] as? Number)?.toLong() ?: stableMealId(date, memberId)
            val lunch = (m["lunch"] as? Number)?.toDouble() ?: 0.0
            val dinner = (m["dinner"] as? Number)?.toDouble() ?: 0.0
            MealEntryEntity(
                id = id,
                monthKey = monthKey,
                date = date,
                memberId = memberId,
                lunch = lunch,
                dinner = dinner
            )
        }.sortedWith(compareBy<MealEntryEntity> { it.date }.thenBy { it.memberId })

        val bazarsMap = data["bazars"] as? Map<*, *> ?: emptyMap<Any, Any>()
        val bazars = bazarsMap.values.mapNotNull { raw ->
            val b = raw as? Map<*, *> ?: return@mapNotNull null
            val id = (b["id"] as? Number)?.toLong() ?: return@mapNotNull null
            val date = b["date"] as? String ?: return@mapNotNull null
            val shopperId = (b["shopperId"] as? Number)?.toLong()
            val shopperName = (b["shopperName"] as? String) ?: "Unknown"
            val amount = (b["amount"] as? Number)?.toDouble() ?: return@mapNotNull null
            val notes = (b["notes"] as? String) ?: ""
            val paidFromPersonalPocket = (b["paidFromPersonalPocket"] as? Boolean) ?: false
            val linkedDepositId = (b["linkedDepositId"] as? Number)?.toLong()
            BazarEntryEntity(
                id = id,
                monthKey = monthKey,
                date = date,
                shopperId = shopperId,
                shopperName = shopperName,
                amount = amount,
                notes = notes,
                paidFromPersonalPocket = paidFromPersonalPocket,
                linkedDepositId = linkedDepositId
            )
        }.sortedWith(compareByDescending<BazarEntryEntity> { it.date }.thenByDescending { it.id })

        val depositsMap = data["deposits"] as? Map<*, *> ?: emptyMap<Any, Any>()
        val deposits = depositsMap.values.mapNotNull { raw ->
            val d = raw as? Map<*, *> ?: return@mapNotNull null
            val id = (d["id"] as? Number)?.toLong() ?: return@mapNotNull null
            val date = d["date"] as? String ?: return@mapNotNull null
            val memberId = (d["memberId"] as? Number)?.toLong() ?: return@mapNotNull null
            val amount = (d["amount"] as? Number)?.toDouble() ?: return@mapNotNull null
            val note = (d["note"] as? String) ?: ""
            val isAutoFromBazar = (d["isAutoFromBazar"] as? Boolean) ?: false
            DepositEntity(
                id = id,
                monthKey = monthKey,
                date = date,
                memberId = memberId,
                amount = amount,
                note = note,
                isAutoFromBazar = isAutoFromBazar
            )
        }.sortedWith(compareByDescending<DepositEntity> { it.date }.thenByDescending { it.id })

        return MonthLedgerData(
            monthKey = monthKey,
            meals = meals,
            bazars = bazars,
            deposits = deposits,
            existsInCloud = true
        )
    }

    private data class SeedBundle(
        val members: List<MemberEntity>,
        val meals: List<MealEntryEntity>,
        val bazars: List<BazarEntryEntity>,
        val deposits: List<DepositEntity>
    )

    private fun buildDefaultHouseSeed(monthKey: String, includeSampleTransactions: Boolean): SeedBundle {
        val samplePhones = listOf(
            "01711-234501",
            "01819-445502",
            "01912-667703",
            "01615-889904",
            "01755-112205",
            "01822-334406",
            "01988-556607"
        )
        val members = DEFAULT_SEVEN_NAMES.mapIndexed { idx, name ->
            MemberEntity(
                id = (idx + 1).toLong(),
                name = name,
                phone = if (includeSampleTransactions) samplePhones[idx] else "",
                displayOrder = idx
            )
        }
        if (!includeSampleTransactions) {
            return SeedBundle(members, emptyList(), emptyList(), emptyList())
        }

        val (year, month) = MessDateUtils.parseMonthKey(monthKey)
        val today = MessDateUtils.todayDateKey()
        val (_, _, todayDay) = MessDateUtils.parseDateKey(today)
        val maxDay = todayDay.coerceAtMost(MessDateUtils.daysInMonth(monthKey))
        fun clampDay(d: Int) = MessDateUtils.formatDateKey(year, month, d.coerceAtMost(maxDay).coerceAtLeast(1))

        val deposits = mutableListOf(
            DepositEntity(id = 101L, monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 1), memberId = 1L, amount = 3500.0, note = "1st Installment (Cash)"),
            DepositEntity(id = 102L, monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 1), memberId = 2L, amount = 3000.0, note = "1st Installment (bKash)"),
            DepositEntity(id = 103L, monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 2), memberId = 3L, amount = 3200.0, note = "1st Installment (Cash)"),
            DepositEntity(id = 104L, monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 2), memberId = 4L, amount = 2500.0, note = "1st Installment (Nagad)"),
            DepositEntity(id = 105L, monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 3), memberId = 5L, amount = 4000.0, note = "Full Month Advance"),
            DepositEntity(id = 106L, monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 3), memberId = 6L, amount = 2800.0, note = "1st Installment (bKash)"),
            DepositEntity(id = 107L, monthKey = monthKey, date = MessDateUtils.formatDateKey(year, month, 4), memberId = 7L, amount = 3500.0, note = "1st Installment (Cash)")
        )

        val bazarSpecs = listOf(
            Triple(1, 0, Triple(4250.0, "Miniket Rice 25kg, Soybean Oil 5L, Mosur Dal 3kg, Onion 5kg", false)),
            Triple(4, 1, Triple(2380.0, "Broiler Chicken 4kg, Potato 5kg, Eggs 30pcs, Ginger, Garlic", false)),
            Triple(8, 2, Triple(2640.0, "Rui Fish 3kg, Pangash 2kg, Green Chili, Spinach, Eggplant", false)),
            Triple(12, 3, Triple(3150.0, "Beef 2.5kg, Garam Masala, Turmeric, Tomatoes, Cucumber", true)),
            Triple(16, 4, Triple(2190.0, "Chicken 3.5kg, Eggs 30pcs, Cauliflower, Cabbage, Coriander", false)),
            Triple(20, 5, Triple(2820.0, "Miniket Rice 15kg, Oil 2L, Salt, Lentils, Hilsha & Telapia", false)),
            Triple(24, 6, Triple(1890.0, "Chicken 3kg, Vegetables, Potato 4kg, Onion 3kg, Oil 1L", true))
        )
        val bazars = mutableListOf<BazarEntryEntity>()
        var nextBazarId = 201L
        var nextAutoDepId = 301L
        for ((day, memberIdx, detail) in bazarSpecs) {
            if (day <= maxDay || day == 1) {
                val (amount, notes, fromPocket) = detail
                val bDate = clampDay(day)
                val member = members[memberIdx]
                val linkedDepId = if (fromPocket) {
                    val depId = nextAutoDepId++
                    deposits.add(
                        DepositEntity(
                            id = depId,
                            monthKey = monthKey,
                            date = bDate,
                            memberId = member.id,
                            amount = amount,
                            note = "Bazar (Personal): ${notes.take(40)}",
                            isAutoFromBazar = true
                        )
                    )
                    depId
                } else {
                    null
                }
                bazars.add(
                    BazarEntryEntity(
                        id = nextBazarId++,
                        monthKey = monthKey,
                        date = bDate,
                        shopperId = member.id,
                        shopperName = member.name,
                        amount = amount,
                        notes = notes,
                        paidFromPersonalPocket = fromPocket,
                        linkedDepositId = linkedDepId
                    )
                )
            }
        }

        val meals = mutableListOf<MealEntryEntity>()
        for (d in 1..maxDay) {
            val dateStr = MessDateUtils.formatDateKey(year, month, d)
            for (idx in members.indices) {
                val seed = (d * 13 + idx * 7) % 19
                val lunch = when {
                    seed == 0 -> 0.0
                    seed == 1 -> 0.5
                    seed == 17 && idx == 0 -> 2.0
                    else -> 1.0
                }
                val dinner = when {
                    seed == 2 -> 0.0
                    seed == 3 -> 0.5
                    seed == 18 && idx == 2 -> 2.0
                    else -> 1.0
                }
                if (lunch > 0.0 || dinner > 0.0) {
                    val mId = members[idx].id
                    meals.add(
                        MealEntryEntity(
                            id = stableMealId(dateStr, mId),
                            monthKey = monthKey,
                            date = dateStr,
                            memberId = mId,
                            lunch = lunch,
                            dinner = dinner
                        )
                    )
                }
            }
        }
        return SeedBundle(members, meals, bazars, deposits)
    }
}
