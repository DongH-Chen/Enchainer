plugins {
    id("java")
    application
}

group = "dev.cdh"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("com.formdev:flatlaf:3.8")
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "dev.cdh.Main"
    applicationDefaultJvmArgs = listOf("-Xmx2g")
    applicationName = "Enchainer"
}

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 25
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "dev.cdh.Main"
        attributes["Implementation-Title"] = "Enchainer"
        attributes["Implementation-Version"] = project.version
    }
}

// Self-contained runnable jar (only FlatLaf is bundled; no third-party UI toolkit).
tasks.register<Jar>("fatJar") {
    group = "distribution"
    description = "Builds a self-contained runnable jar in build/libs."
    archiveClassifier = "all"
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = "dev.cdh.Main"
        attributes["Implementation-Title"] = "Enchainer"
        attributes["Implementation-Version"] = project.version
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get().filter { it.name.endsWith(".jar") }.map { zipTree(it) }
    }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/MANIFEST.MF", "module-info.class")
    }
}

// Paints the Swing UI off-screen (no visible window) for visual checks.
tasks.register<JavaExec>("snapshot") {
    group = "verification"
    description = "Renders off-screen UI snapshots into build/snapshots."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("dev.cdh.enchainer.ui.SnapshotTool")
    args(layout.buildDirectory.dir("snapshots").get().asFile.absolutePath)
    jvmArgs("-Xmx2g")
}
