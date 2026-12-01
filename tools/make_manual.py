"""Builds docs/manual/VenueSound-Manual.pdf from docs/manual/book.md and docs/guide/items.md (needs pypdf and Chrome)."""
import re,html,subprocess,os,sys
from pypdf import PdfReader
import tempfile
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); S=tempfile.mkdtemp(); D=R+'/docs'; B=D+'/manual'
CHROME=os.environ.get('CHROME','/Applications/Google Chrome.app/Contents/MacOS/Google Chrome')
ZH='zh' in sys.argv[1:]
BOOK=B+('/book.zh-CN.md' if ZH else '/book.md'); OUT=B+('/VenueSound-Manual.zh-CN.pdf' if ZH else '/VenueSound-Manual.pdf')
toc=[]
def inl(t):
    t=re.sub(r'(?<=[\u3000-\u9fff\uff00-\uffef]) (?=[\u3000-\u9fff\uff00-\uffef])','',t)
    t=re.sub(r'\[([^\]]+)\]\((https?://[^)]+)\)',r'\1',t); t=re.sub(r'\[([^\]]+)\]\([^)]+\)',r'\1',t)
    codes=[]
    def c(m): codes.append(html.escape(m.group(1))); return '\0%d\0'%(len(codes)-1)
    t=re.sub(r'`([^`]+)`',c,t); t=html.escape(t,quote=False)
    t=re.sub(r'\*\*(.+?)\*\*',r'<b>\1</b>',t); t=re.sub(r'(?<!\*)\*([^*]+)\*(?!\*)',r'<i>\1</i>',t)
    return re.sub('\0(\\d+)\0',lambda m:'<code>'+codes[int(m.group(1))]+'</code>',t)
def conv(md,ref=False):
    L=md.split('\n'); o=[]; i=0
    while i<len(L):
        l=L[i]
        if not l.strip(): i+=1; continue
        m=re.match(r'(#+) (.*)',l)
        if m:
            n=len(m.group(1)); t=m.group(2); part=t.endswith('{part}'); t=t.replace(' {part}','')
            if ref: n-=1
            idn='h%d'%len(toc)
            if part: toc.append((0,t,idn)); o.append(f'<section class=part id={idn}><h1>{html.escape(t.split(". ")[0])}</h1><h2>{html.escape(t.split(". ",1)[1])}</h2></section>')
            elif n<=2 and (n==1 or ref): toc.append((n,t,idn)); o.append(f'<h{n} class="{"chap" if n==1 else "item"}" id={idn}>{inl(t)}</h{n}>')
            else: o.append(f'<h{n}>{inl(t)}</h{n}>')
            i+=1; continue
        if l.startswith('```'):
            j=i+1
            while not L[j].startswith('```'): j+=1
            o.append('<pre>'+html.escape('\n'.join(L[i+1:j]))+'</pre>'); i=j+1; continue
        imgs=re.findall(r'<img src="\.\./images/([^"]+)"',l)
        if imgs:
            o.append('<div class=pics>'+''.join(f'<img class={"icon" if "-icon" in x else "ph"} src="file://{D}/images/{x}">' for x in imgs)+'</div>'); i+=1; continue
        m=re.match(r'!\[([^\]]*)\]\(([^)]+)\)',l.strip())
        if m:
            o.append(f'<figure><img src="file://{D}/images/{os.path.basename(m.group(2))}"><figcaption>{inl(m.group(1))}</figcaption></figure>'); i+=1; continue
        if l.lstrip().startswith('|'):
            rows=[]
            while i<len(L) and L[i].lstrip().startswith('|'): rows.append([x.strip() for x in L[i].strip().strip('|').split('|')]); i+=1
            h=''.join(f'<th>{inl(x)}</th>' for x in rows[0]); 
            o.append('<table><thead><tr>'+h+'</tr></thead><tbody>'+''.join('<tr>'+''.join(f'<td>{inl(x)}</td>' for x in r)+'</tr>' for r in rows[2:])+'</tbody></table>'); continue
        if l.startswith('>'):
            b=[]
            while i<len(L) and L[i].startswith('>'): b.append(L[i].lstrip('> ')); i+=1
            o.append('<aside>'+inl(' '.join(b))+'</aside>'); continue
        m=re.match(r'\s*(\d+\.|[-*]) ',l)
        if m:
            tag='ol' if m.group(1)[0].isdigit() else 'ul'; it=[]
            while i<len(L) and L[i].strip() and not L[i].startswith(('#','|','<img','```')):
                mm=re.match(r'\s*(\d+\.|[-*]) (.*)',L[i])
                if mm: it.append(mm.group(2))
                else: it[-1]+=' '+L[i].strip()
                i+=1
            o.append(f'<{tag}>'+''.join(f'<li>{inl(x)}</li>' for x in it)+f'</{tag}>'); continue
        p=[]
        while i<len(L) and L[i].strip() and not re.match(r'#|\||```|>|<img|!\[|\s*[-*] |\s*\d+\. ',L[i]): p.append(L[i].strip()); i+=1
        if not p: p=[L[i].strip()]; i+=1
        o.append('<p>'+inl(' '.join(p))+'</p>')
    return '\n'.join(o)
body=conv(open(BOOK,encoding='utf-8').read())
it=open(D+('/guide/items.zh-CN.md' if ZH else '/guide/items.md'),encoding='utf-8').read()
it=it[it.index('\n## 信号源' if ZH else '\n## Sources'):]
# the cable chapter of the book covers what this section repeats
it=re.sub(r'### How every cable works.*?(?=\n\| Cable \| Ends)','',it,flags=re.S)
if ZH: it=re.sub(r'### 线材通用用法.*?(?=\n\| 线材|\n\| \[音频线|\n\| 线 \|)','',it,flags=re.S)
intro='<h1 class=chap>How to read this part</h1><p>Every entry shows the icon, the thing itself, its recipe, its controls and what it connects to. Recipes are a three by three crafting grid, and a dot is an empty slot. Everything is also in the creative tab. A device is placed with its front towards you unless the entry says otherwise. Blue rings are inputs and red rings are outputs.</p>'
if ZH: intro='<h1 class=chap>怎么看这一部分</h1><p>每个条目都有图标、实物图、配方、控件和接法。配方是三乘三的合成格，点表示空格。所有物品也都在创造模式的物品栏里。除非条目另有说明，设备摆放时正面朝向你。蓝圈是输入，红圈是输出。</p>'

body+=intro+conv(it,True).replace('class="chap"','class="chap" style="break-before:auto;margin-top:12mm"',1)
css='''@page{size:176mm 250mm;margin:20mm 18mm 20mm;@bottom-center{content:counter(page);font:9pt "Avenir Next";color:#777}}
@page cover{margin:0}@page part{@bottom-center{content:none}}
body{font:9.8pt/1.46 Charter,Georgia,serif;color:#1c1f24;margin:0;counter-reset:page 1}h1,h2,h3,h4,th,figcaption,.toc,aside{font-family:"Avenir Next",Helvetica,sans-serif}
h1.chap{break-before:page;font-size:25pt;font-weight:600;line-height:1.15;margin:0 0 9mm;padding-bottom:4mm;border-bottom:1.2mm solid #c8442e}
h2{font-size:14pt;margin:8mm 0 2.5mm;break-after:avoid}h2.item{font-size:16pt;border-top:.3mm solid #bbb;padding-top:4mm;margin-top:9mm}h3{font-size:11.5pt;break-after:avoid}
p{margin:0 0 3mm;orphans:3;widows:3}pre{white-space:pre-wrap}code{overflow-wrap:anywhere}img{max-width:100%}table{border-collapse:collapse;width:100%;margin:3mm 0 5mm;font-size:9.2pt;line-height:1.38}th{text-align:left;font-size:8.6pt;border-bottom:.5mm solid #1c1f24;padding:1.2mm 3mm 1.2mm 0}td code{word-break:break-word}td{border-bottom:.2mm solid #d4d4d4;padding:1.4mm 3mm 1.4mm 0;vertical-align:top}tr{break-inside:avoid}
figure{margin:5mm 0 6mm;break-inside:avoid}figure img{width:100%;max-height:88mm;object-fit:contain;object-position:left;display:block}figcaption{font-size:8.6pt;color:#555;margin-top:1.5mm}
aside{background:#f4efe6;border-left:1.2mm solid #c8442e;padding:3mm 4mm;font-size:9.2pt;margin:4mm 0;break-inside:avoid}code{font:8.8pt Menlo,monospace}pre{font:8.6pt/1.4 Menlo,monospace;background:#f3f3f1;padding:2.5mm 4mm;margin:2mm 0 4mm;break-inside:avoid}
.pics{display:flex;flex-wrap:wrap;gap:5mm;align-items:flex-end;margin:1mm 0 4mm;break-inside:avoid;break-after:avoid}.pics .icon{width:15mm}.pics .ph{width:70mm}
li{margin-bottom:1.2mm}.part{page:part;break-before:page;height:200mm;display:flex;flex-direction:column;justify-content:center}.part h1{font-size:15pt;color:#c8442e;margin:0;font-weight:600}.part h2{font-size:34pt;margin:2mm 0;font-weight:600}
.cover{page:cover;width:176mm;height:250mm;background:#14161b;color:#fff;position:relative;overflow:hidden;font-family:"Avenir Next"}.cover img{position:absolute;bottom:0;left:0;width:176mm;height:125mm;object-fit:cover}.cover h1{position:absolute;top:34mm;left:18mm;font-size:50pt;margin:0;font-weight:600;line-height:1}.cover p{position:absolute;top:60mm;left:18mm;font-size:17pt;margin:0;color:#e9b9a8}.cover small{position:absolute;top:73mm;left:18mm;font-size:10pt;color:#aab}
.imp{font-size:9pt}.toc{break-before:page}.toc h1{font-size:25pt;margin:0 0 6mm;font-weight:600}.toc a{display:flex;color:inherit;text-decoration:none;font-size:9.6pt;line-height:1.75}.toc a.l0{font-weight:700;margin-top:3.5mm;color:#c8442e}.toc a.l2{padding-left:6mm;font-size:8.8pt;line-height:1.6}.toc i{flex:1}'''
def pdf(h,name):
    open(S+'/'+name+'.html','w').write(h)
    subprocess.run([CHROME,'--headless','--allow-file-access-from-files','--user-data-dir='+S+'/chr','--no-pdf-header-footer','--print-to-pdf='+S+'/'+name+'.pdf','file://'+S+'/'+name+'.html'],capture_output=True)
IMP='<div class=imp><h2>VenueSound: The Manual</h2><p>First edition, December 2026. For VenueSound 1.3.1.</p><p>VenueSound is made by TonyD365. Project page: github.com/TonyD365/venue-sound</p><p>This is not an official Minecraft product. It is not approved by or associated with Mojang or Microsoft. Other product names belong to their owners and are used only to say what VenueSound works with.</p></div>'
if ZH: IMP='<div class=imp><h2>VenueSound 使用手册</h2><p>2026 年 12 月第一版，对应 VenueSound 1.3.1。</p><p>VenueSound 由 TonyD365 制作。项目主页：github.com/TonyD365/venue-sound</p><p>本手册不是 Minecraft 官方产品，未获 Mojang 或 Microsoft 认可，也与其无关。其他产品名称归各自所有者，仅用于说明 VenueSound 能与什么配合使用。</p></div>'
SUB=('使用手册','1.3.1 版，适用于 Minecraft 1.20.1 和 1.21.1') if ZH else ('The Manual','Version 1.3.1 for Minecraft 1.20.1 and 1.21.1')
if ZH: css+='body,p,td,li{font-family:"Songti SC","STSong",serif}h1,h2,h3,h4,th,figcaption,.toc,aside,.cover{font-family:"PingFang SC","Avenir Next",sans-serif}b{font-family:"PingFang SC",sans-serif;font-weight:600}'
def build(pages):
    from pypdf import PdfWriter
    t='<div class=toc><h1>'+('目录' if ZH else 'Contents')+'</h1>'+''.join(f'<a class=l{n} href="#{i}"><span>{html.escape(x)}</span><i></i><span>{pages.get(i,"")}</span></a>' for n,x,i in toc)+'</div>'
    h=f'<!doctype html><html lang={"zh-CN" if ZH else "en"}><meta charset=utf-8><title>VenueSound Manual</title><style>{css}</style>{IMP}{t}{body}</html>'
    pdf(h,'book')
    pdf(f'<!doctype html><meta charset=utf-8><style>@page{{size:176mm 250mm;margin:0}}body{{margin:0}}{css[css.index(".cover{"):css.index(".imp{")].replace("page:cover;","")}</style><div class=cover><h1>VenueSound</h1><p>{SUB[0]}</p><small>{SUB[1]}</small><img src="file://{D}/images/book-desk.jpg"></div>','cover')
    w=PdfWriter(clone_from=S+'/book.pdf'); w.insert_page(PdfReader(S+'/cover.pdf').pages[0],0)
    for n,x,i in toc:
        if i in pages and n==0: par=w.add_outline_item(title=x,page_number=pages[i])
        elif i in pages and n==1: w.add_outline_item(title=x,page_number=pages[i],parent=par)
    w.add_metadata({'/Title':'VenueSound 使用手册' if ZH else 'VenueSound: The Manual','/Author':'TonyD365'}); w.write(OUT)
    return PdfReader(OUT)
r=build({}); d=r.named_destinations; pg={}
for k,v in d.items(): pg[k.lstrip('/')]=r.get_destination_page_number(v)
print(len(r.pages),'pages',len(pg),'dests',len(toc),'entries')
r=build(pg); print(len(r.pages)); print([p for p in range(len(r.pages)) if len(r.pages[p].extract_text())<160]); miss=[x for n,x,i in toc if i not in pg]; print('missing',miss[:5])
bad=re.findall(r'src="file://([^"]+)"',open(S+'/book.html').read()); print('missing images',[b for b in bad if not os.path.exists(b)])
