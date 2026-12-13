"""Populate a private, resumable import cache. No credentials or Telegram bot required."""
import argparse
import re
import time
from pathlib import Path
from xml.etree import ElementTree

import requests

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / ".work/cache"
SITE = "https://ru.inshaker.com"


def get(session, url, target, delay):
    if target.exists():
        return target.read_bytes()
    target.parent.mkdir(exist_ok=True, parents=True)
    for attempt in range(4):
        time.sleep(delay if attempt == 0 else 3 ** attempt)
        try:
            response = session.get(url, timeout=(10, 30))
            if response.status_code == 429:
                time.sleep(max(int(response.headers.get("Retry-After", "60")), 60))
                continue
            response.raise_for_status()
            if "html" in target.suffix and b"common-name" not in response.content:
                raise ValueError(f"No recipe or ingredient at {url}")
            target.with_suffix(".part").write_bytes(response.content)
            target.with_suffix(".part").replace(target)
            return response.content
        except requests.RequestException:
            if attempt == 3:
                raise
    raise RuntimeError(f"Too many requests, try later: {url}")


def pages():
    tree = ElementTree.parse(CACHE / "cocktails.xml")
    for element in tree.iterfind(".//{*}loc"):
        match = re.fullmatch(re.escape(SITE) + r"/cocktails/((\d+)-[^/?#]+)", element.text)
        if match:
            yield int(match[2]), match[1]


def download(recipes=True, delay=0.65):
    session = requests.Session()
    session.headers["User-Agent"] = "PocketShaker/1.0 (recipe index, personal use)"
    if recipes:
        get(session, SITE + "/sitemap-cocktails.xml", CACHE / "cocktails.xml", delay)
        entries = [(SITE + "/cocktails/" + slug, CACHE / f"recipes/{i}.html") for i, slug in pages()]
    else:
        goods = sorted({int(i) for path in (CACHE / "recipes").glob("*.html")
                        for i in re.findall(rb'href="/goods/(\d+)"', path.read_bytes().split(b"<table>",1)[-1].split(b"</table>",1)[0])})
        entries = [(f"{SITE}/goods/{i}", CACHE / f"goods/{i}.html") for i in goods]
    errors = []
    for n, (url, file) in enumerate(entries, start=1):
        try:
            get(session, url, file, delay)
        except (ValueError, requests.RequestException) as e:
            errors.append(url)
            print(e, flush=True)
            if len(errors) > 10:
                raise
        if n % 25 == 0 or n == len(entries):
            print(f"{n}/{len(entries)}   {len(errors)} errors", flush=True)
    if errors:
        raise RuntimeError(errors)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--goods", action="store_true", help="Download ingredient tags after recipes")
    parser.add_argument("--delay", type=float, default=0.65)
    args = parser.parse_args()
    download(not args.goods, args.delay)
