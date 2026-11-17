/*
 * This file is part of the uc-odrl project.
 */
package parser

import com.fasterxml.jackson.core.JsonToken
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.io.File

data class Policy(
    val type: String?,
    val uid: String?,
    val profile: String?,
    val creator: String?,
    val description: String?,
    val issued: String?,
    val provider: String?,
    val consumer: String?,
    val permissions: List<Rule>,
    val obligations: List<Rule>,
)

data class Rule(
    val ruleType: String,
    val target: Party?,
    val assigner: Party?,
    val assignee: Party?,
    val actions: List<Action>,
    val constraints: List<Constraint>,
    val duties: List<Duty>,
)

data class Party(val types: List<String>, val value: String?, val refinements: List<Constraint>)

data class Action(val value: String?, val refinements: List<Constraint>)

data class RightOperandValue(val value: String?, val type: String?)

data class PipEndpoint(
    val type: String?,
    val interfaceDescription: String?,
    val endpointURI: String?,
)

data class Constraint(
    val leftOperand: String?,
    val operator: String?,
    val rightOperand: List<RightOperandValue>,
    val rightOperandReference: List<RightOperandValue>,
    val unit: String?,
    val frequency: String?,
    val pipEndpoints: List<PipEndpoint>,
) {
    val isStaticallyResolvable: Boolean
        get() =
            rightOperand.isNotEmpty() && rightOperandReference.isEmpty() && pipEndpoints.isEmpty()
}

data class Duty(
    val actions: List<Action>,
    val hasPolicy: String?,
    val consentingParty: List<Party>,
    val constraints: List<Constraint>,
    val informedParty: List<Party>,
)

class ODRLParser {

    private val mapper = jacksonObjectMapper()

    fun parse(path: String): Policy {
        val root = readTreeMergingDuplicates(File(path))

        return Policy(
            type = root["@type"]?.asText(),
            uid = root["uid"]?.asText(),
            profile = root["profile"]?.asText(),
            creator = root["dc:creator"]?.asText(),
            description = root["dc:description"]?.asText(),
            issued = root["dc:issued"]?.asText(),
            provider = root["ids:provider"]?.asText(),
            consumer = root["ids:consumer"]?.asText(),
            permissions = parseRules(root, "permission"),
            obligations = parseRules(root, "obligation"),
        )
    }

    private fun parseRules(root: JsonNode, key: String): List<Rule> {
        val node = root[key] ?: return emptyList()
        val items = if (node.isArray) node.toList() else listOf(node)

        return items.map { rule ->
            Rule(
                ruleType = key,
                target = parseParty(rule["target"], valueKeys = listOf("source", "@id")),
                assigner = parseParty(rule["assigner"], valueKeys = listOf("uid", "@id")),
                assignee = parseParty(rule["assignee"], valueKeys = listOf("source", "@id")),
                actions = parseActions(rule["action"]),
                constraints = parseConstraints(rule["constraint"]),
                duties = parseDuties(rule["duty"]),
            )
        }
    }

    private fun readTreeMergingDuplicates(file: File): JsonNode {
        mapper.factory.createParser(file).use { p ->
            if (p.nextToken() != JsonToken.START_OBJECT) return mapper.readTree(file)
            val root = mapper.createObjectNode()
            while (p.nextToken() == JsonToken.FIELD_NAME) {
                val key = p.currentName()
                p.nextToken()
                val value: JsonNode = mapper.readTree(p)
                val old = root.get(key)
                if (old == null) {
                    root.set<JsonNode>(key, value)
                } else {
                    System.err.println(
                        "note: '$key' occurs several times in ${file.name}; all occurrences are read"
                    )
                    val list = if (old is ArrayNode) old else mapper.createArrayNode().add(old)
                    if (value is ArrayNode) list.addAll(value) else list.add(value)
                    root.set<JsonNode>(key, list)
                }
            }
            return root
        }
    }

    private fun parseParty(node: JsonNode?, valueKeys: List<String>): Party? {
        if (node == null) return null

        if (node.isTextual) {
            return Party(types = emptyList(), value = node.asText(), refinements = emptyList())
        }

        val types =
            node["@type"]?.let {
                if (it.isArray) it.map { t -> t.asText() } else listOf(it.asText())
            } ?: emptyList()

        var value: String? = null
        for (key in valueKeys) {
            val candidate = node[key]?.asText()
            if (candidate != null) {
                value = candidate
                break
            }
        }

        val refinements =
            node["refinement"]
                ?.let { if (it.isArray) it.toList() else listOf(it) }
                ?.map { parseConstraint(it) } ?: emptyList()

        return Party(types = types, value = value, refinements = refinements)
    }

    private fun parseActions(node: JsonNode?): List<Action> {
        if (node == null) return emptyList()
        val items = if (node.isArray) node.toList() else listOf(node)

        return items.map { item ->
            val value =
                when {
                    item.isTextual -> item.asText()
                    item["rdf:value"] != null -> item["rdf:value"]["@id"]?.asText()
                    item["@id"] != null -> item["@id"].asText()
                    else -> null
                }
            val refinements =
                item["refinement"]
                    ?.let { if (it.isArray) it.toList() else listOf(it) }
                    ?.map { parseConstraint(it) } ?: emptyList()

            Action(value = value, refinements = refinements)
        }
    }

    private fun parseConstraints(node: JsonNode?): List<Constraint> {
        if (node == null) return emptyList()
        val items = if (node.isArray) node.toList() else listOf(node)
        return items.map { parseConstraint(it) }
    }

    private fun parseConstraint(node: JsonNode): Constraint {
        return Constraint(
            leftOperand = node["leftOperand"]?.asText(),
            operator = node["operator"]?.asText(),
            rightOperand = parseRightOperandValues(node["rightOperand"]),
            rightOperandReference = parseRightOperandValues(node["rightOperandReference"]),
            unit = node["unit"]?.asText(),
            frequency = node["dc:frequency"]?.get("@id")?.asText(),
            pipEndpoints = parsePipEndpoints(node["ids:pipEndpoint"]),
        )
    }

    private fun parseRightOperandValues(node: JsonNode?): List<RightOperandValue> {
        if (node == null) return emptyList()
        val items = if (node.isArray) node.toList() else listOf(node)

        return items.map { item ->
            if (item.isTextual) {
                RightOperandValue(value = item.asText(), type = null)
            } else {
                RightOperandValue(
                    value = item["@value"]?.asText() ?: item["@id"]?.asText(),
                    type = item["@type"]?.asText(),
                )
            }
        }
    }

    private fun parsePipEndpoints(node: JsonNode?): List<PipEndpoint> {
        if (node == null) return emptyList()
        val items = if (node.isArray) node.toList() else listOf(node)

        return items.map { ep ->
            PipEndpoint(
                type = ep["@type"]?.asText(),
                interfaceDescription = ep["ids:interfaceDescription"]?.get("@value")?.asText(),
                endpointURI = ep["ids:endpointURI"]?.get("@value")?.asText(),
            )
        }
    }

    private fun parseDuties(node: JsonNode?): List<Duty> {
        if (node == null) return emptyList()
        val items = if (node.isArray) node.toList() else listOf(node)

        return items.map { duty ->
            Duty(
                actions = parseActions(duty["action"]),
                hasPolicy = parseHasPolicy(duty["hasPolicy"]),
                consentingParty = parsePartyList(duty["consentingParty"]),
                constraints = parseConstraints(duty["constraint"]),
                informedParty = parsePartyList(duty["informedParty"]),
            )
        }
    }

    private fun parsePartyList(node: JsonNode?): List<Party> {
        if (node == null) return emptyList()
        val items = if (node.isArray) node.toList() else listOf(node)
        return items.mapNotNull { parseParty(it, valueKeys = listOf("uid", "@id")) }
    }

    private fun parseHasPolicy(node: JsonNode?): String? {
        if (node == null) return null
        // hasPolicy can be a bare string reference or a nested policy object with @id/uid
        return when {
            node.isTextual -> node.asText()
            node["@id"] != null -> node["@id"].asText()
            node["uid"] != null -> node["uid"].asText()
            else -> null
        }
    }
}
