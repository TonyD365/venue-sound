"""Render the user guide (docs/guide) as the website's wiki, under <out>/wiki/.

    pip install markdown==3.7
    python scripts/build_wiki_site.py _site

docs/guide is the only source: every page here is rendered from the files in the repository at
build time (by .github/workflows/pages.yml on every push to main that touches docs/), so the
site always shows exactly what is in the repository. Links between guide files become links
between wiki pages, images point at <out>/images (a copy of docs/images), and anything else in
the repository becomes a link to it on GitHub. Each page has the guide's sidebar, an EN/中文
switch (to the .zh-CN.md twin when there is one) and a search box over every page.
"""

from __future__ import annotations

import html
import json
import re
import sys
from pathlib import Path

import markdown

ROOT = Path(__file__).resolve().parent.parent
GUIDE = ROOT / "docs" / "guide"
REPO = "https://github.com/TonyD365/venue-sound"

# Sidebar order: (English file, title, Chinese title). A Chinese page is docs/guide/<name>.zh-CN.md
# when it exists; otherwise the Chinese sidebar links the English page.
SECTIONS = [
    ("README.md", "Home", "首页"),
    ("tutorial.md", "Tutorial: your first concert", "教程：你的第一场演出"),
    ("getting-started.md", "Getting started", "快速上手"),
    ("signal-chain.md", "The signal chain", "信号链"),
    ("devices.md", "Devices", "设备"),
    ("items.md", "Every item and block", "物品大全"),
    ("cabling.md", "Cabling", "布线"),
    ("console.md", "The mixing console", "调音台"),
    ("monitoring.md", "Monitoring and intercom", "监听与内通"),
    ("osc.md", "OSC remote control", "OSC 遥控"),
    ("workbench.md", "Workbench", "Workbench 桌面版"),
    ("troubleshooting.md", "Troubleshooting and FAQ", "故障排除与常见问题"),
    ("building.md", "Building from source", "从源码构建"),
]

_LINK = re.compile(r'(href|src)="(?!https?://|mailto:|#|data:)([^"]+)"')


def page_name(source: str) -> str:
    """docs/guide file -> page file in <out>/wiki."""
    stem = source[: -len(".md")]
    return "index" + stem[len("README"):] + ".html" if stem.startswith("README") else stem + ".html"


def zh_twin(source: str) -> str | None:
    twin = source[: -len(".md")] + ".zh-CN.md"
    return twin if (GUIDE / twin).exists() else None


def fix_link(attr: str, target: str) -> str:
    path, _, anchor = target.partition("#")
    suffix = f"#{anchor}" if anchor else ""
    if attr == "href" and "/" not in path and path.endswith(".md") and (GUIDE / path).exists():
        return page_name(path) + suffix
    parts: list[str] = []
    for part in ("docs/guide/" + path).split("/"):
        if part == "..":
            if parts:
                parts.pop()
        elif part not in ("", "."):
            parts.append(part)
    if parts[:2] == ["docs", "images"]:
        return "../images/" + "/".join(parts[2:]) + suffix
    return f"{REPO}/blob/main/{'/'.join(parts)}{suffix}"


def slugify(value: str, separator: str) -> str:
    value = re.sub(r"[^\w\s-]", "", value.strip().lower())
    return re.sub(r"[\s]+", separator, value)


def render(text: str) -> tuple[str, list[tuple[str, str]]]:
    md = markdown.Markdown(
        extensions=["tables", "fenced_code", "toc", "sane_lists", "attr_list"],
        extension_configs={"toc": {"slugify": slugify}},
    )
    body = md.convert(text)
    body = _LINK.sub(lambda m: f'{m.group(1)}="{html.escape(fix_link(m.group(1), html.unescape(m.group(2))))}"', body)
    heads = [(t["id"], t["name"]) for t in _flatten(md.toc_tokens) if t["level"] <= 3]
    return body, heads


def _flatten(tokens):
    for t in tokens:
        yield t
        yield from _flatten(t["children"])


def sidebar(lang: str, current: str) -> str:
    items = []
    for source, en, zh in SECTIONS:
        target = (zh_twin(source) or source) if lang == "zh" else source
        title = zh if lang == "zh" else en
        if not (GUIDE / target).exists():
            continue
        note = ' <small>(EN)</small>' if lang == "zh" and target == source and source != "README.md" else ""
        cls = ' class="on"' if target == current else ""
        items.append(f'<li><a{cls} href="{page_name(target)}">{html.escape(title)}{note}</a></li>')
    return "\n".join(items)


TEMPLATE = """<!doctype html>
<html lang="{lang_attr}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title} · VenueSound wiki</title>
<link rel="icon" href="../images/icon.png">
<link rel="stylesheet" href="wiki.css">
</head>
<body>
<header class="top">
  <a class="brand" href="../"><img src="../images/icon.png" alt="">VenueSound</a>
  <nav>
    <a href="../">{home}</a>
    <a href="https://github.com/TonyD365/venue-sound/releases/latest">{download}</a>
    <a class="on" href="{wiki_home}">Wiki</a>
    <a href="https://github.com/TonyD365/venue-sound">GitHub</a>
    <a class="lang" href="{switch}">{switch_label}</a>
  </nav>
</header>
<div class="layout">
  <aside>
    <input id="q" type="search" placeholder="{search}" autocomplete="off">
    <ul id="hits"></ul>
    <ul class="toc">
{sidebar}
    </ul>
  </aside>
  <main>
{body}
    <p class="edit"><a href="{REPO}/edit/main/docs/guide/{source}">{edit}</a></p>
  </main>
</div>
<script src="search.js"></script>
</body>
</html>
"""

CSS = """
:root { --bg:#111214; --panel:#1c1e22; --gold:#e8b84a; --text:#e9e9ea; --dim:#9aa0a6; --line:#2b2e33; }
* { box-sizing:border-box; }
body { margin:0; background:var(--bg); color:var(--text); font:16px/1.65 -apple-system, "Segoe UI", "PingFang SC", sans-serif; }
a { color:var(--gold); }
header.top { display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:10px; padding:12px 24px; border-bottom:1px solid var(--line); background:var(--panel); position:sticky; top:0; z-index:2; }
.brand { display:flex; align-items:center; gap:10px; font-weight:700; font-size:19px; text-decoration:none; }
.brand img { width:30px; height:30px; border-radius:6px; }
header nav { display:flex; gap:18px; flex-wrap:wrap; }
header nav a { text-decoration:none; } header nav a.on { font-weight:700; text-decoration:underline; }
.lang { border:1px solid var(--gold); border-radius:6px; padding:0 8px; }
.layout { display:flex; max-width:1240px; margin:0 auto; }
aside { width:270px; flex:none; padding:22px 16px; border-right:1px solid var(--line); position:sticky; top:58px; align-self:flex-start; max-height:calc(100vh - 58px); overflow:auto; }
aside ul { list-style:none; padding:0; margin:0; }
.toc li a { display:block; padding:5px 10px; border-radius:6px; color:var(--text); text-decoration:none; font-size:15px; }
.toc li a:hover { background:var(--panel); } .toc li a.on { background:var(--panel); color:var(--gold); font-weight:700; }
.toc small { color:var(--dim); }
#q { width:100%; padding:8px 10px; margin-bottom:12px; background:#0b0c0d; color:var(--text); border:1px solid var(--line); border-radius:8px; font-size:15px; }
#hits li a { display:block; padding:5px 10px; font-size:14px; text-decoration:none; border-bottom:1px solid var(--line); }
#hits li span { display:block; color:var(--dim); font-size:12px; }
#hits:not(:empty) { margin-bottom:14px; }
main { flex:1; min-width:0; padding:10px 40px 60px; }
main h1, main h2 { color:var(--gold); } main h2 { margin-top:40px; border-bottom:1px solid var(--line); padding-bottom:4px; }
main img { max-width:100%; border-radius:10px; border:1px solid var(--line); }
table { border-collapse:collapse; display:block; overflow:auto; margin:14px 0; }
th, td { border:1px solid var(--line); padding:6px 10px; vertical-align:top; text-align:left; }
th { background:var(--panel); }
code { background:#0b0c0d; border:1px solid var(--line); border-radius:5px; padding:1px 5px; font-size:.9em; }
pre { background:#0b0c0d; border:1px solid var(--line); border-radius:10px; padding:14px; overflow:auto; font-size:14px; }
pre code { border:0; padding:0; }
blockquote { margin:14px 0; padding:8px 16px; border-left:4px solid var(--gold); background:var(--panel); border-radius:0 8px 8px 0; }
.edit { margin-top:50px; color:var(--dim); font-size:14px; }
@media (max-width:820px) { .layout { display:block; } aside { position:static; width:auto; max-height:none; border-right:0; border-bottom:1px solid var(--line); } main { padding:10px 18px 40px; } }
"""

SEARCH_JS = """
(() => {
  const q = document.getElementById('q'), hits = document.getElementById('hits');
  let index = null;
  const esc = s => s.replace(/[&<>"]/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
  q.addEventListener('input', async () => {
    const words = q.value.trim().toLowerCase().split(/\\s+/).filter(Boolean);
    if (!words.length) { hits.innerHTML = ''; return; }
    index = index || await (await fetch('search.json')).json();
    const found = [];
    for (const p of index) for (const s of p.s) {
      const hay = (s.h + ' ' + s.t).toLowerCase();
      if (words.every(w => hay.includes(w))) found.push([p, s, s.h.toLowerCase().includes(words[0]) ? 0 : 1]);
    }
    found.sort((a, b) => a[2] - b[2]);
    hits.innerHTML = found.slice(0, 15).map(([p, s]) =>
      `<li><a href="${p.u}#${s.i}">${esc(s.h)}<span>${esc(p.t)}</span></a></li>`).join('') ||
      '<li><span>' + (document.documentElement.lang === 'zh-CN' ? '没有结果' : 'No results') + '</span></li>';
  });
})();
"""


def sections_for_search(body: str) -> list[dict]:
    """Split a rendered page at its h1-h3 headings, as plain text, for the search box."""
    out = []
    for chunk in re.split(r"(?=<h[1-3] )", body):
        m = re.match(r'<h[1-3] id="([^"]*)">(.*?)</h[1-3]>', chunk, re.S)
        text = html.unescape(re.sub(r"<[^>]+>", " ", chunk))
        text = re.sub(r"\s+", " ", text).strip()
        if m:
            head = html.unescape(re.sub(r"<[^>]+>", "", m.group(2)))
            out.append({"i": m.group(1), "h": head, "t": text[len(head):][:600]})
    return out


def main(out: Path) -> None:
    wiki = out / "wiki"
    wiki.mkdir(parents=True, exist_ok=True)
    titles = {}
    for source, en, zh in SECTIONS:
        titles[source] = en
        if zh_twin(source):
            titles[zh_twin(source)] = zh
    search = []
    for source in sorted(p.name for p in GUIDE.glob("*.md")):
        zh = source.endswith(".zh-CN.md")
        en_source = source.replace(".zh-CN.md", ".md")
        body, _ = render((GUIDE / source).read_text(encoding="utf-8"))
        title = titles.get(source) or re.search(r"<h1[^>]*>(.*?)</h1>", body).group(1)
        if zh:
            switch, label = page_name(en_source), "EN"
        else:
            switch, label = page_name(zh_twin(source) or "README.zh-CN.md"), "中文"
        page = TEMPLATE.format(
            lang_attr="zh-CN" if zh else "en",
            title=html.escape(re.sub(r"<[^>]+>", "", title)),
            home="主页" if zh else "Home",
            download="下载" if zh else "Download",
            wiki_home="index.zh-CN.html" if zh else "index.html",
            switch=switch,
            switch_label=label,
            search="搜索 wiki…" if zh else "Search the wiki…",
            sidebar=sidebar("zh" if zh else "en", source),
            body=body,
            REPO=REPO,
            source=source,
            edit="在 GitHub 上编辑此页" if zh else "Edit this page on GitHub",
        )
        (wiki / page_name(source)).write_text(page, encoding="utf-8")
        search.append({"u": page_name(source), "t": re.sub(r"<[^>]+>", "", title), "s": sections_for_search(body)})
    (wiki / "wiki.css").write_text(CSS.lstrip(), encoding="utf-8")
    (wiki / "search.js").write_text(SEARCH_JS.lstrip(), encoding="utf-8")
    (wiki / "search.json").write_text(json.dumps(search, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"Wrote {len(search)} wiki pages to {wiki}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
