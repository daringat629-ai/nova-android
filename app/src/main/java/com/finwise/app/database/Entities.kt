package com.finwise.app.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal

enum class TxType { INCOME, EXPENSE }

/** Группа для правила 50/30/20: NEED — необходимое, WANT — желания, SAVING — накопления. */
enum class BudgetGroup { NEED, WANT, SAVING }

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: TxType,
    val icon: String,
    val color: Long,
    val limitAmount: BigDecimal? = null,
    val budgetGroup: BudgetGroup = BudgetGroup.NEED,
)

@Entity(tableName = "transactions", indices = [Index("date"), Index("categoryId")])
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TxType,
    val amount: BigDecimal,
    val currency: String,
    val categoryId: Long,
    /** LocalDate.toEpochDay() */
    val date: Long,
    val note: String = "",
    val recurringId: Long? = null,
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val target: BigDecimal,
    val saved: BigDecimal,
    val currency: String,
    val monthlyContribution: BigDecimal = BigDecimal.ZERO,
    val createdAt: Long,
)

@Entity(tableName = "recurring")
data class RecurringEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: TxType,
    val amount: BigDecimal,
    val currency: String,
    val categoryId: Long,
    val dayOfMonth: Int,
    /** Месяц начала, формат yyyy-MM */
    val startMonth: String,
    /** Последний месяц, за который операция уже создана, формат yyyy-MM */
    val lastGeneratedMonth: String? = null,
    val remind: Boolean = true,
    val active: Boolean = true,
)
