"""Frozen scan fixtures, stream partition and independent reference checks."""
import unittest
import fisst_stage3_oracle as o


class TestScans(unittest.TestCase):
    def test_fixtures(self):
        self.assertEqual(o.FIXTURE.read_text().splitlines(),list(o.fixtures()))
        self.assertEqual(o.visits(6,6),18703)
        self.assertEqual(o.visits(0,2),1)
        self.assertEqual(o.visits(2,0),3)

    def test_separation(self):
        keys=o.manifest()
        self.assertTrue(set(k[-1] for k in keys).isdisjoint(k[-1] for k in o.prior.manifest()))
        for phase in o.PHASES:
            self.assertEqual(sum(k[4] for k in keys if k[0]==phase),4194304)
            with self.assertRaises(ValueError):
                o.assess([],phase)

    def test_zero_and_tail(self):
        ref=o.references()
        for name in ('impossible','certain-empty'):
            self.assertEqual(ref[name], [0,0])
        for name in o.s1.BOUNDS:
            z, tail, *p=ref[name]
            self.assertGreater(z,0)
            self.assertAlmostEqual(sum(p),1)
            self.assertTrue(0 <= tail <= 1)
        self.assertGreater(ref['blind'][1],.999)
        self.assertEqual(ref['perfect'][4],1)


if __name__ == '__main__':
    unittest.main()
