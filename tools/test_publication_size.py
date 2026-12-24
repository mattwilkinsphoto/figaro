"""Offline controls for development CI publication size reporting."""
import hashlib
import io
import json
import unittest
from zipfile import ZipFile

from central_release import signed_payload
from publication_size import HISTORY, SUFFIXES, markdown, measure


def fixture(version="7.6.0", damage=False, omit=False):
    prefix = f"maven/io/github/mattwilkinsphoto/figaro_3/{version}/figaro_3-{version}"
    data = {prefix + suffix: bytes(i) for i, suffix in enumerate(SUFFIXES.values(), 1)}
    hashes = {k: hashlib.sha256(v).hexdigest() for k, v in data.items()}
    if damage:
        data[prefix + ".jar"] = b"changed"
    if omit:
        del data[prefix + ".pom"]
    output = io.BytesIO()
    with ZipFile(output, "w") as archive:
        archive.writestr("supplemental/example-fat.jar", bytes(10000))
        archive.writestr("release.json", json.dumps(dict(version=version, artifactSha256=hashes)))
        for k, v in data.items():
            archive.writestr(k, v)
            archive.writestr(k + ".sha256", hashes[k])
    return output


class PublicationSizeTests(unittest.TestCase):
    def test_actual_publisher_layout_with_representative_signature_length(self):
        report = measure(fixture(), "7.6.0")
        files = signed_payload({str(i): bytes(i) for i in range(1, 5)},
                               lambda *_: b"-----BEGIN PGP SIGNATURE-----".ljust(659))
        self.assertEqual(len(files), 24)
        self.assertEqual(report["total_payload_bytes"], 10)
        self.assertEqual(report["estimated_release_bytes"], sum(map(len, files.values())))
        self.assertIsNone(report["projected_usage_bytes"])

    def test_previous_releases_and_snapshots_respect_major_and_numeric_order(self):
        for v, expected in [("7.6.0-SNAPSHOT", ["7.5.0", "7.4.2"]),
                            ("7.6.0", ["7.5.0", "7.4.2"]),
                            ("7.7.0", ["7.6.0", "7.5.0", "7.4.2"]),
                            ("7.8.0", ["7.7.0", "7.6.0", "7.5.0", "7.4.2"]),
                            ("7.10.0", ["7.8.0", "7.7.0", "7.6.0", "7.5.0", "7.4.2"]),
                            ("7.5.0", ["7.4.2"]),
                            ("6.1.2", ["6.1.1"]), ("8.0.0", [])]:
            result = measure(fixture(v), v)
            self.assertEqual(list(result["previous_payload_bytes"]), expected)
            self.assertIn("Scaladoc", markdown(result))

    def test_projections_do_not_assume_current_usage(self):
        result = measure(fixture(), "7.6.0", 123)
        self.assertEqual(result["projected_usage_bytes"], 123 + 3718)
        self.assertEqual(result["monthly_scenarios_bytes"]["4"], 4 * 3718)
        with self.assertRaises(ValueError):
            measure(fixture(), "7.6.0", -1)

    def test_known_totals_match_published_file_listings(self):
        totals = {"6.1.1": 22104177, "6.1.2": 22106087, "7.4.2": 24563577, "7.5.0": 25021428,
                  "7.6.0": 25537692, "7.7.0": 26227587, "7.8.0": 27837355}
        for version, size in totals.items():
            self.assertEqual(sum(HISTORY[version]) + 3708, size)

    def test_invalid_inputs(self):
        for archive, v in [(fixture(), "7.5.0"), (fixture(), "../7.6.0"),
                           (fixture(damage=True), "7.6.0"), (fixture(omit=True), "7.6.0")]:
            with self.assertRaises((ValueError, KeyError)):
                measure(archive, v)


if __name__ == "__main__":
    unittest.main()
