package com.finwise.app.data

import com.finwise.app.database.*
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/** Резервная копия в JSON (org.json встроен в Android). */
object BackupManager {
    private const val VERSION = 1

    fun toJson(d: BackupData): String = JSONObject().apply {
        put("version", VERSION)
        put("categories", JSONArray(d.categories.map { c -> JSONObject().apply {
            put("id", c.id); put("name", c.name); put("type", c.type.name); put("icon", c.icon)
            put("color", c.color); put("limit", c.limitAmount?.toPlainString() ?: JSONObject.NULL); put("group", c.budgetGroup.name) } }))
        put("transactions", JSONArray(d.transactions.map { t -> JSONObject().apply {
            put("id", t.id); put("type", t.type.name); put("amount", t.amount.toPlainString()); put("currency", t.currency)
            put("categoryId", t.categoryId); put("date", t.date); put("note", t.note); put("recurringId", t.recurringId ?: JSONObject.NULL) } }))
        put("goals", JSONArray(d.goals.map { g -> JSONObject().apply {
            put("id", g.id); put("name", g.name); put("target", g.target.toPlainString()); put("saved", g.saved.toPlainString())
            put("currency", g.currency); put("monthly", g.monthlyContribution.toPlainString()); put("createdAt", g.createdAt) } }))
        put("recurring", JSONArray(d.recurring.map { r -> JSONObject().apply {
            put("id", r.id); put("title", r.title); put("type", r.type.name); put("amount", r.amount.toPlainString())
            put("currency", r.currency); put("categoryId", r.categoryId); put("day", r.dayOfMonth); put("start", r.startMonth)
            put("last", r.lastGeneratedMonth ?: JSONObject.NULL); put("remind", r.remind); put("active", r.active) } }))
    }.toString(2)

    fun fromJson(s: String): BackupData {
        val o = JSONObject(s)
        fun JSONObject.strOrNull(k: String) = if (isNull(k)) null else getString(k)
        fun <T> JSONArray.mapObj(f: (JSONObject) -> T) = (0 until length()).map { f(getJSONObject(it)) }
        return BackupData(
            categories = o.getJSONArray("categories").mapObj { CategoryEntity(it.getLong("id"), it.getString("name"),
                TxType.valueOf(it.getString("type")), it.getString("icon"), it.getLong("color"),
                it.strOrNull("limit")?.let(::BigDecimal), BudgetGroup.valueOf(it.optString("group", "NEED"))) },
            transactions = o.getJSONArray("transactions").mapObj { TransactionEntity(it.getLong("id"), TxType.valueOf(it.getString("type")),
                BigDecimal(it.getString("amount")), it.getString("currency"), it.getLong("categoryId"), it.getLong("date"),
                it.optString("note"), if (it.isNull("recurringId")) null else it.getLong("recurringId")) },
            goals = o.getJSONArray("goals").mapObj { GoalEntity(it.getLong("id"), it.getString("name"), BigDecimal(it.getString("target")),
                BigDecimal(it.getString("saved")), it.getString("currency"), BigDecimal(it.getString("monthly")), it.getLong("createdAt")) },
            recurring = o.getJSONArray("recurring").mapObj { RecurringEntity(it.getLong("id"), it.getString("title"), TxType.valueOf(it.getString("type")),
                BigDecimal(it.getString("amount")), it.getString("currency"), it.getLong("categoryId"), it.getInt("day"), it.getString("start"),
                it.strOrNull("last"), it.getBoolean("remind"), it.getBoolean("active")) },
        )
    }
}
