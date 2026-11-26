// ---- In the file with dataArguments / bindToAsset -------------------------------------------
// The data can also be the object a method is called on: o.write(w) writes o into w.
// import de.fraunhofer.aisec.cpg.graph.expressions.MemberCall

fun dataArguments(call: Call, asset: String?): List<Node> {
    if (asset != null) {
        val candidates = call.arguments + listOfNotNull((call as? MemberCall)?.base)
        val carrying = candidates.filter { carriesAsset(it, asset) }
        if (carrying.isNotEmpty()) return carrying
    }
    return listOfNotNull(dataArgument(call))
}

// in bindToAsset, the condition becomes:
        val base = (c as? MemberCall)?.base
        if (c.arguments.isEmpty() ||
                c.arguments.any { carriesAsset(it, asset) } ||
                (base != null && carriesAsset(base, asset)))
            relevant += c
