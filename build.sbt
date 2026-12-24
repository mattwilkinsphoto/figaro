//
// build.sbt
// Figaro SBT build script
//
// Copyright 2017 Avrom J. Pfeffer and Charles River Analytics, Inc.
// See LICENSE and FigaroAttributions.txt.
//

import sbt.{given, *}
import Keys.*
import sbtassembly.AssemblyPlugin.autoImport.*

// sbt uses this fixed ZIP-entry timestamp for package tasks. Declaring it here,
// together with sbt-assembly's stable ordering, makes the release policy explicit.
val reproducibleTimestamp = 1262304000000L
packageTimestamp := Some(reproducibleTimestamp)
assemblyRepeatableBuild := true

lazy val DetTest = config("det").extend(Test)
lazy val NonDetTest = config("nonDet").extend(Test)

// Keep Maven's hyphen in the JVM version. OSGi uses a fourth, dot-separated qualifier.
def bundleVersion(revision: String): String = {
  require(revision.matches("[0-9]+[.][0-9]+[.][0-9]+(-SNAPSHOT)?"), s"Unsupported Figaro version $revision")
  revision.replace("-SNAPSHOT", ".SNAPSHOT")
}

def readManifest(path: String, revision: String, libraryVersion: String): java.util.jar.Manifest = {
  val stream = new java.io.FileInputStream(file(path))
  val manifest = try new java.util.jar.Manifest(stream) finally stream.close()
  val headers = manifest.getMainAttributes
  headers.putValue("Bundle-Version", bundleVersion(revision))
  headers.putValue("Implementation-Version", revision)
  if (headers.getValue("Bundle-SymbolicName") == "com.cra.figaro.examples") {
    val required = "com.cra.figaro;bundle-version=\"" + bundleVersion(libraryVersion) + "\""
    headers.putValue("Require-Bundle", required + "," + headers.getValue("Require-Bundle"))
  }
  manifest
}

def legalMappings(repositoryRoot: File, converter: xsbti.FileConverter): Seq[(xsbti.HashedVirtualFileRef, String)] = Seq(
  repositoryRoot / "LICENSE" -> "META-INF/LICENSE",
  repositoryRoot / "FigaroAttributions.txt" -> "META-INF/FigaroAttributions.txt",
  repositoryRoot / "ArviZ-LICENSE.txt" -> "META-INF/ArviZ-LICENSE.txt"
).map { case (source, destination) => converter.toVirtualFile(source.toPath) -> destination }

// Read external legal/manifest inputs on each invocation; parent package tasks
// still cache using the resulting content hashes and manifest attributes.
lazy val legalSettings = Seq(
  Compile / packageBin / packageOptions := Def.uncached {
    val path = (baseDirectory.value / "META-INF" / "MANIFEST.MF").getPath
    Seq(Package.JarManifest(readManifest(path, version.value, (LocalProject("figaro") / version).value)))
  },
  Compile / packageBin / mappings ++= Def.uncached { legalMappings(baseDirectory.value.getParentFile, fileConverter.value) },
  Compile / packageSrc / mappings ++= Def.uncached { legalMappings(baseDirectory.value.getParentFile, fileConverter.value) },
  Compile / packageDoc / mappings ++= Def.uncached { legalMappings(baseDirectory.value.getParentFile, fileConverter.value) }
)

lazy val figaroSettings = Seq(
  organization := "io.github.mattwilkinsphoto",
  description := "Figaro: a language for probabilistic programming",
  version := "7.8.0",
  scalaVersion := "3.9.0",
  crossScalaVersions := Seq("3.9.0"),
  crossPaths := true,
  publishMavenStyle := true,
  homepage := Some(uri("https://github.com/mattwilkinsphoto/figaro")),
  licenses := Seq("Figaro License" -> uri("https://github.com/charles-river-analytics/figaro/blob/master/LICENSE")),
  scmInfo := Some(
    ScmInfo(
      uri("https://github.com/mattwilkinsphoto/figaro"),
      "scm:git:https://github.com/mattwilkinsphoto/figaro.git"
    )
  ),
  developers := List(
    Developer(
      id = "cra-figaro",
      name = "Figaro contributors",
      email = "figaro@cra.com",
      url = uri("https://github.com/charles-river-analytics/figaro")
    )
  ),
  Compile / scalacOptions ++= Seq(
    "-release:17",
    // Keep the repository's brace-delimited syntax without indentation semantics.
    "-no-indent",
    "-feature",
    "-deprecation",
    // Retired language/library APIs must not return through library, examples, or tests.
    "-Wconf:cat=deprecation:error",
    "-language:postfixOps"
  ),
  Compile / javacOptions ++= Seq("--release", "17")
)

lazy val root = project
  .in(file("."))
  .settings(figaroSettings)
  .settings(name := "figaro-root", publish / skip := true)
  .dependsOn(figaro, examples)
  .aggregate(figaro, examples)

lazy val figaro = project
  .in(file("Figaro"))
  .configs(DetTest, NonDetTest)
  .settings(figaroSettings)
  .settings(legalSettings)
  .settings(
    // Isolate baseline resolution without removing publishLocal's library resolver.
    mimaDependencyResolution := (compatibility / dependencyResolution).value,
    mimaPreviousArtifacts := Set("io.github.mattwilkinsphoto" %% "figaro" % "7.0.0",
      "io.github.mattwilkinsphoto" %% "figaro" % "7.1.0",
      "io.github.mattwilkinsphoto" %% "figaro" % "7.2.0",
      "io.github.mattwilkinsphoto" %% "figaro" % "7.3.0",
      "io.github.mattwilkinsphoto" %% "figaro" % "7.4.0",
      "io.github.mattwilkinsphoto" %% "figaro" % "7.4.1",
      "io.github.mattwilkinsphoto" %% "figaro" % "7.4.2",
      "io.github.mattwilkinsphoto" %% "figaro" % "7.5.0",
      "io.github.mattwilkinsphoto" %% "figaro" % "7.6.0"),
    Test / fork := true,
    Test / javaOptions += "-Xmx6G",
    Compile / run / fork := true,
    Compile / run / baseDirectory := baseDirectory.value,
    Compile / run / javaOptions += "-Xmx6G",
    Test / parallelExecution := false,
    Test / testOptions += Tests.Argument("-oD"),
    assembly / test := sbt.protocol.testing.TestResult.Empty,
    assembly / packageOptions += Package.FixedTimestamp(Some(reproducibleTimestamp)),
    assembly / assemblyJarName := s"figaro_${scalaBinaryVersion.value}-${version.value}-fat.jar",
    assembly / assemblyOption := (assembly / assemblyOption).value.withIncludeScala(false),
    assembly / assemblyMergeStrategy := {
      val previous = (assembly / assemblyMergeStrategy).value
      {
        // A classpath assembly cannot retain several dependencies' JPMS module descriptors.
        // Keep multi-release implementation classes and all dependency legal notices.
        case path if path == "module-info.class" || path.matches("META-INF/versions/[0-9]+/module-info.class") => MergeStrategy.discard
        case path => previous(path)
      }
    },
    logBuffered := false,
    libraryDependencies ++= Seq(
      "org.apache.commons" % "commons-math3" % "3.6.1",
      "org.apache.commons" % "commons-rng-simple" % "1.7",
      "io.github.argonaut-io" %% "argonaut" % "6.3.13",
      "org.scala-lang.modules" %% "scala-swing" % "3.0.0",
      "org.scala-lang.modules" %% "scala-parallel-collections" % "1.2.0",
      "org.scalatest" %% "scalatest" % "3.2.20" % Test
    )
  )
  .settings(inConfig(DetTest)(Defaults.testTasks))
  .settings(DetTest / testOptions := Seq(Tests.Argument("-l", "com.cra.figaro.test.nonDeterministic")))
  .settings(inConfig(NonDetTest)(Defaults.testTasks))
  .settings(NonDetTest / testOptions := Seq(Tests.Argument("-n", "com.cra.figaro.test.nonDeterministic")))

lazy val examples = project
  .in(file("FigaroExamples"))
  .dependsOn(figaro)
  .settings(figaroSettings)
  .settings(legalSettings)

// Isolated release tooling: never included in Figaro's runtime dependencies/POM.
// The official sbt-tasty-mima plugin is sbt 1-only; invoke its maintained core API.
lazy val compatibility = project.in(file("tools/compatibility"))
  .settings(
    externalResolvers := Seq(Resolver.mavenCentral),
    scalaVersion := "3.9.0",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "io.github.mattwilkinsphoto" %% "figaro" % "7.2.0",
      ("ch.epfl.scala" %% "tasty-mima" % "1.4.1").exclude("ch.epfl.scala", "tasty-query_3"),
      "ch.epfl.scala" %% "tasty-query" % "1.9.0"
    ),
    Compile / run / fork := true,
    Compile / run / javaOptions += "-Xmx3G"
  )

// Add the immediate released baseline without dropping the existing 7.2 gate.
lazy val compatibility73 = project.in(file("tools/compatibility73"))
  .settings(
    externalResolvers := Seq(Resolver.mavenCentral),
    scalaVersion := "3.9.0",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "io.github.mattwilkinsphoto" %% "figaro" % "7.3.0",
      ("ch.epfl.scala" %% "tasty-mima" % "1.4.1").exclude("ch.epfl.scala", "tasty-query_3"),
      "ch.epfl.scala" %% "tasty-query" % "1.9.0"
    ),
    Compile / unmanagedSources := Seq(
      file("tools/compatibility/src/main/scala/CompatibilityCheck.scala"),
      baseDirectory.value / "OldFixedBudgetClient.scala"),
    Compile / run / fork := true,
    Compile / run / javaOptions += "-Xmx3G"
  )

// Preserve older gates and compile a guided-filter client against published 7.4.0.
lazy val compatibility74 = project.in(file("tools/compatibility74"))
  .settings(
    externalResolvers := Seq(Resolver.mavenCentral),
    scalaVersion := "3.9.0",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "io.github.mattwilkinsphoto" %% "figaro" % "7.4.0",
      ("ch.epfl.scala" %% "tasty-mima" % "1.4.1").exclude("ch.epfl.scala", "tasty-query_3"),
      "ch.epfl.scala" %% "tasty-query" % "1.9.0"
    ),
    Compile / unmanagedSources := Seq(
      file("tools/compatibility/src/main/scala/CompatibilityCheck.scala"),
      baseDirectory.value / "OldGuidedClient.scala"),
    Compile / run / fork := true,
    Compile / run / javaOptions += "-Xmx3G"
  )

lazy val compatibility741 = project.in(file("tools/compatibility741"))
  .settings(
    externalResolvers := Seq(Resolver.mavenCentral),
    scalaVersion := "3.9.0",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "io.github.mattwilkinsphoto" %% "figaro" % "7.4.1",
      ("ch.epfl.scala" %% "tasty-mima" % "1.4.1").exclude("ch.epfl.scala", "tasty-query_3"),
      "ch.epfl.scala" %% "tasty-query" % "1.9.0"
    ),
    Compile / unmanagedSources := Seq(
      file("tools/compatibility/src/main/scala/CompatibilityCheck.scala"),
      file("tools/compatibility74/OldGuidedClient.scala")),
    Compile / run / fork := true,
    Compile / run / javaOptions += "-Xmx3G"
  )

lazy val compatibility742 = project.in(file("tools/compatibility742"))
  .settings(
    externalResolvers := Seq(Resolver.mavenCentral),
    scalaVersion := "3.9.0",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "io.github.mattwilkinsphoto" %% "figaro" % "7.4.2",
      ("ch.epfl.scala" %% "tasty-mima" % "1.4.1").exclude("ch.epfl.scala", "tasty-query_3"),
      "ch.epfl.scala" %% "tasty-query" % "1.9.0"
    ),
    Compile / unmanagedSources := Seq(
      file("tools/compatibility/src/main/scala/CompatibilityCheck.scala"),
      file("tools/compatibility74/OldGuidedClient.scala")),
    Compile / run / fork := true,
    Compile / run / javaOptions += "-Xmx3G"
  )

lazy val compatibility750 = project.in(file("tools/compatibility750"))
  .settings(
    externalResolvers := Seq(Resolver.mavenCentral),
    scalaVersion := "3.9.0",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "io.github.mattwilkinsphoto" %% "figaro" % "7.5.0",
      ("ch.epfl.scala" %% "tasty-mima" % "1.4.1").exclude("ch.epfl.scala", "tasty-query_3"),
      "ch.epfl.scala" %% "tasty-query" % "1.9.0"
    ),
    Compile / unmanagedSources := Seq(
      file("tools/compatibility/src/main/scala/CompatibilityCheck.scala"),
      file("tools/compatibility74/OldGuidedClient.scala")),
    Compile / run / fork := true,
    Compile / run / javaOptions += "-Xmx3G"
  )

lazy val compatibility760 = project.in(file("tools/compatibility760"))
  .settings(
    externalResolvers := Seq(Resolver.mavenCentral),
    scalaVersion := "3.9.0",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "io.github.mattwilkinsphoto" %% "figaro" % "7.6.0",
      ("ch.epfl.scala" %% "tasty-mima" % "1.4.1").exclude("ch.epfl.scala", "tasty-query_3"),
      "ch.epfl.scala" %% "tasty-query" % "1.9.0"
    ),
    Compile / unmanagedSources := Seq(
      file("tools/compatibility/src/main/scala/CompatibilityCheck.scala"),
      file("tools/compatibility74/OldGuidedClient.scala")),
    Compile / run / fork := true,
    Compile / run / javaOptions += "-Xmx3G"
  )
