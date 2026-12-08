package com.example.murmur.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [NoteEntity::class, SavedViewEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class MurmurDatabase : RoomDatabase() {
  abstract fun noteDao(): NoteDao

  companion object {
    @Volatile private var instance: MurmurDatabase? = null

    fun getInstance(context: Context): MurmurDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          MurmurDatabase::class.java,
          "murmur_notes.db",
        ).build().also { instance = it }
      }
    }
  }
}
