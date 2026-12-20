package com.finwise.app.data

import com.finwise.app.database.CategoryEntity
import com.finwise.app.database.TransactionEntity
import com.finwise.app.database.TxType
import java.time.LocalDate

object CsvExporter {
    fun export(txs: List<TransactionEntity>, cats: List<CategoryEntity>): String {
        val names = cats.associate { it.id to it.name }
        val sb = StringBuilder("\uFEFF") // BOM, чтобы Excel правильно открыл кириллицу
        sb.append("Дата;Тип;Категория;Сумма;Валюта;Описание\n")
        txs.sortedBy { it.date }.forEach { t ->
            sb.append(LocalDate.ofEpochDay(t.date)).append(';')
                .append(if (t.type == TxType.INCOME) "Доход" else "Расход").append(';')
                .append(esc(names[t.categoryId] ?: "")).append(';')
                .append(t.amount.toPlainString()).append(';')
                .append(t.currency).append(';')
                .append(esc(t.note)).append('\n')
        }
        return sb.toString()
    }
    private fun esc(s: String) = if (s.any { it == ';' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}
