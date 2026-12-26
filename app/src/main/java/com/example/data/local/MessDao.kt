package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MessDao {
    // --- Members ---
    @Query("SELECT * FROM members ORDER BY displayOrder ASC, id ASC")
    fun observeMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members ORDER BY displayOrder ASC, id ASC")
    suspend fun getAllMembersOnce(): List<MemberEntity>

    @Query("SELECT COUNT(*) FROM members")
    suspend fun getMemberCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<MemberEntity>): List<Long>

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Query("DELETE FROM members WHERE id = :memberId")
    suspend fun deleteMemberById(memberId: Long)

    // --- Meals ---
    @Query("SELECT * FROM meal_entries WHERE monthKey = :monthKey ORDER BY date ASC, memberId ASC")
    fun observeMealsForMonth(monthKey: String): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries ORDER BY date ASC, memberId ASC")
    suspend fun getAllMealsOnce(): List<MealEntryEntity>

    @Query("SELECT * FROM meal_entries WHERE date = :date AND memberId = :memberId LIMIT 1")
    suspend fun getMealEntry(date: String, memberId: Long): MealEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeal(entry: MealEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeals(entries: List<MealEntryEntity>)

    @Query("DELETE FROM meal_entries WHERE date = :date AND memberId = :memberId")
    suspend fun deleteMealEntry(date: String, memberId: Long)

    @Transaction
    suspend fun upsertMeal(monthKey: String, date: String, memberId: Long, lunch: Double, dinner: Double) {
        val existing = getMealEntry(date, memberId)
        if (lunch <= 0.0 && dinner <= 0.0) {
            if (existing != null) {
                deleteMealEntry(date, memberId)
            }
        } else if (existing != null) {
            insertMeal(existing.copy(monthKey = monthKey, lunch = lunch, dinner = dinner))
        } else {
            insertMeal(
                MealEntryEntity(
                    monthKey = monthKey,
                    date = date,
                    memberId = memberId,
                    lunch = lunch,
                    dinner = dinner
                )
            )
        }
    }

    @Transaction
    suspend fun markAllFullDay(monthKey: String, date: String, memberIds: List<Long>, value: Double) {
        for (memberId in memberIds) {
            upsertMeal(monthKey, date, memberId, lunch = value, dinner = value)
        }
    }

    // --- Bazar ---
    @Query("SELECT * FROM bazar_entries WHERE monthKey = :monthKey ORDER BY date DESC, id DESC")
    fun observeBazarForMonth(monthKey: String): Flow<List<BazarEntryEntity>>

    @Query("SELECT * FROM bazar_entries ORDER BY date ASC, id ASC")
    suspend fun getAllBazarOnce(): List<BazarEntryEntity>

    @Query("SELECT * FROM bazar_entries WHERE id = :id LIMIT 1")
    suspend fun getBazarById(id: Long): BazarEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBazar(entry: BazarEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBazarList(entries: List<BazarEntryEntity>)

    @Update
    suspend fun updateBazar(entry: BazarEntryEntity)

    @Query("DELETE FROM bazar_entries WHERE id = :id")
    suspend fun deleteBazarById(id: Long)

    @Query("UPDATE bazar_entries SET shopperName = :newName WHERE shopperId = :memberId")
    suspend fun updateShopperNameForMember(memberId: Long, newName: String)

    // --- Deposits ---
    @Query("SELECT * FROM deposits WHERE monthKey = :monthKey ORDER BY date DESC, id DESC")
    fun observeDepositsForMonth(monthKey: String): Flow<List<DepositEntity>>

    @Query("SELECT * FROM deposits ORDER BY date ASC, id ASC")
    suspend fun getAllDepositsOnce(): List<DepositEntity>

    @Query("SELECT * FROM deposits WHERE id = :id LIMIT 1")
    suspend fun getDepositById(id: Long): DepositEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeposit(entry: DepositEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeposits(entries: List<DepositEntity>)

    @Update
    suspend fun updateDeposit(entry: DepositEntity)

    @Query("DELETE FROM deposits WHERE id = :id")
    suspend fun deleteDepositById(id: Long)

    @Query("UPDATE bazar_entries SET linkedDepositId = NULL, paidFromPersonalPocket = 0 WHERE linkedDepositId = :depositId")
    suspend fun unlinkDepositFromBazar(depositId: Long)

    // --- Atomic Personal-Pocket Bazar <-> Deposit Sync ---
    @Transaction
    suspend fun saveBazarWithOptionalAutoDeposit(
        existingId: Long?,
        monthKey: String,
        date: String,
        shopperId: Long?,
        shopperName: String,
        amount: Double,
        notes: String,
        paidFromPersonalPocket: Boolean
    ) {
        val existingBazar = existingId?.let { getBazarById(it) }
        val existingLinkedDepositId = existingBazar?.linkedDepositId
        val autoNote = if (notes.isNotBlank()) "Bazar: $notes" else "Auto deposit from Bazar"

        val finalLinkedDepositId: Long? = if (paidFromPersonalPocket && shopperId != null) {
            if (existingLinkedDepositId != null) {
                val existingDep = getDepositById(existingLinkedDepositId)
                if (existingDep != null) {
                    updateDeposit(
                        existingDep.copy(
                            monthKey = monthKey,
                            date = date,
                            memberId = shopperId,
                            amount = amount,
                            note = autoNote,
                            isAutoFromBazar = true
                        )
                    )
                    existingDep.id
                } else {
                    insertDeposit(
                        DepositEntity(
                            monthKey = monthKey,
                            date = date,
                            memberId = shopperId,
                            amount = amount,
                            note = autoNote,
                            isAutoFromBazar = true
                        )
                    )
                }
            } else {
                insertDeposit(
                    DepositEntity(
                        monthKey = monthKey,
                        date = date,
                        memberId = shopperId,
                        amount = amount,
                        note = autoNote,
                        isAutoFromBazar = true
                    )
                )
            }
        } else {
            // If previously linked to an auto deposit, remove it to prevent double counting
            if (existingLinkedDepositId != null) {
                deleteDepositById(existingLinkedDepositId)
            }
            null
        }

        val entry = BazarEntryEntity(
            id = existingBazar?.id ?: 0L,
            monthKey = monthKey,
            date = date,
            shopperId = shopperId,
            shopperName = shopperName,
            amount = amount,
            notes = notes,
            paidFromPersonalPocket = paidFromPersonalPocket && shopperId != null,
            linkedDepositId = finalLinkedDepositId
        )
        if (existingBazar != null) {
            updateBazar(entry)
        } else {
            insertBazar(entry)
        }
    }

    @Transaction
    suspend fun deleteBazarAndLinkedDeposit(bazarId: Long) {
        val existing = getBazarById(bazarId) ?: return
        deleteBazarById(bazarId)
        existing.linkedDepositId?.let { depId ->
            deleteDepositById(depId)
        }
    }

    @Transaction
    suspend fun deleteDepositSafely(depositId: Long) {
        unlinkDepositFromBazar(depositId)
        deleteDepositById(depositId)
    }

    // --- Bulk Wipe / Restore ---
    @Query("DELETE FROM meal_entries")
    suspend fun clearAllMeals()

    @Query("DELETE FROM bazar_entries")
    suspend fun clearAllBazar()

    @Query("DELETE FROM deposits")
    suspend fun clearAllDeposits()

    @Query("DELETE FROM members")
    suspend fun clearAllMembers()

    @Transaction
    suspend fun clearTransactionsOnly() {
        clearAllMeals()
        clearAllBazar()
        clearAllDeposits()
    }

    @Transaction
    suspend fun replaceAllData(
        members: List<MemberEntity>,
        meals: List<MealEntryEntity>,
        deposits: List<DepositEntity>,
        bazars: List<BazarEntryEntity>
    ) {
        clearAllMeals()
        clearAllBazar()
        clearAllDeposits()
        clearAllMembers()
        insertMembers(members)
        insertDeposits(deposits)
        insertBazarList(bazars)
        insertMeals(meals)
    }
}
