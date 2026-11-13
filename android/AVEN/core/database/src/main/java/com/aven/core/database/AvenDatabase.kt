package com.aven.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.aven.core.database.dao.MessageDao
import com.aven.core.database.dao.UserDao
import com.aven.core.database.entity.MessageEntity
import com.aven.core.database.entity.UserEntity

@Database(
    entities = [UserEntity::class, MessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AvenDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun messageDao(): MessageDao
}
