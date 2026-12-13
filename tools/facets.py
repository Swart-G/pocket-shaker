"""Index the public recipe IDs under each Inshaker filter.

Recipe pages display at most five labels. The site's public filter results are
cumulative, so reading the first and final pages yields the full list of IDs.
Cache just the numbers so a refresh can resume without repeating requests.
"""
import json
import math
import re
import time

import requests
from bs4 import BeautifulSoup, SoupStrainer

from catalog import group_tags
from download import CACHE, SITE, pages

FACETS = CACHE / "facets.json"
RESULTS = SoupStrainer("div", class_="search-results cocktail-rows")


def fetch(session, label, page=1):
    for attempt in range(4):
        time.sleep(0.8 if not attempt else 3 ** attempt)
        try:
            response = session.get(f"{SITE}/cocktails", params={"q": label, "search_page": page},
                                   timeout=(10, 55))
            if response.status_code == 429:
                time.sleep(max(int(response.headers.get("Retry-After", "60")), 60))
                continue
            response.raise_for_status()
            doc = BeautifulSoup(response.content, "lxml", parse_only=RESULTS, from_encoding="utf-8")
            if not doc.find("div"):
                raise ValueError(f"{label} missing on page {page}")
            ids = [int(el["data-id"]) for el in doc.select(".cocktail-item[data-id]")]
            link = doc.select_one("a.common-more")
            more = 0
            if link:
                remaining = re.search(r"из\s+([0-9\s]+)", link.get_text())
                if not remaining:
                    raise ValueError(f"Check pagination for {label}")
                more = int("".join(remaining[1].split()))
            return ids, more
        except requests.RequestException:
            if attempt == 3:
                raise
    raise RuntimeError("Too many requests, try again later")


def collect_filters():
    session = requests.Session()
    session.headers["User-Agent"] = "PocketShaker/1.0 (recipe index, personal use)"
    groups = group_tags(BeautifulSoup(next((CACHE / "recipes").glob("*.html")).read_bytes(),
                                      "lxml", from_encoding="utf-8"))
    index = json.loads(FACETS.read_text()) if FACETS.is_file() else {}
    labels = [tag for group in ("Группа", "Серия", "Цвет", "Метод", "Основа", "Вкус", "Крепость")
              for tag in groups[group]]
    known = {i for i, _ in pages()}
    for n, label in enumerate(labels, start=1):
        if label in index:
            continue
        ids, remaining = fetch(session, label)
        if remaining:
            target = 1 + math.ceil(remaining / len(ids))
            complete, more = fetch(session, label, target)
            if more or len(complete) != len(ids) + remaining:
                raise ValueError(f"Pagination changed for {label!r}, expected {len(ids) + remaining}, got {len(complete)}")
            ids = complete
        unknown = set(ids) - known
        print(f"{n}/{len(labels)} {label}: {len(set(ids))} ids, {len(unknown)} outside sitemap", flush=True)
        index[label] = sorted(set(ids) & known)
        temp = FACETS.with_suffix(".tmp")
        temp.write_text(json.dumps(index, ensure_ascii=False))
        temp.replace(FACETS)


if __name__ == "__main__":
    collect_filters()
