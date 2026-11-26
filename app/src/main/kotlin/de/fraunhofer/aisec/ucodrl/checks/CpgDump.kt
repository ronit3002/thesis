/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.checks

import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.cpg.graph.*
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation

private fun Node.startLine() = location?.region?.startLine ?: 0

private fun Node.pos() = location?.region?.let { "${it.startLine}:${it.startColumn}" } ?: "-"

fun dumpEog(result: TranslationResult) {
    result.nodes
        .filter { it.nextEOG.isNotEmpty() || it.prevEOG.isNotEmpty() }
        .filter { it.location?.artifactLocation?.uri?.toString()?.endsWith(".py") == true }
        .sortedWith(compareBy({ it.startLine() }, { it.location?.region?.startColumn ?: 0 }))
        .forEach { n ->
            val succ =
                n.nextEOG.joinToString(", ") { s ->
                    val back = s.startLine() in 1 until n.startLine()
                    "${s::class.simpleName}@${s.pos()}" + if (back) " <-- BACK EDGE" else ""
                }
            println(
                "${n.pos().padEnd(7)} ${n::class.simpleName?.padEnd(24)} " +
                    "'${n.code?.take(28)?.replace("\n", " ")}'  ->  $succ"
            )
        }
}

fun dumpCalls(result: TranslationResult) {
    result.calls
        .sortedWith(compareBy({ it.startLine() }, { it.location?.region?.startColumn ?: 0 }))
        .forEach { c ->
            val labels = c.overlays.filterIsInstance<GenericLLMOperation>().map { it.operationName }
            val args =
                c.arguments.joinToString(" | ") { a ->
                    "'${a.code?.take(20)}' <- ${a.prevDFG.joinToString { "'" + it.code?.take(15) + "'" }}"
                }
            println("${c.pos()}  ${c.name}  labels=$labels  args: $args")
            println(
                "${c.location?.region?.startLine}:${c.location?.region?.startColumn}  ${c.name}  |  invokes=${c.invokes.map { it.name }}  labels=..."
            )
        }
}

fun dumpDecorators(result: TranslationResult) {
    result.functions.forEach { f ->
        println("${f.name}  annotations=${f.annotations.map { it.name }}")
        f.annotations.forEach { ann ->
            println("  -> members=${ann.members.map { "${it.name}=${it.value}" }}")
        }
    }
}

private fun dfgTree(
    n: Node,
    depth: Int,
    indent: String,
    seen: MutableSet<Node>,
    out: StringBuilder,
) {
    if (depth == 0) return
    for (p in n.prevDFG) {
        val again = !seen.add(p)
        out.append(
            "$indent<- ${p::class.simpleName} '${p.code?.take(30)?.replace("\n", " ")}' @${p.pos()}" +
                (if (again) " (seen)" else "") +
                "\n"
        )
        if (!again) dfgTree(p, depth - 1, "$indent    ", seen, out)
    }
}

/**
 * For every call: the functions it resolves to, what flows into its result, and into each argument.
 */
fun dumpDfg(result: TranslationResult, depth: Int = 6) {
    result.calls
        .sortedWith(compareBy({ it.startLine() }, { it.location?.region?.startColumn ?: 0 }))
        .forEach { c ->
            val targets = c.invokes.joinToString { "${it.name}@${it.pos()}" }
            println("${c.pos()}  ${c.name}  invokes=[$targets]")

            val resultTree = StringBuilder()
            dfgTree(c, depth, "      ", mutableSetOf(c), resultTree)
            if (resultTree.isNotEmpty()) print("    result:\n$resultTree")

            c.arguments.forEach { a ->
                val argTree = StringBuilder()
                dfgTree(a, depth, "      ", mutableSetOf(a), argTree)
                if (argTree.isNotEmpty()) print("    arg '${a.code?.take(20)}':\n$argTree")
            }
        }
}
