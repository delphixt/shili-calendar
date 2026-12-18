/*
 * AppDatabase.kt —— Room 数据库
 * 作用：App 的本地 SQLite 数据库入口，单例，全 App 共享一个实例。
 * 教学注释：数据库创建开销大，务必单例；用 synchronized 双重检查锁保证线程安全。
 */
package com.shili.calendar.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [CountdownEvent::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao

    companion object {
        @Volatile // 保证 instance 在多线程间可见
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "shili_calendar.db"      // 数据库文件名
                ).build().also { INSTANCE = it }
            }
        }
    }
}
