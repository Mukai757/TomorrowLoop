"""Produce a local instance from a pinned checkout. No launcher, login or EULA changes."""
import argparse
import os
from pathlib import Path
import sys
from check import ROOT, MOD, PY, run, module, lock_and_overrides, story, jars


def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--out',type=Path,default=ROOT/'dist')
    ap.add_argument('--cache',type=Path,default=Path(os.environ.get('UT_CACHE',ROOT/'.library-cache')))
    ap.add_argument('--fetch',action='store_true',help='Fetch missing external mods from the pinned URLs and check hashes')
    ap.add_argument('--multi',action='store_true',help='Also produce a MultiMC layout')
    ap.add_argument('--server',action='store_true',help='Also produce the loopback-only server overlay')
    ap.add_argument('--gradle-offline',action='store_true',help='Only for a machine with a complete ForgeGradle cache')
    ap.add_argument('--jei-dir',type=Path,help='Directory with the two matching JEI API jars, optional')
    ap.add_argument('--jars-only',action='store_true',help='Stop after compiling both project JARs')
    args=ap.parse_args()
    if not __debug__:
        raise SystemExit('Run Python without -O.')
    out=args.out.resolve()
    cache=args.cache.resolve()
    target=out/'UT-Loop-1.20.1-1.0.0.mrpack'
    server=out/'UT-Loop-Server-1.20.1-1.0.0.zip'
    if not args.jars_only and (target.exists() or (args.server and server.exists())):
        raise SystemExit('Existing release file in output. Choose a new --out directory.')
    module()
    lock_and_overrides()
    story()
    wrapper=MOD/('gradlew.bat' if os.name=='nt' else 'gradlew')
    cmd=[str(wrapper),'-p','mod','--console=plain']
    if args.gradle_offline:
        cmd.append('--offline')
    if args.jei_dir:
        cmd.append('-PjeiDir='+args.jei_dir.resolve().as_posix())
    run(*cmd,'build')
    run(*cmd,'-Prailway','jar')
    jars()
    if args.jars_only:
        return
    args_bundle=[PY,'-B','pack/tools/bundle.py','--cache',str(cache),'--out',str(out)]
    if args.fetch:
        args_bundle.append('--fetch')
    if args.multi:
        args_bundle.append('--multi')
    run(*args_bundle)
    run(PY,'-B','pack/tools/bundle.py','--verify',str(target))
    if args.server:
        run(PY,'-B','pack/server/build_server.py',str(target),str(server))
    print('Verified local build:',target)


if __name__=='__main__':
    main()
