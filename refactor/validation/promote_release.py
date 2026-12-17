"""Publish only a checked byte snapshot with demonstrable planned block changes."""
import argparse,hashlib,json,os,shutil,tempfile
from pathlib import Path
from audit_registry import REGISTRY,audit
from check_release import Save
from legacy_bridges import FIXTURE, audit as audit_legacy

def digest(p):
    with open(p,'rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def verify_changes(parent,candidate,contract):
    if contract.get('schema')!=1:raise ValueError('unsupported release contract')
    changes=contract.get('changes',[])
    if not changes:raise ValueError('no planned geometry changes')
    seen=set()
    for c in changes:
        p=tuple(c['pos']);before,after=c['before'],c['after']
        if len(p)!=3 or p in seen or before==after:raise ValueError(f'invalid change {p}')
        seen.add(p)
        if parent(p)!=before or candidate(p)!=after:raise ValueError(f'declared change not present at {p}')
    return len(seen)
def promote(parent,candidate,destination,reg,contract):
    parent,candidate,destination=map(Path,(parent,candidate,destination))
    parent_hash=digest(parent)
    if parent_hash!=contract.get('parent_sha256'):raise ValueError('wrong immutable parent archive')
    if destination.exists() or destination.is_symlink():raise FileExistsError(destination)
    if not destination.parent.is_dir():raise ValueError('destination directory missing')
    fd,tmp=tempfile.mkstemp(prefix='.release-',suffix='.zip',dir=destination.parent);os.close(fd);tmp=Path(tmp)
    try:
        shutil.copyfile(candidate,tmp)
        before=digest(tmp)
        if before==parent_hash:raise ValueError('identical parent and candidate')
        s=Save(tmp);old=Save(parent)
        try:
            report=audit(s.block,reg)
            if not report['passed']:raise ValueError(f"release rejected: {len(report['failures'])} failed checks")
            extra=audit_legacy(s.block,json.loads(FIXTURE.read_text()))
            if not extra['passed']:raise ValueError(f"release rejected: {len(extra['failures'])} failed legacy bridge checks")
            changed=verify_changes(old.block,s.block,contract)
        finally:s.zip.close();old.zip.close()
        if digest(tmp)!=before or digest(parent)!=parent_hash:raise ValueError('archive changed during verification')
        os.link(tmp,destination) # atomic, refuses overwrite; same filesystem by construction
        return {'sha256':before,'parent_sha256':parent_hash,'checks':report['checks'],'legacy_bridge_checks':extra['checks'],'declared_changed_blocks_verified':changed,'destination':str(destination)}
    finally:tmp.unlink(missing_ok=True)
def main():
    p=argparse.ArgumentParser();p.add_argument('parent');p.add_argument('candidate');p.add_argument('destination');p.add_argument('contract',type=Path);a=p.parse_args()
    print(json.dumps(promote(a.parent,a.candidate,a.destination,json.loads(REGISTRY.read_text()),json.loads(a.contract.read_text())),indent=2))
if __name__=='__main__':main()
