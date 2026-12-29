"""Download the frozen Windows inputs and verify each one before staging."""
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
from pathlib import Path
import shutil
import urllib.request

ROOT = Path(__file__).resolve().parent
URLS = json.loads((ROOT / "dependencies.json").read_text())
HASHES = {name: digest for digest, name in
          (row.split() for row in (ROOT / "licenses/Components.txt").read_text().splitlines())}


def verify(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def download(item):
    name, url = item
    if not url.startswith("https://") or Path(name).name != name:
        raise ValueError(f"Invalid download entry {name}")
    path = ROOT / "downloads" / name
    if not path.exists() or verify(path) != HASHES[name]:
        partial = path.with_suffix(path.suffix + ".part")
        with urllib.request.urlopen(url, timeout=100) as response, partial.open("wb") as out:
            shutil.copyfileobj(response, out)
        if verify(partial) != HASHES[name]:
            raise ValueError(f"Unexpected SHA-256 for {name}")
        partial.replace(path)
    print(f"Verified {name}", flush=True)


if __name__ == "__main__":
    if set(HASHES) != set(URLS):
        raise ValueError("Download list and checksums disagree")
    (ROOT / "downloads").mkdir(exist_ok=True)
    with ThreadPoolExecutor(5) as pool:
        list(pool.map(download, URLS.items()))
