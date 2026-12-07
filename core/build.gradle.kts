plugins { id("org.jetbrains.kotlin.jvm"); id("org.jetbrains.kotlin.plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    testImplementation("junit:junit:4.13.2")
}
tasks.register<JavaExec>("replay") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.solitairevision.debug.ReplayKt")
    args(rootProject.file(providers.gradleProperty("replayFile").getOrElse("replays/example.jsonl")).absolutePath)
}
tasks.register<JavaExec>("strategyAudit") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.solitairevision.debug.StrategyAuditKt")
    args(rootProject.file(providers.gradleProperty("replayFile").get()).absolutePath,
        rootProject.file(providers.gradleProperty("auditReport").get()).absolutePath)
}
tasks.register<JavaExec>("strategyBenchmark") {
    dependsOn("testClasses")
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.solitairevision.StrategyBenchmarkKt")
    maxHeapSize = "1g"
    args(providers.gradleProperty("benchmarkStart").getOrElse("1000"),
        providers.gradleProperty("benchmarkCount").getOrElse("100"),
        rootProject.file(providers.gradleProperty("benchmarkReport").getOrElse(".tools/game-review/strategy-holdout.csv")).absolutePath,
        providers.gradleProperty("benchmarkWorkers").getOrElse("4"),
        providers.gradleProperty("benchmarkPolicy").getOrElse("information"))
}

tasks.register<JavaExec>("strategyFailureAudit") {
    dependsOn("testClasses")
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.solitairevision.StrategyFailureAuditKt")
    maxHeapSize = "1g"
    args(rootProject.file(".tools/game-review/failures").absolutePath,"6101","6115","6157")
}
