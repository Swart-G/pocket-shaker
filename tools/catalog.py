"""Generate Pocket Shaker's local recipe index using DrinkGenius-Bot's parser.

Run after download.py, download.py --goods and facets.py. Only normalized search/quantity
data and source references go in the app. No photos, comments, pages or article
text in the index. See README for the pinned upstream and refresh instructions.
"""
import argparse
import hashlib
import importlib.util
import json
import re
from collections import Counter
from decimal import Decimal
from types import SimpleNamespace
from urllib.parse import urlparse
from bs4 import BeautifulSoup
from download import CACHE, ROOT, pages

PARSER = ROOT / ".work/DrinkGenius-Bot/website_scraper.py"
PIN = "4434c3aad6e48a0c1d8f4b244114f4d79d45a1750755856658ad87469dbaf23b"
DEST = ROOT / "app/src/main/catalog.json"
GROUPS = ["Крепость", "Вкус", "Основа", "Группа", "Серия", "Цвет", "Метод"]
SPIRIT = {"крепкие", "слабоалкогольные"}


def bot_parser():
    if hashlib.sha256(PARSER.read_bytes()).hexdigest() != PIN:
        raise ValueError("Check out DrinkGenius-Bot commit 173f3fe29a467a667cee75220f8d16efee2beaaf")
    spec = importlib.util.spec_from_file_location("drinkgenius", PARSER)
    bot = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(bot)
    # Upstream prepends the US hostname and stores a JPEG blob in SQLite.
    # Return only the path instead. Coil downloads the photograph on demand.
    bot.requests = SimpleNamespace(get=lambda url: SimpleNamespace(content=urlparse(url).path))
    return bot.extract_cocktail_details


def clean(text):
    text = " ".join(text.replace("\xad", "").replace("\u200b", "").split())
    for broken in ("Черносморо-динов", "Бальзами-ческ", "Крыжов-ников", "Консервирован-ный", "Свеже-морожен"):
        text = text.replace(broken, broken.replace("-", ""))
    return text


def text(node):
    return clean(node.get_text()) if node else ""


def group_tags(soup):
    return {group: [text(el).lower() for el in section.select(".list .item span")[1:]]
            for group, section in zip(GROUPS, soup.select(".filter-select"), strict=True)}


def parse_recipe(parser, recipe_id, slug, path, products):
    soup = BeautifulSoup(path.read_bytes(), "lxml", from_encoding="utf-8")
    # Keep upstream extraction intact. The website can have fewer than four
    # categories, or several tastes before the base. Map *all* tags by name.
    tags = [text(li).lower() for li in soup.select("ul.tags li")]
    for _ in range(4 - len(tags)):
        soup.select_one("ul.tags").append(soup.new_tag("li"))
    photo, title, ingredients, steps, degree, *_ = parser(soup)
    tables = soup.find_all("table", limit=2)
    if not ingredients or not steps or not photo.startswith("/uploads/"):
        raise ValueError(f"{recipe_id}: incomplete source")
    icons = {int(a["href"].split("/")[-1]): a.select_one("[lazy-bg]")["lazy-bg"]
             for a in soup.select("a.common-good-icon[href^='/goods/']")
             if a.select_one("[lazy-bg]")}
    parts = []
    tools = []
    for row in tables[0].select("tr")[1:]:
        link = row.a
        i = int(link["href"].split("/")[-1])
        brand = text(link.i)
        if link.i:
            link.i.decompose()
        name = text(link)
        if i not in products:
            products[i] = dict(id=i, name=name, brand=brand, icon=icons.get(i, ""))
        cell = row.select_one(".amount")
        # HTML rounds down (e.g. 22.5 ml -> 22 ml). Use the site's portion
        # calculator and remove floating point noise such as 2.8000000000000003.
        amount = cell.get("data-dose-base", text(cell)).replace(",", ".").replace(" ", "")
        unit = text(row.select_one(".unit"))
        dose = Decimal(amount)
        if unit == "кл":  # Inshaker's 5e-7 kilolitres of oil in Umfazi
            dose *= 1_000_000
            unit = "мл"
        dose = round(dose, 4)
        if not dose.is_finite() or dose <= 0 or unit not in {"мл", "г", "шт", "л", "кг"}:
            raise ValueError((recipe_id, amount, unit))
        parts.append([i, format(dose.normalize(), "f"), unit])
    for row in tables[1].select("tr")[1:]:
        tools.append(text(row.a))
    if not tags or clean(degree) != tags[0]:
        raise ValueError((recipe_id, degree, tags))
    published = re.search(rb'"datePublished":"(\d{4}-\d{2}-\d{2})', path.read_bytes())
    author = soup.select_one(".common-origin a.barman")
    credit = None
    if author:
        profile = author["href"].removeprefix("/barmen/")
        if not re.fullmatch(r"[0-9]+-[^/?#]+", profile):
            raise ValueError(f"Unexpected profile link for {slug}")
        credit = dict(name=text(author), city=text(soup.select_one(".common-origin a.city")), slug=profile)
    return dict(id=recipe_id, slug=slug, name=clean(title), en=text(soup.select_one(".name-en")),
                author=credit,
                published=published[1].decode() if published else "",
                tags=list(dict.fromkeys(tags)), photo=photo, parts=parts, tools=tools,
                rating=float(text(soup.select_one("#total")).replace(",", ".") or 0),
                votes=int(text(soup.select_one("#counter")).strip("()").replace(" ", "") or 0),
                likes=int(text(soup.select_one("#like-counter")).replace(" ", "") or 0))


def collect(partial=False):
    parser = bot_parser()
    products, recipes = {}, []
    tags = None
    for recipe_id, slug in pages():
        path = CACHE / f"recipes/{recipe_id}.html"
        if not path.is_file() and partial:
            continue
        if not tags:
            tags = group_tags(BeautifulSoup(path.read_bytes(), "lxml", from_encoding="utf-8"))
        try:
            recipes.append(parse_recipe(parser, recipe_id, slug, path, products))
        except Exception as e:
            if not partial:
                raise RuntimeError(f"Check {slug}") from e
            print(f"Skipped {slug}: {e}")
    for i, good in products.items():
        path = CACHE / f"goods/{i}.html"
        if not path.is_file() and partial:
            continue
        doc = BeautifulSoup(path.read_bytes(), "lxml", from_encoding="utf-8")
        good["tags"] = [text(a).lower() for a in doc.select("ul.tags li")]
    # The cards truncate their labels after the fifth one. Keep their visible
    # order, then add the remaining matches from public filter result pages.
    filters = CACHE / "facets.json"
    if filters.is_file() or not partial:
        facets = json.loads(filters.read_text())
        labels = [tag for options in tags.values() for tag in options]
        if not partial and set(facets) != set(labels):
            raise ValueError("Incomplete site filters. Run python3 tools/facets.py first.")
        by_id = {recipe["id"]: recipe for recipe in recipes}
        for tag in labels:
            for i in facets.get(tag, []):
                if i in by_id and tag not in by_id[i]["tags"]:
                    by_id[i]["tags"].append(tag)
    return dict(groups=tags, products=list(products.values()), recipes=recipes)


def export(data, partial):
    uses = Counter()
    for recipe in data["recipes"]:
        for i, amount, unit in recipe["parts"]:
            uses[i] += 1
    # Stable IDs are persisted in preferences. Retain the audited classification
    # even when an upstream page has no strength label.
    corrections = json.loads((ROOT / "tools/alcohol.json").read_text())
    for item in data["products"]:
        i = item["id"]
        alcoholic = bool(set(item.get("tags", [])) & (SPIRIT | {"ароматический биттер"}))
        item["alcohol"] = corrections.get(str(i), alcoholic)
        item["uses"] = uses[i]
    alcoholic_ids = {item["id"] for item in data["products"] if item["alcohol"]}
    if not partial:
        for recipe in data["recipes"]:
            has_alcohol = any(i in alcoholic_ids for i, _, _ in recipe["parts"])
            # Taiga Tea includes 1 ml Angostura. Do not list it among mocktails.
            if recipe["id"] == 864 and has_alcohol and recipe["tags"][0] == "безалкогольные":
                recipe["tags"][0] = "слабоалкогольные"
            if has_alcohol == ("безалкогольные" in recipe["tags"]):
                raise ValueError(f'Check strength of {recipe["slug"]} against its ingredients')
    data["recipes"].sort(key=lambda r: (-r["likes"], -r["votes"], r["id"]))
    data["products"].sort(key=lambda x: (-x["uses"], x["id"]))
    print(len(data["recipes"]), "recipes", len(data["products"]), "ingredients",
          sum(item["alcohol"] for item in data["products"]), "alcoholic")
    out = ROOT / ".work/preview.json" if partial else DEST
    out.parent.mkdir(parents=True, exist_ok=True)
    temp = out.with_suffix(".tmp")
    temp.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n")
    temp.replace(out)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--partial", action="store_true", help="For local inspection only")
    preview = cli.parse_args().partial
    catalog = collect(preview)
    export(catalog, preview)
