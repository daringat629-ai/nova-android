package com.finwise.app.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    suspend fun getAll(): List<TransactionEntity>
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?
    @Insert suspend fun insert(t: TransactionEntity): Long
    @Insert suspend fun insertAll(list: List<TransactionEntity>)
    @Update suspend fun update(t: TransactionEntity)
    @Delete suspend fun delete(t: TransactionEntity)
    @Query("DELETE FROM transactions") suspend fun deleteAll()
    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countForCategory(categoryId: Long): Int
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY type, id")
    fun observeAll(): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories") suspend fun getAll(): List<CategoryEntity>
    @Query("SELECT COUNT(*) FROM categories") suspend fun count(): Int
    @Insert suspend fun insert(c: CategoryEntity): Long
    @Insert suspend fun insertAll(list: List<CategoryEntity>)
    @Update suspend fun update(c: CategoryEntity)
    @Delete suspend fun delete(c: CategoryEntity)
    @Query("DELETE FROM categories") suspend fun deleteAll()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY id DESC")
    fun observeAll(): Flow<List<GoalEntity>>
    @Query("SELECT * FROM goals") suspend fun getAll(): List<GoalEntity>
    @Insert suspend fun insert(g: GoalEntity): Long
    @Insert suspend fun insertAll(list: List<GoalEntity>)
    @Update suspend fun update(g: GoalEntity)
    @Delete suspend fun delete(g: GoalEntity)
    @Query("DELETE FROM goals") suspend fun deleteAll()
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring ORDER BY dayOfMonth")
    fun observeAll(): Flow<List<RecurringEntity>>
    @Query("SELECT * FROM recurring") suspend fun getAll(): List<RecurringEntity>
    @Insert suspend fun insert(r: RecurringEntity): Long
    @Insert suspend fun insertAll(list: List<RecurringEntity>)
    @Update suspend fun update(r: RecurringEntity)
    @Delete suspend fun delete(r: RecurringEntity)
    @Query("DELETE FROM recurring") suspend fun deleteAll()
}
