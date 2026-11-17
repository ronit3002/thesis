plugins { id("buildlogic.kotlin-application-conventions") }

dependencies {
    implementation(kotlin("reflect"))

    api(libs.bundles.cpg) { isChanging = true }
    implementation(libs.cpg.neo4j) { isChanging = true }

    implementation(libs.clikt)
    implementation("de.fraunhofer.aisec:cpg-analysis:RONIT-LOCAL")
    implementation("com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:2.17.2")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.17.2")
}

application { mainClass = "de.fraunhofer.aisec.ucodrl.MainKt" }
