package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MemberEntity::class,
        MealEntryEntity::class,
        BazarEntryEntity::class,
        DepositEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MessDatabase : RoomDatabase() {
    abstract fun messDao(): MessDao

    companion object {
        @Volatile
        private var INSTANCE: MessDatabase? = null

        fun getInstance(context: Context): MessDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MessDatabase::class.java,
                    "mess_hisab_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
