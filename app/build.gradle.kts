plugins { id("buildlogic.kotlin-application-conventions") }

dependencies {
    implementation(kotlin("reflect"))

    api(libs.bundles.cpg) { isChanging = true }
    implementation(libs.cpg.neo4j) { isChanging = true }

    implementation(libs.clikt)
}

application { mainClass = "de.fraunhofer.aisec.ucodrl.MainKt" }
