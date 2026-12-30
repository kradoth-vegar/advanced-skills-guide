#!/usr/bin/env python3
"""Builds src/main/resources/com/advancedskillsguide/bank_recipes.tsv.

usage: build_bank_recipes.py <materials.tsv from build_materials.py> <recipes.json> <osrs-dumps checkout> <output.tsv>

Adds what matters when taking things out of the bank: essence and talismans for runes, the herb and vial of water for
unfinished potions, and the other tools that work just as well.

One line per recipe: skill, level, name, label, makes, materials, tools, from, icon
A material is item:quantity, with | between items of which one is needed. "from" is item>materials, for a material that
can be made on the spot. "icon" is the potion, as the skill guide shows an ingredient instead.
"""
import json
import re
import sys

ESSENCE, PURE = "1436|7936|24704", "7936|24704"
TALISMANS = {
    "Air": "5527|1438", "Mind": "5529|1448", "Water": "5531|1444", "Earth": "5535|1440", "Fire": "5537|1442",
    "Body": "5533|1446", "Cosmic": "5539|1454", "Chaos": "5543|1452", "Astral": "9106", "Nature": "5541|1462",
    "Law": "5545|1458", "Death": "5547|1456", "Wrath": "22121|22118"}
RUNES = [("Air", 1), ("Mind", 2), ("Water", 5), ("Earth", 9), ("Fire", 14), ("Body", 20), ("Cosmic", 27), ("Chaos", 35),
         ("Astral", 40), ("Nature", 44), ("Law", 54), ("Death", 65), ("Wrath", 95)]
COMBINED = {"Mist runes", "Dust runes", "Mud runes", "Smoke runes", "Steam runes", "Lava runes", "Sunfire runes", "Aether runes"}
TOOLS = {"2347": "2347|25644|29775", "8794": "8794|9625|24880", "946": "946|31043",
         "1755": "1755|34024", "1733": "1733|29920"}
# The costume needle replaces both the needle and the thread
THREAD, NEEDLE, COSTUME_NEEDLE = "1734", "1733", "29920"
VIAL, COCONUT_MILK = 227, 5935


def item_names(dump):
    names, current = {}, None
    for line in open(dump + "/config/dump.obj", encoding="utf-8", errors="replace"):
        if line.startswith("// "):
            current = int(line[3:])
        elif line.startswith("name=") and current is not None:
            names[current] = line[5:].rstrip("\n")
    return names


def main():
    source, recipes, dump, target = sys.argv[1:5]
    names = item_names(dump)
    ids = {}
    for i, name in sorted(names.items()):
        ids.setdefault(name.lower(), i)

    def herb(name):
        clean = ids.get(name) or ids.get(name + " leaf") or ids.get(name + " weed")
        grimy = ids.get("grimy " + names[clean].lower())
        return "%d|%d" % (clean, grimy) if grimy else str(clean)

    start = {}
    for i, name in names.items():
        m = re.fullmatch(r"(Guam|Marrentill|Tarromin|Harralander|Ranarr|Irit|Avantoe|Kwuarm|Cadantine|Dwarf weed|Torstol|"
                         r"Lantadyme|Toadflax|Snapdragon|Huasca) potion \(unf\)", name)
        if m:
            start[str(i)] = "%s:1,%d:1" % (herb(m[1].lower()), VIAL)
    start[str(ids["antidote+ (unf)"])] = "%s:1,%d:1" % (herb("toadflax"), COCONUT_MILK)
    start[str(ids["antidote++ (unf)"])] = "%s:1,%d:1" % (herb("irit"), COCONUT_MILK)
    start[str(ids["weapon poison+ (unf)"])] = "%d:1,%d:1" % (ids["cactus spine"], COCONUT_MILK)
    start[str(ids["weapon poison++ (unf)"])] = "%d:1,%d:1" % (ids["cave nightshade"], COCONUT_MILK)

    nails = "|".join(str(ids[k + " nails"]) for k in ("bronze", "iron", "steel", "black", "mithril", "adamantite", "rune", "dragon"))
    paints = "|".join(str(i) for i, n in sorted(names.items()) if n.lower().endswith(" paint") and 32000 < i < 32200)

    products = {}
    for r in json.load(open(recipes, encoding="utf-8"))["recipes"]:
        if r.get("productId") and r.get("skill", "").lower() == "herblore":
            key = (r["level"], frozenset(i["itemId"] for i in r["ingredients"]))
            # Most potions are made with three doses
            if key not in products or names.get(r["productId"], "").endswith("(3)"):
                products[key] = r["productId"]

    out = []
    for name, level in RUNES:
        out.append(("12", str(level), name + " runes", "", "1", (ESSENCE if level <= 20 else PURE) + ":1", TALISMANS[name], "", ""))
    out.append(("12", "77", "Blood runes", "Dark essence", "1", "7938:1", "", "", ""))
    out.append(("12", "77", "Blood runes", "Pure essence", "1", PURE + ":1", "5549|1450", "", ""))
    out.append(("12", "90", "Soul runes", "", "1", "7938:1", "", "", ""))
    for line in open(source, encoding="utf-8"):
        if line.startswith("#") or not line.strip():
            continue
        skill, level, name, label, makes, materials, tools = line.rstrip("\n").split("\t")
        if skill == "12" and name.endswith(" runes"):
            if name not in COMBINED:
                continue
            materials += ",%s:1" % PURE
        materials = materials.replace("1539=Nails", nails).replace("32096=Paint of that trim", paints)
        icon = ""
        if skill == "9":
            icon = str(products.get((int(level), frozenset(int(m.split(":")[0].split("|")[0]) for m in materials.split(","))), ""))
        assert "=" not in materials, line
        if NEEDLE in tools.split(","):
            materials = ",".join(re.sub(r"^%s:" % THREAD, "%s|%s:" % (THREAD, COSTUME_NEEDLE), m) for m in materials.split(","))
        tools = ",".join(TOOLS.get(t, t) for t in tools.split(",") if t)
        made = [m.split(":")[0] for m in materials.split(",") if m.split(":")[0] in start]
        out.append((skill, level, name, label, makes, materials, tools, made[0] + ">" + start[made[0]] if made else "", icon))

    with open(target, "w", encoding="utf-8", newline="\n") as f:
        f.write("# Recipes for skill guide entries. Recipe data: OSRS Wiki contributors, CC BY-NC-SA 3.0\n")
        f.writelines("\t".join(r) + "\n" for r in out)
    print(len(out), "recipes,", sum(1 for r in out if r[7]), "with an unfinished potion; paints", paints, "nails", nails)


main()
