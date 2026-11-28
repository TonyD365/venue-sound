"""Write the user guide (docs/guide) as GitHub wiki pages.

    python scripts/sync_wiki.py <wiki checkout>

docs/guide is the source (changed through pull requests); the wiki is a copy for reading on
GitHub. Each guide file becomes a page, links between them become wiki links, and links that
only work inside the repository become full GitHub links. Pages no longer in the guide are
removed. Run by .github/workflows/wiki.yml after the guide changes on main.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

REPO = "https://github.com/TonyD365/venue-sound"
GUIDE = Path(__file__).resolve().parent.parent / "docs" / "guide"

# Guide file -> wiki page, in sidebar order (README is the wiki's Home).
PAGES = {
    "README.md": ("Home", None),
    "tutorial.md": ("Tutorial", "Tutorial: your first concert"),
    "tutorial.zh-CN.md": ("Tutorial-zh-CN", "教程：你的第一场演出"),
    "getting-started.md": ("Getting-started", "Getting started"),
    "signal-chain.md": ("The-signal-chain", "The signal chain"),
    "devices.md": ("Devices", "Devices"),
    "items.md": ("Items", "Every item and block"),
    "items.zh-CN.md": ("Items-zh-CN", "物品大全"),
    "monitoring.md": ("Monitoring-and-intercom", "Monitoring and intercom"),
    "monitoring.zh-CN.md": ("Monitoring-zh-CN", "监听与内通"),
    "cabling.md": ("Cabling", "Cabling"),
    "console.md": ("The-mixing-console", "The mixing console"),
    "osc.md": ("OSC-remote-control", "OSC remote control"),
    "osc.zh-CN.md": ("OSC-zh-CN", "OSC 遥控"),
    "workbench.md": ("Workbench", "Workbench"),
    "troubleshooting.md": ("Troubleshooting", "Troubleshooting and FAQ"),
    "building.md": ("Building", "Building from source"),
}

SIDEBAR_TAIL = """
**Elsewhere**

- [Website](https://tonyd365.github.io/venue-sound/)
- [Download](https://github.com/TonyD365/venue-sound/releases/latest)
- [FAQ](https://github.com/TonyD365/venue-sound#faq)
- [Discussions](https://github.com/TonyD365/venue-sound/discussions)
- [Report a problem](https://github.com/TonyD365/venue-sound/issues/new/choose)
- [中文说明](https://github.com/TonyD365/venue-sound/blob/main/README.zh-CN.md)
"""

FOOTER = (
    "[Website](https://tonyd365.github.io/venue-sound/) · [GitHub](https://github.com/TonyD365/venue-sound)"
    " · [Discussions](https://github.com/TonyD365/venue-sound/discussions)"
    " · [Report a problem](https://github.com/TonyD365/venue-sound/issues/new/choose)\n"
)

NOTE = (
    "\n---\n\n<sub>This page is copied from"
    " [`docs/guide`](https://github.com/TonyD365/venue-sound/tree/main/docs/guide) in the repository."
    " To change it, edit the file there (a pull request is welcome); edits made only here would"
    " be overwritten by the next copy.</sub>\n"
)

_LINK = re.compile(r"\]\((?!https?://|mailto:|#)([^)\s]+)\)")
_IMG_SRC = re.compile(r'src="(?!https?://)([^"]+)"')
_IMG_MD = re.compile(r"!\[([^\]]*)\]\((?!https?://)([^)\s]+)\)")
RAW = "https://raw.githubusercontent.com/TonyD365/venue-sound/main"


def wiki_link(target: str) -> str:
    """A link from a guide file, as it should read on the wiki."""
    path, _, anchor = target.partition("#")
    suffix = f"#{anchor}" if anchor else ""
    name = Path(path).name
    if path == name and name in PAGES:
        return PAGES[name][0] + suffix
    # Anything else in the repository: a full link to it on main.
    resolved = (Path("docs/guide") / path).as_posix()
    parts: list[str] = []
    for part in resolved.split("/"):
        if part == "..":
            parts.pop()
        elif part not in ("", "."):
            parts.append(part)
    return f"{REPO}/blob/main/{'/'.join(parts)}{suffix}"


def raw_link(target: str) -> str:
    """An image in the repository, as a direct link the wiki can show."""
    parts: list[str] = []
    for part in (Path("docs/guide") / target).as_posix().split("/"):
        if part == "..":
            parts.pop()
        elif part not in ("", "."):
            parts.append(part)
    return f"{RAW}/{'/'.join(parts)}"


def convert(text: str) -> str:
    text = _IMG_MD.sub(lambda m: f"![{m.group(1)}]({raw_link(m.group(2))})", text)
    text = _IMG_SRC.sub(lambda m: f'src="{raw_link(m.group(1))}"', text)
    return _LINK.sub(lambda m: f"]({wiki_link(m.group(1))})", text).rstrip("\n") + "\n" + NOTE


def main(wiki: Path) -> None:
    wanted = {page for page, _ in PAGES.values()} | {"_Sidebar", "_Footer"}
    for old in wiki.glob("*.md"):
        if old.stem not in wanted:
            old.unlink()
    for source, (page, _) in PAGES.items():
        text = (GUIDE / source).read_text(encoding="utf-8")
        (wiki / f"{page}.md").write_text(convert(text), encoding="utf-8")
    links = [f"- [{title}]({page})" for page, title in PAGES.values() if title]
    sidebar = "**[VenueSound wiki](Home)**\n\n" + "\n".join(links) + "\n" + SIDEBAR_TAIL
    (wiki / "_Sidebar.md").write_text(sidebar, encoding="utf-8")
    (wiki / "_Footer.md").write_text(FOOTER, encoding="utf-8")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
