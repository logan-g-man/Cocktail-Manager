#!/usr/bin/env python3
"""
Converts bar-assistant/data (v5) into Cocktail Manager's offline starter library:
  - app/src/main/resources/starter_library.json
  - app/src/main/assets/cocktail_images/<slug>.webp

Usage:
  python3 scripts/import_bar_assistant_data.py /tmp/bar-assistant-data
"""

from __future__ import annotations

import concurrent.futures
import glob
import json
import math
import os
import re
import shutil
import subprocess
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_JSON = ROOT / "app" / "src" / "main" / "resources" / "starter_library.json"
OUT_IMAGES = ROOT / "app" / "src" / "main" / "assets" / "cocktail_images"

MAX_IMAGE_DIM = 720
WEBP_QUALITY = 78

# Explicit overrides for bar-assistant ingredients that have an empty category field.
INGREDIENT_ID_CATEGORY_OVERRIDES: dict[str, str] = {
    "spirits": "SPIRITS",
    "infusions": "SPIRITS",
    "aperitif": "LIQUEURS",
    "creme-de": "LIQUEURS",
    "fortified-wine": "LIQUEURS",
    "liqueurs": "LIQUEURS",
    "wines": "LIQUEURS",
    "beer": "JUICES_MIXERS",
    "beverages": "JUICES_MIXERS",
    "juices": "JUICES_MIXERS",
    "dairy": "JUICES_MIXERS",
    "tea": "JUICES_MIXERS",
    "white-peach-puree": "JUICES_MIXERS",
    "aquafaba": "JUICES_MIXERS",
    "cream-of-coconut": "SYRUPS",
    "fig-jam": "SYRUPS",
    "marmalade": "SYRUPS",
    "strawberry-jam": "SYRUPS",
    "sweeteners": "SYRUPS",
    "activated-charcoal": "BITTERS_GARNISH",
    "apple-cider-vinegar": "BITTERS_GARNISH",
    "balsamic-vinegar": "BITTERS_GARNISH",
    "batter": "BITTERS_GARNISH",
    "bitters": "BITTERS_GARNISH",
    "celery": "BITTERS_GARNISH",
    "cinnamon": "BITTERS_GARNISH",
    "crushed-ice": "BITTERS_GARNISH",
    "fish-sauce": "BITTERS_GARNISH",
    "fruits-and-vegetables": "BITTERS_GARNISH",
    "olive-brine": "BITTERS_GARNISH",
    "onion-brine": "BITTERS_GARNISH",
    "rose-water": "BITTERS_GARNISH",
    "saline-solution": "BITTERS_GARNISH",
    "salt": "BITTERS_GARNISH",
    "soy-sauce": "BITTERS_GARNISH",
    "spices": "BITTERS_GARNISH",
    "tabasco": "BITTERS_GARNISH",
    "vanilla-extract": "BITTERS_GARNISH",
    "worcestershire-sauce": "BITTERS_GARNISH",
}

TOP_CATEGORY_MAP: dict[str, str] = {
    "spirits": "SPIRITS",
    "infusions": "SPIRITS",
    "liqueurs": "LIQUEURS",
    "amaro": "LIQUEURS",
    "apéritif": "LIQUEURS",
    "aperitif": "LIQUEURS",
    "crème de": "LIQUEURS",
    "creme de": "LIQUEURS",
    "fortified wine": "LIQUEURS",
    "wines": "LIQUEURS",
    "juices": "JUICES_MIXERS",
    "beverages": "JUICES_MIXERS",
    "dairy": "JUICES_MIXERS",
    "syrups": "SYRUPS",
    "sweeteners": "SYRUPS",
    "bitters": "BITTERS_GARNISH",
    "fruits and vegetables": "BITTERS_GARNISH",
    "spices": "BITTERS_GARNISH",
    "batter": "BITTERS_GARNISH",
    "uncategorized": "BITTERS_GARNISH",
}

GLASS_MAP: dict[str, str] = {
    "lowball": "ROCKS",
    "shot": "ROCKS",
    "julep": "ROCKS",
    "coupe": "COUPE",
    "nick and nora": "COUPE",
    "margarita": "COUPE",
    "fizzio": "COUPE",
    "cocktail": "MARTINI",
    "highball": "HIGHBALL",
    "glass mug": "HIGHBALL",
    "copper mug": "COPPER_MUG",
    "hurricane": "HURRICANE",
    "tiki": "HURRICANE",
    "wine": "WINE",
    "champagne": "WINE",
    "absinthe": "WINE",
}

LOWERCASE_WORDS = {"of", "de", "du", "di", "la", "le", "des", "and", "or", "with", "in", "a", "an", "the", "del", "della"}


def title_case_ingredient(name: str) -> str:
    cleaned = re.sub(r"\s+", " ", name.strip())
    if not cleaned:
        return cleaned
    words = cleaned.split(" ")
    out = []
    for idx, word in enumerate(words):
        # Keep words that already have uppercase letters inside (e.g., "Cointreau", "IPA", "7Up", "B&B")
        if any(ch.isupper() for ch in word):
            out.append(word)
        elif idx > 0 and word.lower() in LOWERCASE_WORDS:
            out.append(word.lower())
        else:
            out.append(word.capitalize())
    return " ".join(out)


def map_ingredient_category(ing_data: dict | None, ing_id: str) -> str:
    if ing_id in INGREDIENT_ID_CATEGORY_OVERRIDES:
        return INGREDIENT_ID_CATEGORY_OVERRIDES[ing_id]
    if ing_data:
        raw_cat = (ing_data.get("category") or "").strip()
        if raw_cat:
            top = raw_cat.split(">")[0].strip().lower()
            if top in TOP_CATEGORY_MAP:
                return TOP_CATEGORY_MAP[top]
        strength = ing_data.get("strength") or 0
        if strength >= 30:
            return "SPIRITS"
        if strength > 0:
            return "LIQUEURS"
    return "BITTERS_GARNISH"


def infer_spirit_family(ing_name: str, ing_data: dict | None) -> str | None:
    text = " ".join(
        filter(
            None,
            [
                ing_name,
                (ing_data or {}).get("category") or "",
                (ing_data or {}).get("_id") or "",
                (ing_data or {}).get("_parent_id") or "",
            ],
        )
    ).lower()

    if any(k in text for k in ("bourbon", "whiskey", "whisky", "rye", "scotch")):
        return "Whiskey"
    if "tequila" in text:
        return "Tequila"
    if "mezcal" in text:
        return "Mezcal"
    if any(k in text for k in ("gin", "genever")):
        return "Gin"
    if any(k in text for k in ("rum", "cachaça", "cachaca", "rhum", "batavia arrack", "arrack")):
        return "Rum"
    if "vodka" in text:
        return "Vodka"
    if any(k in text for k in ("brandy", "cognac", "armagnac", "calvados", "pisco", "applejack", "eau de vie", "grappa")):
        return "Brandy"
    if "absinthe" in text:
        return "Absinthe"
    if any(k in text for k in ("aquavit", "akvavit", "sake", "shochu", "soju", "baijiu", "sotol", "raicilla")):
        return "Other Spirit"
    return None


def infer_base_spirit(ingredients: list[dict], ing_by_id: dict[str, dict]) -> str:
    # 1. Look for primary spirit ingredient (in sort order, prioritizing non-optional)
    ordered = sorted(ingredients, key=lambda x: (bool(x.get("optional")), x.get("sort") or 999))
    for item in ordered:
        iid = item.get("_id") or ""
        ing_data = ing_by_id.get(iid)
        cat = map_ingredient_category(ing_data, iid)
        if cat == "SPIRITS":
            family = infer_spirit_family(item.get("name") or "", ing_data)
            if family:
                return family
    # 2. Check all ingredients for spirit family match (e.g. infused spirits)
    for item in ordered:
        iid = item.get("_id") or ""
        ing_data = ing_by_id.get(iid)
        family = infer_spirit_family(item.get("name") or "", ing_data)
        if family:
            return family
    # 3. Check wine / champagne / liqueur / aperitif
    has_alcohol = False
    has_wine = False
    for item in ordered:
        iid = item.get("_id") or ""
        ing_data = ing_by_id.get(iid)
        raw_cat = ((ing_data or {}).get("category") or "").lower()
        strength = (ing_data or {}).get("strength") or 0
        if "wine" in raw_cat or any(k in (item.get("name") or "").lower() for k in ("champagne", "prosecco", "wine", "vermouth", "sherry", "port")):
            has_wine = True
            has_alcohol = True
        elif strength > 0 or map_ingredient_category(ing_data, iid) == "LIQUEURS":
            has_alcohol = True
    if has_wine:
        return "Wine"
    if has_alcohol:
        return "Liqueur"
    return "Non-Alcoholic"


def infer_cocktail_category(cocktail: dict, glassware: str) -> str:
    tags = {t.strip().lower() for t in (cocktail.get("tags") or [])}
    method = (cocktail.get("method") or "").strip().lower()
    name = (cocktail.get("name") or "").lower()

    if tags & {"tiki", "tropical"} or glassware == "HURRICANE":
        return "TROPICAL"
    if tags & {"spritz", "fizz", "sparkling", "champagne"} or "spritz" in name or "fizz" in name:
        return "SPRITZ"
    if tags & {"sour", "margarita", "daiquiri", "citrusy", "tart"} or "sour" in name or "margarita" in name or "daiquiri" in name:
        return "SOUR"
    if tags & {"old fashioned", "manhattan", "negroni", "bitter", "smokey", "boozy"} or method == "stir":
        return "SPIRIT_FORWARD"
    if tags & {"refreshing", "summer", "cooler", "highball", "julep", "swizzle", "minty", "frozen"} or glassware in ("HIGHBALL", "COPPER_MUG"):
        return "REFRESHING"
    if tags & {"iba cocktail", "the unforgettables", "contemporary classics", "classic", "classics"}:
        return "CLASSIC"
    if method == "shake":
        return "SOUR"
    return "CLASSIC"


def format_number(val: float) -> str:
    if abs(val - round(val)) < 1e-6:
        return str(int(round(val)))
    return f"{val:.2f}".rstrip("0").rstrip(".")


def round_half_up_to_half_oz(oz_val: float) -> float:
    return math.floor(oz_val * 2.0 + 0.5) / 2.0


def format_ml_as_oz(ml: float) -> str:
    if ml <= 1.5:
        return "1 dash"
    if ml < 7.5:
        return "1 barspoon"
    rounded = round_half_up_to_half_oz(ml / 30.0)
    if rounded < 0.5:
        rounded = 0.5
    return f"{format_number(rounded)} oz"


def format_oz(oz_val: float) -> str:
    if oz_val <= 0.17:
        return "1 barspoon"
    rounded = round_half_up_to_half_oz(oz_val)
    if rounded < 0.5:
        rounded = 0.5
    return f"{format_number(rounded)} oz"


def format_amount(item: dict) -> str:
    amt = item.get("amount")
    amt_max = item.get("amount_max")
    unit = (item.get("units") or "").strip()
    unit_lower = unit.lower()

    if unit_lower == "topup":
        return "Top up"

    if amt is None or amt == 0:
        if unit:
            return unit.capitalize()
        return "To taste"

    if unit_lower in ("ml", "cl"):
        factor = 10.0 if unit_lower == "cl" else 1.0
        ml_min = float(amt) * factor
        if amt_max is not None and float(amt_max) > float(amt):
            ml_max = float(amt_max) * factor
            s_min = format_ml_as_oz(ml_min)
            s_max = format_ml_as_oz(ml_max)
            if s_min == s_max:
                return s_min
            if s_min.endswith(" oz") and s_max.endswith(" oz"):
                return f"{s_min[:-3]}–{s_max}"
            return f"{s_min}–{s_max}"
        return format_ml_as_oz(ml_min)

    if unit_lower == "oz":
        oz_min = float(amt)
        if amt_max is not None and float(amt_max) > oz_min:
            s_min = format_oz(oz_min)
            s_max = format_oz(float(amt_max))
            if s_min == s_max:
                return s_min
            if s_min.endswith(" oz") and s_max.endswith(" oz"):
                return f"{s_min[:-3]}–{s_max}"
            return f"{s_min}–{s_max}"
        return format_oz(oz_min)

    # Non-volume units: normalize pluralization slightly and format cleanly
    amt_str = format_number(float(amt))
    if amt_max is not None and float(amt_max) > float(amt):
        amt_str = f"{amt_str}–{format_number(float(amt_max))}"

    if not unit:
        return amt_str

    if unit_lower in ("dash", "dashes"):
        unit_display = "dash" if amt == 1 and amt_max is None else "dashes"
    elif unit_lower in ("drop", "drops"):
        unit_display = "drop" if amt == 1 and amt_max is None else "drops"
    elif unit_lower in ("sprig", "sprigs"):
        unit_display = "sprig" if amt == 1 and amt_max is None else "sprigs"
    elif unit_lower in ("slice", "slices"):
        unit_display = "slice" if amt == 1 and amt_max is None else "slices"
    elif unit_lower in ("leaf", "leaves"):
        unit_display = "leaf" if amt == 1 and amt_max is None else "leaves"
    else:
        unit_display = unit

    return f"{amt_str} {unit_display}".strip()


def parse_instructions(raw: str | None) -> list[str]:
    if not raw:
        return ["Combine ingredients according to recipe."]
    lines = []
    for line in raw.replace("\r\n", "\n").split("\n"):
        cleaned = re.sub(r"^\s*(?:\d+[.)]|[-*•])\s*", "", line).strip()
        if cleaned:
            lines.append(cleaned)
    return lines if lines else ["Combine ingredients according to recipe."]


def strip_existing_images() -> None:
    if OUT_IMAGES.exists():
        shutil.rmtree(OUT_IMAGES)
    if OUT_JSON.is_file():
        recipes = json.loads(OUT_JSON.read_text(encoding="utf-8"))
        for recipe in recipes:
            recipe.pop("imageUri", None)
            recipe.pop("imageAttribution", None)
        OUT_JSON.write_text(
            json.dumps(recipes, ensure_ascii=False, separators=(",", ":")),
            encoding="utf-8",
        )
        print(f"Stripped bundled photo fields from {len(recipes)} recipes ({OUT_JSON.stat().st_size / 1024:.1f} KB)")


def main() -> None:
    if "--strip-existing-images" in sys.argv:
        strip_existing_images()
        return

    if len(sys.argv) < 2:
        print("Usage: import_bar_assistant_data.py <path-to-bar-assistant-data-repo>", file=sys.stderr)
        sys.exit(1)

    repo_dir = Path(sys.argv[1]).resolve()
    data_dir = repo_dir / "data"
    if not data_dir.is_dir():
        print(f"Error: {data_dir} not found", file=sys.stderr)
        sys.exit(1)

    ing_by_id: dict[str, dict] = {}
    for p in sorted(glob.glob(str(data_dir / "ingredients" / "*" / "data.json"))):
        d = json.loads(Path(p).read_text(encoding="utf-8"))
        ing_by_id[d["_id"]] = d

    # Group cocktails by normalized name to drop duplicate "-2" imports cleanly
    raw_cocktails: list[tuple[Path, dict]] = []
    for p in sorted(glob.glob(str(data_dir / "cocktails" / "*" / "data.json"))):
        path = Path(p)
        d = json.loads(path.read_text(encoding="utf-8"))
        raw_cocktails.append((path, d))

    by_norm_name: dict[str, list[tuple[Path, dict]]] = {}
    for path, d in raw_cocktails:
        norm = re.sub(r"\s+", " ", (d.get("name") or "").strip().lower())
        if not norm:
            continue
        by_norm_name.setdefault(norm, []).append((path, d))

    selected_cocktails: list[tuple[Path, dict]] = []
    for norm, group in sorted(by_norm_name.items()):
        if len(group) == 1:
            selected_cocktails.append(group[0])
        else:
            # Prefer canonical slug without trailing "-2", or IBA Cocktail
            def rank(entry: tuple[Path, dict]) -> tuple[int, int, str]:
                _, item = entry
                slug = item.get("_id") or ""
                is_iba = 0 if "IBA Cocktail" in (item.get("tags") or []) else 1
                is_dup_slug = 1 if re.search(r"-\d+$", slug) else 0
                return (is_iba, is_dup_slug, slug)

            group.sort(key=rank)
            selected_cocktails.append(group[0])

    # Sort final recipes alphabetically by name
    selected_cocktails.sort(key=lambda pair: (pair[1].get("name") or "").strip().lower())

    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    if OUT_IMAGES.exists():
        shutil.rmtree(OUT_IMAGES)

    output_recipes: list[dict] = []
    spirit_counts: Counter[str] = Counter()
    category_counts: Counter[str] = Counter()
    glass_counts: Counter[str] = Counter()

    for path, d in selected_cocktails:
        name = re.sub(r"\s+", " ", (d.get("name") or "").strip())
        description = (d.get("description") or "").strip()
        garnish = (d.get("garnish") or "").strip()
        raw_glass = (d.get("glass") or "").strip().lower()
        glassware = GLASS_MAP.get(raw_glass, "ROCKS")
        category = infer_cocktail_category(d, glassware)
        raw_ings = sorted(d.get("ingredients") or [], key=lambda x: x.get("sort") or 999)
        base_spirit = infer_base_spirit(raw_ings, ing_by_id)
        instructions = parse_instructions(d.get("instructions"))

        seen_ing_norms: set[str] = set()
        mapped_ings: list[dict] = []
        for item in raw_ings:
            iid = item.get("_id") or ""
            ing_data = ing_by_id.get(iid)
            ing_name = title_case_ingredient(item.get("name") or (ing_data or {}).get("name") or "")
            if not ing_name:
                continue
            ing_norm = ing_name.lower()
            if ing_norm in seen_ing_norms:
                continue
            seen_ing_norms.add(ing_norm)
            ing_cat = map_ingredient_category(ing_data, iid)
            mapped_ings.append(
                {
                    "name": ing_name,
                    "category": ing_cat,
                    "amount": format_amount(item),
                    "isOptional": bool(item.get("optional", False)),
                }
            )

        if not mapped_ings:
            continue

        spirit_counts[base_spirit] += 1
        category_counts[category] += 1
        glass_counts[glassware] += 1

        output_recipes.append(
            {
                "name": name,
                "description": description,
                "category": category,
                "baseSpirit": base_spirit,
                "glassware": glassware,
                "garnish": garnish,
                "instructions": instructions,
                "ingredients": mapped_ings,
            }
        )

    # Write compact JSON (recipe metadata only; no third-party photos bundled)
    OUT_JSON.write_text(
        json.dumps(output_recipes, ensure_ascii=False, separators=(",", ":")),
        encoding="utf-8",
    )

    unique_ings = {
        ing["name"].strip().lower()
        for r in output_recipes
        for ing in r["ingredients"]
    }
    print(f"Wrote {len(output_recipes)} recipes ({len(unique_ings)} unique ingredients)")
    print(f"JSON size: {OUT_JSON.stat().st_size / 1024:.1f} KB")
    print("Base spirits:", spirit_counts.most_common())
    print("Categories:", category_counts.most_common())
    print("Glassware:", glass_counts.most_common())


if __name__ == "__main__":
    main()
