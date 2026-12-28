"""Assemble the offline start page from local guides, using only the standard library."""
from pathlib import Path
from urllib.parse import urlsplit, unquote
from base64 import b64encode
from html import escape
import re, posixpath

TOOLS=Path(__file__).resolve().parent
ROOT=TOOLS.parent
def icon(m):
    name=m[1]+'.png'
    for directory in ('mod/src/main/resources/assets/underneathtime','pack/parts/railway/src/main/resources/assets/utline','pack/parts/machinery/overrides/kubejs/assets/kubejs'):
        path=ROOT/directory/'textures/item'/name
        if path.is_file():
            return 'data:image/png;base64,'+b64encode(path.read_bytes()).decode('ascii')
    raise FileNotFoundError(name)
def md(text,folder):
    rows=text.splitlines()
    out=[]
    def inline(s):
        # Markdown subset used in the handbook. Raw HTML stays escaped.
        def part(m):
            token=m.group()
            if token.startswith('§'):return ''
            if token.startswith(chr(96)):return '<code>'+escape(token[1:-1])+'</code>'
            if token.startswith('**'):return '<strong>'+inline(token[2:-2])+'</strong>'
            img,label,link=re.fullmatch(r'(!?)\[([^\]]*)\]\((.+)\)',token).groups()
            scheme=urlsplit(link).scheme
            if scheme and scheme!='https':return escape(label)
            if not scheme:
                link=posixpath.normpath(folder+'/'+unquote(link)).lstrip('/')
                if link.startswith('..'):return escape(label)
            link=escape(link)
            if img:
                return '<img loading="lazy" src="'+link+'" alt="'+escape(label)+'">'
            ext=' target="_blank" rel="noopener noreferrer"' if scheme else ''
            return '<a href="'+link+'"'+ext+'>'+escape(label)+'</a>'
        tokens=re.compile(r'\x60[^\x60]+\x60|!?\[[^\]]*\]\([^)\n]+\)|\*\*[^*]+\*\*')
        i=0;buf=''
        for m in tokens.finditer(s):
            buf+=escape(s[i:m.start()])+part(m)
            i=m.end()
        return buf+escape(s[i:])
    i=0
    while i<len(rows):
        s=rows[i].strip();i+=1
        if not s:continue
        if s.startswith((chr(96)*3,'~~~')):
            start=i
            while i<len(rows) and not rows[i].startswith(s[:3]):i+=1
            out.append('<pre><code>'+escape('\n'.join(rows[start:i]))+'</code></pre>');i+=1;continue
        if s.startswith('|'):
            out.append('<div class="scroll"><table>');i-=1;headers=True
            while i<len(rows) and rows[i].strip().startswith('|'):
                line=rows[i].strip();i+=1
                if re.fullmatch(r'[| \-:]+',line):continue
                cell='th' if headers else 'td';headers=False
                out.append('<tr>'+''.join('<'+cell+'>'+inline(c.strip())+'</'+cell+'>' for c in line.strip('|').split('|'))+'</tr>')
            out.append('</table></div>');continue
        m=re.match(r'^(#{1,4}) +(.*)',s)
        if m:
            n=str(len(m[1]));out.append('<h'+n+'>'+inline(m[2])+'</h'+n+'>');continue
        if s.startswith('> '):
            out.append('<blockquote>'+inline(s[2:])+'</blockquote>');continue
        t=re.match(r'^(?:([-*])|(\d+)\.) +(.+)',s)
        if t:
            tag='ul' if t[1] else 'ol'
            reg=r'^[-*] +(.+)' if t[1] else r'^\d+\. +(.+)'
            out.append('<'+tag+(' start="'+t[2]+'"' if t[2] else '')+'>');i-=1
            while i<len(rows) and (m:=re.match(reg,rows[i].strip())):
                out.append('<li>'+inline(m[1])+'</li>');i+=1
            out.append('</'+tag+'>');continue
        out.append('<p>'+inline(s)+'</p>')
    return '\n'.join(out)
