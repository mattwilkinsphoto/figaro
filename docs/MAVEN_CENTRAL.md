# Maven Central publication

## Overview and current status

### Figaro 7.8.0 on Maven Central

[Install 7.8.0](#consumer-quick-start) for [value of information comparisons](VALUE_OF_INFORMATION.md).
Use 6.1.2 for applications staying on the 6.x line.

[Signed staging](https://github.com/mattwilkinsphoto/figaro/actions/runs/51548587391) validated deployment
`9bbd1a01-b1c5-4bd0-bdec-4e27d68e692e`. The [publication request](https://github.com/mattwilkinsphoto/figaro/actions/runs/51548845106)
timed out while Central processed the release. A [read-only check](https://github.com/mattwilkinsphoto/figaro/actions/runs/51551853995)
confirmed publication of the same deployment without a second upload.
[Central-only verification](https://github.com/mattwilkinsphoto/figaro/actions/runs/51550882828)
confirmed that the [library, sources, Scaladoc and POM](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.8.0/)
matched the approved release byte for byte. All twelve consumer programs
passed, including the eight-state Buy and Decline checks. The signed upload
contained 24 files totaling 27,837,355 bytes.

#### JAR identity

The published 7.8.0 library and supplemental assembly carry a stale OSGi
`Bundle-Version: 6.1.0`. The inspected 7.7.0, 7.6.0 and 6.1.2 library JARs
carry that same value. Use the resolved Maven coordinate and the
[approved digest](#consumer-quick-start) to identify 7.8.0 on the classpath.
Do not infer the Maven version from this header. OSGi selection by bundle
version can distinguish these builds incorrectly. No OSGi deployment has
been validated. The [build correction](BUILDING.md#checking-the-runtime-version)
applies to future artifacts only. Keep existing release bytes and hashes intact.

### Figaro 7.7.0 on Maven Central

Figaro 7.7.0 introduced [finite-horizon POMDPs](FINITE_HORIZON_POMDP_API.md).
Use 6.1.2 for applications staying on the 6.x API.

[Signed staging](https://github.com/mattwilkinsphoto/figaro/actions/runs/51197021606) validated deployment
`b61d9cf7-7c36-49c6-9256-c71affe9499c`. The [publication request](https://github.com/mattwilkinsphoto/figaro/actions/runs/51197381169)
timed out while Central processed the release. A [read-only check](https://github.com/mattwilkinsphoto/figaro/actions/runs/51202980449)
confirmed publication of the same deployment without another upload.
[Central-only verification](https://github.com/mattwilkinsphoto/figaro/actions/runs/51202986224) confirmed that the
[library, sources, Scaladoc and POM](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.7.0/) matched the approved release
byte for byte. All eleven consumer checks passed, including the new POMDP
check for conditional actions, impossible observations and shared-model replay.
The four files, their signatures and checksums totaled 26,227,587 bytes.

### Figaro 7.6.0 on Maven Central

Version 7.6.0 introduced [finite-horizon planning](FINITE_HORIZON_MDP.md).
Applications staying on the 6.x API can continue to use 6.1.2.

The [first deployment](https://github.com/mattwilkinsphoto/figaro/actions/runs/50591615725)
failed at the monthly publishing limit. After the limit increased, the
[replacement stage](https://github.com/mattwilkinsphoto/figaro/actions/runs/50867221431)
signed the same four payloads from the [approved GitHub bundle](#optional-github-bundles).
The [publication request](https://github.com/mattwilkinsphoto/figaro/actions/runs/50867741880)
timed out while Sonatype was still processing it. A [status check](https://github.com/mattwilkinsphoto/figaro/actions/runs/50870808704)
confirmed publication of that deployment without another upload.
[Independent verification](https://github.com/mattwilkinsphoto/figaro/actions/runs/50870850620)
checked the [public library, sources, Scaladoc and POM](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.6.0/)
byte for byte. All ten Central-only consumers passed, including the finite-horizon
planner. The published deployment ID is `f3d27705-7e36-48bd-9116-0cfbbab643d7`.

### Zero-weight query releases

**7.5.0 and 6.1.2 are available on Maven Central.** Both include the
[zero-weight query correction](MIGRATION.md#zero-weight-posterior-queries-750).
7.5.0 also introduces [random finite sets](FINITE_SETS.md) and
[bounded noisy observations](FINITE_SET_OBSERVATIONS.md) for static inference.
The maintenance release retains the 6.x API. See the [consumer quick start](#consumer-quick-start).

The publisher checked each library JAR, sources JAR, API documentation JAR
and POM against the approved GitHub bundle. The Central-only consumers
verified the loaded library hashes. [Publisher CI](https://github.com/mattwilkinsphoto/figaro/actions/runs/49578084706)
covers the release tooling independently of the two source commits.

| Version | Signed staging | Publication and Central-only consumers | Deployment |
| --- | --- | --- | --- |
| [7.5.0](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.5.0/) | [Validated](https://github.com/mattwilkinsphoto/figaro/actions/runs/49584793887) | [Published](https://github.com/mattwilkinsphoto/figaro/actions/runs/49587708076) · [Nine checks passed](https://github.com/mattwilkinsphoto/figaro/actions/runs/49587708076) | `77053076-a721-489c-9c0b-6f12964b837f` |
| [6.1.2](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/6.1.2/) | [Validated](https://github.com/mattwilkinsphoto/figaro/actions/runs/49584552259) | [Published](https://github.com/mattwilkinsphoto/figaro/actions/runs/49585176896) · [Two checks passed](https://github.com/mattwilkinsphoto/figaro/actions/runs/49585176896) | `0f76cdbe-048c-4ae3-95d3-a9b85354f462` |

### Importance evidence patches

The [importance evidence correction](MIGRATION.md#importance-evidence-correction-742)
is published and verified on Maven Central for **7.4.2** and **6.1.1**.
Use the [consumer quick start](#consumer-quick-start). The JAR, sources,
Scaladoc and POM for each version match the approved GitHub release byte for
byte. Both Central-only suites check the actual loaded JAR and exercise the
evidence correction with ordinary, tiny and zero weights.

| Version | Signed staging | Publication and Central-only consumers | Deployment |
| --- | --- | --- | --- |
| [7.4.2](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.4.2/) | [Validated](https://github.com/mattwilkinsphoto/figaro/actions/runs/49170559998) | [Eight checks passed](https://github.com/mattwilkinsphoto/figaro/actions/runs/49170691882) | `80e00a18-5f54-4390-9f09-8bb301ee654c` |
| [6.1.1](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/6.1.1/) | [Validated](https://github.com/mattwilkinsphoto/figaro/actions/runs/49173108963) | [Two checks passed](https://github.com/mattwilkinsphoto/figaro/actions/runs/49173234295) | `0b364df3-024d-4d8d-ae4e-f8b992f5dc42` |

The 6.1.1 release also required [main publisher CI](https://github.com/mattwilkinsphoto/figaro/actions/runs/49170381119)
in addition to the maintenance source run below.

### Optional GitHub bundles

| Release | Source | Final CI | Bundle SHA-256 |
| --- | --- | --- | --- |
| [7.8.0](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.8.0) | `c15493f7` | [main](https://github.com/mattwilkinsphoto/figaro/actions/runs/51523068455) | `68887870d6de988432db2bf40f2802e402842d1460a196386a46c12255cb57d4` |
| [7.7.0](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.7.0) | `a484f9ab` | [main](https://github.com/mattwilkinsphoto/figaro/actions/runs/51128731832) | `adf51221f5d23e36f055005a83032c09ccbf8871890c510e82fb6fc3f8bd34bd` |
| [7.6.0](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.6.0) | `9f404b68` | [main](https://github.com/mattwilkinsphoto/figaro/actions/runs/50586245917) | `eb4e851b932f97b02b96734f95f0d1376409d48ac448e549788bca2ab96961f9` |
| [7.5.0](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.5.0) | `54ae593d` | [main](https://github.com/mattwilkinsphoto/figaro/actions/runs/49484273394) | `3578d9fc609337907c58bad2b4ce347a6305068db73ffecfba156db0d9a76325` |
| [6.1.2](https://github.com/mattwilkinsphoto/figaro/releases/tag/v6.1.2) | `f2c002ae` | [release/6.1.x](https://github.com/mattwilkinsphoto/figaro/actions/runs/49572289612) | `edb1e85d372e23ca568783fa231e102167c513ad8248d44cb4e1aa92f522ca35` |
| [7.4.2](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.4.2) | `97a311e0` | [main](https://github.com/mattwilkinsphoto/figaro/actions/runs/49155763299) | `24ec2ca37452777536e35e6c78da2d857cc561d9fdd9bad42bc1f9635099ab5d` |
| [6.1.1](https://github.com/mattwilkinsphoto/figaro/releases/tag/v6.1.1) | `84bc2b1b` | [release/6.1.x](https://github.com/mattwilkinsphoto/figaro/actions/runs/49155449470) | `83b873cea6ffa3e15916498af07a0fc5a670147e7d6c7895898496d152e44eb4` |

1. Download the Maven ZIP for your release line. Compare its SHA-256 with
   the table above using `sha256sum` or PowerShell's `Get-FileHash`.
2. Extract it and point `FIGARO_RELEASE_MAVEN_ROOT` at the extracted
   `maven` directory containing `io`.
3. In `build.sbt`, replace the old dependency with the following settings.
   Use the version matching the downloaded ZIP. For the 6.x line choose `6.1.2`.

   ```scala
   resolvers += "figaro-release" at file(sys.env("FIGARO_RELEASE_MAVEN_ROOT")).toURI.toString
   libraryDependencies += "io.github.mattwilkinsphoto" %% "figaro" % "7.8.0"
   ```

The POM supplies the runtime dependency list. Keep Central enabled for those
dependencies. For normal 7.8.0 builds, remove the local resolver and use Central directly.
For 7.8.0, verify that the thin JAR has SHA-256
`2ddc17a674d01eb24846a801f2d39fda97d57b8ae0722be2a8e6866809c6dac8`.

### Historical 7.4.1 publication

**Figaro 7.4.1 is published and verified on Maven Central.** This compatible patch
corrects tied-quantile tail-ESS diagnostics; stopping and defaults are unchanged.
All four public payloads match the approved bundle and all seven Central-only
packaged consumers passed, including the new diagnostic regression.

- [Immutable 7.4.1 release](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.4.1)
- [Final-main CI](https://github.com/mattwilkinsphoto/figaro/actions/runs/40399023532)
- [Signed staging](https://github.com/mattwilkinsphoto/figaro/actions/runs/40405201840)
- [PUBLISHED, byte checks and seven consumers](https://github.com/mattwilkinsphoto/figaro/actions/runs/40405442432)
- [Full provenance and retained preparation history](RELEASE_7_4_1_STATUS.md)

Source: `2dd65ba20dfa96a165f3e93eb17126948484b3a6`.
Bundle SHA-256: `6c2d84a3fa8f3f404e0618aee0a4c06b0a65b5964b48e451b85289ea965cea41`.
Thin JAR SHA-256: `cdf9a7fdaa9c3beb1f3fcb1feb6ead3b525c28e5920246cd5b3bbf4d5c963adb`.
Deployment `94b3e5bc-9a15-42a8-813a-5aa406a12dd9` completed on 2026-10-26 UTC,
without repeat upload/publication. Independent public downloads also matched all
four payloads. Released bundle metadata remains unchanged.

### Historical 7.4.0 publication

**Figaro 7.4.0 is published and verified on Maven Central.** All four artifacts
match the approved release bytes, and all six Central-only consumers passed,
including guided and auxiliary fixed-budget filtering. Stopping and defaults are unchanged.

- [Immutable release](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.4.0)
- [All five final-source main CI jobs](https://github.com/mattwilkinsphoto/figaro/actions/runs/39975157515)
- [Signed staging and validation](https://github.com/mattwilkinsphoto/figaro/actions/runs/39980905388)
- [PUBLISHED, byte checks and six consumers](https://github.com/mattwilkinsphoto/figaro/actions/runs/39981195050)
- [7.4.0 artifact directory](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.4.0/)

Source: `86f48a06334da78a9315292d2e7fd87fd7e7ef88`.
Bundle SHA-256: `d64b4aecdd1b87301c428fd22653e36961626b0898554fe9da0eba58019e337e`.
Thin JAR SHA-256: `0abfdadfeb007af1eee39a04b0591e49686d4cab74181402ccf8d9948abe4dbf`.

Verification completed on 2026-10-23 UTC using deployment
`3fdcd5e9-13b3-4d80-86a9-d630adfe7c93`, without a repeat upload or publication request.
Independent public downloads also matched all four approved hashes. The
[complete 7.4.0 record](RELEASE_7_4_STATUS.md) distinguishes passed required gates
from one unresolved, pre-existing advisory timing failure. Released bundle bytes
retain their original pre-publication metadata and have not been rewritten.

### Historical 7.3.0 publication

**Figaro 7.3.0 is published and verified on Maven Central.** All four artifacts
match the approved release bytes, and all five Central-only consumers passed,
including explicit-policy fixed-budget filtering and its numerical contracts.

- [Immutable release](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.3.0)
- [All four final-source main CI jobs](https://github.com/mattwilkinsphoto/figaro/actions/runs/39854173198)
- [Signed staging and validation](https://github.com/mattwilkinsphoto/figaro/actions/runs/39857552154)
- [PUBLISHED, byte checks and five consumers](https://github.com/mattwilkinsphoto/figaro/actions/runs/39858137427)
- [7.3.0 artifact directory](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.3.0/)

Source: `abf5eec75b62f26c0b812859322dc76181bf8139`.
Bundle SHA-256: `798cb09713cf60cfdbac22df1427d92b5239438f7c11ebf25031f37cb82d7c21`.
Thin JAR SHA-256: `6b82a0efc92ea4119a51cdfe42e38090b3680d129625d16b653e37cc821cee1f`.

Verification completed on 2026-10-22 UTC. An initial malformed deployment argument
was rejected before Portal publication; the corrected run used the same validated
deployment without re-uploading. See the [complete 7.3.0 record](RELEASE_7_3_STATUS.md).
The bundle's pre-publication metadata is retained unchanged; this record documents
later Central availability. The released stopping estimator is unchanged.

### Historical 7.2.0 publication

**Figaro 7.2.0 is published and verified on Maven Central.** All four artifacts
match the approved release bytes, and all four Central-only consumers passed,
including the new filtering APIs, retained log weights and tiny-ancestor recovery.

- [Immutable release](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.2.0)
- [All four final-source main CI jobs](https://github.com/mattwilkinsphoto/figaro/actions/runs/39649444437)
- [Signed staging and validation](https://github.com/mattwilkinsphoto/figaro/actions/runs/39652578059)
- [PUBLISHED, byte checks and four consumers](https://github.com/mattwilkinsphoto/figaro/actions/runs/39654901458)
- [7.2.0 artifact directory](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.2.0/)

Source: `12023c2c4fba152256aec7a0fd6bf31c66ad4e75`.
Bundle SHA-256: `b6f4b831a3063f130afc39d3faf4b98ff111b8268515b54268a3189a2086462a`.
Thin JAR SHA-256: `3532720d1b17c8580146b7b9c605ef2fbf46142af5b56a32e563f18e1444cf18`.

The [first publication wait](https://github.com/mattwilkinsphoto/figaro/actions/runs/39652862059)
timed out while Sonatype reported `PUBLISHING`. The successful continuation reused
deployment `01620fe1-39f5-48e3-88ad-d0cf2abb8f86`, without another upload or repeat
publish request in that state. Verification completed on 2026-10-21 UTC. The
bundle's `mavenCentralPublication: false` records its creation before publication;
released bytes were not rewritten. See the [7.2 readiness record](RELEASE_7_2_STATUS.md).

### Historical 7.1.0 publication

**Figaro 7.1.0 is published and verified on Maven Central.** All four artifacts
match the approved release bytes, and all three Central-only consumers passed.

- [Immutable release](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.1.0)
- [All four main CI jobs](https://github.com/mattwilkinsphoto/figaro/actions/runs/38272596410)
- [Signed staging and validation](https://github.com/mattwilkinsphoto/figaro/actions/runs/38275122583)
- [PUBLISHED, byte checks and three consumers](https://github.com/mattwilkinsphoto/figaro/actions/runs/38276722116)
- [7.1.0 artifact directory](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.1.0/)

Source: `ad22068d9d47dfca2be9e35ff44696c7be9faeef`.
Bundle SHA-256: `7028044a441594d94a8c7d28b206edc71830d823ee28a10c41aee70fcf128a4d`.
Thin JAR SHA-256: `324f6a640e6b0c0e802aa1ab39821b46135f21ef23c2c1dc38da29f6605c3f35`.

The [initial publication wait](https://github.com/mattwilkinsphoto/figaro/actions/runs/38275398200)
timed out while Sonatype reported `PUBLISHING`. The successful continuation reused
deployment `e110b032-f444-47a6-b5ad-c30b628ee768`, without another upload or duplicate
publish request. Verification completed on 2026-10-12 UTC. The bundle's
`mavenCentralPublication: false` describes its creation time; released bytes were
not rewritten after publication. See the [readiness record](RELEASE_7_1_STATUS.md).

### Historical 7.0.0 publication

**Figaro 7.0.0 is published and verified on Maven Central.** The thin JAR,
sources, Scaladoc and POM match the approved GitHub release bytes. Both the
baseline consumer and the new integration consumer passed on a fresh runner
using Central only, with the loaded JAR SHA-256 checked explicitly.

- [Release and immutable assets](https://github.com/mattwilkinsphoto/figaro/releases/tag/v7.0.0)
- [All four main CI jobs, clean reproducibility and packaged consumers](https://github.com/mattwilkinsphoto/figaro/actions/runs/38202501464)
- [Signing and Sonatype validation](https://github.com/mattwilkinsphoto/figaro/actions/runs/38204303085)
- [PUBLISHED, four artifact byte matches and both Central-only consumers](https://github.com/mattwilkinsphoto/figaro/actions/runs/38205220510)
- [7.0.0 artifact directory](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/7.0.0/)

Source: `9468aacb9a16be34178b31dfc1abf6dc263767f3`.
Bundle SHA-256: `f26043a59b6741ee7c2372ce694253e2bc48c65bd51aa46a10aa94a6cd4a6ac6`.
Thin JAR SHA-256: `3d6806de0c895b432c1fc699cf3226df9ec0f8c8ad021479005e5838538a4eb4`.

The [first publication wait](https://github.com/mattwilkinsphoto/figaro/actions/runs/38204433317)
timed out with Sonatype still reporting `PUBLISHING`. The successful continuation
used the same deployment, `54dd64e7-80b0-4bf5-bfd2-a19422aac56c`, without another
upload or a repeated publish request while publishing. A timeout was not treated
as proof of a failed deployment. Verification completed on 2026-10-12 UTC.
The bundle's `mavenCentralPublication: false` records its creation before Central
publication; its bytes remain immutable. This record tracks the later publication.

Read the [old/new modernization bridge](INFERENCE_INTEGRATION.md#modernization-bridge-old-and-new-usage)
before adopting the changed particle-failure and filtering extension contracts.

### Historical 6.1.0 publication

The Central release workflow distributes Figaro as a normal Maven dependency,
without asking applications to compile Figaro or configure a downloaded file
repository. Version **6.1.0 is available on Maven Central**. All four public
artifacts match the original GitHub release bytes. The existing GitHub 6.1.0 bundle
remains usable independently.

- [Signed staging and Sonatype validation](https://github.com/mattwilkinsphoto/figaro/actions/runs/34442400348)
- [Central byte checks and standalone consumer](https://github.com/mattwilkinsphoto/figaro/actions/runs/34442608897)
- [Successful same-deployment continuation: PUBLISHED and consumer passed](https://github.com/mattwilkinsphoto/figaro/actions/runs/34442733153)
- [Artifact directory on Central](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/6.1.0/)

The initial publish request was accepted, but its workflow stopped when the Portal
omitted coordinate metadata during status polling. No second bundle was uploaded.
The separate read-only verification checks actual public artifacts independently
of Portal metadata. The status handler now accepts unavailable post-publication
metadata while retaining strict pre-publication and artifact identity checks.
The successful continuation confirmed `PUBLISHED` with an empty `purls` array,
then passed the byte comparisons and Central-only consumer again.

The first publication reuses the exact 6.1.0 thin JAR, sources, documentation and
POM from the tested GitHub release. It does not rebuild them, change the POM under
an existing version, move the tag, or publish the supplemental fat JAR. The existing
POM preserves the original contributor metadata. Maintainer metadata improvements
belong in the next version rather than silently changing released bytes.

## Consumer quick start

For an application staying on the 6.x API, substitute `6.1.2` for `7.8.0`.

1. Use JDK 17+ and Scala 3.9.0.
2. Add to `build.sbt`:

   ```scala
   scalaVersion := "3.9.0"
   libraryDependencies += "io.github.mattwilkinsphoto" %% "figaro" % "7.8.0"
   ```

3. Compile and run the application normally. No `publishLocal`, local Figaro
   checkout or custom Figaro resolver is needed. Maven/Gradle consumers use the
   explicit artifact name `figaro_3`.

Central publication does not change runtime performance, statistical guarantees,
Scala/JDK requirements, or the licensing terms.

## Maintainer workflow

The manually dispatched **Maven Central release** workflow only releases from
`main`. Pushes and pull requests run in-memory tooling tests without credentials;
they do not stage or publish anything. Actions are pinned to commit hashes.

1. Select **7.8.0** (default) or **6.1.2** and choose **stage**. Keep the same
   version for every action on that deployment. The workflow checks the CI
   requirements below and the approved GitHub bundle SHA-256. It verifies the source record,
   artifact hashes and POM metadata; signs and locally verifies all four artifacts;
   adds checksums; and uploads a `USER_MANAGED` deployment to Sonatype. It waits
   for `VALIDATED`, not publication. Save the public deployment UUID from the log
   or the `central-release-record` artifact's `deployment.json`.
2. Review the stage result and Sonatype validation. Choose **publish** and supply
   that exact UUID. The workflow refuses a different deployment name or different
   coordinates, and only publishes a validated deployment. The action is an
   explicit release approval: Central publication is immutable.
3. Publication waits for `PUBLISHED`, downloads all four artifacts from Central and
   compares their bytes with the original GitHub release. A fresh-runner standalone
   consumer then resolves from **Central only**, verifies the loaded JAR hash and
   exercises the integration checks. Choose **verify** to repeat these read-only
   availability and consumer checks later.

### Estimate publication size

The development build posts a size table in the GitHub Actions job summary
and includes `publication-size.json` with the JVM artifacts. This is an
advisory estimate. It has no size cutoff and uses no publishing credentials.
A malformed bundle fails validation regardless of size.

To inspect a locally built release bundle, run the following from the repository
root, substituting the version and path for your build.

```sh
python3 -B tools/publication_size.py target/capability-bundle/figaro-7.8.0-maven.zip 7.8.0
```

The report verifies the four artifact hashes against the bundle manifest.
It counts the library, sources, Scaladoc and POM once each. The publisher adds
four checksums per file and a detached signature. The estimate uses the
observed 659 bytes per signature. The GitHub assembly, enclosing ZIP and
GitHub-only metadata are excluded. The total is a file-size estimate, not
a reading of the account. The monthly rows show additional decimal MB for
one through four similarly sized releases. Repeated CI builds use no Central
publication capacity.

Before a release, check the quota and current usage for the publishing namespace in the
[Usage Center](https://central.sonatype.com/publishing/usage).
Append `--used-bytes` followed by the current calendar month's usage in bytes
to project the total after **one** new release. Include all releases counted against that quota,
including maintenance releases. Do not add a release that is already counted.
Use Sonatype's [publishing limits](https://central.sonatype.org/publish/maven-central-publishing-limits/)
and [size guidance](https://central.sonatype.org/publish/reducing-publishing-usage/)
when comparing the projection with available capacity.

After verifying a new public release, record its four file sizes in
`HISTORY` in `tools/publication_size.py` and the published total in
`tools/test_publication_size.py`. Use the
[Central version directories](https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/).
The table compares against earlier recorded versions on the same major line.
Refresh the signature estimate if the signing format changes. These records
are independent of the publishing pins and release eligibility policy.

### Source and publisher checks

For **7.8.0**, a successful push CI run on `main` at the exact approved release
commit remains mandatory. All twelve Central-only consumer checks must pass,
including the finite-set, MDP, POMDP and value of information examples.

For **6.1.2 only**, the publisher requires both a successful push CI run on
`release/6.1.x` at the approved maintenance commit and a successful push CI run
on `main` at the exact commit running the publisher. The lightweight tag
`v6.1.2` must point to that maintenance commit. A manual test run or a successful
development branch cannot substitute for either push. If the latest main CI
is pending, wait for it to finish before dispatching. Signing stays on main.
The maintenance consumer checks the 6.1 API and the evidence correction against
the pinned JAR from Central. It does not exercise APIs added in 7.x.

Both releases are pinned in `tools/central_release.py`. A new version requires reviewing and updating the
version, source revision, bundle checksum and expected consumer hash together;
an arbitrary tag or user-supplied download URL is not accepted.

## Credentials, signing and recovery

Repository Actions secrets:

| Name | Contents |
| --- | --- |
| `MAVEN_CENTRAL_USERNAME` | Portal token-generated username, not account login |
| `MAVEN_CENTRAL_PASSWORD` | Portal token-generated password |
| `GPG_PRIVATE_KEY` | Passphrase-protected ASCII-armored signing key |
| `GPG_PASSPHRASE` | Signing-key passphrase |
| `GPG_FINGERPRINT` | Full uppercase primary-key fingerprint |

Never commit credentials, private keys, key backups or revocation certificates.
Keep an encrypted recovery backup and its password separately. Publish the public
key to a Central-supported keyserver. Token expiration affects new publication,
not existing consumers. Replacing a token requires updating both token secrets.

Signing occurs in a separate temporary directory on the Linux runner. Secrets
are removed from the subprocess environment, private inputs are sent through stdin,
and the key directory is removed after signing. Only signed public artifacts and
the non-secret receipt are uploaded. Signing and publication use different steps
of the human workflow; publishing never requires exposing a private key to chat.

## Gotchas and failure handling

- Choose **status** with the version and deployment UUID to inspect an existing
  deployment without signing, uploading or publishing. A successful status workflow
  means the lookup succeeded. Check the returned deployment state and errors.
  For a size-limit failure, confirm sufficient capacity in the [Usage Center](https://central.sonatype.com/publishing/usage)
  before staging the approved bundle again. A failed deployment cannot be published.
- **Do not re-upload blindly after a timeout.** Upload is not automatically retried:
  the server may have accepted it despite a lost response. Inspect the Portal for
  the deployment name/UUID. Validation failures remain available for diagnosis.
- A successful upload is not a successful validation, and validation is not
  publication. A publication timeout can occur after release; use **verify** or
  inspect the existing deployment instead of creating another one.
- A `PUBLISHED` response can precede download availability. Polling is bounded;
  a later **verify** run can complete the consumer gate after propagation.
- Coordinate metadata is required before publishing. If the Portal omits it
  during/after publication, the workflow still checks deployment identity and
  independently compares all four public artifact hashes; omission is not treated
  as proof of a different artifact. Any supplied conflicting coordinates fail.
- A wrong/expired key or missing public-keyserver record is a release blocker,
  not a reason to omit signatures. Signing passphrase errors are deliberately
  reported without echoing private subprocess output.
- Central artifacts are immutable. Fixes require a new version. Keep the GitHub
  bundle as a supplemental channel and never replace a JAR under existing
  coordinates to address metadata or platform differences.
- The bundle's original README records its pre-Central distribution status. It
  is historical release content; this page and the workflow record track later
  Central availability without rewriting the original archive.

## Related

- [Release 7.0 scope and acceptance](INFERENCE_INTEGRATION_STATUS.md)

- [Release 6.1 scope and validation](RELEASE_6_1.md)
- [Standalone consumer](../tools/acceptance-consumer/README.md)
- [Sonatype publication requirements](https://central.sonatype.org/publish/requirements/)
- [Central Portal API and deployment states](https://central.sonatype.org/publish/publish-portal-api/)
- [Central immutability policy](https://central.sonatype.org/publish/requirements/immutability/)
