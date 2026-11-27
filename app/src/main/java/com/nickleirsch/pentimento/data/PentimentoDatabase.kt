package com.nickleirsch.pentimento.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [Poem::class, Version::class, CutLine::class, Alternate::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class PentimentoDatabase : RoomDatabase() {
    abstract fun poems(): PoemDao
    abstract fun versions(): VersionDao
    abstract fun cutLines(): CutLineDao
    abstract fun alternates(): AlternateDao

    companion object {
        @Volatile
        private var instance: PentimentoDatabase? = null

        fun get(context: Context): PentimentoDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                PentimentoDatabase::class.java,
                "pentimento.db",
            ).build().also { instance = it }
        }
    }
}
