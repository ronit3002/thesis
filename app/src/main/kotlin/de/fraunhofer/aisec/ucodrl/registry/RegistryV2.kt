/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl.registry.v2

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.module.kotlin.KotlinModule
import com.fasterxml.jackson.module.kotlin.readValue
import java.io.File
import java.io.InputStream

enum class Pattern {
    @JsonProperty("dominating_guard") DOMINATING_GUARD,
    @JsonProperty("preceding_op") PRECEDING_OP,
    @JsonProperty("following_op") FOLLOWING_OP,
    @JsonProperty("not_applicable") NOT_APPLICABLE,
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class Check(
    val pattern: Pattern,
    val guard: String? = null,
    val required: List<String>? = null,
    @JsonProperty("required_from_value") val requiredFromValue: String? = null,
    val reason: String? = null,
    val note: String? = null,
    val compare: Boolean = false,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class OperationSpec(val kind: String, val description: String)

@JsonIgnoreProperties(ignoreUnknown = true)
data class DutySpec(
    @JsonProperty("default_timing") val defaultTiming: String = "after_use",
    @JsonProperty("before_use") val beforeUse: Check? = null,
    @JsonProperty("after_use") val afterUse: Check? = null,
) {
    fun forTiming(timing: String?): Check? =
        when (timing ?: defaultTiming) {
            "before_use" -> beforeUse
            "after_use" -> afterUse
            else -> null
        }
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class ActionSpec(
    val source: String,
    @JsonProperty("included_in") val includedIn: List<String> = emptyList(),
    @JsonProperty("sink_group") val sinkGroup: String? = null,
    @JsonProperty("duty_side") val dutySide: String? = null,
    val duty: DutySpec? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PositionSpec(
    val kind: String, // guard | parameter | timing | unsupported
    val checks: List<Check> = emptyList(),
    @JsonProperty("timing_values") val timingValues: Map<String, String> = emptyMap(),
    val note: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class LeftOperandSpec(
    val source: String,
    @JsonProperty("value_kind") val valueKind: String? = null,
    val default: PositionSpec,
    val positions: Map<String, PositionSpec> = emptyMap(),
) {
    fun at(position: String): PositionSpec = positions[position] ?: default
}

@JsonIgnoreProperties(ignoreUnknown = true) data class OperatorSpec(val family: String)

@JsonIgnoreProperties(ignoreUnknown = true)
data class ArtifactStateSpec(val op: String? = null, val note: String? = null)

@JsonIgnoreProperties(ignoreUnknown = true)
data class RulePartSpec(
    val enabled: Boolean = false,
    val checks: List<Check> = emptyList(),
    val note: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class Aliases(
    val actions: Map<String, String> = emptyMap(),
    @JsonProperty("left_operands") val leftOperands: Map<String, String> = emptyMap(),
    val operators: Map<String, String> = emptyMap(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class Expect(
    val actions: List<String> = emptyList(),
    val constraints: List<String> = emptyList(),
    val duties: List<String> = emptyList(),
    val parts: List<String> = emptyList(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PolicyClassSpec(val pc: String? = null, val expect: Expect)

@JsonIgnoreProperties(ignoreUnknown = true)
data class RegistryV2(
    val version: Int,
    val operations: Map<String, OperationSpec>,
    @JsonProperty("sink_groups") val sinkGroups: Map<String, List<String>>,
    val actions: Map<String, ActionSpec>,
    @JsonProperty("left_operands") val leftOperands: Map<String, LeftOperandSpec>,
    val operators: Map<String, OperatorSpec>,
    @JsonProperty("artifact_states")
    val artifactStates: Map<String, ArtifactStateSpec> = emptyMap(),
    @JsonProperty("rule_parts") val ruleParts: Map<String, RulePartSpec> = emptyMap(),
    val aliases: Aliases = Aliases(),
    @JsonProperty("policy_classes") val policyClasses: Map<String, PolicyClassSpec> = emptyMap(),
    @JsonProperty("inverse_ops") val inverseOps: Map<String, List<String>> = emptyMap(),
) {
    fun sinkOps(group: String): Set<String> =
        sinkGroups[group]?.toSet() ?: error("Unknown sink group '$group'")

    fun normalizeAction(term: String): String? = normalize(term, actions.keys, aliases.actions)

    fun normalizeLeftOperand(term: String): String? =
        normalize(term, leftOperands.keys, aliases.leftOperands)

    fun normalizeOperator(term: String): String? =
        normalize(term, operators.keys, aliases.operators)

    fun normalizeArtifactState(term: String): String? =
        normalize(term, artifactStates.keys, emptyMap())

    private fun snake(s: String) = s.replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), "_").uppercase()

    private fun normalize(
        term: String,
        known: Set<String>,
        aliasMap: Map<String, String>,
    ): String? {
        aliasMap[term]?.let {
            return it
        }
        aliasMap.entries
            .firstOrNull { it.key.equals(term, ignoreCase = true) }
            ?.let {
                return it.value
            }
        if (term in known) return term
        known
            .firstOrNull { it.equals(term, ignoreCase = true) }
            ?.let {
                return it
            }
        val local = term.substringAfterLast(':')
        listOf("idsc:" + snake(local), "odrl:$local")
            .firstOrNull { it in known }
            ?.let {
                return it
            }
        return null
    }
}

object RegistryV2Loader {
    private val mapper =
        ObjectMapper(YAMLFactory())
            .registerModule(KotlinModule.Builder().build())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)

    fun loadDefault(): RegistryV2 =
        (RegistryV2Loader::class.java.getResourceAsStream("/registry-v2.yaml")
                ?: error("registry-v2.yaml not found on classpath"))
            .use { load(it) }

    fun load(file: File): RegistryV2 = file.inputStream().use { load(it) }

    fun load(input: InputStream): RegistryV2 {
        val registry = mapper.readValue<RegistryV2>(input)
        val problems = validate(registry)
        require(problems.isEmpty()) {
            "Invalid registry:\n" + problems.joinToString("\n") { " - $it" }
        }
        return registry
    }

    fun validate(r: RegistryV2): List<String> {
        val problems = mutableListOf<String>()
        val ops = r.operations.keys

        fun checkCheck(where: String, c: Check) {
            c.guard?.let { if (it !in ops) problems += "$where: undeclared guard '$it'" }
            c.required?.filter { it !in ops }?.forEach { problems += "$where: undeclared op '$it'" }
            when (c.pattern) {
                Pattern.DOMINATING_GUARD ->
                    if (c.guard == null) problems += "$where: dominating_guard needs 'guard'"
                Pattern.PRECEDING_OP,
                Pattern.FOLLOWING_OP ->
                    if (c.required == null && c.requiredFromValue == null)
                        problems += "$where: needs 'required' or 'required_from_value'"
                Pattern.NOT_APPLICABLE ->
                    if (c.reason == null) problems += "$where: not_applicable needs 'reason'"
            }
        }

        r.sinkGroups.forEach { (g, list) ->
            list
                .filter { it !in ops }
                .forEach { problems += "sink group '$g': undeclared op '$it'" }
        }

        r.actions.forEach { (name, a) ->
            a.sinkGroup?.let {
                if (it !in r.sinkGroups) problems += "action $name: unknown sink_group '$it'"
            }
            a.includedIn.forEach {
                if (it !in r.actions) problems += "action $name: included_in unknown action '$it'"
            }
            a.duty?.beforeUse?.let { checkCheck("action $name.duty.before_use", it) }
            a.duty?.afterUse?.let { checkCheck("action $name.duty.after_use", it) }
        }

        r.leftOperands.forEach { (name, lo) ->
            (listOf("default" to lo.default) + lo.positions.map { it.key to it.value }).forEach {
                (pos, spec) ->
                spec.checks.forEachIndexed { i, c -> checkCheck("left_operand $name.$pos[$i]", c) }
                if (spec.kind == "guard" && spec.checks.isEmpty())
                    problems += "left_operand $name.$pos: guard without checks"
            }
        }

        r.artifactStates.forEach { (name, s) ->
            s.op?.let { if (it !in ops) problems += "artifact_state $name: undeclared op '$it'" }
        }

        r.ruleParts.forEach { (name, p) ->
            p.checks.forEachIndexed { i, c -> checkCheck("rule_part $name[$i]", c) }
        }

        r.aliases.actions.forEach { (k, v) ->
            if (v !in r.actions) problems += "alias action '$k' -> unknown '$v'"
        }
        r.aliases.leftOperands.forEach { (k, v) ->
            if (v !in r.leftOperands) problems += "alias left_operand '$k' -> unknown '$v'"
        }
        r.aliases.operators.forEach { (k, v) ->
            if (v !in r.operators) problems += "alias operator '$k' -> unknown '$v'"
        }

        r.policyClasses.forEach { (name, pc) ->
            (pc.expect.actions + pc.expect.duties).forEach {
                if (it !in r.actions) problems += "policy_class $name: unknown action '$it'"
            }
            pc.expect.constraints.forEach {
                if (it !in r.leftOperands)
                    problems += "policy_class $name: unknown left operand '$it'"
            }
            pc.expect.parts.forEach {
                if (it !in r.ruleParts) problems += "policy_class $name: unknown rule part '$it'"
            }
        }

        r.inverseOps.forEach { (op, inverses) ->
            if (op !in ops) problems += "inverse_ops: undeclared op '$op'"
            inverses
                .filter { it !in ops }
                .forEach { problems += "inverse_ops: undeclared op '$it'" }
        }
        return problems
    }
}
