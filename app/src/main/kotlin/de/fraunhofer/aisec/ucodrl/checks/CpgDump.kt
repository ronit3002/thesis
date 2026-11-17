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
        }
}

fun dumpDecorators(result: TranslationResult) {
    result.functions.forEach { f ->
        println("${f.name}  annotations=${f.annotations.map { it.name }}")
    }
}
