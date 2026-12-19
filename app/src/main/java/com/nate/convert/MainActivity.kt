package com.nate.convert

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime

private val DisplayFont = FontFamily(Font(R.font.display, FontWeight.SemiBold))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val night = LocalTime.now().hour.let { it < 7 || it >= 19 }
        // Light status bar icons on the sky either way (the sky is dark at the top day and night).
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            Box(Modifier.fillMaxSize()) {
                SkyBackground(night, Modifier.fillMaxSize())
                ConverterScreen(if (night) NightFrost else DayFrost)
            }
        }
    }
}

/** Remembers the last category, units and number between launches. */
private class Prefs(context: Context) {
    private val p = context.getSharedPreferences("convert", Context.MODE_PRIVATE)
    var category: Category
        get() = p.getString("cat", null)?.let { runCatching { Category.valueOf(it) }.getOrNull() } ?: Category.LENGTH
        set(v) { p.edit().putString("cat", v.name).apply() }
    var input: String
        get() = p.getString("input", "") ?: ""
        set(v) { p.edit().putString("input", v).apply() }

    private val defaults = mapOf(
        Category.LENGTH to ("mm" to "in"),
        Category.MASS to ("g" to "oz"),
        Category.VOLUME to ("mL" to "fl oz"),
        Category.TEMPERATURE to ("°C" to "°F"),
        Category.PRESSURE to ("psi" to "bar"),
        Category.AREA to ("cm²" to "in²"),
    )

    fun from(c: Category): Uom = find(c, p.getString("from_${c.name}", null) ?: defaults.getValue(c).first)
    fun to(c: Category): Uom = find(c, p.getString("to_${c.name}", null) ?: defaults.getValue(c).second)
    fun setUnits(c: Category, from: Uom, to: Uom) {
        p.edit().putString("from_${c.name}", from.symbol).putString("to_${c.name}", to.symbol).apply()
    }

    private fun find(c: Category, symbol: String) = UNITS.getValue(c).let { list -> list.firstOrNull { it.symbol == symbol } ?: list.first() }
}

@Composable
private fun ConverterScreen(frost: Frost) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val clipboard = LocalClipboardManager.current

    var category by remember { mutableStateOf(prefs.category) }
    var from by remember { mutableStateOf(prefs.from(category)) }
    var to by remember { mutableStateOf(prefs.to(category)) }
    var field by remember { prefs.input.let { mutableStateOf(TextFieldValue(it, TextRange(it.length))) } }

    val value = parse(field.text)
    val result = value?.let { format(convert(category, it, from, to), 7) } ?: ""

    fun copy(text: String) {
        if (text.isEmpty()) return
        clipboard.setText(AnnotatedString(text))
        // Android 13+ shows its own clipboard confirmation.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Copied $text", Toast.LENGTH_SHORT).show()
    }
    fun setText(t: String) {
        field = TextFieldValue(t, TextRange(t.length))
        prefs.input = t
    }
    fun pickCategory(c: Category) {
        category = c; prefs.category = c
        from = prefs.from(c); to = prefs.to(c)
    }
    fun pickUnits(f: Uom, t: Uom) {
        from = f; to = t; prefs.setUnits(category, f, t)
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Convert", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 4.dp))

        // Category bar: frosted strip, selected category raised.
        Row(
            Modifier
                .fillMaxWidth()
                .glass(frost, 22.dp)
                .horizontalScroll(rememberScrollState())
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Category.entries.forEach { c ->
                val sel = c == category
                Text(
                    c.title,
                    color = if (sel) frost.text else frost.subText,
                    fontSize = 14.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (sel) frost.pill else Color.Transparent)
                        .clickable { pickCategory(c) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        // Converter card
        Column(Modifier.fillMaxWidth().glass(frost, 22.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Label("From", frost)
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = field,
                    onValueChange = { v ->
                        // Digits, one decimal mark, and a leading minus only.
                        val t = v.text.replace(',', '.')
                        if (t.matches(Regex("-?\\d*\\.?\\d*"))) { field = v.copy(text = t); prefs.input = t }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(color = frost.text, fontSize = 44.sp, fontFamily = DisplayFont),
                    cursorBrush = SolidColor(frost.accent),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    decorationBox = { inner ->
                        Box {
                            if (field.text.isEmpty()) Text("0", color = frost.subText.copy(alpha = 0.5f), fontSize = 44.sp, fontFamily = DisplayFont)
                            inner()
                        }
                    },
                )
                Text(from.symbol, color = frost.subText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.size(8.dp))
                // ± for negative temperatures (many number keyboards have no minus key)
                RoundButton("±", frost) { setText(if (field.text.startsWith("-")) field.text.drop(1) else "-" + field.text) }
                Spacer(Modifier.size(6.dp))
                RoundButton("✕", frost) { setText("") }
            }
            UnitPills(category, from, frost) { pickUnits(it, to) }

            // Swap
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(1.dp).background(frost.text.copy(alpha = 0.15f)))
                Box(
                    Modifier
                        .padding(horizontal = 10.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(frost.pill)
                        .border(1.dp, frost.border, CircleShape)
                        .clickable {
                            // Carry the current result over so the number stays meaningful after the swap.
                            if (result.isNotEmpty()) setText(result)
                            pickUnits(to, from)
                        },
                    contentAlignment = Alignment.Center,
                ) { Text("⇅", color = frost.text, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                Box(Modifier.weight(1f).height(1.dp).background(frost.text.copy(alpha = 0.15f)))
            }

            Label("To  ·  tap to copy", frost)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { copy(result) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    result.ifEmpty { "0" },
                    color = if (result.isEmpty()) frost.subText.copy(alpha = 0.5f) else frost.text,
                    fontSize = 44.sp,
                    fontFamily = DisplayFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(to.symbol, color = frost.subText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
            UnitPills(category, to, frost) { pickUnits(from, it) }
        }

        // Every unit in the category at once
        if (value != null) {
            Column(Modifier.fillMaxWidth().glass(frost, 22.dp).padding(vertical = 8.dp)) {
                Label("All ${category.title.lowercase()} units  ·  tap to copy", frost, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                UNITS.getValue(category).forEach { unit ->
                    val v = format(convert(category, value, from, unit), 7)
                    Row(
                        Modifier.fillMaxWidth().clickable { copy(v) }.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(unit.name, color = frost.subText, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(v, color = frost.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(" " + unit.symbol, color = frost.subText, fontSize = 14.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Frosted glass card: see-through fill with a light edge (WeatherCast style). */
private fun Modifier.glass(frost: Frost, radius: androidx.compose.ui.unit.Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape).background(frost.card).border(1.dp, frost.border, shape)
}

@Composable
private fun Label(text: String, frost: Frost, modifier: Modifier = Modifier) {
    Text(text.uppercase(), color = frost.subText, fontSize = 12.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold, modifier = modifier)
}

@Composable
private fun RoundButton(text: String, frost: Frost, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(frost.pill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = frost.text, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun UnitPills(category: Category, selected: Uom, frost: Frost, onPick: (Uom) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        UNITS.getValue(category).forEach { unit ->
            val sel = unit == selected
            val shape = RoundedCornerShape(14.dp)
            Text(
                unit.symbol,
                color = if (sel) Color.White else frost.text,
                fontSize = 15.sp,
                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier
                    .clip(shape)
                    .background(if (sel) frost.accent.copy(alpha = 0.85f) else frost.pill)
                    .border(1.dp, if (sel) Color.Transparent else frost.border, shape)
                    .clickable { onPick(unit) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
