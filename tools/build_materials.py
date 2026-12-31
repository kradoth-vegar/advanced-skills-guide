#!/usr/bin/env python3
"""Builds src/main/resources/com/advancedskillsguide/materials.tsv.

usage: build_materials.py <recipes.json> <osrs-dumps checkout> <output.tsv> [--report]

The skill guide entries come from the game cache dump (table skill_features), the
materials from recipe data generated from the OSRS Wiki. Rune costs of spells are read
from the cache. The plugin itself only reads the finished file.

One line per recipe: skill, level, first line of the entry's text, label, makes, materials, tools
A material is item:quantity, with | between items of which one is needed, and item=name:quantity if it is shown by
another name than that of the item.
"""
import collections
import re
import sys

from extra_materials import EXTRA, NOT_MADE
from process_steps import GNOME_FOOD, read_recipes

SKILLS = dict(enumerate(
    "- Attack Strength Ranged Magic Defence Hitpoints Prayer Agility Herblore Thieving Crafting Runecraft "
    "Mining Smithing Fishing Cooking Firemaking Woodcutting Fletching Slayer Farming Construction Hunter Sailing".split()))
MAX_RECIPES = 6
RUNE_PARAMS = ((365, 366), (367, 368), (369, 370), (606, 607))


def blocks(path):
    current = None
    for line in open(path, encoding="utf-8", errors="replace"):
        line = line.rstrip("\n")
        if line.startswith("// "):
            current = {"id": int(line[3:]), "lines": []}
        elif line.startswith("[") and current is not None:
            current["name"] = line[1:-1]
        elif not line and current is not None:
            yield current
            current = None
        elif current is not None:
            current["lines"].append(line)
    if current is not None:
        yield current


def norm(name):
    name = re.sub(r"<[^>]+>", " ", name).lower().replace("\u00a0", " ")
    name = re.sub(r"\([^)]*\)", " ", name).replace("'", "").replace("-", " ")
    words = re.sub(r"[^a-z0-9 ]", " ", name).split()
    return " ".join(w[:-1] if len(w) > 3 and w.endswith("s") and not w.endswith("ss") else w for w in words)


PRODUCTION = {"Crafting", "Smithing", "Fletching", "Herblore", "Cooking", "Runecraft", "Construction", "Sailing", "Farming",
              "Firemaking"}
# guide text -> recipe name, where the game and the wiki use different names
ALIASES = {
    "anti poison potion": "antipoison", "stat restore potion": "restore potion", "guthix balance potion": "guthix balance",
    "prayer restore potion": "prayer potion", "super attack potion": "super attack",
    "super anti poison potion": "superantipoison", "super energy potion": "super energy",
    "super strength potion": "super strength", "super restore potion": "super restore",
    "super defence potion": "super defence", "gilded mahogany cape rack": "gilded cape rack",
    "oak wardrobe": "oak magic wardrobe", "carved oak wardrobe": "carved oak magic wardrobe",
    "teak wardrobe": "teak magic wardrobe", "carved teak wardrobe": "carved teak magic wardrobe",
    "mahogany wardrobe": "mahogany magic wardrobe", "gilded mahogany wardrobe": "gilded magic wardrobe",
    "marble wardrobe": "marble magic wardrobe",
    "anti firebreath potion": "antifire potion",
    "extended antifire potion": "extended antifire", "holy symbol": "unstrung symbol", "unholy symbol": "unstrung emblem",
    "cup": "unfired cup", "plant pot": "unfired plant pot", "silver crossbow bolt": "silver bolt",
    "red topaz amulet": "topaz amulet u",
    "magic essence potion": "magic essence", "woad": "woad leaf", "yak hide body armour": "yak hide armour",
    "crystal shield": "crystal shield", "marrentill": "grimy marrentill", "chocolate chip crunchy": "chocchip crunchy",
    "chocolate chip crunchie": "chocchip crunchie", "cheese and tomato batta": "cheesetom batta",
    "vegetable ball": "vegetable ball", "baked potato with chilli con carne": "chilli potato",
    "baked potato with egg and tomato": "egg potato", "baked potato with mushroom and onion": "mushroom potato",
    "baked potato with tuna and sweetcorn": "tuna potato", "scrambled egg and tomato": "egg and tomato",
    "fried mushroom and onion": "mushroom and onion", "tuna and sweetcorn": "tuna and corn",
}
ALIASES.update({h: "grimy " + h for h in (
    "guam leaf", "tarromin", "harralander", "ranarr weed", "toadflax", "irit leaf", "avantoe", "kwuarm",
    "snapdragon", "huasca", "cadantine", "lantadyme", "dwarf weed", "torstol", "belladonna")})
FARMING_ONLY = {k for k, v in ALIASES.items() if v.startswith("grimy ")}
TINDERBOX = 590
# Not the items meant: Pat of not garlic butter, and a staff without a name
REPLACE_ITEMS = {24788: 6697, 8843: 2416}


def special(skill, text, icon, objs_by_title):
    """Entries whose materials follow from the text itself."""
    if skill == "Fletching":
        m = re.match(r"(\d+) Arrow shafts \((.+)\)", text)
        if m:
            return [{"makes": int(m[1]), "ingredients": [{"itemId": objs_by_title[m[2].lower()], "quantity": 1}],
                     "tools": [946]}]
    if skill == "Firemaking" and re.search(r" logs( \(barbarian technique\))?$", text):
        if "pyre" in text:
            return []
        return [{"ingredients": [{"itemId": icon, "quantity": 1}],
                 "tools": [] if "barbarian" in text else [TINDERBOX]}]
    return []


# Everything that takes feathers also takes the coloured ones
FEATHERS = re.compile(r".+ feather", re.I)


NAILS = re.compile(r"(bronze|iron|steel|black|mithril|adamantite|rune|dragon) nails", re.I)
STEEL_NAILS = 1539
ANGLERS_PAINT = 32102
BOATS = ("Raft", "Skiff", "Sloop")


def any_nails(skill, recipe):
    """Whether it does not matter which nails are used. The wiki lists one kind for these all the same."""
    name = recipe.get("name", "")
    if skill == "Construction":
        return "repair kit" not in name.lower() and "Wyrmscraig" not in name and "Crab trap" not in name \
            and recipe.get("skill") == skill
    return name.startswith(("Broodoo shield", "Fishing Crane"))


def tidy(skill, text, found, icon, names):
    """Leaves out ways that only differ from another one in something that does not matter."""
    def materials(r):
        return [names.get(i["itemId"], "") for i in r["ingredients"]]

    def prefer(keep):
        kept = [r for r in found if keep(r)]
        return kept or found

    def without(*parts):
        return prefer(lambda r: not any(p.lower() in r.get("name", "").lower() for p in parts))

    # Items from the Gauntlet have the names of real ones
    found = without("(basic)", "(attuned)", "(perfected)", "The Gauntlet", "Corrupted ")
    # Unstrung bows and unfinished potions have the same name as the finished ones, but for the part in brackets
    found = prefer(lambda r: not re.search(r"\((u|unf)\)", r.get("name", "")) or r.get("productId") == icon)
    # It saves the thread, but the ordinary way is with thread
    found = without("Costume needle")
    found = prefer(lambda r: not any(FEATHERS.fullmatch(m) for m in materials(r)))

    if skill == "Construction":
        # What it takes to upgrade, not to build it from nothing
        found = without("(Total)", "Mahogany Homes")
        m = re.search(r"upgrade from (\w+)", text)
        if m:
            found = prefer(lambda r: "Upgrade - " + m[1] in r.get("name", ""))
        found = prefer(lambda r: not any("blueprints" in x for x in materials(r)))
    else:
        found = without("(Upgrade")
    if skill == "Smithing":
        found = without("Superheat", "Blast Furnace", "Catalysed", "Double ammo mould")
    if skill in ("Smithing", "Crafting"):
        found = prefer(lambda r: r.get("productId") == icon)
        if len(found) > 1 and any("Crystal" in m for r in found for m in materials(r)):
            found = found[:1]
    if skill == "Runecraft":
        found = prefer(lambda r: not any("extract" in m for m in materials(r)))
    if skill == "Farming":
        found = prefer(lambda r: not any(m.startswith("Grimy ") for m in materials(r)))
    if skill == "Herblore":
        found = prefer(lambda r: "Unfinished potion" not in materials(r))
        found = prefer(lambda r: not any("mixture" in m.lower() for m in materials(r)))
        if len(found) > 1:
            found = prefer(lambda r: not any("(unf)" in m for m in materials(r)))

    # Upgrading a potion works with any number of doses, so show it for a full one
    best = {}
    for r in found:
        doses = [int(d) for m in materials(r) for d in re.findall(r"\((\d)\)$", m)]
        key = tuple(sorted(re.sub(r"\(\d\)$", "", m) for m in materials(r))) if doses else id(r)
        if key not in best or sum(doses) > best[key][0]:
            best[key] = (sum(doses), r)
    found = [r for _, r in best.values()]
    return found[:1] if skill == "Herblore" else found


def merge(ways):
    """One way with a choice of material, if that is all the ways differ in."""
    if len(ways) < 2 or len({makes for _, makes, _, _ in ways}) > 1:
        return ways
    sets = [set(m) for _, _, m, _ in ways]
    common = set.intersection(*sets)
    rest = [w - common for w in sets]
    if any(len(w) != 1 for w in rest) or len({next(iter(w))[1] for w in rest}) > 1:
        return ways
    label, makes, materials, tools = ways[0]
    choice = "|".join(next(iter(w))[0] for w in rest)
    quantity = next(iter(rest[0]))[1]
    return [(label, makes, tuple((choice, quantity) if m not in common else m for m in materials), tools)]


def overlap(a, b):
    a = {"wood" if w == "wooden" else w for w in a.split()}
    b = {"wood" if w == "wooden" else w for w in b.split()}
    return len(a & b) / max(1, len(a | b))


def main():
    recipes_path, dump, out_path = sys.argv[1:4]
    recipes = read_recipes(recipes_path)
    by_product = collections.defaultdict(list)
    by_name = collections.defaultdict(list)
    for r in recipes:
        skill = r.get("skill", "").capitalize()
        r["ingredients"] = [i for i in r["ingredients"] if i["itemId"] > 0]
        if not skill or not r["ingredients"]:
            continue
        if r["productId"]:
            by_product[skill, r["productId"]].append(r)
        by_name[skill, norm(r["name"])].append(r)
    any_product = collections.defaultdict(list)
    for r in recipes:
        if r["productId"] and r["ingredients"] and r.get("skill"):
            any_product[r["productId"]].append(r)

    objs, titles, names = {}, {}, {}
    for b in blocks(dump + "/config/dump.obj"):
        params = {}
        for l in b["lines"]:
            m = re.match(r"param=param_(\d+),(.*)", l)
            if m:
                params[int(m[1])] = m[2]
        objs[b["name"]] = (b["id"], params)
        title = next((l[5:].lower() for l in b["lines"] if l.startswith("name=")), None)
        if title:
            names[b["id"]] = next(l[5:] for l in b["lines"] if l.startswith("name="))
            titles.setdefault(title, b["id"])

    out, seen, fuzzy = [], set(), []
    matched, later = {}, []
    hits, misses = collections.Counter(), collections.defaultdict(list)

    def emit(skill_id, level, text, found):
        skill = SKILLS[skill_id]
        ways = []
        for r in found:
            ingredients = []
            for i in r["ingredients"]:
                item, name = REPLACE_ITEMS.get(i["itemId"], i["itemId"]), names.get(i["itemId"], "")
                if skill == "Runecraft" and (name.endswith((" essence", " extract")) or "essence fragments" in name):
                    # Everyone knows that runes are made of essence
                    continue
                if NAILS.fullmatch(name) and any_nails(skill, r):
                    ingredients.append(("%d=Nails" % STEEL_NAILS, i["quantity"]))
                elif text == "Trims" and name.endswith(" paint"):
                    ingredients.append(("%d=Paint of that trim" % item, i["quantity"]))
                else:
                    ingredients.append((str(item), i["quantity"]))
            if not ingredients:
                continue
            boat = next((b for b in BOATS if "(%s)" % b in r.get("name", "")), "")
            if boat and skill == "Sailing" and r["level"] > level:
                boat += " (level %d)" % r["level"]
            # A patch gives a varying number of crops
            makes = 1 if skill == "Farming" else r.get("makes", 1)
            way = (boat, makes, tuple(sorted(ingredients, key=lambda i: int(i[0].split("=")[0]))), tuple(r.get("tools", [])))
            if not any(way[:3] == w[:3] or text == "Trims" and boat == w[0] for w in ways):
                ways.append(way)
        if not ways:
            return
        hits[skill] += 1
        ways = merge(ways) if not ways[0][0] else ways
        for label, makes, ingredients, tools in ways[:MAX_RECIPES]:
            line = "\t".join((str(skill_id), str(level), text, label, str(makes),
                              ",".join("%s:%d" % i for i in ingredients), ",".join(map(str, tools))))
            if line not in seen:
                seen.add(line)
                out.append(line)

    for b in blocks(dump + "/config/dump.dbrow"):
        if "table=skill_features" not in b["lines"]:
            continue
        data = collections.defaultdict(list)
        for l in b["lines"]:
            if l.startswith("data="):
                key, _, value = l[5:].partition(",")
                data[key].append(value)
        text = data["text"][0].split("<br>")[0].strip() if data["text"] else ""
        icon = objs.get(data["icon"][0], (0, {}))[0] if data["icon"] else 0
        for entry in data["skill"]:
            skill_id, level, tab = map(int, entry.split(","))
            skill = SKILLS.get(skill_id)
            if not text or not skill or (skill, text) in NOT_MADE:
                continue
            if skill not in PRODUCTION and (skill, text) in EXTRA:
                later.append((skill_id, level, tab, text, icon))
                continue
            found = []
            if skill == "Magic":
                if not data["otherdata_magic"]:
                    continue
                params = objs[data["otherdata_magic"][0]][1]
                runes = [(objs[params[a]][0], int(params[n])) for a, n in RUNE_PARAMS
                         if a in params and params[a] in objs and int(params.get(n, 0)) > 0]
                found = [{"ingredients": [{"itemId": i, "quantity": q} for i, q in runes], "level": level}] if runes else []
            else:
                pool = list(by_product.get((skill, icon), [])) if icon else []
                name = norm(text)
                if name.startswith("spirit tree") and "planted" in name:
                    name = "spirit tree"
                elif name not in FARMING_ONLY or skill == "Farming":
                    name = ALIASES.get(name, name)
                if "(bedroom)" in text:
                    name = name.replace("magic wardrobe", "wardrobe")
                named = by_name.get((skill, name), [])
                pool += [r for r in named if r not in pool]
                exact = [r for r in pool if r["level"] == level]
                near = [r for r in pool if norm(r["name"]) == name]
                if skill == "Sailing" and any("(%s)" % b in r["name"] for r in pool for b in BOATS):
                    exact = pool
                if skill in ("Crafting", "Smithing") and icon:
                    # Singing crystal is Smithing for the wiki, and both for the game
                    sung = any_product[icon] + [r for r in by_name["Smithing", name] if "rystal" in text]
                    exact = [r for r in sung if r["level"] == level and r["skill"] in ("Crafting", "Smithing")] or exact
                found = special(skill, text, icon, titles) or exact or near
                if not found and skill in PRODUCTION and icon:
                    found = [r for r in any_product[icon] if r["level"] == level]
                if not found and skill == "Construction" and tab > 1:
                    same = [(overlap(norm(r["name"]), norm(text)), i) for i, r in enumerate(recipes)
                            if r.get("skill") == skill and r["level"] == level and r["ingredients"]]
                    best = max(same, default=(0, 0))
                    if best[0] >= 0.5:
                        base = norm(recipes[best[1]]["name"])
                        found = [recipes[i] for _, i in same if norm(recipes[i]["name"]) == base]
                        fuzzy.append((text, recipes[best[1]]["name"]))
                found.sort(key=lambda r: ("uperheat" in r.get("name", ""), norm(r.get("name", "")) != name))
            if len(found) > 1:
                found = tidy(skill, text, found, icon, names)
            if found and skill in PRODUCTION:
                matched[text] = found
            elif not found and skill in PRODUCTION and tab != 0 and level > 0:
                later.append((skill_id, level, tab, text, icon))
                continue
            if not found:
                misses[skill].append((level, tab, text, icon))
                continue
            emit(skill_id, level, text, found)

    # the same entry often stands in two guides, e.g. boat parts under Construction and Sailing
    for skill_id, level, tab, text, icon in later:
        extra = EXTRA.get((SKILLS[skill_id], text)) or EXTRA.get((SKILLS[skill_id], re.sub(r" \([^)]*\)$", "", text)))
        if extra:
            hits[SKILLS[skill_id]] += 1
            for label, makes, materials, tools in extra if isinstance(extra, list) else [("",) + extra]:
                ingredients = ["%s:%d" % ("|".join(str(i) for i in choice) if choice[0] else titles[choice[1].lower()], quantity)
                               for choice, quantity in materials]
                out.append("\t".join((str(skill_id), str(level), text, label, str(makes), ",".join(ingredients),
                                      ",".join(map(str, tools)))))
        elif text in matched:
            emit(skill_id, level, text, matched[text])
        else:
            misses[SKILLS[skill_id]].append((level, tab, text, icon))

    cooking = str(next(i for i, s in SKILLS.items() if s == "Cooking"))
    for i, line in enumerate(out):
        fields = line.split("\t")
        if fields[0] == cooking and fields[2] in GNOME_FOOD:
            makes, materials, tools = GNOME_FOOD[fields[2]]
            out[i] = "\t".join(fields[:4] + [str(makes), ",".join("%d:%d" % (c[0], q) for c, q in materials),
                                            ",".join(map(str, tools))])

    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("# Materials for skill guide entries. Recipe data: OSRS Wiki contributors, CC BY-NC-SA 3.0\n")
        f.write("\n".join(out) + "\n")
    print(len(out), "recipes")
    if "--report" in sys.argv:
        for s in sorted(set(hits) | set(misses)):
            print(s, hits[s], "matched,", len(misses[s]), "without")
        print("by similar name:", fuzzy)
        for s in sorted(PRODUCTION):
            print("==", s, [m for m in misses[s] if 0 < m[0] < 99 and m[1] != 0 and not (s in ("Sailing", "Construction") and m[1] < 5)])


if __name__ == "__main__":
    main()
