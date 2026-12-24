"""Report Central publication sizes from the development CI bundle, offline."""
import argparse
import hashlib
import json
from pathlib import Path
import re
from zipfile import ZipFile

# Published file lengths from the version directories under
# https://repo.maven.apache.org/maven2/io/github/mattwilkinsphoto/figaro_3/
# Keep the most recent stable comparisons per supported line (see MAVEN_CENTRAL.md).
SUFFIXES = {"Library": ".jar", "Sources": "-sources.jar",
            "Scaladoc": "-javadoc.jar", "POM": ".pom"}
HISTORY = {
    "6.1.1": (5881499, 677157, 15539017, 2796),
    "6.1.2": (5883092, 677474, 15539017, 2796),
    "7.4.2": (6449454, 724218, 17383401, 2796),
    "7.5.0": (6536291, 731344, 17747289, 2796),
    "7.6.0": (6626222, 735890, 18169076, 2796),
    "7.7.0": (6753250, 742989, 18724844, 2796),
    "7.8.0": (6986562, 749170, 20095119, 2796),
}
# These releases each have four 659-byte armored signatures. Real signatures vary.
SIGNATURE_BYTES = 659
CHECKSUM_BYTES = sum(2 * n + 1 for n in (16, 20, 32, 64))  # hex and LF


def version_key(version):
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-SNAPSHOT)?", version):
        raise ValueError("Expected a numeric Figaro release or snapshot")
    return tuple(map(int, version.removesuffix("-SNAPSHOT").split(".")))


def measure(bundle, version, used_bytes=None):
    """Read the four checksummed inputs. A projection assumes one new publication."""
    current = version_key(version)
    if used_bytes is not None and used_bytes < 0:
        raise ValueError("Monthly usage cannot be negative")
    prefix = f"maven/io/github/mattwilkinsphoto/figaro_3/{version}/figaro_3-{version}"
    sizes = {}
    with ZipFile(bundle) as archive:
        names = archive.namelist()
        if len(names) != len(set(names)):
            raise ValueError("Duplicate bundle entries")
        record = json.loads(archive.read("release.json"))
        if record["version"] != version:
            raise ValueError("Bundle version mismatch")
        for label, suffix in SUFFIXES.items():
            name = prefix + suffix
            data = archive.read(name)
            if not data or hashlib.sha256(data).hexdigest() != record["artifactSha256"][name]:
                raise ValueError(f"Missing or damaged {label} payload")
            sizes[label] = len(data)

    history = {}
    for v in sorted(HISTORY, key=version_key, reverse=True):
        key = version_key(v)
        if key[0] == current[0] and key < current:
            history[v] = dict(zip(SUFFIXES, HISTORY[v], strict=True))
    payload = sum(sizes.values())
    checksums = len(sizes) * CHECKSUM_BYTES
    signatures = len(sizes) * SIGNATURE_BYTES
    estimate = payload + checksums + signatures
    return dict(version=version, payload_bytes=sizes, previous_payload_bytes=history,
                total_payload_bytes=payload, checksum_bytes=checksums,
                estimated_signature_bytes=signatures, estimated_release_bytes=estimate,
                monthly_scenarios_bytes={str(i): i * estimate for i in range(1, 5)},
                reported_usage_bytes=used_bytes,
                projected_usage_bytes=None if used_bytes is None else used_bytes + estimate)


def markdown(result):
    previous = result["previous_payload_bytes"]
    lines = [f"### Figaro {result['version']} publication size", "",
             "Artifact | Bytes | Change in bytes vs. latest prior release",
             "---|---:|---:"]
    baseline = next(iter(previous), None)
    for label, size in result["payload_bytes"].items():
        delta = f"{size - previous[baseline][label]:+,}" if baseline else "unavailable"
        lines.append(f"{label} | {size:,} | {delta}")
    payload = result["total_payload_bytes"]
    lines.extend(["", f"Measured payload **{payload:,} bytes**. "
                  f"With checksums and estimated signatures **{result['estimated_release_bytes']:,} bytes**."])
    for version, sizes in previous.items():
        total = sum(sizes.values())
        lines.append(f"- Compared with {version} ({total:,} payload bytes), "
                     f"the change is {payload - total:+,} bytes ({payload / total - 1:+.1%}).")
    if not previous:
        lines.append("No earlier same-major release is recorded.")
    lines.extend(["", "New releases of this size in one month | Estimated additional MB",
                  "---:|---:"])
    for count, size in result["monthly_scenarios_bytes"].items():
        lines.append(f"{count} | {size / 1_000_000:.2f}")
    if result["projected_usage_bytes"] is not None:
        lines.extend(["", f"Reported month-to-date usage plus one new release "
                      f"would total about {result['projected_usage_bytes']:,} bytes."])
    lines.extend(["", "Estimates exclude GitHub-only files. Check the "
                  "[Usage Center](https://central.sonatype.com/publishing/usage) "
                  "for actual usage and limits. CI does not publish."])
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("bundle", type=Path)
    parser.add_argument("version")
    parser.add_argument("--used-bytes", type=int, help="Current month usage before this release")
    parser.add_argument("--json", type=Path, help="New file for the machine-readable report")
    args = parser.parse_args()
    result = measure(args.bundle, args.version, args.used_bytes)
    if args.json:
        with args.json.open("x", encoding="utf-8") as stream:
            json.dump(result, stream, indent=2)
            stream.write("\n")
    print(markdown(result))


if __name__ == "__main__":
    main()
