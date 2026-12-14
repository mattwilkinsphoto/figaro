"""Check frozen references and failure detection without opening a sampling stream."""
import math
import unittest
from fisst_stage2_oracle import ROOT, assess, manifest, reference_lines


class Stage2(unittest.TestCase):
    def test_reference(self):
        fixture = ROOT / 'Figaro/src/test/resources/fisst-stage2-v1.txt'
        self.assertEqual(fixture.read_text().splitlines(), list(reference_lines()))

    def test_manifest(self):
        keys = manifest()
        self.assertEqual(len({key[-1] for key in keys}), 576)
        self.assertEqual(sum(key[4] for key in keys), 5242880)

    def test_faults(self):
        # Deliberately wrong synthetic records, only for testing the checker.
        rows = []
        for key in manifest()[:288]:
            n = key[4]
            rows.append(dict(key=key, attempts=n, returned=n, failure=None, seconds=1,
                             peakBytes=1, visits=0, evaluations=0 if key[2]=='forward' else n,
                             counts=[n]+[0]*8+[n], weights=[n/2, n/2],
                             posterior=.5, logEvidence=0))
        def verify():
            return assess(rows, 'qualification')
        self.assertFalse(verify()['passed'])
        for index, field, bad in [(0,'attempts',8193), (0,'peakBytes',8*1024**3+1),
                                  (0,'seconds',301), (0,'failure','timeout'),
                                  (0,'key',rows[1]['key']), (-1,'weights',[0,0]),
                                  (-1,'posterior',math.nan), (-1,'logEvidence',1)]:
            old = rows[index][field]
            rows[index][field] = bad
            with self.assertRaises(ValueError):
                verify()
            rows[index][field] = old
        rows.pop()
        with self.assertRaises(ValueError):
            verify()


if __name__ == '__main__':
    unittest.main()
