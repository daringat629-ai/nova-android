package com.finwise.app.data

import androidx.room.withTransaction
import com.finwise.app.database.*
import com.finwise.app.domain.RecurringScheduler
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

class FinanceRepository(private val db: FinWiseDatabase) {
    private val txDao = db.transactionDao()
    private val catDao = db.categoryDao()
    private val goalDao = db.goalDao()
    private val recDao = db.recurringDao()

    val transactions: Flow<List<TransactionEntity>> = txDao.observeAll()
    val categories: Flow<List<CategoryEntity>> = catDao.observeAll()
    val goals: Flow<List<GoalEntity>> = goalDao.observeAll()
    val recurring: Flow<List<RecurringEntity>> = recDao.observeAll()

    suspend fun seedIfEmpty() {
        if (catDao.count() == 0) catDao.insertAll(DefaultCategories.list())
    }

    suspend fun getTransaction(id: Long) = txDao.getById(id)
    suspend fun saveTransaction(t: TransactionEntity) { if (t.id == 0L) txDao.insert(t) else txDao.update(t) }
    suspend fun deleteTransaction(t: TransactionEntity) = txDao.delete(t)

    suspend fun saveCategory(c: CategoryEntity) { if (c.id == 0L) catDao.insert(c) else catDao.update(c) }
    /** Удаляет категорию, только если по ней нет операций. */
    suspend fun deleteCategory(c: CategoryEntity): Boolean {
        if (txDao.countForCategory(c.id) > 0) return false
        catDao.delete(c); return true
    }

    suspend fun saveGoal(g: GoalEntity) { if (g.id == 0L) goalDao.insert(g) else goalDao.update(g) }
    suspend fun deleteGoal(g: GoalEntity) = goalDao.delete(g)

    suspend fun saveRecurring(r: RecurringEntity) { if (r.id == 0L) recDao.insert(r) else recDao.update(r) }
    suspend fun deleteRecurring(r: RecurringEntity) = recDao.delete(r)
    suspend fun allRecurring() = recDao.getAll()

    /** Создаёт операции по регулярным платежам, срок которых уже наступил. */
    suspend fun processRecurring(today: LocalDate) = db.withTransaction {
        for (r in recDao.getAll()) {
            if (!r.active) continue
            val due = RecurringScheduler.dueDates(r, today)
            if (due.isEmpty()) continue
            due.forEach { d ->
                txDao.insert(TransactionEntity(type = r.type, amount = r.amount, currency = r.currency,
                    categoryId = r.categoryId, date = d.toEpochDay(), note = r.title, recurringId = r.id))
            }
            recDao.update(r.copy(lastGeneratedMonth = YearMonth.from(due.last()).toString()))
        }
    }

    suspend fun snapshot() = BackupData(catDao.getAll(), txDao.getAll(), goalDao.getAll(), recDao.getAll())

    suspend fun restore(data: BackupData) = db.withTransaction {
        txDao.deleteAll(); recDao.deleteAll(); goalDao.deleteAll(); catDao.deleteAll()
        catDao.insertAll(data.categories); txDao.insertAll(data.transactions)
        goalDao.insertAll(data.goals); recDao.insertAll(data.recurring)
    }
}

data class BackupData(
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val goals: List<GoalEntity>,
    val recurring: List<RecurringEntity>,
)
