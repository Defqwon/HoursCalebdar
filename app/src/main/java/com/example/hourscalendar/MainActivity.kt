package com.example.hourscalendar

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import android.app.DatePickerDialog
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as DTStyle
import java.util.Locale

private val RU = Locale("ru")
private val Teal = Color(0xFF00595B)
private val Tint = Color(0xFF5FD0D0)
private val Worked = Color(0xFFC8FFFF)
private val Cyan = Color(0xFF00FFFF)
private val Ink = Color(0xFF00292B)
private val DarkBg = Color(0xFF0B1316)
private val Light = Color(0xFFE6FFFF)


private fun fmt(x: Double): String =
    DecimalFormat(
        "#,##0.##",
        DecimalFormatSymbols.getInstance(Locale("pl", "PL"))
    ).format(x) + " PLN"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("hours", Context.MODE_PRIVATE)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(primary = Teal, onPrimary = Color.White, onSurface = Ink, onSurfaceVariant = Ink)
            ) {
                Surface(Modifier.fillMaxSize(), color = DarkBg, contentColor = Ink) { HoursApp(prefs) }
            }
        }
    }
}

@Composable
fun HoursApp(prefs: SharedPreferences) {
    val ctx = LocalContext.current
    val today = remember { LocalDate.now() }

    val hours = remember {
        mutableStateMapOf<String, Float>().apply {
            prefs.all.forEach { (k, v) -> if (k.startsWith("h_") && v is Float) put(k.removePrefix("h_"), v) }
        }
    }
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var from by remember {
        mutableStateOf(prefs.getString("from", null)?.let { LocalDate.parse(it) } ?: today.withDayOfMonth(1))
    }
    var to by remember {
        mutableStateOf(prefs.getString("to", null)?.let { LocalDate.parse(it) } ?: YearMonth.now().atEndOfMonth())
    }
    var rate by remember { mutableStateOf(prefs.getString("rate", "") ?: "") }
    var cur by remember { mutableStateOf(prefs.getString("cur", "₽") ?: "₽") }
    var selected by remember { mutableStateOf<LocalDate?>(null) }

    fun setPeriod(a: LocalDate, b: LocalDate) {
        from = a; to = b
        prefs.edit().putString("from", a.toString()).putString("to", b.toString()).apply()
    }

    val a = minOf(from, to)
    val b = maxOf(from, to)
    var total = 0.0
    var days = 0
    hours.forEach { (k, v) ->
        val d = LocalDate.parse(k)
        if (!d.isBefore(a) && !d.isAfter(b)) { total += v; days++ }
    }
    val r = rate.replace(',', '.').toDoubleOrNull() ?: 0.0
    val pk = "${a}_${b}"
    var adv by remember(pk) { mutableStateOf(prefs.getString("adv_$pk", "") ?: "") }
    var extra by remember(pk) { mutableStateOf(prefs.getString("extra_$pk", "") ?: "") }
    val advV = adv.replace(',', '.').toDoubleOrNull() ?: 0.0
    val extraV = extra.replace(',', '.').toDoubleOrNull() ?: 0.0

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(14.dp)
    ) {
        // Month header
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                ym.month.getDisplayName(DTStyle.FULL_STANDALONE, RU).replaceFirstChar { it.uppercase() } + " " + ym.year,
                fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Light, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { ym = ym.minusMonths(1) }) { Text("‹", fontSize = 24.sp, color = Light) }
            TextButton(onClick = { ym = ym.plusMonths(1) }) { Text("›", fontSize = 24.sp, color = Light) }
        }

        // Calendar
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Cyan).padding(8.dp)) {
            Row {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = Color(0xFF1D5F61))
                }
            }
            Spacer(Modifier.height(4.dp))
            val offset = ym.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
            val cells = offset + ym.lengthOfMonth()
            val rows = (cells + 6) / 7
            for (row in 0 until rows) {
                Row(Modifier.padding(vertical = 2.dp)) {
                    for (col in 0 until 7) {
                        val day = row * 7 + col - offset + 1
                        if (day < 1 || day > ym.lengthOfMonth()) {
                            Spacer(Modifier.weight(1f).height(54.dp))
                        } else {
                            val date = ym.atDay(day)
                            val h = hours[date.toString()]
                            val inRange = !date.isBefore(a) && !date.isAfter(b)
                            val bg = when { inRange -> Tint; h != null -> Worked; else -> Color.Transparent }
                            Column(
                                Modifier.weight(1f).height(54.dp).padding(1.dp).clip(RoundedCornerShape(10.dp))
                                    .background(bg).clickable { selected = date },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    day.toString(), fontSize = 15.sp,
                                    fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
                                    color = if (date == today) Teal else Color.Black
                                )
                                Text(h?.let { fmt(it.toDouble()) } ?: "", fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold, color = Teal)
                            }
                        }
                    }
                }
            }
        }

        // Result
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Cyan).padding(16.dp)) {
            Text("К выплате за период", color = Ink, fontSize = 14.sp)
            Text(fmt(total * r - advV + extraV) + " " + cur, color = Ink, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
            Text("Начислено: ${fmt(total * r)} $cur (${fmt(total)} ч за $days дн. × ${fmt(r)})", color = Ink, fontSize = 14.sp)
            if (advV != 0.0 || extraV != 0.0) {
                Text("Аванс −${fmt(advV)}, доплата +${fmt(extraV)}", color = Ink, fontSize = 14.sp)
            }
        }

        // Period + rate
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Cyan).padding(16.dp)) {
            Text("Период и ставка", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick = {
                    val s = today.minusDays((today.dayOfWeek.value - 1).toLong()); setPeriod(s, s.plusDays(6))
                }, label = { Text("Неделя") })
                AssistChip(onClick = {
                    setPeriod(today.withDayOfMonth(1), YearMonth.from(today).atEndOfMonth())
                }, label = { Text("Месяц") })
                AssistChip(onClick = {
                    val p = YearMonth.from(today).minusMonths(1); setPeriod(p.atDay(1), p.atEndOfMonth())
                }, label = { Text("Прошлый") })
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = {
                    DatePickerDialog(ctx, { _, y, m, d -> setPeriod(LocalDate.of(y, m + 1, d), to) },
                        from.year, from.monthValue - 1, from.dayOfMonth).show()
                }, Modifier.weight(1f)) { Text("С: " + from.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))) }
                OutlinedButton(onClick = {
                    DatePickerDialog(ctx, { _, y, m, d -> setPeriod(from, LocalDate.of(y, m + 1, d)) },
                        to.year, to.monthValue - 1, to.dayOfMonth).show()
                }, Modifier.weight(1f)) { Text("По: " + to.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = rate, onValueChange = { rate = it; prefs.edit().putString("rate", it).apply() },
                    label = { Text("Ставка за час") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(2f)
                )
                OutlinedTextField(
                    value = cur, onValueChange = { cur = it.take(4); prefs.edit().putString("cur", cur).apply() },
                    label = { Text("Валюта") }, singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = adv, onValueChange = { adv = it; prefs.edit().putString("adv_$pk", it).apply() },
                    label = { Text("Аванс") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = extra, onValueChange = { extra = it; prefs.edit().putString("extra_$pk", it).apply() },
                    label = { Text("Доплата") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Day dialog
    selected?.let { date ->
        var text by remember(date) { mutableStateOf(hours[date.toString()]?.let { fmt(it.toDouble()).replace(" ", "").replace('\u00A0', ' ').replace(" ", "") } ?: "") }
        fun step(d: Double) {
            val v = (text.replace(',', '.').toDoubleOrNull() ?: 0.0) + d
            text = DecimalFormat("0.##", DecimalFormatSymbols(RU)).format(v.coerceIn(0.0, 24.0))
        }
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = Cyan,
            title = { Text(date.dayOfMonth.toString() + " " + date.month.getDisplayName(DTStyle.FULL, RU) + " " + date.year) },
            text = {
                Column {
                    OutlinedTextField(
                        value = text, onValueChange = { text = it }, label = { Text("Часы") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { step(-1.0) }) { Text("−1") }
                        TextButton(onClick = { step(-0.5) }) { Text("−0,5") }
                        TextButton(onClick = { step(0.5) }) { Text("+0,5") }
                        TextButton(onClick = { step(1.0) }) { Text("+1") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = text.replace(',', '.').toFloatOrNull()
                    val k = date.toString()
                    if (v == null || v <= 0f) { hours.remove(k); prefs.edit().remove("h_$k").apply() }
                    else { val c = v.coerceAtMost(24f); hours[k] = c; prefs.edit().putFloat("h_$k", c).apply() }
                    selected = null
                }) { Text("Сохранить") }
            },
            dismissButton = {
                Row {
                    if (hours.containsKey(date.toString())) {
                        TextButton(onClick = {
                            val k = date.toString(); hours.remove(k); prefs.edit().remove("h_$k").apply(); selected = null
                        }) { Text("Удалить", color = Color(0xFFB3412F)) }
                    }
                    TextButton(onClick = { selected = null }) { Text("Отмена") }
                }
            }
        )
    }
}
