"""Adds the experience to bank_recipes.tsv, in its own column: what making it once gives, or nothing if it is not known.

    python3 -B tools/build_xp.py recipes.json osrs-dumps bank_recipes.tsv

skill_xp.tsv is what the skill calculator of RuneLite has. The rest is from the wiki.
"""
import collections
import os
import re
import sys

import build_bank_recipes as bank
import build_materials as guide
from process_steps import read_recipes

COLUMN = 10

# RuneLite has these for one item, and not for all that are made at a time
PER_ITEM = {"Fletching"}
PER_ITEM_NAMES = {"Amethyst bolt tips", "Amethyst arrowtips", "Amethyst javelin tips", "Amethyst dart tips"}

# What building with a material gives. Planks are left out, as they do not give a whole number.
BUILDING = {"oak plank": 60, "teak plank": 90, "mahogany plank": 140, "gold leaf": 300, "marble block": 500, "magic stone": 1000,
            "steel bar": 20, "bolt of cloth": 15, "soft clay": 10, "molten glass": 1, "limestone brick": 20}

# Either not the same for each, or not known for sure
UNKNOWN = {("Construction", "Large orrery"), ("Fletching", "Hunter's spears"), ("Magic", "Ape Atoll Teleport")}

LOGS = {"Normal": (10, 40), "Achey": (10, 40), "Oak": (15, 60), "Willow": (22.5, 90), "Teak": (26.2, 105), "Arctic Pine": (31.2, 125),
        "Maple": (33.7, 135), "Mahogany": (39.3, 157.5), "Yew": (50.6, 202.5), "Camphor": (61.2, 245), "Magic": (75.9, 303.8),
        "Ironwood": (80, 320), "Redwood": (87, 350), "Rosewood": (105, 420)}
OILS = {"Oak": 10, "Willow": 15, "Teak": 15, "Arctic Pine": 10, "Maple": 15, "Mahogany": 15, "Yew": 20, "Camphor": 20, "Magic": 20,
        "Ironwood": 20, "Redwood": 20, "Rosewood": 20, "Normal": 10}

WIKI = {
    "Herblore": {
        "Attack mix": 8, "Antipoison mix": 12, "Relicym's mix": 14, "Strength mix": 17, "Restore mix": 21, "Energy mix": 23,
        "Defence mix": 25, "Agility mix": 27, "Combat mix": 28, "Prayer mix": 29, "Super attack mix": 33, "Anti-poison supermix": 35,
        "Fishing mix": 38, "Super energy mix": 39, "Hunting mix": 40, "Super strength mix": 42, "Magic essence mix": 43,
        "Super restore mix": 48, "Super defence mix": 50, "Antidote+ mix": 52, "Antifire mix": 53, "Ranging mix": 54, "Magic mix": 57,
        "Zamorak mix": 58, "Stamina mix": 60, "Extended antifire mix": 61, "Ancient mix": 63, "Super antifire mix": 70,
        "Extended super antifire mix": 78},
    "Prayer": {"Fortify Elidinis' Ward": 260},
    "Cooking": {"Cheese and tomato batta": 158},
    # Planting, and for what is only checked or picked once also that
    "Farming": {
        "Barley": 8.5, "Hammerstone hops": 9, "Asgarnian hops": 10.9, "Yanillian hops": 14.5, "Krandorian hops": 17.5,
        "Wildblood hops": 23, "Redberry bushes": 75.5, "Cadavaberry bushes": 120.5, "Dwellberry bushes": 209,
        "Jangerberry bushes": 335, "White berry bushes": 515.5, "Poison ivy bushes": 795, "Marigolds": 55.5, "Rosemary": 78.5,
        "Nasturtiums": 130.5, "Woad": 136, "Limpwurt plants": 141.5},
    # Six at a time
    "Fletching": {
        "Bronze 'brutal' arrows": 6 * 1.4, "Iron 'brutal' arrows": 6 * 2.6, "Steel 'brutal' arrows": 6 * 5.1,
        "Black 'brutal' arrows": 6 * 6.5, "Mithril 'brutal' arrows": 6 * 7.5, "Adamant 'brutal' arrows": 6 * 10.2,
        "Rune 'brutal' arrows": 6 * 12.5},
    "Magic": {
        "Level 1 Enchant": 17.5, "Level 2 Enchant": 37, "Level 3 Enchant": 59, "Level 4 Enchant": 67, "Level 5 Enchant": 78,
        "Level 6 Enchant": 97, "Level 7 Enchant": 110, "Astral Contact": 63},
    "Construction": {"Wooden workbench": 143, "Boss lair display": 1483, "Basic jewellery box": 605, "Fancy jewellery box": 1350,
                     "Ornate jewellery box": 2680, "Mahogany adventure log": 504, "Gilded adventure log": 1100,
                     "Marble adventure log": 1160, "Quest list": 310, "Mounted coins": 800, "Mounted emblem": 5300,
                     "Ancient Altar": 1490, "Lunar Altar": 1957, "Dark Altar": 3888},
    "Crafting": {"Holy symbol": 50, "Unholy symbol": 50},
}
THRALLS = {"Lesser": 55, "Superior": 70, "Greater": 88}

# Depends on the altar, which is the one of the rune that is not brought along
COMBINATIONS = {
    "Mist runes": {"Water": 8, "Air": 8.5}, "Dust runes": {"Earth": 8.3, "Air": 9}, "Mud runes": {"Earth": 9.3, "Water": 9.5},
    "Smoke runes": {"Fire": 8.5, "Air": 9.5}, "Steam runes": {"Fire": 9.3, "Water": 10}, "Lava runes": {"Fire": 10, "Earth": 10.5}}


# Built on top of these, which only gives experience for the rest of the materials
UPGRADED = re.compile(r"(crafting table \d|tool store \d|steel framed bench|bench with vice|"
                      r"\w+( \w+)? (magic wardrobe|cape rack|fancy dress box|armour case|treasure chest))$")


def base(name):
    return guide.norm(re.sub(r"\(.*?\)", "", name))


class Finder:
    def __init__(self, recipes_file, dumps):
        self.names = bank.item_names(dumps)
        self.skills = {str(k): v for k, v in guide.SKILLS.items()}
        self.read_icons(dumps)
        self.read_actions()
        self.products = collections.defaultdict(list)
        for recipe in read_recipes(recipes_file):
            if recipe.get("productId") and recipe.get("skill") and recipe["ingredients"]:
                self.products[recipe["skill"].lower(), recipe["level"]].append(recipe)

    def read_icons(self, dumps):
        ids = {b["name"]: b["id"] for b in guide.blocks(dumps + "/config/dump.obj")}
        self.icons = collections.defaultdict(set)
        for block in guide.blocks(dumps + "/config/dump.dbrow"):
            if "table=skill_features" not in block["lines"]:
                continue
            data = collections.defaultdict(list)
            for line in block["lines"]:
                if line.startswith("data="):
                    key, _, value = line[5:].partition(",")
                    data[key].append(value)
            if data["icon"] and data["icon"][0] in ids:
                text = data["text"][0].split("<br>")[0].strip() if data["text"] else ""
                for entry in data["skill"]:
                    skill, level, _ = entry.split(",")
                    self.icons[skill, level, text].add(ids[data["icon"][0]])

    def read_actions(self):
        self.actions = collections.defaultdict(list)
        with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "skill_xp.tsv")) as file:
            for line in file:
                fields = line.rstrip("\n").split("\t")
                values = dict(x.split("=", 1) for x in fields[2:])
                items = {int(values.get("itemId", 0)), int(values.get("icon", 0) or 0)} - {0}
                name = values.get("name") or self.names.get(int(values.get("itemId", 0)), fields[1])
                self.actions[fields[0], int(values["level"])].append(
                    (float(values["xp"]), items, {base(name), base(fields[1].replace("_", " "))}))

    def from_calculator(self, skill, row):
        """By what the skill guide shows for it, then by what it makes, then by its name."""
        materials = {(int(m.split(":")[0].split("|")[0]), int(m.split(":")[1])) for m in row[5].split(",")}
        shown = set(self.icons[row[0], row[1], row[2]])
        if row[8]:
            shown.add(int(row[8]))
        made = {r["productId"] for r in self.products[skill.lower(), int(row[1])]
                if {(i["itemId"], i["quantity"]) for i in r["ingredients"]} == materials and r.get("makes", 1) == int(row[4])}
        name = base(guide.ALIASES.get(guide.norm(row[2]), row[2]))
        actions = self.actions[skill, int(row[1])]
        named = [a for a in actions if name in a[2]]
        for found in ([a for a in actions if a[1] & shown], [a for a in actions if a[1] & made], named):
            for some in (found, [a for a in found if a in named], [a for a in found if a[1] & shown]):
                if len({a[0] for a in some}) == 1:
                    return some[0][0]
        return None

    def find(self, row):
        skill, name, makes = self.skills[row[0]], row[2], int(row[4])
        materials = [(self.names.get(int(m.split(":")[0].split("|")[0]), "?"), int(m.split(":")[1])) for m in row[5].split(",")]
        if (skill, name) in UNKNOWN:
            return None
        if name in WIKI.get(skill, {}):
            return WIKI[skill][name]
        if name in COMBINATIONS:
            return next(xp for rune, xp in COMBINATIONS[name].items() if materials[0][0] == rune + " rune")
        if name == "Blood runes":
            return 24.425 if materials[0][0].startswith("Dark essence") else 10.5
        if skill == "Farming" and name.startswith("Spirit trees"):
            return 19501.3
        if skill == "Fletching" and "Arrow shafts" in name:
            return makes / 3
        thrall = re.match(r"Resurrect (\w+) (Ghost|Skeleton|Zombie)", name)
        if thrall:
            return THRALLS[thrall[1]]
        logs = re.match(r"(.+) (pyre ships|pyre logs|logs \(barbarian technique\))$", name)
        if logs and logs[2] == "pyre ships":
            return LOGS[logs[1]][0 if skill == "Crafting" else 1]
        if logs and logs[2] == "pyre logs":
            return OILS.get(logs[1])
        if logs:
            # The same as with a tinderbox
            item = int(row[5].split(",")[0].split(":")[0].split("|")[0])
            found = {a[0] for (s, _), actions in self.actions.items() if s == skill for a in actions if item in a[1]}
            return found.pop() if len(found) == 1 else None
        xp = self.from_calculator(skill, row)
        if xp is not None:
            return xp * makes if skill in PER_ITEM or name in PER_ITEM_NAMES else xp
        materials = [m for m in materials if not UPGRADED.match(m[0].lower())]
        if skill == "Construction" and all(m.lower() in BUILDING for m, _ in materials):
            return sum(BUILDING[m.lower()] * amount for m, amount in materials)
        return None


def main():
    finder = Finder(sys.argv[1], sys.argv[2])
    lines = open(sys.argv[3]).read().splitlines()
    missing = collections.defaultdict(list)
    for i, line in enumerate(lines):
        if not line or line.startswith("#"):
            continue
        fields = line.split("\t")
        row = fields[:COLUMN]
        xp = finder.find(row)
        if xp is None:
            missing[finder.skills[row[0]]].append(row[2])
        lines[i] = "\t".join(row + ["" if xp is None else "%g" % round(xp, 3) if xp < 1e5 and round(xp, 3) == float("%g" % round(xp, 3)) else repr(round(xp, 3))] + fields[COLUMN + 1:])
    with open(sys.argv[3], "w", newline="\n") as file:
        file.write("\n".join(lines) + "\n")
    for skill, names in missing.items():
        print(skill, len(names), "; ".join(names))


if __name__ == "__main__":
    main()
