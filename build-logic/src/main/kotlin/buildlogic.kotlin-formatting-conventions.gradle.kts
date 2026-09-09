import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.diffplug.spotless")
}

tasks.withType<KotlinCompile> {
    dependsOn("spotlessApply")
}

val headerWithStars = """/*
 * This file is part of the uc-odrl project.
 */
"""

spotless {
    kotlin {
        target("**/*.kt")
        ktfmt().kotlinlangStyle()
        licenseHeader(headerWithStars).yearSeparator(" - ")
    }
    kotlinGradle {
        ktfmt().kotlinlangStyle()
    }
}
