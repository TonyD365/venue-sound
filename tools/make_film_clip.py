"""Makes the clip the WATERFrAMES screen plays in the demo film: self-made, nothing copyrighted.

    python3 tools/make_film_clip.py          # writes run/1.20.1/film-clip/clip.mp4
    python3 -m http.server 8765 -d run/1.20.1/film-clip &   # serve it for the film (FilmMode.CLIP)

Generated pictures (a colour-cycling Mandelbrot zoom) with music from tools/make_music.py.
"""

import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "run" / "1.20.1" / "film-clip"
SECONDS = 60


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        music = Path(tmp) / "music.wav"
        subprocess.run([sys.executable, str(ROOT / "tools" / "make_music.py"), str(music), str(SECONDS)], check=True)
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", f"mandelbrot=s=1280x720:rate=30,hue=h=t*30,trim=duration={SECONDS}",
                        "-i", str(music), "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac",
                        "-shortest", "-movflags", "+faststart", str(OUT / "clip.mp4")], check=True)
    print(f"wrote {OUT / 'clip.mp4'}")


if __name__ == "__main__":
    main()
