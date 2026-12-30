package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.AppCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        MonitoredAppEntity::class,
        CategoryRuleEntity::class,
        DailyUsageEntity::class,
        FocusSessionEntity::class,
        AlertLogEntity::class,
        QuoteEntity::class,
        AppPreferencesEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(StillnessConverters::class)
abstract class StillnessDatabase : RoomDatabase() {
    abstract fun stillnessDao(): StillnessDao

    companion object {
        @Volatile
        private var INSTANCE: StillnessDatabase? = null

        fun getInstance(context: Context): StillnessDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StillnessDatabase::class.java,
                    "stillness_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun seedDefaultsIfNeeded(database: StillnessDatabase, scope: CoroutineScope) {
            scope.launch(Dispatchers.IO) {
                val dao = database.stillnessDao()

                if (dao.getPreferences() == null) {
                    dao.upsertPreferences(AppPreferencesEntity())
                }

                dao.insertCategoryRulesIgnore(defaultCategoryRules())

                if (dao.getQuotesCount() == 0) {
                    dao.insertQuotes(defaultQuotes())
                }
            }
        }

        fun defaultCategoryRules(): List<CategoryRuleEntity> = listOf(
            CategoryRuleEntity(
                category = AppCategory.SOCIAL,
                dailyLimitMinutes = 60,
                curfewEnabled = true,
                curfewStartMinutes = 22 * 60 + 30,
                curfewEndMinutes = 7 * 60,
                autoBlockEnabled = true
            ),
            CategoryRuleEntity(
                category = AppCategory.GAMES,
                dailyLimitMinutes = 45,
                curfewEnabled = true,
                curfewStartMinutes = 22 * 60,
                curfewEndMinutes = 7 * 60,
                autoBlockEnabled = true
            ),
            CategoryRuleEntity(
                category = AppCategory.OTHER,
                dailyLimitMinutes = 90,
                curfewEnabled = false,
                curfewStartMinutes = 23 * 60,
                curfewEndMinutes = 6 * 60 + 30,
                autoBlockEnabled = false
            )
        )

        fun defaultQuotes(): List<QuoteEntity> = listOf(
            QuoteEntity(text = "The cost of a thing is the amount of life you exchange for it.", author = "Henry David Thoreau", tag = "Awareness"),
            QuoteEntity(text = "Where your attention goes, your energy and future flow.", author = "Daily Practice", tag = "Focus"),
            QuoteEntity(text = "Almost everything will work again if you unplug it for a few minutes — including you.", author = "Anne Lamott", tag = "Rest"),
            QuoteEntity(text = "Discipline is choosing between what you want now and what you want most.", author = "Abraham Lincoln", tag = "Habits"),
            QuoteEntity(text = "Silence isn't empty; it is full of answers.", author = "Proverb", tag = "Mindfulness"),
            QuoteEntity(text = "Guard your morning quiet. It sets the rhythm for your entire day.", author = "Reclaim", tag = "Routine"),
            QuoteEntity(text = "A few minutes of boredom is often the doorway to deep creativity.", author = "Cal Newport", tag = "Creativity"),
            QuoteEntity(text = "Small consistent choices beat occasional heroic efforts.", author = "James Clear", tag = "Habits"),
            QuoteEntity(text = "Your phone is a tool, not your home. Put it down and live in the room.", author = "Reclaim", tag = "Balance"),
            QuoteEntity(text = "You do not have to respond to every notification to be present.", author = "Reclaim", tag = "Boundaries"),
            QuoteEntity(text = "Be here now — the scroll can wait, this moment cannot.", author = "Reclaim", tag = "Presence"),
            QuoteEntity(text = "Energy is finite. Spend your best hours on what you will remember.", author = "Reclaim", tag = "Purpose")
        )
    }
}
