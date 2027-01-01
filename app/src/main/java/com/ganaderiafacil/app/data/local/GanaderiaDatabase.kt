package com.ganaderiafacil.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ganaderiafacil.app.data.local.dao.AnimalDao
import com.ganaderiafacil.app.data.local.dao.CorralDao
import com.ganaderiafacil.app.data.local.dao.OperationDao
import com.ganaderiafacil.app.data.local.dao.RentalDao
import com.ganaderiafacil.app.data.local.dao.SyncQueueDao
import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.data.local.entity.OperationAnimalEntity
import com.ganaderiafacil.app.data.local.entity.OperationEntity
import com.ganaderiafacil.app.data.local.entity.RentalEntity
import com.ganaderiafacil.app.data.local.entity.SyncQueueEntity

@Database(
    entities = [
        CorralEntity::class,
        AnimalEntity::class,
        OperationEntity::class,
        OperationAnimalEntity::class,
        RentalEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class GanaderiaDatabase : RoomDatabase() {
    abstract fun corralDao(): CorralDao
    abstract fun animalDao(): AnimalDao
    abstract fun operationDao(): OperationDao
    abstract fun rentalDao(): RentalDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        private const val DB_NAME = "ganaderia_facil.db"

        fun create(context: Context): GanaderiaDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                GanaderiaDatabase::class.java,
                DB_NAME
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        val now = System.currentTimeMillis()
                        db.execSQL(
                            "INSERT OR IGNORE INTO corrals (id, name, sort_order, created_at) VALUES ('COR-DEFAULT-1', 'Corral 1', 1, $now)"
                        )
                        db.execSQL(
                            "INSERT OR IGNORE INTO corrals (id, name, sort_order, created_at) VALUES ('COR-DEFAULT-2', 'Corral grande', 2, $now)"
                        )
                    }
                })
                .build()
        }
    }
}
