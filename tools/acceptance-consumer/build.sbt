import sbt.{given, *}
import Keys.*

scalaVersion := "3.9.0"
name := "figaro-acceptance-consumer"
publish / skip := true
libraryDependencies += "io.github.mattwilkinsphoto" %% "figaro" % sys.env.getOrElse("FIGARO_VERSION", "6.1.0")
// Keep the immutable 6.1 Central consumer runnable without resolving newer APIs.
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_VERSION").exists(_.startsWith("7."))) Seq(baseDirectory.value / "src" / "integration" / "scala")
  else Seq.empty
}
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_CAPABILITY_CHECK").contains("true")) Seq(baseDirectory.value / "src" / "capability" / "scala")
  else Seq.empty
}
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_BUDGET_CHECK").contains("true")) Seq(baseDirectory.value / "src" / "budget" / "scala")
  else Seq.empty
}
// New development API is not compiled when testing older published artifacts.
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_FIXED_BUDGET_CHECK").contains("true")) Seq(baseDirectory.value / "src" / "fixed" / "scala")
  else Seq.empty
}
// New guided API remains isolated from checks against older published artifacts.
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_GUIDED_FIXED_CHECK").contains("true")) Seq(baseDirectory.value / "src" / "guided" / "scala")
  else Seq.empty
}
// Keep the 7.4.0 negative control and previous Central checks independent of FISST.
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_VERSION").exists(Set("7.5.0", "7.6.0", "7.7.0", "7.8.0", "7.8.1"))) Seq(baseDirectory.value / "src" / "fisst" / "scala")
  else Seq.empty
}
// Keep the planner out of builds against immutable earlier coordinates.
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_VERSION").exists(Set("7.6.0", "7.7.0", "7.8.0", "7.8.1"))) Seq(baseDirectory.value / "src" / "mdp" / "scala")
  else Seq.empty
}
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_VERSION").exists(Set("7.7.0", "7.8.0", "7.8.1"))) Seq(baseDirectory.value / "src" / "pomdp" / "scala")
  else Seq.empty
}
// Compile the paired comparison client only for the verified 7.8 API line.
Compile / unmanagedSourceDirectories ++= {
  if (sys.env.get("FIGARO_VERSION").exists(Set("7.8.0", "7.8.1"))) Seq(baseDirectory.value / "src" / "voi" / "scala")
  else Seq.empty
}
// When testing the release bundle, exclude Ivy local so a cached publishLocal
// cannot hide a broken Maven layout or POM.
externalResolvers ~= { defaults =>
  if (sys.env.get("FIGARO_CENTRAL_ONLY").contains("true")) Seq(Resolver.mavenCentral)
  else sys.env.get("FIGARO_RELEASE_MAVEN_ROOT").map { path =>
    require(file(path).isDirectory, "Release Maven directory does not exist")
    Seq("figaro-release" at file(path).toURI.toString, Resolver.mavenCentral)
  }.getOrElse(defaults)
}
Compile / scalacOptions ++= Seq("-release:17", "-deprecation", "-Wconf:cat=deprecation:error")
Compile / run / fork := true
Compile / run / javaOptions ++= Seq("-Xmx1G", "-Xss6M")
