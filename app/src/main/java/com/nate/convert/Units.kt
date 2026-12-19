package com.nate.convert

import java.math.BigDecimal
import java.math.MathContext

/**
 * A unit, defined by how many base units one of it equals.
 * Bases: metre (length), gram (mass), millilitre (volume), pascal (pressure), square metre (area).
 * Temperature is handled separately (offsets, not just a factor).
 * US customary units throughout. Factors marked "exact" are exact by definition.
 */
data class Uom(val symbol: String, val name: String, val factor: BigDecimal)

enum class Category(val title: String) { LENGTH("Length"), MASS("Mass"), VOLUME("Volume"), TEMPERATURE("Temp"), PRESSURE("Pressure"), AREA("Area") }

private fun u(symbol: String, name: String, factor: String) = Uom(symbol, name, BigDecimal(factor))

val UNITS: Map<Category, List<Uom>> = mapOf(
    Category.LENGTH to listOf(
        u("µm", "micrometre", "0.000001"),
        u("mm", "millimetre", "0.001"),
        u("cm", "centimetre", "0.01"),
        u("m", "metre", "1"),
        u("km", "kilometre", "1000"),
        u("thou", "thou (mil)", "0.0000254"),   // exact
        u("in", "inch", "0.0254"),              // exact
        u("ft", "foot", "0.3048"),              // exact
        u("yd", "yard", "0.9144"),              // exact
        u("mi", "mile", "1609.344"),            // exact
    ),
    Category.MASS to listOf(
        u("µg", "microgram", "0.000001"),
        u("mg", "milligram", "0.001"),
        u("g", "gram", "1"),
        u("kg", "kilogram", "1000"),
        u("oz", "ounce", "28.349523125"),       // exact (avoirdupois)
        u("lb", "pound", "453.59237"),          // exact (avoirdupois)
    ),
    Category.VOLUME to listOf(
        u("µL", "microlitre", "0.001"),
        u("mL", "millilitre", "1"),
        u("L", "litre", "1000"),
        u("tsp", "US teaspoon", "4.92892159375"),   // exact
        u("tbsp", "US tablespoon", "14.78676478125"), // exact
        u("fl oz", "US fluid ounce", "29.5735295625"), // exact
        u("cup", "US cup", "236.5882365"),          // exact
        u("pt", "US pint", "473.176473"),           // exact
        u("qt", "US quart", "946.352946"),          // exact
        u("gal", "US gallon", "3785.411784"),       // exact
    ),
    Category.TEMPERATURE to listOf(
        u("°C", "Celsius", "1"),
        u("°F", "Fahrenheit", "1"),
        u("K", "kelvin", "1"),
    ),
    Category.PRESSURE to listOf(
        u("Pa", "pascal", "1"),
        u("kPa", "kilopascal", "1000"),
        u("MPa", "megapascal", "1000000"),
        u("mbar", "millibar", "100"),
        u("bar", "bar", "100000"),
        u("psi", "pound per sq inch", "6894.757293168361"), // lbf/in², from exact lb, g0 and inch
        u("atm", "atmosphere", "101325"),                  // exact
        u("torr", "torr", "133.3223684210526"),            // 101325/760
        u("mmHg", "mm of mercury", "133.322387415"),        // conventional
        u("inHg", "inch of mercury", "3386.388640341"),     // conventional, 0 °C
    ),
    Category.AREA to listOf(
        u("mm²", "square millimetre", "0.000001"),
        u("cm²", "square centimetre", "0.0001"),
        u("m²", "square metre", "1"),
        u("in²", "square inch", "0.00064516"),   // exact
        u("ft²", "square foot", "0.09290304"),   // exact
        u("acre", "acre", "4046.8564224"),       // exact (international)
    ),
)

private val MC = MathContext(20)

/** Converts [value] from [from] to [to] in [cat]. */
fun convert(cat: Category, value: BigDecimal, from: Uom, to: Uom): BigDecimal {
    if (cat != Category.TEMPERATURE) return value.multiply(from.factor, MC).divide(to.factor, MC)
    val c = when (from.symbol) {
        "°F" -> (value - BigDecimal(32)).multiply(BigDecimal(5)).divide(BigDecimal(9), MC)
        "K" -> value - BigDecimal("273.15")
        else -> value
    }
    return when (to.symbol) {
        "°F" -> c.multiply(BigDecimal(9)).divide(BigDecimal(5), MC) + BigDecimal(32)
        "K" -> c + BigDecimal("273.15")
        else -> c
    }
}

/** Display text: [sig] significant digits, no trailing zeros, never scientific notation. */
fun format(v: BigDecimal, sig: Int): String {
    if (v.signum() == 0) return "0"
    val s = v.round(MathContext(sig)).stripTrailingZeros().toPlainString()
    return if (s == "-0") "0" else s
}

/** Parses what's typed; accepts a comma as the decimal mark. Null for empty or partial input like "-" or ".". */
fun parse(text: String): BigDecimal? = text.replace(',', '.').trim().toBigDecimalOrNull()
