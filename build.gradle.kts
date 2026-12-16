plugins {
    id("java-library")
    id("maven-publish")
    id("signing")
}

group = "io.ltr8"
version = "1.0.2-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    // Part of the publication, not an extra: a consumer reading this API in an IDE is the audience.
    withSourcesJar()
    withJavadocJar()
}

// The Unicode data files are the ucd/ of the repository of what the ports of this library share, which
// scripts/fetch-references.sh checks out here at the commit it pins, with the stated cases HubVectorsTest reads. This
// build fetches nothing: the tables written from the files are committed, so only the generator and the tests read them.
val shared = file(".references/ltr8-unicode-identifier")
val ucd = shared.resolve("ucd")

// The generator that writes the carried tables, with the data files as its resources: a source set of its own, so
// neither is in the published jar. The tests read the files from its class path, through its parser.
val tables = sourceSets.create("tables") {
    resources {
        setSrcDirs(listOf(shared))
        include("ucd/**")
    }
}

// A source directory that is absent is an empty one to Gradle, which would run the generator and the tests as far as
// the first file they miss. Whatever reads the files fails here first, with the command that fetches them.
val requireUnicodeDataFiles = tasks.register("requireUnicodeDataFiles") {
    doLast {
        if (!ucd.isDirectory) {
            throw GradleException("The Unicode data files are not in $ucd: run scripts/fetch-references.sh")
        }
    }
}

tasks.named(tables.processResourcesTaskName) {
    dependsOn(requireUnicodeDataFiles)
}

dependencies {
    implementation("io.ltr8:ltr8-unicode-units:1.0.0")
    testImplementation(tables.output)
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    // Java 21 is the baseline whichever JDK runs the build: javac refuses a language feature or an API newer than it.
    options.release.set(21)
    // -module: javac lints a module name with a component ending in a digit, and `ltr8` is the name.
    // -serial: no ltr8 library is meant to be serialized, so none declares a serialVersionUID.
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-module", "-Xlint:-serial"))
}

tasks.withType<Javadoc> {
    options.encoding = "UTF-8"
    // Every doclint group except `missing`: an obvious accessor is clearer undocumented than wrapped in a restatement
    // of its name. Gradle has no doclint setting, so the flag rides in the key and `-quiet` is a filler value.
    (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:all,-missing", "-quiet")
}

tasks.javadoc {
    // The generated tables are public only to cross a package boundary, and the module does not export them, so
    // their sources are left out. The API's sources name them, and javadoc reads the module from the sources it is
    // given alone: the compiled classes are patched into it for those names to resolve.
    exclude("io/ltr8/unicode/identifier/data/**")
    val compiled = sourceSets.main.get().output.classesDirs
    inputs.files(compiled)
    doFirst {
        (options as StandardJavadocDocletOptions)
            .addStringOption("-patch-module", "io.ltr8.unicode.identifier=${compiled.asPath}")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
    // HubVectorsTest reads these as it runs, so a run is stale once the pin or the cases have moved.
    inputs.file("scripts/fetch-references.sh").withPropertyName("pin").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(fileTree(shared.resolve("conformance"))).withPropertyName("statedCases")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// What a parse allocates is measured in the interpreter, which allocates exactly what the bytecode does. Compiled code
// can only allocate less, and C2 removes an allocation at one call site and not at another, so a compiled figure moves
// with what was inlined. On its own task so that the rest of the suite keeps the JIT; `test` runs it.
val parseAllocation = tasks.register<Test>("parseAllocation") {
    description = "Measures what each parse of an identifier allocates, in the interpreter."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    filter { includeTestsMatching("*ParseAllocationTest") }
    jvmArgs("-Xint")
}

tasks.test {
    filter { excludeTestsMatching("*ParseAllocationTest") }
    dependsOn(parseAllocation)
}

// Each jar is redistributed on its own, the sources and the Javadoc too, so each carries the terms it is under:
// the library's, and the Unicode License's for the tables derived from Unicode's data files. The Unicode License is
// committed beside the others, so that a jar needs nothing fetched; UcdTablesTest holds it to the data files' own.
val terms = listOf("LICENSE", "NOTICE", "LICENSE-unicode.txt").map { file(it) }

tasks.withType<Jar> {
    metaInf {
        from(terms)
    }
    // A copy leaves out a file that is absent and says nothing, and a jar published without its terms stays so.
    doFirst {
        terms.filterNot { it.isFile }.forEach { throw GradleException("$it is absent, and every jar carries it") }
    }
}

tasks.register<JavaExec>("generateUnicodeTables") {
    group = "build"
    description = "Writes the carried Unicode tables, as io.ltr8.unicode.identifier.data, from every carried " +
        "version's data files."
    dependsOn(requireUnicodeDataFiles)
    classpath = tables.runtimeClasspath
    mainClass.set("io.ltr8.unicode.identifier.tables.GenerateTables")
    args(ucd, file("src/main/java/io/ltr8/unicode/identifier/data"))
}

// Maven Central takes a release as one archive laid out as a Maven repository, uploaded whole. This directory is that
// layout, so the release is published here and zipped rather than sent to a remote repository.
val centralStaging = layout.buildDirectory.dir("central-staging")

publishing {
    repositories {
        maven {
            name = "centralStaging"
            url = uri(centralStaging)
        }
    }
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            pom {
                name.set(project.name)
                description.set(
                    "Unicode identifiers and their security: UAX #31 identifier profiles, normalization forms, and " +
                        "UTS #39 identifier status, confusable skeletons and restriction levels"
                )
                url.set("https://github.com/ltr8-io/ltr8-unicode-identifier-java")
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
                developers {
                    developer {
                        name.set("David Ryan")
                        email.set("oobles@users.noreply.github.com")
                        organization.set("Litterat Pty Ltd")
                        organizationUrl.set("https://litterat.io/")
                    }
                }
                scm {
                    url.set("https://github.com/ltr8-io/ltr8-unicode-identifier-java")
                    connection.set("scm:git:https://github.com/ltr8-io/ltr8-unicode-identifier-java.git")
                    developerConnection.set("scm:git:ssh://git@github.com/ltr8-io/ltr8-unicode-identifier-java.git")
                }
                // The project's hub takes the issues of every port, so that a report is answered in each.
                issueManagement {
                    system.set("GitHub")
                    url.set("https://github.com/ltr8-io/ltr8-unicode-identifier/issues")
                }
            }
        }
    }
}

signing {
    // A key passed as a property (ORG_GRADLE_PROJECT_signingKey, ascii-armoured) serves a machine with no keyring;
    // without one the signer is the gpg on the path, so a private key need not leave its keyring.
    val signingKey = providers.gradleProperty("signingKey")
    if (signingKey.isPresent) {
        // A key with no passphrase is given the empty one: Gradle configures no signer at all for a null.
        useInMemoryPgpKeys(signingKey.get(), providers.gradleProperty("signingPassword").getOrElse(""))
    } else {
        useGpgCmd()
    }
    sign(publishing.publications["mavenJava"])
}

// Only Maven Central asks for signatures. Signing whenever a publication is published would make
// `publishToMavenLocal` need a key, on a contributor's machine and in CI.
tasks.withType<Sign>().configureEach {
    onlyIf("only the bundle for Maven Central is signed") { gradle.taskGraph.hasTask(":centralBundle") }
}

val emptyCentralStaging = tasks.register<Delete>("emptyCentralStaging") {
    delete(centralStaging)
}

// The bundle is everything in the directory, so a version published there earlier would ride along with this one.
tasks.named("publishMavenJavaPublicationToCentralStagingRepository") {
    dependsOn(emptyCentralStaging)
}

tasks.register<Zip>("centralBundle") {
    group = "publishing"
    description = "Builds the signed archive of this version that Maven Central takes as an upload."
    dependsOn("publishMavenJavaPublicationToCentralStagingRepository")
    from(centralStaging)
    // The index of a repository's versions, which Maven Central keeps itself.
    exclude("**/maven-metadata.xml*")
    destinationDirectory.set(layout.buildDirectory.dir("central"))
    archiveClassifier.set("central-bundle")
}

// Maven Central refuses a snapshot only once it is uploaded. Refusing here, before any task runs, keeps a signature
// from being made over a version that is not a release.
gradle.taskGraph.whenReady {
    if (hasTask(":centralBundle") && version.toString().endsWith("-SNAPSHOT")) {
        throw GradleException("$version is a snapshot: Maven Central takes releases only")
    }
}
