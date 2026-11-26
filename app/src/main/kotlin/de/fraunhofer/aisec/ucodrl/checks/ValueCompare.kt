/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.checks

import de.fraunhofer.aisec.ucodrl.Verdict
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

data class PolicyValue(
    val operator: String, // canonical registry operator, e.g. idsc:LTEQ or odrl:lteq
    val valueKind: String?, // datetime | number (from the registry's left operand)
    val values: List<String>,
    val resolvable: Boolean, // Constraint.isStaticallyResolvable
)

private data class Bound(val v: Double, val inclusive: Boolean)

private data class Interval(val lo: Bound? = null, val hi: Bound? = null)

private fun policyInterval(op: String, v: Double): Interval? =
    when (op) {
        "idsc:LT",
        "odrl:lt",
        "idsc:BEFORE" -> Interval(hi = Bound(v, false))
        "idsc:LTEQ",
        "odrl:lteq" -> Interval(hi = Bound(v, true))
        "idsc:GT",
        "odrl:gt",
        "idsc:AFTER" -> Interval(lo = Bound(v, false))
        "idsc:GTEQ",
        "odrl:gteq" -> Interval(lo = Bound(v, true))
        "idsc:EQUALS",
        "odrl:eq" -> Interval(Bound(v, true), Bound(v, true))
        else -> null
    }

private fun codeInterval(op: String, v: Double): Interval? =
    when (op) {
        "<" -> Interval(hi = Bound(v, false))
        "<=" -> Interval(hi = Bound(v, true))
        ">" -> Interval(lo = Bound(v, false))
        ">=" -> Interval(lo = Bound(v, true))
        "==" -> Interval(Bound(v, true), Bound(v, true))
        else -> null
    }

private fun lowerOk(code: Bound?, policy: Bound?): Boolean =
    when {
        policy == null -> true
        code == null -> false
        else -> code.v > policy.v || (code.v == policy.v && !(code.inclusive && !policy.inclusive))
    }

private fun upperOk(code: Bound?, policy: Bound?): Boolean =
    when {
        policy == null -> true
        code == null -> false
        else -> code.v < policy.v || (code.v == policy.v && !(code.inclusive && !policy.inclusive))
    }

private const val DAY = 86400.0
private const val MONTH_DAYS = 30.0 // convention: a month is 30 days
private const val YEAR_DAYS = 365.0 // convention: a year is 365 days

private val isoDuration =
    Regex(
        "^P(?:(\\d+(?:\\.\\d+)?)Y)?(?:(\\d+(?:\\.\\d+)?)M)?(?:(\\d+(?:\\.\\d+)?)W)?" +
            "(?:(\\d+(?:\\.\\d+)?)D)?(?:T(?:(\\d+(?:\\.\\d+)?)H)?(?:(\\d+(?:\\.\\d+)?)M)?" +
            "(?:(\\d+(?:\\.\\d+)?)S)?)?$"
    )

fun durationSeconds(text: String): Double? {
    val t = text.trim()
    val m = isoDuration.matchEntire(t) ?: return null
    if ((1..7).all { m.groups[it] == null } || t.endsWith("T")) return null
    fun part(i: Int) = m.groups[i]?.value?.toDouble() ?: 0.0
    return part(1) * YEAR_DAYS * DAY +
        part(2) * MONTH_DAYS * DAY +
        part(3) * 7 * DAY +
        part(4) * DAY +
        part(5) * 3600 +
        part(6) * 60 +
        part(7)
}

private fun durationPolicyInterval(op: String, v: Double): Interval? =
    when (op) {
        "odrl:eq",
        "idsc:EQUALS",
        "idsc:DURATION_EQ",
        "odrl:lteq",
        "idsc:LTEQ",
        "idsc:SHORTER_EQ" -> Interval(hi = Bound(v, true))
        "odrl:lt",
        "idsc:LT",
        "idsc:SHORTER" -> Interval(hi = Bound(v, false))
        else -> null
    }

private fun parseSeconds(s: String): Double? {
    val t = s.trim()
    return try {
        Instant.parse(t).epochSecond.toDouble()
    } catch (e: Exception) {
        try {
            OffsetDateTime.parse(t).toEpochSecond().toDouble()
        } catch (e: Exception) {
            try {
                LocalDate.parse(t).atStartOfDay(ZoneOffset.UTC).toEpochSecond().toDouble()
            } catch (e: Exception) {
                null
            }
        }
    }
}

private fun toNumber(value: Any?, kind: String?, unit: String): Double? =
    when (kind) {
        "datetime" ->
            when (value) {
                is Number -> if (unit == "ms") value.toDouble() / 1000.0 else value.toDouble()
                is String -> parseSeconds(value)
                else -> null
            }
        "duration" ->
            when (value) {
                is Number -> if (unit == "ms") value.toDouble() / 1000.0 else value.toDouble()
                is String -> durationSeconds(value) ?: value.trim().toDoubleOrNull()
                else -> null
            }
        else ->
            when (value) {
                is Number -> value.toDouble()
                is String -> value.trim().toDoubleOrNull()
                else -> null
            }
    }

fun compareToPolicy(
    policy: PolicyValue,
    codeOperator: String,
    codeValue: Any?,
    unit: String = "s",
): Pair<Verdict, String> = compareToPolicyAll(policy, listOf(codeOperator to codeValue), unit)

private fun intersect(a: Interval, b: Interval): Interval {
    fun lo(x: Bound?, y: Bound?): Bound? =
        when {
            x == null -> y
            y == null -> x
            x.v > y.v -> x
            y.v > x.v -> y
            else -> if (!x.inclusive) x else y
        }
    fun hi(x: Bound?, y: Bound?): Bound? =
        when {
            x == null -> y
            y == null -> x
            x.v < y.v -> x
            y.v < x.v -> y
            else -> if (!x.inclusive) x else y
        }
    return Interval(lo(a.lo, b.lo), hi(a.hi, b.hi))
}

fun compareToPolicyAll(
    policy: PolicyValue,
    bounds: List<Pair<String, Any?>>,
    unit: String = "s",
): Pair<Verdict, String> {
    if (bounds.isEmpty()) return Verdict.UNDECIDABLE to "no comparison in the code"
    if (!policy.resolvable)
        return Verdict.UNDECIDABLE to "policy value is a reference or PIP endpoint"
    if (policy.values.size != 1)
        return Verdict.UNDECIDABLE to "only single-valued constraints are compared"

    val p =
        toNumber(policy.values[0], policy.valueKind, "s")
            ?: return Verdict.UNDECIDABLE to
                "policy value '${policy.values[0]}' not readable as ${policy.valueKind ?: "number"}"
    val pi =
        (if (policy.valueKind == "duration") durationPolicyInterval(policy.operator, p)
        else policyInterval(policy.operator, p))
            ?: return Verdict.UNDECIDABLE to "policy operator ${policy.operator} not supported"

    val intervals =
        bounds.map { (op, v) ->
            val c =
                toNumber(v, policy.valueKind, unit)
                    ?: return Verdict.UNDECIDABLE to "code value '$v' not readable"
            codeInterval(op, c) ?: return Verdict.UNDECIDABLE to "code operator '$op' not supported"
        }
    val ci = intervals.reduce { a, b -> intersect(a, b) }
    val shown = bounds.joinToString(" and ") { "'${it.first} ${it.second}'" }

    return if (lowerOk(ci.lo, pi.lo) && upperOk(ci.hi, pi.hi))
        Verdict.SATISFIED to "code enforces $shown, within the policy limit"
    else
        Verdict.VIOLATED to
            "code enforces $shown, which allows more than the policy " +
                "('${policy.operator} ${policy.values[0]}')"
}

private val setOperators =
    setOf("odrl:isPartOf", "odrl:isAnyOf", "idsc:IN", "odrl:eq", "idsc:EQUALS")
private val excludingSetOperators = setOf("odrl:isNoneOf")

fun compareSets(policy: PolicyValue, bounds: List<Pair<String, Any?>>): Pair<Verdict, String> {
    if (!policy.resolvable) return Verdict.UNDECIDABLE to "policy value is a reference"
    if (policy.values.isEmpty() || policy.values.any { it.startsWith("?") })
        return Verdict.UNDECIDABLE to "policy value is a placeholder, not a concrete value"
    if (policy.operator !in setOperators && policy.operator !in excludingSetOperators)
        return Verdict.UNDECIDABLE to "policy operator ${policy.operator} not supported for sets"
    if (bounds.size != 1)
        return Verdict.UNDECIDABLE to
            "${bounds.size} comparisons on the same guard (and / or cannot be told apart)"

    val (op, v) = bounds[0]
    val code: Set<String> =
        when (op) {
            "in" ->
                (v as? List<*>)?.map { it.toString() }?.toSet()
                    ?: return Verdict.UNDECIDABLE to "collection in the code is not readable"
            "==" ->
                v?.toString()?.let { setOf(it) }
                    ?: return Verdict.UNDECIDABLE to "value in the code is not readable"
            else -> return Verdict.UNDECIDABLE to "operator '$op' does not give a finite set"
        }

    val listed = policy.values.toSet()
    if (policy.operator in excludingSetOperators) {
        val excluded = code intersect listed
        return if (excluded.isEmpty())
            Verdict.SATISFIED to
                "code lets through $code, none of them excluded by the policy ($listed)"
        else Verdict.VIOLATED to "code lets through $excluded, which the policy excludes ($listed)"
    }
    val extra = code - listed
    return if (extra.isEmpty())
        Verdict.SATISFIED to "code lets through $code, all allowed by the policy"
    else
        Verdict.VIOLATED to
            "code also lets through $extra, which the policy does not allow ($listed)"
}
