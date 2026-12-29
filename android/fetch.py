"""Get the original, hash-pinned Android libraries and offline OCR data."""
import hashlib
from pathlib import Path
from shutil import copyfileobj
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parent
INPUTS = {
    **{f"deps/{lib}.jar": f"https://repo.maven.apache.org/maven2/org/bouncycastle/{lib}-jdk15to18/1.83/{lib}-jdk15to18-1.83.jar" for lib in ("bcprov", "bcpkix", "bcutil")},
    "deps/fitz.aar":
        "https://maven.ghostscript.com/com/artifex/mupdf/fitz/1.28.5/fitz-1.28.5.aar",
    "deps/tess.aar":
        "https://jitpack.io/com/github/adaptech-cz/Tesseract4Android/"
        "tesseract4android/4.9.0/tesseract4android-4.9.0.aar",
    "assets/eng.traineddata":
        "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/eng.traineddata",
}


def sha256(path):
    digest = hashlib.sha256()
    with path.open("rb") as data:
        for block in iter(lambda: data.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def fetch(name, url, expected):
    path = ROOT / name
    if not path.is_file() or sha256(path) != expected:
        path.parent.mkdir(exist_ok=True, parents=True)
        temp = path.with_name(path.name + ".part")
        try:
            with urlopen(url, timeout=120) as response, temp.open("wb") as out:
                copyfileobj(response, out)
            if sha256(temp) != expected:
                raise ValueError(f"Unexpected SHA-256 for {name}")
            temp.replace(path)
        finally:
            if temp.exists():
                temp.unlink()
    print(f"Verified {name}", flush=True)


if __name__ == "__main__":
    hashes = {}
    for line in (ROOT / "dependencies.sha256").read_text().splitlines():
        digest, name = line.split()
        hashes[name] = digest
    if hashes.keys() != INPUTS.keys():
        raise ValueError("Download list and checksums disagree.")
    for name, url in INPUTS.items():
        fetch(name, url, hashes[name])
