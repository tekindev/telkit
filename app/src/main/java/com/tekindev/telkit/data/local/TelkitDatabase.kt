package com.tekindev.telkit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookEntity::class,
        BookmarkEntity::class,
        AnnotationEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TelkitDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun annotationDao(): AnnotationDao

    companion object {
        @Volatile
        private var instance: TelkitDatabase? = null

        fun getInstance(context: Context): TelkitDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TelkitDatabase::class.java,
                    "telkit.db",
                ).build().also { instance = it }
            }
    }
}
