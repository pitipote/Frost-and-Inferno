import json,unittest
from audit_registry import REGISTRY,audit,paths
from route_search import find_approach
from check_release import up
from promote_release import verify_changes
AIR={'Name':'minecraft:air'};STONE={'Name':'minecraft:deepslate_bricks'}
class RegistryTests(unittest.TestCase):
    def setUp(self):
        self.reg={'schema':1,'bridges':[['fixture',0,[0,0,0],'111111111','W10','E10']],'piers':[[4,0,-12,-2,4]],'removed':[[7,0,-30,-2]],'floor_repairs':[[0,0,10]]}
        self.cells={}
        for _,lanes,approaches in paths(self.reg):
            for path in lanes+approaches:
                for p in path:self.cells[up(p,-1)]=STONE
        for y in range(-12,-1):
            for dx,dz in ((0,0),(1,0),(-1,0),(0,1),(0,-1)):self.cells[(4+dx,y,dz)]=STONE
        self.cells[(0,-1,10)]=STONE
    def block(self,p):return self.cells.get(p,AIR)
    def check_mutation(self,p,value,kind):
        self.cells[p]=value;self.assertIn(kind,{x['kind'] for x in audit(self.block,self.reg)['failures']})
    def test_clean(self):self.assertTrue(audit(self.block,self.reg)['passed'])
    def test_side_gap(self):self.check_mutation((4,-1,1),AIR,'deck_cell')
    def test_disconnected_approach(self):self.check_mutation((-4,-1,0),AIR,'approach_cell')
    def test_blocked_approach(self):self.check_mutation((-4,1,0),STONE,'approach_edge')
    def test_thin_pier(self):self.check_mutation((5,-8,0),AIR,'pier_section')
    def test_shaft_regression(self):self.check_mutation((7,-25,0),STONE,'removed_shaft')
    def test_floor_regression(self):self.check_mutation((0,-1,10),AIR,'floor_repair')
    def test_route_search(self):
        deck={p for _,lanes,_ in paths(self.reg) for lane in lanes for p in lane}
        self.assertIsNotNone(find_approach(self.block,(0,0,0),0,-1,deck))
        self.cells[(-4,-1,0)]=AIR
        self.assertIsNone(find_approach(self.block,(0,0,0),0,-1,deck))
    def test_registry_schema(self):
        r=json.loads(REGISTRY.read_text());self.assertEqual(r['schema'],1);self.assertEqual(len(r['bridges']),3);self.assertEqual(len(r['piers']),38)
    def test_change_contract(self):
        c={'schema':1,'changes':[{'pos':[0,0,0],'before':AIR,'after':STONE}]}
        self.assertEqual(verify_changes(lambda p:AIR,lambda p:STONE,c),1)
        with self.assertRaises(ValueError):verify_changes(lambda p:AIR,lambda p:AIR,c)
        with self.assertRaises(ValueError):verify_changes(lambda p:AIR,lambda p:STONE,{'schema':1,'changes':[]})
if __name__=='__main__':unittest.main()
