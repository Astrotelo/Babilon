package app.babilon.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LanguageSettings::class, Video::class, SubtitleTrack::class, Phrase::class,
        Card::class, ReviewLog::class, ActivityDay::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class BabilonDatabase : RoomDatabase() {
    abstract fun dao(): BabilonDao

    companion object {
        fun create(context: Context): BabilonDatabase =
            Room.databaseBuilder(context, BabilonDatabase::class.java, "babilon.db").build()
    }
}
