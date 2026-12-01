/*
 * This file is part of the uc-odrl project.
 */
package de.fraunhofer.aisec.ucodrl

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.file
import com.github.ajalt.clikt.parameters.types.int
import de.fraunhofer.aisec.cpg.TranslationResult
import de.fraunhofer.aisec.cpg.graph.*
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept
import de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation
import de.fraunhofer.aisec.cpg.graph.functions
import de.fraunhofer.aisec.cpg.graph.namespaces
import de.fraunhofer.aisec.cpg.graph.nodes
import de.fraunhofer.aisec.cpg.graph.records
import de.fraunhofer.aisec.cpg.passes.PrepareSerialization
import de.fraunhofer.aisec.cpg.passes.concepts.LoadPersistedConcepts
import de.fraunhofer.aisec.cpg.persistence.Neo4jConnectionDefaults
import de.fraunhofer.aisec.cpg.persistence.pushToNeo4j
import de.fraunhofer.aisec.cpg.project.Project
import de.fraunhofer.aisec.cpg.query.*
import de.fraunhofer.aisec.ucodrl.registry.v2.RegistryV2Loader
import java.io.File
import java.nio.file.Paths
import kotlin.system.exitProcess
import org.slf4j.LoggerFactory

private const val S_TO_MS_FACTOR = 1000

private val log = LoggerFactory.getLogger("uc-odrl")

/**
 * uc-odrl is a CLI tool that builds a Code Property Graph (CPG) from a source code folder.
 *
 * This is the minimal first milestone: parse a folder, build the CPG in auto-mode (all default
 * language frontends present on the classpath, all default passes), print a summary, and exit.
 * Optionally persist the CPG to a Neo4j database with `--neo4j`.
 */
class UcOdrl : CliktCommand(name = "uc-odrl") {
    private val folderToScan by
        argument(
            name = "folder-to-scan",
            help = "Path to the folder (or file) containing the source code to analyze.",
        )

    private val neo4j by
        option("--neo4j", help = "Persist the CPG to a Neo4j database after analysis.").flag()

    private val neo4jHost by
        option("--neo4j-host", help = "Neo4j host (default: ${Neo4jConnectionDefaults.HOST}).")

    private val neo4jPort by
        option("--neo4j-port", help = "Neo4j port (default: ${Neo4jConnectionDefaults.PORT}).")
            .int()

    private val neo4jUser by
        option(
            "--neo4j-user",
            help = "Neo4j username (default: ${Neo4jConnectionDefaults.USERNAME}).",
        )

    private val neo4jPassword by
        option(
            "--neo4j-password",
            help = "Neo4j password (default: ${Neo4jConnectionDefaults.PASSWORD}).",
        )

    private val conceptsYaml by
        option(
            "--concepts-yaml",
            help = "Path to a YAML file containing persisted LLM concepts to load into the CPG.",
        )

    private val policyFiles by
        option(
                "--policy-file",
                help = "Policy JSON file to check against the code. Can be repeated.",
            )
            .multiple()

    private val verbose by
        option("--verbose", help = "Print the CPG summary, the parsed policy and the check plan.")
            .flag()

    private val dumpEog by
        option("--dump-eog", help = "Debug: print the EOG of the analysed code.").flag()

    private val dumpCalls by
        option(
                "--dump-calls",
                help = "Debug: print every call with its labels and argument sources.",
            )
            .flag()

    private val dumpDfg by
        option("--dump-dfg", help = "Debug: print the dfg of the analysed code.").flag()

    private val trace by
        option("--trace", help = "Debug: print what happens inside each check.").flag()

    private val dumpDecorators by option("--dump-decorators").flag()

    private val functionSummaries by
        option(
                "--function-summaries",
                help =
                    "YAML or JSON file with DFG function summaries for library calls (repeatable)",
            )
            .file(mustExist = true, canBeDir = false)
            .multiple()

    override fun run() {
        de.fraunhofer.aisec.ucodrl.checks.Trace.enabled = trace
        println("uc-odrl is starting... scanning: $folderToScan")

        val conceptsFile = conceptsYaml?.let { File(it) }
        if (conceptsFile != null && !conceptsFile.isFile) {
            log.error("Concepts YAML file not found: {}", conceptsFile.absolutePath)
            exitProcess(2)
        }

        val project =
            try {
                setupProject(folderToScan, neo4j, conceptsFile, functionSummaries)
            } catch (e: IllegalArgumentException) {
                log.error("Failed to set up project: {}", e.message)
                exitProcess(2)
            }

        val startTime = System.currentTimeMillis()
        val translationResult =
            try {
                project.analyze()
            } catch (e: Exception) {
                log.error("CPG analysis failed: {}", e.message, e)
                exitProcess(3)
            }
        val analyzingTime = System.currentTimeMillis()

        val seconds = (analyzingTime - startTime) / S_TO_MS_FACTOR
        log.info("Benchmark: analyzed code in {} s.", seconds)

        if (verbose) printSummary(translationResult, seconds)
        if (dumpEog) de.fraunhofer.aisec.ucodrl.checks.dumpEog(translationResult)
        if (dumpCalls) de.fraunhofer.aisec.ucodrl.checks.dumpCalls(translationResult)
        println()
        if (dumpDecorators) de.fraunhofer.aisec.ucodrl.checks.dumpDecorators(translationResult)
        if (dumpDfg) de.fraunhofer.aisec.ucodrl.checks.dumpDfg(translationResult)
        val registry = RegistryV2Loader.loadDefault()
        val parser = parser.ODRLParser()
        policyFiles.forEach { path ->
            val id = File(path).nameWithoutExtension
            println()
            println("--- $id ---")
            val policy = parser.parse(path)
            if (verbose) {
                policy.permissions.forEach { r ->
                    println(
                        "PARSED rule: actions=${r.actions.map { it.value }} " +
                            "constraints=${r.constraints.map { "${it.leftOperand} ${it.operator} ${it.rightOperand.map { v -> v.value }}" }} " +
                            "target=${r.target?.value}"
                    )
                }
            }
            val plan = decompose(policy, registry)
            if (verbose) {
                plan.forEach {
                    println("PLAN ${it.summary()} | value=${it.policyValue} | asset=${it.asset}")
                }
            }
            val findings = runPlan(translationResult, registry, id, plan)
            if (findings.isEmpty()) println("  no checkable parts in this policy")
            findings.forEach {
                println("  ${it.verdict}  ${it.check}  ${it.location ?: ""}  ${it.reason}")
            }
            println("  POLICY VERDICT: ${combine(findings)}")
        }

        if (neo4j) {
            val pushStart = System.currentTimeMillis()
            println()
            println("Persisting CPG to Neo4j...")
            try {
                translationResult.pushToNeo4j(
                    host = neo4jHost ?: Neo4jConnectionDefaults.HOST,
                    port = neo4jPort ?: Neo4jConnectionDefaults.PORT,
                    neo4jUsername = neo4jUser ?: Neo4jConnectionDefaults.USERNAME,
                    neo4jPassword = neo4jPassword ?: Neo4jConnectionDefaults.PASSWORD,
                )
                val pushSeconds = (System.currentTimeMillis() - pushStart) / S_TO_MS_FACTOR
                println("Neo4j persistence complete (${pushSeconds} s).")
            } catch (e: Exception) {
                log.error("Neo4j persistence failed: {}", e.message, e)
                exitProcess(4)
            }
        }
    }
}

/**
 * Parses [folder] and sets up a [Project] rooted there, in auto-mode: no explicit languages block,
 * so [Project] registers every default language frontend present on the classpath. When [withNeo4j]
 * is true, the [PrepareSerialization] pass is registered so the graph can be persisted. When
 * [conceptsFile] is non-null, the [LoadPersistedConcepts] pass is registered and configured to read
 * concepts from that file.
 *
 * @throws IllegalArgumentException if the path does not point to an existing, non-hidden file or
 *   directory.
 */
fun setupProject(
    folder: String,
    withNeo4j: Boolean = false,
    conceptsFile: File? = null,
    functionSummaries: List<File> = emptyList(),
): Project {
    val path = Paths.get(folder).toAbsolutePath().normalize()
    val file = path.toFile()
    require(file.exists() && !file.isHidden) { "Please use a correct path. It was: $path" }

    return Project.from(path) {
        if (withNeo4j || conceptsFile != null) {
            passes {
                default()
                if (withNeo4j) {
                    use<PrepareSerialization>()
                }
                if (conceptsFile != null) {
                    use<LoadPersistedConcepts>()
                }
            }
            if (conceptsFile != null || functionSummaries.isNotEmpty()) {
                translation { builder ->
                    if (conceptsFile != null) {
                        builder.configurePass(
                            LoadPersistedConcepts::class,
                            LoadPersistedConcepts.Configuration(conceptFiles = listOf(conceptsFile)),
                        )
                    }
                    if (functionSummaries.isNotEmpty()) {
                        builder.registerFunctionSummaries(*functionSummaries.toTypedArray())
                    }
                }
            }
        }
    }
}

/** Prints a human-readable summary of [result] to stdout. */
private fun printSummary(result: TranslationResult, seconds: Long) {
    val components = result.components
    val languages = result.usedLanguages.map { it.name.toString() }.sorted()
    val functions = result.functions
    val records = result.records
    val namespaces = result.namespaces
    val translationUnits = components.flatMap { it.translationUnits }

    println()
    println("--- CPG summary ---")
    println("Build time: ${seconds} s")
    println("Components: ${components.size}")
    components.forEach { c ->
        println("  - ${c.name} (${c.translationUnits.size} translation units)")
    }
    println("Languages (${languages.size}): ${languages.joinToString { it }}")
    println("Translation units: ${translationUnits.size}")
    println("Translated files: ${result.translatedFiles.size}")
    println("Functions: ${functions.size}")
    println("Records: ${records.size}")
    println("Namespaces: ${namespaces.size}")

    val concepts = result.nodes.flatMap { it.overlays }.filterIsInstance<GenericLLMConcept>()
    val operations = result.nodes.flatMap { it.overlays }.filterIsInstance<GenericLLMOperation>()
    if (concepts.isNotEmpty() || operations.isNotEmpty()) {
        println("--- LLM concepts ---")
        println("Concepts: ${concepts.size}")
        concepts.forEach { c -> println("  - ${c.conceptName}: ${c.description}") }
        println("Operations: ${operations.size}")
        operations.forEach { op -> println("  - ${op.operationName}: ${op.description}") }
    }
}

fun main(args: Array<String>) = UcOdrl().main(args)
