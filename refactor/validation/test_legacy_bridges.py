import json,unittest
from legacy_bridges import FIXTURE, audit, inspect, point, seam, turning_approach
from check_release import BASELINE, up
AIR={'Name':'minecraft:air'}
STONE={'Name':'minecraft:deepslate_bricks'}
WALL={'Name':'minecraft:deepslate_brick_wall'}
WATER={'Name':'minecraft:water'}

class LegacyBridgeTests(unittest.TestCase):
    def setUp(self):
        self.spec={'id':'fixture','source':'test','direction':[1,0],'start':[0,0,0],'rows':10}
        self.cells={}
        for i in range(10):
            for lane in (-1,0,1):self.cells[up(point(self.spec,i,lane),-1)]=STONE
        # Both approaches turn perpendicular -- a straight outward search misses them.
        for x in (-1,10):
            for z in range(10):self.cells[(x,-1,z)]=STONE
        self.ref={'schema':1,'baseline':BASELINE,'crossings':[dict(spec=self.spec,**inspect(self.block,self.spec))]}
    def block(self,p):return self.cells.get(p,AIR)
    def test_turning(self):
        r=self.ref['crossings'][0]
        self.assertEqual(r['strict_approaches'],[False,False])
        self.assertTrue(all(r['approaches']))
        self.assertTrue(audit(self.block,self.ref)['passed'])
    def test_disconnected_deck(self):
        for lane in (-1,0,1):self.cells[(5,-1,lane)]=AIR
        r=audit(self.block,self.ref)
        self.assertFalse(r['passed'])
        self.assertIn('span_connection',{x['kind'] for x in r['failures']})
    def test_side_gap(self):
        self.cells[(4,-1,1)]=AIR
        r=audit(self.block,self.ref)
        self.assertFalse(r['passed'])
        self.assertEqual(r['crossings'][0]['defects']['missing_floor'],1)
        self.assertTrue(r['crossings'][0]['center_connected'])
    def test_rail_not_gap(self):
        self.cells[(4,0,1)]=WALL
        r=inspect(self.block,self.spec)
        self.assertEqual(r['defects']['railing'],1)
        self.assertNotIn('missing_floor',r['defects'])
    def test_approach_regression(self):
        self.cells[(-1,-1,5)]=AIR
        r=audit(self.block,self.ref)
        self.assertIn('approach_cell',{x['kind'] for x in r['failures']})
    def test_liquid_floor(self):
        self.cells[(4,-1,1)]=WATER
        self.assertFalse(audit(self.block,self.ref)['passed'])
    def test_seam_rejects_nonadjacency(self):
        self.assertFalse(seam(self.block,(0,0,0),(2,0,0)))
    def test_reference_inventory(self):
        r=json.loads(FIXTURE.read_text())
        self.assertEqual(r['baseline'],BASELINE)
        self.assertEqual(len(r['crossings']),29)
        self.assertTrue(all(c['center_connected'] and all(c['approaches']) for c in r['crossings']))
        self.assertEqual(sum(len(c['valid']) for c in r['crossings']),1077)
if __name__=='__main__':unittest.main()
