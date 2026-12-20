package com.example.hourscalendar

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DTStyle
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

private val RU = Locale("ru")
private val PL = Locale("pl", "PL")

// Цвета: тёмный графитовый фон, светло-серые окошки, приглушённый синий акцент
private val DarkBg = Color(0xFF14171B)
private val CardBg = Color(0xFFD3D6DB)
private val Ink = Color(0xFF1B1F24)
private val Muted = Color(0xFF505968)
private val Accent = Color(0xFF2F4B7C)
private val Tint = Color(0xFFAEB7C6)
private val Worked = Color(0xFFE9EBEF)
// Приглушённые оттенки для дней соседних месяцев
private val TintDim = Color(0xFFBFC6D2)
private val WorkedDim = Color(0xFFDDE0E4)
private val MutedDay = Color(0xFF6C7686)
private val Light = Color(0xFFE8EAED)
private val Danger = Color(0xFFB3261E)
private val Ok = Color(0xFF2E6B3E)

private val DM = DateTimeFormatter.ofPattern("dd.MM")
private val ADJ_KEY = Regex("^(adv|extra|recv|advin)_\\d{4}-\\d{2}-\\d{2}$")

private fun fmt(x: Double): String =
    DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(PL)).format(x)

private fun mondayOf(d: LocalDate): LocalDate =
    d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("hours", Context.MODE_PRIVATE)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Accent, onPrimary = Color.White,
                    onSurface = Ink, onSurfaceVariant = Muted
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = DarkBg, contentColor = Ink) { HoursApp(prefs) }
            }
        }
    }
}

@Composable
fun HoursApp(prefs: SharedPreferences) {
    val today = remember { LocalDate.now() }

    val hours = remember {
        mutableStateMapOf<String, Float>().apply {
            prefs.all.forEach { (k, v) -> if (k.startsWith("h_") && v is Float) put(k.removePrefix("h_"), v) }
        }
    }
    // Данные по неделям: ключи adv_, extra_, recv_ (получено на руки), advin_ (аванс входит в «получено») + понедельник недели
    val adj = remember {
        mutableStateMapOf<String, String>().apply {
            prefs.all.forEach { (k, v) -> if (v is String && ADJ_KEY.matches(k)) put(k, v) }
        }
    }
    var weekStart by remember { mutableStateOf(mondayOf(today)) }   // последняя выбранная неделя
    var weeks by remember { mutableStateOf(setOf(mondayOf(today))) } // все выбранные недели
    var ym by remember { mutableStateOf(YearMonth.from(mondayOf(today).plusDays(3))) }
    var mode by remember { mutableStateOf(prefs.getString("mode", "week") ?: "week") }
    var rate by remember { mutableStateOf(prefs.getString("rate", "") ?: "") }
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val monthMode = mode == "month"

    fun num(s: String?): Double = s?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
    fun advOf(m: LocalDate): Double = num(adj["adv_$m"])
    fun extraOf(m: LocalDate): Double = num(adj["extra_$m"])
    fun recvOf(m: LocalDate): Double = num(adj["recv_$m"])
    fun advIn(m: LocalDate): Boolean = adj["advin_$m"] == "1"
    fun store(key: String, v: String) { adj[key] = v; prefs.edit().putString(key, v).apply() }
    fun setMode(m: String) { mode = m; prefs.edit().putString("mode", m).apply() }
    fun goWeek(w: LocalDate) { weekStart = w; weeks = setOf(w); ym = YearMonth.from(w.plusDays(3)) }
    fun toggleWeek(m: LocalDate) {
        if (m in weeks) {
            weeks = weeks - m
            if (weekStart == m) weekStart = weeks.maxByOrNull { it.toEpochDay() } ?: m
        } else {
            weeks = weeks + m
            weekStart = m
        }
    }
    fun weekText(m: LocalDate): String = m.format(DM) + "–" + m.plusDays(6).format(DM)
    val sortedWeeks = weeks.sortedBy { it.toEpochDay() }

    // Период расчёта: все выбранные недели или весь отображаемый месяц
    val a = ym.atDay(1)
    val b = ym.atEndOfMonth()
    fun counted(d: LocalDate): Boolean =
        if (monthMode) !d.isBefore(a) && !d.isAfter(b) else mondayOf(d) in weeks

    var total = 0.0
    var days = 0
    hours.forEach { (k, v) ->
        val d = LocalDate.parse(k)
        if (counted(d)) { total += v; days++ }
    }

    // Недели, участвующие в расчёте: выбранные или все недели месяца (неделя относится к месяцу, где её четверг)
    val calcWeeks = ArrayList<LocalDate>()
    if (monthMode) {
        var m = mondayOf(a)
        while (!m.isAfter(b)) {
            if (YearMonth.from(m.plusDays(3)) == ym) calcWeeks.add(m)
            m = m.plusWeeks(1)
        }
    } else {
        calcWeeks.addAll(sortedWeeks)
    }
    var advV = 0.0        // все авансы
    var advSeparate = 0.0 // авансы, которые НЕ входят в «Получено на руки» (учитываются отдельно)
    var extraV = 0.0
    var recvV = 0.0
    calcWeeks.forEach { w ->
        advV += advOf(w)
        if (!advIn(w)) advSeparate += advOf(w)
        extraV += extraOf(w)
        recvV += recvOf(w)
    }
    val r = num(rate)
    val earned = total * r
    val dueTotal = earned + extraV              // заработано + доплата
    val receivedTotal = recvV + advSeparate     // на руки + аванс (если он не входит в «на руки»)
    val diff = dueTotal - receivedTotal
    val eps = 0.005
    val statusText = when { diff > eps -> "Мне должны"; diff < -eps -> "Переплата"; else -> "Расчёт произведён" }
    val statusColor = when { diff > eps -> Accent; diff < -eps -> Danger; else -> Ok }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(14.dp)
    ) {
        // Заголовок месяца
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                ym.month.getDisplayName(DTStyle.FULL_STANDALONE, RU).replaceFirstChar { it.uppercase() } + " " + ym.year,
                fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Light, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { ym = ym.minusMonths(1) }) {
                Text("‹", fontSize = 24.sp, color = Light)
            }
            TextButton(onClick = { ym = ym.plusMonths(1) }) {
                Text("›", fontSize = 24.sp, color = Light)
            }
        }

        // Календарь
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(CardBg).padding(8.dp)) {
            Row {
                Text("№", Modifier.width(30.dp), textAlign = TextAlign.Center, fontSize = 12.sp, color = Muted)
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = Muted)
                }
            }
            Spacer(Modifier.height(4.dp))
            val offset = ym.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
            val rows = (offset + ym.lengthOfMonth() + 6) / 7
            val gridStart = ym.atDay(1).minusDays(offset.toLong())
            for (row in 0 until rows) {
                val monday = gridStart.plusWeeks(row.toLong())
                val weekSel = monday in weeks
                Row(Modifier.padding(vertical = 2.dp)) {
                    // Номер недели: нажмите, чтобы выбрать неделю
                    Box(
                        Modifier.width(30.dp).height(54.dp).padding(1.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (weekSel) Accent else Color.Transparent)
                            .clickable { toggleWeek(monday) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            monday.plusDays(3).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR).toString(),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            color = if (weekSel) Color.White else Muted
                        )
                    }
                    for (col in 0 until 7) {
                        val date = monday.plusDays(col.toLong())
                        val other = YearMonth.from(date) != ym   // день соседнего месяца
                        val h = hours[date.toString()]
                        val inRange = counted(date)
                        val bg = when {
                            inRange -> if (other) TintDim else Tint
                            h != null -> if (other) WorkedDim else Worked
                            else -> Color.Transparent
                        }
                        Column(
                            Modifier.weight(1f).height(54.dp).padding(1.dp).clip(RoundedCornerShape(10.dp))
                                .background(bg).clickable { selected = date },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                date.dayOfMonth.toString(), fontSize = 15.sp,
                                fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
                                color = if (date == today) Accent else if (other) MutedDay else Ink
                            )
                            Text(
                                h?.let { fmt(it.toDouble()) } ?: "", fontSize = 11.sp,
                                fontWeight = FontWeight.Bold, color = if (other) MutedDay else Accent
                            )
                        }
                    }
                }
                // Аванс и доплата этой недели прямо под её строкой
                val advW = advOf(monday)
                val exW = extraOf(monday)
                val recW = recvOf(monday)
                if (advW != 0.0 || exW != 0.0 || recW != 0.0) {
                    val parts = listOfNotNull(
                        if (advW != 0.0) "Аванс −${fmt(advW)}" else null,
                        if (exW != 0.0) "Доплата +${fmt(exW)}" else null,
                        if (recW != 0.0) "На руки ${fmt(recW)}" else null
                    )
                    Text(
                        parts.joinToString(" · ") + " PLN",
                        modifier = Modifier.fillMaxWidth().padding(start = 30.dp, bottom = 2.dp),
                        textAlign = TextAlign.Center, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, color = Accent
                    )
                }
            }
        }

        // Итог и взаиморасчёт
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg).padding(16.dp)) {
            Text(
                if (monthMode) "Взаиморасчёт за месяц: " + ym.month.getDisplayName(DTStyle.FULL_STANDALONE, RU)
                else when (weeks.size) {
                    0 -> "Выберите неделю в календаре"
                    1 -> "Взаиморасчёт за неделю ${weekText(sortedWeeks[0])}"
                    else -> "Взаиморасчёт за выбранные недели (${weeks.size})"
                },
                color = Muted, fontSize = 14.sp
            )
            if (monthMode || weeks.isNotEmpty()) {
                Text(statusText, color = statusColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("${fmt(abs(diff))} PLN", color = Ink, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                Text("Заработано: ${fmt(earned)} PLN (${fmt(total)} ч за $days дн. × ${fmt(r)} PLN)", color = Ink, fontSize = 14.sp)
                if (extraV != 0.0) {
                    Text("Доплата: +${fmt(extraV)} PLN", color = Ink, fontSize = 14.sp)
                }
                Text("Должны всего: ${fmt(dueTotal)} PLN", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Получено всего: ${fmt(receivedTotal)} PLN (на руки ${fmt(recvV)} + аванс ${fmt(advSeparate)})",
                    color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold
                )
                if (advV - advSeparate > eps) {
                    Text(
                        "Аванс ${fmt(advV - advSeparate)} PLN уже входит в «на руки», повторно не вычитается",
                        color = Muted, fontSize = 12.sp
                    )
                }
            }
        }

        // Период, ставка, аванс и доплата
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg).padding(16.dp)) {
            Text("Период", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            val chipColors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = Accent, selectedLabelColor = Color.White
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = !monthMode, onClick = { setMode("week") }, label = { Text("Неделя") }, colors = chipColors)
                FilterChip(selected = monthMode, onClick = { setMode("month") }, label = { Text("Месяц") }, colors = chipColors)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { goWeek(weekStart.minusWeeks(1)) }, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) { Text("Предыдущая неделя", fontSize = 13.sp, textAlign = TextAlign.Center) }
                OutlinedButton(
                    onClick = { goWeek(weekStart.plusWeeks(1)) }, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) { Text("Следующая неделя", fontSize = 13.sp, textAlign = TextAlign.Center) }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = rate, onValueChange = { rate = it; prefs.edit().putString("rate", it).apply() },
                label = { Text("Ставка за час (PLN)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Text("Аванс, доплата и получено по неделям", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (sortedWeeks.isEmpty()) {
                Text("Нажмите на номер недели слева от календаря", color = Muted, fontSize = 13.sp)
            }
            sortedWeeks.forEach { w ->
                Spacer(Modifier.height(10.dp))
                Text("Неделя ${weekText(w)}", color = Muted, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = adj["adv_$w"] ?: "",
                        onValueChange = { store("adv_$w", it) },
                        label = { Text("Аванс (PLN)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = adj["extra_$w"] ?: "",
                        onValueChange = { store("extra_$w", it) },
                        label = { Text("Доплата (PLN)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = adj["recv_$w"] ?: "",
                    onValueChange = { store("recv_$w", it) },
                    label = { Text("Получено на руки (PLN)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = advIn(w), onCheckedChange = { store("advin_$w", if (it) "1" else "0") })
                    Text("Аванс уже входит в «Получено на руки»", fontSize = 13.sp)
                }
            }
        }
    }

    // Окно ввода часов
    selected?.let { date ->
        var text by remember(date) {
            mutableStateOf(
                hours[date.toString()]?.let { DecimalFormat("0.##", DecimalFormatSymbols(PL)).format(it.toDouble()) } ?: ""
            )
        }
        fun step(d: Double) {
            val v = (text.replace(',', '.').toDoubleOrNull() ?: 0.0) + d
            text = DecimalFormat("0.##", DecimalFormatSymbols(PL)).format(v.coerceIn(0.0, 24.0))
        }
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = CardBg,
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
                        }) { Text("Удалить", color = Danger) }
                    }
                    TextButton(onClick = { selected = null }) { Text("Отмена") }
                }
            }
        )
    }
}
