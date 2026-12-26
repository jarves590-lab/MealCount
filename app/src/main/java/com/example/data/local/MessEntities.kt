package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val displayOrder: Int = 0
)

@Entity(
    tableName = "meal_entries",
    foreignKeys = [
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["date", "memberId"], unique = true),
        Index(value = ["monthKey"]),
        Index(value = ["memberId"])
    ]
)
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val monthKey: String,
    val date: String,
    val memberId: Long,
    val lunch: Double = 0.0,
    val dinner: Double = 0.0
)

@Entity(
    tableName = "deposits",
    foreignKeys = [
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["monthKey"]),
        Index(value = ["memberId"])
    ]
)
data class DepositEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val monthKey: String,
    val date: String,
    val memberId: Long,
    val amount: Double,
    val note: String = "",
    val isAutoFromBazar: Boolean = false
)

@Entity(
    tableName = "bazar_entries",
    foreignKeys = [
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["shopperId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["monthKey"]),
        Index(value = ["shopperId"])
    ]
)
data class BazarEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val monthKey: String,
    val date: String,
    val shopperId: Long?,
    val shopperName: String,
    val amount: Double,
    val notes: String = "",
    val paidFromPersonalPocket: Boolean = false,
    val linkedDepositId: Long? = null
)
