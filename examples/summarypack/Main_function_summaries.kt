// Change to the tool (not to the CPG library): a new option that passes DFG function summaries
// to the CPG library. Add the option next to your other Clikt options (e.g. --concepts-yaml):

import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.types.file

    private val functionSummaries by option(
        "--function-summaries",
        help = "YAML or JSON file with DFG function summaries for library calls (repeatable)",
    ).file(mustExist = true, canBeDir = false).multiple()

// Then, where the TranslationConfiguration is built (TranslationConfiguration.builder() ... .build()),
// add one line before .build():

        .registerFunctionSummaries(*functionSummaries.toTypedArray())

// Without the option, the list is empty and nothing changes, so all earlier runs stay as they were.
