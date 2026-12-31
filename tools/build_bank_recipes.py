#!/usr/bin/env python3
"""Builds src/main/resources/com/advancedskillsguide/bank_recipes.tsv.

usage: build_bank_recipes.py <materials.tsv from build_materials.py> <recipes.json> <osrs-dumps checkout> <output.tsv>

Adds what matters when taking things out of the bank: essence and talismans for runes, the herb and vial of water for
unfinished potions, how to make the materials themselves, and the other tools that work just as well.

One line per recipe: skill, level, name, label, makes, materials, tools, from, icon, helpers, experience, levels
A material is item:quantity, with | between items of which one is needed. "from" is how to make the materials, with ;
between the steps. A step is item*makes>materials>tools, and comes after everything that needs what it makes. "icon" is the potion, as the skill guide shows an ingredient instead. "helpers" are bags and
pouches that save trips to the bank, which only show for players who have them. The experience is added by build_xp.py.
"levels" are skill:level, for what needs other levels than the one of the entry.
"""
import re
import sys

from build_materials import SKILLS, blocks
from extra_materials import LEVELS, MADE
from process_steps import Steps, read_recipes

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

# What the reagent pouch gives from the inside. It also holds ashes, but those have to be taken out.
REAGENTS = {221, 235, 225, 223, 1975, 239, 2152, 9736, 231, 2970, 241, 6049, 245, 3138, 6051, 6693, 21975, 9018, 247, 10111,
            27272, 10937, 6018, 7650, 29993, 6016, 11324, 11326, 30800, 31569, 32357}
REAGENT_POUCH, COAL_BAG, PLANK_SACK = "29996|29998", "12019|24480", "24882"
RUNE_POUCH = "27281|27509|12791|24416"
ESSENCE_POUCHES = "5509,5510|5511,5512|5513,5514|5515,26784|26786"
LOG_BASKET = "28143|28145|28140|28142"
SEED_BOX, COMPOST_BUCKET = "13639|24482", "22997|22994"
COAL, PURE_ESSENCE = 453, 7936
PLANKS = {960, 8778, 8780, 8782, 31432, 31435, 31438}
GEMS, SEMIPRECIOUS_GEMS = {1617, 1619, 1621, 1623, 1631}, {1625, 1627, 1629}
GEM_BAG, SEMIPRECIOUS_GEM_BAG = "33393|33395|12020|24481", "33393|33395|33390|33392|33387|33389|33384|33386"
# Raids, coral, and seeds that need no compost or are not planted from the seed box
NO_COMPOST = {13657, 22875, 23659, 22881, 22883, 22885, 31511, 31513, 31515}
RAID_SEEDS = {20903, 20906, 20909, 13423, 13424, 13425}


def helpers(skill, name, materials, names):
    """The bags and pouches that are of use for a recipe."""
    used = {int(i) for m in materials.split(",") if m for i in m.split(":")[0].split("|")}
    called = [names.get(i, "").lower() for i in used]
    if skill == "9" and used & REAGENTS:
        return REAGENT_POUCH
    if skill == "14" and COAL in used:
        return COAL_BAG
    if skill in ("22", "24") and used & PLANKS:
        return PLANK_SACK
    if skill == "4" and any(n.endswith(" rune") for n in called):
        return RUNE_POUCH
    if skill == "12" and name.endswith(" runes") and PURE_ESSENCE in used:
        return ESSENCE_POUCHES
    if skill == "11" and name.startswith("Cut ") and used & GEMS:
        return GEM_BAG
    if skill == "11" and name.startswith("Cut ") and used & SEMIPRECIOUS_GEMS:
        return SEMIPRECIOUS_GEM_BAG
    if skill in ("17", "19") and any(n.endswith("logs") for n in called):
        return LOG_BASKET
    if skill == "21" and not used & RAID_SEEDS:
        seeds = any(n.endswith((" seed", " spore", " frag")) for n in called)
        compost = (seeds or any(n.endswith(" sapling") for n in called)) and not used & NO_COMPOST
        return ",".join(([SEED_BOX] if seeds else []) + ([COMPOST_BUCKET] if compost else []))
    return ""


def any_needle(materials):
    return ",".join(re.sub(r"^%s:" % THREAD, "%s|%s:" % (THREAD, COSTUME_NEEDLE), m) for m in materials.split(","))


def other_tools(tools):
    return ",".join(TOOLS.get(t, t) for t in tools if t)


def item_names(dump):
    names, current = {}, None
    for line in open(dump + "/config/dump.obj", encoding="utf-8", errors="replace"):
        if line.startswith("// "):
            current = int(line[3:])
        elif line.startswith("name=") and current is not None:
            names[current] = line[5:].rstrip("\n")
    return names


# The skill guide has an entry in each of these skills if making it takes both
TOGETHER = ({"Sailing", "Construction"}, {"Crafting", "Smithing"}, {"Firemaking", "Crafting"}, {"Firemaking", "Construction"},
            {"Runecraft", "Magic"}, {"Magic", "Slayer"}, {"Mining", "Smithing"}, {"Woodcutting", "Firemaking"},
            {"Fishing", "Cooking"}, {"Prayer", "Smithing"})
# Making the parts only takes Construction
PARTS = " hull & hull parts"


def read_levels(dump):
    """The levels of what takes more than one skill, by name."""
    result = {}
    for block in blocks(dump + "/config/dump.dbrow"):
        if "table=skill_features" not in block["lines"]:
            continue
        text = next((l[10:] for l in block["lines"] if l.startswith("data=text,")), "").split("<br>")[0].strip()
        found = {SKILLS.get(int(l.split(",")[1])): int(l.split(",")[2]) for l in block["lines"] if l.startswith("data=skill,")}
        for skills in TOGETHER:
            if skills <= set(found) and not text.endswith(PARTS):
                result[text] = {s: found[s] for s in skills}
    return result


def write_levels(recipe, together, boats):
    skill, name, label = SKILLS[int(recipe[0])], recipe[2], recipe[3]
    levels = dict(LEVELS.get((skill, name), ()))
    if not levels and skill in together.get(name, {}) and together[name][skill] == int(recipe[1]):
        levels = dict(together[name])
        boat = label.split(" (")[0]
        if "Sailing" in levels:
            levels["Sailing"] = max(levels["Sailing"], boats.get((name, boat), 0))
    ids = {v: k for k, v in SKILLS.items()}
    return ",".join("%d:%d" % (ids[s], levels[s]) for s in sorted(levels, key=lambda s: (s != skill, s)))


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

    recipes = read_recipes(recipes)
    steps = Steps(recipes, names)
    for item, parts in start.items():
        parts = [p.split(":") for p in parts.split(",")]
        steps.made[int(item)] = 1, [(tuple(map(int, p[0].split("|"))), int(p[1])) for p in parts], ()

    def write_materials(parts, tools):
        text = ",".join("%s:%d" % ("|".join(map(str, options)), quantity) for options, quantity in parts)
        return any_needle(text) if int(NEEDLE) in tools else text

    def write_steps(materials):
        parts = [tuple(int(i) for i in m.split(":")[0].split("|")) for m in materials.split(",")]
        return ";".join("%d*%d>%s>%s" % (item, makes, write_materials(parts, tools), other_tools(map(str, tools)))
                        for item, makes, parts, tools in steps.of(parts))

    products = {}
    for r in recipes:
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
        if name.startswith("Abyssal Lantern"):
            # One that is lit with other logs works too, and coloured logs do the same as normal ones
            materials = materials.replace("26822:", "|".join(map(str, range(26822, 26850, 2))) + ":")
            materials = materials.replace("1511:", "1511|7404|7405|7406|10328|10329:")
        icon = str(MADE.get((SKILLS[int(skill)], name, label), ""))
        if skill == "9":
            icon = str(products.get((int(level), frozenset(int(m.split(":")[0].split("|")[0]) for m in materials.split(","))), ""))
        assert "=" not in materials, line
        if NEEDLE in tools.split(","):
            materials = any_needle(materials)
        tools = other_tools(tools.split(","))
        out.append((skill, level, name, label, makes, materials, tools, write_steps(materials), icon))

    together = read_levels(dump)
    # Larger boats can take a higher level
    boats = {}
    for recipe in out:
        larger = re.fullmatch(r"(\w+) \(level (\d+)\)", recipe[3])
        if larger:
            boats[recipe[2], larger[1]] = int(larger[2])

    with open(target, "w", encoding="utf-8", newline="\n") as f:
        f.write("# Recipes for skill guide entries. Recipe data: OSRS Wiki contributors, CC BY-NC-SA 3.0\n")
        f.writelines("\t".join(r + (helpers(r[0], r[2], r[5], names), "", write_levels(r, together, boats))) + "\n" for r in out)
    print(len(out), "recipes,", sum(1 for r in out if r[7]), "with steps; paints", paints, "nails", nails)


if __name__ == "__main__":
    main()
