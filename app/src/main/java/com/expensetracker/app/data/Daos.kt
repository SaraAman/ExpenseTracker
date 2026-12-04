package com.expensetracker.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}

@Dao
interface ExpenseDao {
    @Transaction
    @Query("SELECT * FROM expenses ORDER BY dateMillis DESC")
    fun observeAll(): Flow<List<ExpenseWithCategory>>

    @Transaction
    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): ExpenseWithCategory?

    @Query(
        """
        SELECT c.id AS categoryId, c.name AS name, c.emoji AS emoji, c.color AS color,
               c.monthlyBudget AS monthlyBudget, IFNULL(SUM(e.amount), 0) AS total
        FROM categories c
        LEFT JOIN expenses e ON e.categoryId = c.id AND e.dateMillis BETWEEN :start AND :end
        GROUP BY c.id
        ORDER BY total DESC
        """
    )
    fun observeCategorySpend(start: Long, end: Long): Flow<List<CategorySpend>>

    @Query(
        """
        SELECT c.id AS categoryId, c.name AS name, c.emoji AS emoji, c.color AS color,
               c.monthlyBudget AS monthlyBudget, IFNULL(SUM(e.amount), 0) AS total
        FROM categories c
        LEFT JOIN expenses e ON e.categoryId = c.id AND e.dateMillis BETWEEN :start AND :end
        GROUP BY c.id
        ORDER BY total DESC
        """
    )
    suspend fun getCategorySpend(start: Long, end: Long): List<CategorySpend>

    @Transaction
    @Query("SELECT * FROM expenses WHERE dateMillis BETWEEN :start AND :end ORDER BY dateMillis DESC")
    suspend fun getBetween(start: Long, end: Long): List<ExpenseWithCategory>

    @Query("SELECT IFNULL(SUM(amount), 0) FROM expenses WHERE dateMillis BETWEEN :start AND :end")
    fun observeTotalBetween(start: Long, end: Long): Flow<Double>

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
