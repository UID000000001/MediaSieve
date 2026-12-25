package com.mediasieve.app.data.db

import android.content.Context
import android.os.Environment
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mediasieve.app.data.model.SwipeDirection
import java.io.File

@Database(
    entities = [
        CategoryEntity::class,
        AiAnalysisEntity::class,
        TrashEntity::class,
        OperationEntity::class,
        RecentFolderEntity::class,
        PinnedFolderEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun aiAnalysisDao(): AiAnalysisDao
    abstract fun trashDao(): TrashDao
    abstract fun operationDao(): OperationDao
    abstract fun recentFolderDao(): RecentFolderDao
    abstract fun pinnedFolderDao(): PinnedFolderDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pinned_folders` (
                        `path` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `includeSubfolders` INTEGER NOT NULL,
                        `pinnedAtMs` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`path`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_cache` ADD COLUMN `visualAnalyzed` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `ai_cache` ADD COLUMN `mlKitAnalyzed` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `ai_cache` ADD COLUMN `visualAnimeScore` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `ai_cache` ADD COLUMN `visualScreenshotScore` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `ai_cache` ADD COLUMN `visualPhotoScore` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `ai_cache` ADD COLUMN `visualTagsJoined` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mediasieve.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun defaultCategories(): List<CategoryEntity> {
            val root = Environment.getExternalStorageDirectory()
            val picBase = File(root, "Pictures/Rayline").absolutePath
            val movBase = File(root, "Movies/Rayline").absolutePath
            return listOf(
                CategoryEntity(
                    name = "照片",
                    disguisedName = "照片",
                    targetPath = "$picBase/照片",
                    iconKey = "photo_camera",
                    colorHex = 0xFF34D399,
                    createNoMedia = false,
                    isPrivate = false,
                    sortOrder = 0
                ),
                CategoryEntity(
                    name = "壁纸",
                    disguisedName = "壁纸",
                    targetPath = "$picBase/壁纸",
                    iconKey = "wallpaper",
                    colorHex = 0xFFA78BFA,
                    createNoMedia = false,
                    isPrivate = false,
                    sortOrder = 1,
                    gestureDirection = SwipeDirection.UP.name
                ),
                CategoryEntity(
                    name = "截图",
                    disguisedName = "截图",
                    targetPath = "$picBase/截图",
                    iconKey = "screenshot",
                    colorHex = 0xFF60A5FA,
                    createNoMedia = false,
                    isPrivate = false,
                    sortOrder = 2
                ),
                CategoryEntity(
                    name = "表情包",
                    disguisedName = "表情包",
                    targetPath = "$picBase/表情包",
                    iconKey = "emoji",
                    colorHex = 0xFFFBBF24,
                    createNoMedia = true,
                    isPrivate = false,
                    sortOrder = 3
                ),
                CategoryEntity(
                    name = "二次元",
                    disguisedName = "二次元",
                    targetPath = "$picBase/二次元",
                    iconKey = "palette",
                    colorHex = 0xFFF472B6,
                    createNoMedia = false,
                    isPrivate = false,
                    sortOrder = 4,
                    gestureDirection = SwipeDirection.RIGHT.name
                ),
                CategoryEntity(
                    name = "私密收藏",
                    disguisedName = "系统归档",
                    targetPath = "$picBase/.PrivateVault",
                    iconKey = "lock",
                    colorHex = 0xFFFB7185,
                    createNoMedia = true,
                    isPrivate = true,
                    sortOrder = 5,
                    gestureDirection = SwipeDirection.LEFT.name
                ),
                CategoryEntity(
                    name = "拍摄视频",
                    disguisedName = "拍摄视频",
                    targetPath = "$movBase/拍摄视频",
                    iconKey = "videocam",
                    colorHex = 0xFF2DD4BF,
                    createNoMedia = false,
                    isPrivate = false,
                    sortOrder = 6
                ),
                CategoryEntity(
                    name = "动漫",
                    disguisedName = "动漫",
                    targetPath = "$movBase/动漫",
                    iconKey = "live_tv",
                    colorHex = 0xFF818CF8,
                    createNoMedia = false,
                    isPrivate = false,
                    sortOrder = 7
                ),
                CategoryEntity(
                    name = "下载视频",
                    disguisedName = "下载视频",
                    targetPath = "$movBase/下载视频",
                    iconKey = "movie",
                    colorHex = 0xFF38BDF8,
                    createNoMedia = false,
                    isPrivate = false,
                    sortOrder = 8
                ),
                CategoryEntity(
                    name = "其他",
                    disguisedName = "其他",
                    targetPath = "$picBase/其他",
                    iconKey = "folder",
                    colorHex = 0xFF94A3B8,
                    createNoMedia = false,
                    isPrivate = false,
                    sortOrder = 9
                )
            )
        }
    }
}
