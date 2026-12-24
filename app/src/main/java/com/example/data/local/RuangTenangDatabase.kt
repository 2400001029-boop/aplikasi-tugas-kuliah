package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.FocusSessionDao
import com.example.data.local.dao.PreCounselingNoteDao
import com.example.data.local.dao.TaskBreakdownDao
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.PreCounselingNoteEntity
import com.example.data.local.entity.SubTaskEntity
import com.example.data.local.entity.TaskBreakdownEntity

@Database(
    entities = [
        FocusSessionEntity::class,
        TaskBreakdownEntity::class,
        SubTaskEntity::class,
        PreCounselingNoteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RuangTenangDatabase : RoomDatabase() {
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun taskBreakdownDao(): TaskBreakdownDao
    abstract fun preCounselingNoteDao(): PreCounselingNoteDao

    companion object {
        @Volatile
        private var INSTANCE: RuangTenangDatabase? = null

        fun getInstance(context: Context): RuangTenangDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RuangTenangDatabase::class.java,
                    "ruang_tenang_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
