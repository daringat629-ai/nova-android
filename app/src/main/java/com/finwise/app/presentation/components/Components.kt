package com.finwise.app.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.finwise.app.database.CategoryEntity
import com.finwise.app.database.TxType
import com.finwise.app.domain.BudgetStatus
import com.finwise.app.presentation.theme.ExpenseColor
import com.finwise.app.presentation.theme.IncomeColor
import com.finwise.app.presentation.theme.WarningColor
import com.finwise.app.presentation.viewmodel.TxItem
import com.finwise.app.utils.CategoryIcons
import com.finwise.app.utils.Dates
import com.finwise.app.utils.Money

@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val m = modifier.fillMaxWidth()
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    if (onClick != null) Card(onClick = onClick, modifier = m, shape = RoundedCornerShape(20.dp), colors = colors) { Column(Modifier.padding(16.dp), content = content) }
    else Card(modifier = m, shape = RoundedCornerShape(20.dp), colors = colors) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun CategoryBadge(category: CategoryEntity?, size: Int = 40) {
    val color = Color(category?.color ?: 0xFF9E9E9E)
    Box(Modifier.size(size.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icon(CategoryIcons.get(category?.icon ?: "other"), null, tint = color, modifier = Modifier.size((size * 0.55).dp))
    }
}

@Composable
fun TransactionRow(item: TxItem, onClick: () -> Unit) {
    val income = item.tx.type == TxType.INCOME
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        CategoryBadge(item.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.category?.name ?: "Без категории", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(item.tx.note.takeIf { it.isNotBlank() }, Dates.short(item.tx.date)).joinToString(" · ")
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(Money.formatSigned(item.tx.amount, item.tx.currency, income), color = if (income) IncomeColor else ExpenseColor,
            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

fun statusColor(s: BudgetStatus) = when (s) { BudgetStatus.OK -> IncomeColor; BudgetStatus.WARNING -> WarningColor; BudgetStatus.EXCEEDED -> ExpenseColor }

@Composable
fun AnimatedProgress(percent: Int, color: Color, modifier: Modifier = Modifier) {
    val p by animateFloatAsState((percent.coerceIn(0, 100)) / 100f, tween(700), label = "progress")
    LinearProgressIndicator(progress = { p }, modifier = modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
        color = color, trackColor = color.copy(alpha = 0.15f), strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
}

/** Кольцевая диаграмма расходов. */
@Composable
fun DonutChart(values: List<Pair<Color, Float>>, modifier: Modifier = Modifier, center: @Composable () -> Unit = {}) {
    val anim by animateFloatAsState(1f, tween(900), label = "donut")
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.14f
            val d = size.minDimension - stroke
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            val total = values.sumOf { it.second.toDouble() }.toFloat()
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke))
            if (total <= 0f) return@Canvas
            var start = -90f
            values.forEach { (c, v) ->
                val sweep = v / total * 360f * anim
                drawArc(c, start, (sweep - 1.5f).coerceAtLeast(0.5f), false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        center()
    }
}

/** Столбчатая диаграмма доходов/расходов по месяцам. */
@Composable
fun IncomeExpenseBars(labels: List<String>, income: List<Float>, expense: List<Float>, modifier: Modifier = Modifier) {
    val anim by animateFloatAsState(1f, tween(900), label = "bars")
    val max = (income + expense).maxOrNull()?.takeIf { it > 0f } ?: 1f
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val n = labels.size.coerceAtLeast(1)
            val slot = size.width / n
            val bw = slot * 0.28f
            labels.indices.forEach { i ->
                val x = i * slot + slot / 2
                val hi = income[i] / max * size.height * anim
                val he = expense[i] / max * size.height * anim
                drawRoundRect(IncomeColor, Offset(x - bw - 2f, size.height - hi), Size(bw, hi), CornerRadius(8f, 8f))
                drawRoundRect(ExpenseColor, Offset(x + 2f, size.height - he), Size(bw, he), CornerRadius(8f, 8f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            labels.forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
}

@Composable
fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color)); Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Inbox, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun MoneyField(value: String, onChange: (String) -> Unit, label: String, currency: String, modifier: Modifier = Modifier, isError: Boolean = false) {
    OutlinedTextField(value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label) }, suffix = { Text(Money.symbol(currency)) }, singleLine = true, isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier.fillMaxWidth())
}

@Composable
fun CurrencyChips(selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Money.currencies.forEach { c -> FilterChip(selected = c == selected, onClick = { onSelect(c) }, label = { Text(c) }) }
    }
}

/** Диалог ввода суммы (лимиты, бюджет, пополнение цели). */
@Composable
fun AmountDialog(title: String, currency: String, initial: String = "", allowClear: Boolean = false,
                 onDismiss: () -> Unit, onConfirm: (java.math.BigDecimal?) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val parsed = Money.parse(text)
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = { MoneyField(text, { text = it }, "Сумма", currency, isError = text.isNotEmpty() && parsed == null) },
        confirmButton = { TextButton(enabled = parsed != null && parsed.signum() > 0, onClick = { onConfirm(parsed) }) { Text("Сохранить") } },
        dismissButton = {
            Row {
                if (allowClear) TextButton(onClick = { onConfirm(null) }) { Text("Убрать") }
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        })
}
