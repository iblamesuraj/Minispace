package com.minispace.app

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.preferences by preferencesDataStore(name = "minispace_preferences")

@Entity(tableName = "dashboard_widgets")
data class DashboardWidget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val data: String = "",
    val orderIndex: Int = 0,
    val size: Int = 1,
    val videoAspectMode: String = "original"
)

object WidgetTypes {
    const val LOCAL_VIDEO = "LOCAL_VIDEO"
}

@Entity(tableName = "home_widget_configs")
data class HomeWidgetConfig(
    @PrimaryKey val appWidgetId: Int,
    val dashboardWidgetId: Long
)

@Dao
interface WidgetDao {
    @Query("SELECT * FROM dashboard_widgets ORDER BY orderIndex, id")
    fun observeAll(): Flow<List<DashboardWidget>>

    @Query("SELECT * FROM dashboard_widgets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DashboardWidget?

    @Insert
    suspend fun insert(widget: DashboardWidget): Long

    @Query("UPDATE dashboard_widgets SET title = :title, data = :data WHERE id = :id")
    suspend fun updateContent(id: Long, title: String, data: String): Int

    @Query("UPDATE dashboard_widgets SET size = :size WHERE id = :id")
    suspend fun updateSize(id: Long, size: Int)

    @Query("UPDATE dashboard_widgets SET videoAspectMode = :mode WHERE id = :id")
    suspend fun updateVideoAspectMode(id: Long, mode: String)

    @Query("UPDATE dashboard_widgets SET orderIndex = :orderIndex WHERE id = :id")
    suspend fun updateOrder(id: Long, orderIndex: Int)

    @Query("DELETE FROM dashboard_widgets WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface HomeWidgetConfigDao {
    @Query("SELECT * FROM home_widget_configs WHERE appWidgetId = :appWidgetId LIMIT 1")
    suspend fun getForAppWidget(appWidgetId: Int): HomeWidgetConfig?

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun save(config: HomeWidgetConfig)
}

@Database(
    entities = [DashboardWidget::class, HomeWidgetConfig::class],
    version = 3,
    exportSchema = false
)
abstract class MiniSpaceDatabase : RoomDatabase() {
    abstract fun widgetDao(): WidgetDao
    abstract fun homeWidgetConfigDao(): HomeWidgetConfigDao

    companion object {
        @Volatile private var instance: MiniSpaceDatabase? = null

        fun get(context: Context): MiniSpaceDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MiniSpaceDatabase::class.java,
                "minispace.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
        }

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE dashboard_widgets ADD COLUMN videoAspectMode TEXT NOT NULL DEFAULT 'original'"
                )
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS home_widget_configs (
                        appWidgetId INTEGER NOT NULL,
                        dashboardWidgetId INTEGER NOT NULL,
                        PRIMARY KEY(appWidgetId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "UPDATE dashboard_widgets SET type = 'LOCAL_VIDEO' WHERE type = 'video'"
                )
            }
        }
    }
}

class MiniSpacePreferences(private val context: Context) {
    val darkTheme: Flow<Boolean> = context.preferences.data.map {
        it[booleanPreferencesKey("dark_theme")] ?: true
    }
    val background: Flow<Int> = context.preferences.data.map {
        it[intPreferencesKey("background")] ?: 0
    }

    suspend fun setDarkTheme(value: Boolean) {
        context.preferences.edit { it[booleanPreferencesKey("dark_theme")] = value }
    }

    suspend fun setBackground(value: Int) {
        context.preferences.edit { it[intPreferencesKey("background")] = value }
    }
}
