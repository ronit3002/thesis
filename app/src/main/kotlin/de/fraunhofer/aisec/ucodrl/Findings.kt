/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl

import de.fraunhofer.aisec.cpg.graph.Node
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation
import de.fraunhofer.aisec.cpg.sarif.PhysicalLocation

enum class Verdict {
    SATISFIED,
    VIOLATED,
    UNDECIDABLE,
    NOT_APPLICABLE,
    UNSUPPORTED,
}

data class Finding(
    val policyId: String,
    val check: String,
    val location: PhysicalLocation?,
    val verdict: Verdict,
    val reason: String,
)

fun Node.hasOp(names: Set<String>): Boolean =
    overlays.filterIsInstance<GenericLLMOperation>().any { op ->
        names.any { it.equals(op.operationName, ignoreCase = true) }
    }

fun Node.hasAssetSource(asset: String): Boolean =
    overlays.filterIsInstance<GenericLLMOperation>().any { op ->
        op.operationName.equals("Receive", ignoreCase = true) &&
            op.properties.properties["asset"]?.rawValue?.toString() == asset
    }
