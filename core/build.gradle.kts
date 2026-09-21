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
