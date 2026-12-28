"""Check the player bundle's templates on CI. No runtime, Windows or account required."""
import argparse
import ast
import re
import xml.etree.ElementTree as ET
from pathlib import Path
from tempfile import TemporaryDirectory

import books
import manuals
import seal
import welcome
from build import CORE, GAME_NAME, HERE, PACK, safe


def main():
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--echo',type=Path,help='Also materialize the guides with an EchoIsles checkout')
    args=cli.parse_args()
    if not __debug__:
        cli.error('Run Python without -O.')
    for path in HERE.glob('*.py'):
        ast.parse(path.read_text('utf-8'),filename=path.name)
    for name in ('window.xaml','home.xaml','application.manifest'):
        ET.parse(HERE/name)
    for path in ('/absolute','a/../b','a\\b','C:/a','./a',''):
        try:
            safe(path)
        except ValueError:
            pass
        else:
            raise AssertionError(path)
    assert safe('a/b')=='a/b'
    assert seal.ARCHIVE.endswith('.zip')
    page=(HERE/'welcome.html').read_text('utf8')
    style=(HERE/'welcome.css').read_text('utf8')
    icons=list(re.finditer(r'@I:([a-z0-9_]+)@',page))
    assert icons and all(welcome.icon(m).startswith('data:image/png;base64,') for m in icons)
    for f in re.findall(r"""url\(['"]@P@/随行资料/([^'"]+)['"]\)""",style):
        assert Path(f).stem in manuals.PACK_BRANDING and (PACK/'docs'/f).is_file(),f
    counts=[]
    for source,root,images in [('core', CORE, manuals.CORE_IMAGES),('pack', PACK, manuals.PACK_IMAGES),('game',None,manuals.ECHO_IMAGES)]:
        line=re.search(r'(?m)^ '+source+r':\[\[(.+)\]\]',page)[1]
        slides=re.findall(r"""(?:^|\[)[\'"]([a-zA-Z0-9_-]+)[\'"],""",line)
        assert slides and set(slides)<=set(images),(source,slides)
        counts.append(len(slides))
        if root:
            for name in images:
                assert (root/'docs/screens'/(name+'.png')).is_file(),name
    for f in [*(CORE/x for x in manuals.ARTBOOKS),*(CORE/'heritage/guide'/x for x in manuals.CITY),*(PACK/x for x in manuals.EXTRAS)]:
        assert f.is_file(),f
    if args.echo:
        echo=args.echo.resolve()
        assert (echo/'dist'/GAME_NAME).is_file()
        with TemporaryDirectory() as tmp:
            out=Path(tmp)
            manuals.copy_guides(out,echo)
            manuals.guides(out,echo,books.quick,books.support,books.server_doc)
            for f in re.findall(r"""url\(['"]@P@/随行资料/([^'"]+)['"]\)""",style):
                assert (out/manuals.P/'随行资料'/f).is_file(),f
            for path in out.rglob('*.md'):
                for link in re.findall(r'\]\(([^)]+)\)',path.read_text('utf-8-sig')):
                    if link.startswith(('https://','#')) or link in ('组件说明.md','../'+GAME_NAME):
                        continue
                    assert (path.parent/link).is_file(),(path,link)
    print('Player templates checked:',len(icons),'icons, gallery sizes',counts)


if __name__=='__main__':
    main()
