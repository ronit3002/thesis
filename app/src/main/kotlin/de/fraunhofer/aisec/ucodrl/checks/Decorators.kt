/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.checks

import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.cpg.graph.*
import de.fraunhofer.aisec.cpg.graph.declarations.Function as FunctionDecl
import de.fraunhofer.aisec.cpg.graph.expressions.Call
import de.fraunhofer.aisec.ucodrl.Verdict
import de.fraunhofer.aisec.ucodrl.hasOp

/** Label of the call inside a decorator that hands over to the decorated function. */
const val PROCEED_OP = "Proceed"

/**
 * Result of the decorator step for one sink. verdict = SATISFIED: a checked decorator guards the
 * sink. verdict = UNDECIDABLE: a decorator could be a guard, but it is ambiguous (name not unique,
 * search cut off, argument not constant). verdict = null: no decorator helps, the normal check
 * decides.
 *
 * Like an unlabelled call, a decorator that cannot be checked as a guard (definition not in the
 * analysed code, no call labelled Proceed in it) does not count as a guard. It is only noted.
 */
data class DecoratorOutcome(val verdict: Verdict?, val reason: String)

/** The functions that contain [node], from the innermost to the outermost. */
fun enclosingFunctions(node: Node): List<FunctionDecl> {
    val out = mutableListOf<FunctionDecl>()
    var n: Node? = node.astParent
    while (n != null) {
        if (n is FunctionDecl) out += n
        n = n.astParent
    }
    return out
}

/** Does a guard run before the handover call inside the decorator, on all paths? */
private fun proceedVerdict(
    result: TranslationResult,
    proceed: Call,
    guardOps: Set<String>,
): Pair<Verdict, String> {
    val r = eogReach(proceed, forward = false, blocks = { it.hasOp(guardOps) })
    if (!r.complete) return Verdict.UNDECIDABLE to "search inside the decorator was cut off"
    if (!r.blockReached || r.unblockedEnd)
        return Verdict.VIOLATED to "the decorator does not check $guardOps on all paths"
    val reaching =
        result.calls.filter { g ->
            g.hasOp(guardOps) &&
                eogReach(g, forward = true, blocks = { it === proceed }).blockReached
        }
    if (reaching.isNotEmpty() && reaching.all { guardIgnored(it) })
        return Verdict.VIOLATED to "the decorator calls $guardOps but ignores the result"
    return Verdict.SATISFIED to "the decorator checks $guardOps before the function runs"
}

/** Check of one decorator definition: every handover inside it must be guarded. */
private fun decoratorVerdict(
    result: TranslationResult,
    definition: FunctionDecl,
    guardOps: Set<String>,
): Pair<Verdict, String> {
    val proceeds =
        result.calls.filter { it.hasOp(setOf(PROCEED_OP)) && definition in enclosingFunctions(it) }
    if (proceeds.isEmpty())
        return Verdict.VIOLATED to
            "no call inside the decorator is labelled $PROCEED_OP, not counted as a guard"
    val verdicts = proceeds.map { proceedVerdict(result, it, guardOps) }
    return verdicts.firstOrNull { it.first == Verdict.VIOLATED }
        ?: verdicts.firstOrNull { it.first == Verdict.UNDECIDABLE }
        ?: verdicts.first()
}

/** Compares the first argument of the decorator with the value of the policy. */
private fun argumentVerdict(argument: Any?, policyValue: PolicyValue?): Pair<Verdict, String> {
    if (policyValue == null) return Verdict.SATISFIED to "no value in the policy"
    if (argument == null) return Verdict.UNDECIDABLE to "the decorator argument is not a constant"
    // assumption: the decorator checks for equality with its argument
    val bound = listOf("==" to argument)
    return if (policyValue.valueKind == "string") compareSets(policyValue, bound)
    else compareToPolicyAll(policyValue, bound, "s")
}

/**
 * Looks for a decorator that guards [sink]: on the function that contains the sink, or on a
 * function that calls it (callers are followed upwards, without telling call sites apart).
 */
fun decoratorGuard(
    result: TranslationResult,
    sink: Call,
    guardOps: Set<String>,
    policyValue: PolicyValue?,
): DecoratorOutcome {
    val start = enclosingFunctions(sink).firstOrNull() ?: return DecoratorOutcome(null, "")
    val seen = mutableSetOf<FunctionDecl>()
    val queue = ArrayDeque(listOf(start))
    val notes = mutableListOf<String>()
    var undecidable = false

    while (queue.isNotEmpty()) {
        val f = queue.removeFirst()
        if (!seen.add(f)) continue

        for (ann in f.annotations) {
            val name = ann.name.localName
            val where = "decorator $name on ${f.name.localName}"
            val defs = result.functions.filter { it.name.localName == name }
            if (defs.isEmpty()) {
                notes += "$where: definition is not in the analysed code, not counted as a guard"
                continue
            }
            if (defs.size > 1) {
                notes += "$where: name is not unique"
                undecidable = true
                continue
            }
            val deco = decoratorVerdict(result, defs.single(), guardOps)
            if (deco.first != Verdict.SATISFIED) {
                notes += "$where: ${deco.second}"
                if (deco.first == Verdict.UNDECIDABLE) undecidable = true
                continue
            }
            val argument = ann.members.firstOrNull()?.value?.evaluate()
            val shown = if (argument != null) "$where($argument)" else where
            val arg = argumentVerdict(argument, policyValue)
            when (arg.first) {
                Verdict.SATISFIED ->
                    return DecoratorOutcome(Verdict.SATISFIED, "$shown: ${deco.second}")
                Verdict.UNDECIDABLE -> {
                    notes += "$shown: ${arg.second}"
                    undecidable = true
                }
                else -> notes += "$shown: ${arg.second}"
            }
        }

        result.calls
            .filter { it.invokes.contains(f) }
            .mapNotNull { enclosingFunctions(it).firstOrNull() }
            .forEach { queue.add(it) }
    }

    return DecoratorOutcome(
        if (undecidable) Verdict.UNDECIDABLE else null,
        notes.joinToString("; "),
    )
}
