"""How to make the materials themselves, for showing the whole process of a recipe.

The recipe data has most of it. What is here by hand was checked against the OSRS Wiki in December 2026, because the data
lacks an ingredient, or mixes up items that have the same name.
"""
import json
import re

# The source has another item with the same name for these: one from a quest, a nest that is not empty, a pouch from a
# quest, and a hay sack that already has the spear
WRONG_ITEMS = {23804: 23964, 5074: 5075, 6819: 5512, 6058: 6057}


def read_recipes(path):
    with open(path, encoding="utf-8") as file:
        recipes = json.load(file)["recipes"]
    for recipe in recipes:
        if recipe["name"] == "Crystal dust":
            recipe["productId"] = WRONG_ITEMS[recipe["productId"]]
        for item in recipe["ingredients"]:
            item["itemId"] = WRONG_ITEMS.get(item["itemId"], item["itemId"])
    return recipes


KNIFE = 946
WATER = 1929, 1937, 1921
TROWEL, WATERING_CAN = 5325, 5340
PIE_SHELL, POTATO, COOKED_MEAT = 2315, 1942, (2142, 2140)
IRON_SPIT = 7225


def ids(text):
    result = set()
    for part in text.split():
        first, _, last = part.partition("-")
        result.update(range(int(first), int(last or first) + 1))
    return result


# Items to take from the recipe data. Others are bought, gathered or taken as they are, such as flour, vials and rope.
FROM_DATA = ids(
    # Bars, planks, and what is made of them for a boat or a building
    "2349 2351 2353 2355 2357 2359 2361 2363 9467 13354 32889 32892 960 8778 8780 8782 31432 31435 31438 "
    "31999 32002 32005 32008 32011 32014 32017 32020 32023 32026 32029 32032 32035 32038 3420 8792 1940 1941 "
    "32041 32044 32047 32050 32053 32056 32059 32062 32065 32068 32071 32074 32077 32080 "
    # Clay, glass, leather, cloth and gems
    "1761 1787 1789 1791 4438 1775 1781 567 10980 4525 4527 4535 4540 4542 4544 4546 1741 1743 1745 2505 2507 2509 6289 10820 "
    "1063 1095 1129 2370 1759 31463 31466 31469 31472 31475 31478 33384 33387 33390 29299 29301 3385 3387 3393 "
    "1601 1603 1605 1607 1609 1611 1613 1615 6573 19493 19496 22251 22254 22257 22260 22263 22266 "
    # Fletching
    "39-46 48 50 52-54 56 58 60 62 64 66 68 70 72 819-824 877 1777 2864 2865 4825 9139-9144 9187-9194 9375-9382 9416 11875 "
    "19570 19572 19574 19576 19578 19580 19584 19595 19598 19604 19607 21338 21350 21352 25853 30998 31004 31010 "
    # Smithing
    "2893 30848 30854 30858 30862 30864 "
    # Herblore
    "235 241 6693 9018 9736 10111 21975 26368 29079 31708 31710 2152 "
    # Cooking
    "319 329 333 361 1861 2140 2142 1863 1865 1871 1889 1891 1953 1975 2104 2106 2110 2112 2116 2118 2122 2124 2283 2289 "
    "2307 2309 2315 2317 2319 2321 4237 5988 5992 6008 6701 6703 7062 7064 7066 7068 7070 7072 7074 7076 7078 7080 7082 7084 "
    "7086 7515 7517 7527 7528 7529 19656 20752 21684 22789 30979 31686 31692 31700")

# item: makes, [(items to choose from, quantity)], tools
BY_HAND = {
    # Crystal dust
    23964: (10, [((23962,), 1)], (233,)),
    1881: (1, [((1861,), 1), ((1957,), 1), ((1982,), 1), ((1923,), 1)], (KNIFE,)),
    2001: (1, [((1921,), 1), ((POTATO,), 1), (COOKED_MEAT, 1)], ()),
    2009: (1, [((2001,), 1), ((2007,), 1)], ()),
    2287: (1, [((2283,), 1), ((1982,), 1), ((1985,), 1)], ()),
    339: (1, [((341,), 1)], ()),
    7168: (1, [((PIE_SHELL,), 1), ((6032,), 1), ((1929,), 1), ((434,), 1)], ()),
    7176: (1, [((PIE_SHELL,), 1), ((1982,), 1), ((1957,), 1), ((1965,), 1)], ()),
    7186: (1, [((PIE_SHELL,), 1), ((333,), 1), ((339,), 1), ((POTATO,), 1)], ()),
    7196: (1, [((PIE_SHELL,), 1), ((329,), 1), ((361,), 1), ((POTATO,), 1)], ()),
    7206: (1, [((PIE_SHELL,), 1), ((2136,), 1), ((2876,), 1), ((3226,), 1)], ()),
    7216: (1, [((PIE_SHELL,), 1), ((5504,), 1), ((5982,), 1), ((1955,), 1)], ()),
    7224: (1, [((3226,), 1), ((IRON_SPIT,), 1)], ()),
    7230: (1, [((2876,), 1), ((IRON_SPIT,), 1)], ()),
    9984: (1, [((9978,), 1), ((IRON_SPIT,), 1)], ()),
    9992: (1, [((9986,), 1), ((IRON_SPIT,), 1)], ()),
    6293: (1, [((6291,), 1), ((6305,), 1)], ()),
}

DOUGH, SPICE, EQUA, TOAD_LEGS, WORM, CHEESE = 2171, 2169, 2128, 2152, 2162, 1985
TRAY, TIN, MOULD, SHAKER, GLASS = 2165, 2164, 2166, 2025, 2026
LEMON, ORANGE, PINEAPPLE, LIME = 2102, 2108, 2114, 2120
VODKA, GIN, WHISKY, BRANDY, CREAM, CHOCOLATE, CHOCOLATE_DUST = 2015, 2019, 2017, 2021, 2130, 1973, 1975


def _gnome(tools, *materials):
    return 1, [((m,), 1) if isinstance(m, int) else ((m[0],), m[1]) for m in materials], tools


# Their half made versions all have the same few names, so show everything that goes into them instead
GNOME_FOOD = {
    "Toad crunchies": _gnome((TRAY, SPICE), DOUGH, (TOAD_LEGS, 2), EQUA),
    "Spicy crunchies": _gnome((TRAY, SPICE), DOUGH, (EQUA, 2)),
    "Worm crunchies": _gnome((TRAY, SPICE), DOUGH, (WORM, 2), EQUA),
    "Chocolate chip crunchies": _gnome((TRAY, SPICE), DOUGH, (CHOCOLATE, 2), CHOCOLATE_DUST),
    "Fruit batta": _gnome((TIN, SPICE), DOUGH, (EQUA, 4), 2122, 2110, 2116),
    "Toad batta": _gnome((TIN, SPICE), DOUGH, EQUA, CHEESE, TOAD_LEGS),
    "Worm batta": _gnome((TIN, SPICE), DOUGH, WORM, CHEESE, EQUA),
    "Vegetable batta": _gnome((TIN,), DOUGH, (1982, 2), 2126, 1957, CHEESE, 1965, EQUA),
    "Worm hole": _gnome((MOULD, SPICE), DOUGH, (WORM, 4), (1957, 2), EQUA),
    "Tangled toads' legs": _gnome((MOULD, SPICE), DOUGH, (TOAD_LEGS, 4), (CHEESE, 2), 2126, (EQUA, 2)),
    "Chocolate bomb": _gnome((MOULD,), DOUGH, (CHOCOLATE, 4), EQUA, CHOCOLATE_DUST, (CREAM, 2)),
    "Fruit Blast": _gnome((SHAKER,), GLASS, PINEAPPLE, LEMON, ORANGE, 2106),
    "Pineapple Punch": _gnome((SHAKER,), GLASS, (PINEAPPLE, 2), LEMON, ORANGE, 2122, 2116, 2112),
    "Wizard Blizzard": _gnome((SHAKER,), GLASS, (VODKA, 2), GIN, LIME, LEMON, ORANGE, 2116, 2124),
    "Short Green Guy (SGG)": _gnome((SHAKER,), GLASS, VODKA, (LIME, 3), 2124, EQUA),
    "Drunk Dragon": _gnome((SHAKER,), GLASS, VODKA, GIN, 2126, 2116, CREAM),
    "Chocolate Saturday": _gnome((SHAKER,), GLASS, WHISKY, CHOCOLATE, EQUA, 1927, CHOCOLATE_DUST, CREAM),
    "Blurberry Special": _gnome((SHAKER,), GLASS, VODKA, BRANDY, GIN, (LEMON, 2), ORANGE, 2104, 2110, EQUA, 2124),
}

# Runes are for spells that do the same. The others are other ways that are not the ordinary one.
OTHER_WAYS = re.compile(r".* rune|smithing catalyst|sawmill (coupon|voucher).*|(?!feather).+ feather|pat of not .*|tenti .*|"
                        r"corrupted .*|crystal shards?|damaged .*|malformed .*|oyster pearls|hair", re.I)
# The recipe data has a disguise for getting to where it is made
NOT_TOOLS = {4031}
SKILLS = {None, "Cooking", "Crafting", "Fletching", "Smithing"}


class Steps:
    def __init__(self, recipes, names):
        self.names = names
        self.found = {}
        for r in recipes:
            if r.get("productId") in FROM_DATA and (r.get("skill") in SKILLS or "hull parts" in r["name"]) and r.get("ingredients"):
                self.found.setdefault(r["productId"], []).append(r)
        products = {r["productId"]: r for r in recipes if r.get("productId") and r.get("skill") == "Farming"}
        missing = FROM_DATA - set(self.found)
        assert not missing, sorted((i, names.get(i)) for i in missing)
        self.made = dict(BY_HAND)
        for item, ways in self.found.items():
            self.made.setdefault(item, self.choose(item, ways))
        for item in products:
            if not names.get(item, "").endswith(" sapling"):
                continue
            # A watered seedling, and before that a seedling
            seedling = item
            while len(products[seedling]["ingredients"]) == 1 and products[seedling]["ingredients"][0]["itemId"] in products:
                seedling = products[seedling]["ingredients"][0]["itemId"]
            parts = products[seedling]["ingredients"]
            if len(parts) == 2:
                parts.sort(key=lambda i: "plant pot" in names[i["itemId"]])
                self.made[item] = 1, [((i["itemId"],), i["quantity"]) for i in parts], (TROWEL, WATERING_CAN)

    def choose(self, item, ways):
        ways = [r for r in ways if not any(OTHER_WAYS.fullmatch(self.names.get(i["itemId"], "")) for i in r["ingredients"])]
        assert ways, (item, self.names[item])

        def cost(r):
            coins = sum(i["quantity"] for i in r["ingredients"] if i["itemId"] == 995)
            # The cheapest tanner, but the ordinary furnace. That takes more coal than the Blast Furnace. Thread is
            # left out of the data for the costume needle.
            return coins, -len(r["ingredients"]), -sum(i["quantity"] for i in r["ingredients"])

        best = min(ways, key=cost)
        materials = [([i["itemId"]], i["quantity"]) for i in best["ingredients"]]
        for r in ways:
            other = {(i["itemId"], i["quantity"]) for i in r["ingredients"]}
            mine = {(i["itemId"], i["quantity"]) for i in best["ingredients"]}
            # A choice of one material, such as what the water is in
            if r is not best and r.get("makes", 1) == best.get("makes", 1) and len(other) == len(mine) and len(other - mine) == 1:
                (new, quantity), (old, before) = (other - mine).pop(), (mine - other).pop()
                if quantity == before:
                    next(m for m in materials if m[0][0] == old)[0].append(new)
        for options, _ in materials:
            if 1929 in options:
                options[:] = [i for i in WATER if i in options]
            else:
                options[:] = list(dict.fromkeys(options))
        tools = tuple(t for t in best.get("tools", []) if t not in NOT_TOOLS)
        return best.get("makes", 1), [(tuple(dict.fromkeys(o)), q) for o, q in materials], tools

    def of(self, materials, start=()):
        """The steps for a list of item choices, each after everything that needs what it makes."""
        done, order = set(start), []

        def visit(item, path):
            assert item not in path, (item, path)
            if item in done:
                return
            done.add(item)
            for options, _ in self.made[item][1]:
                walk(options, path + (item,))
            order.append(item)

        def walk(options, path):
            # Which nails, or which kind of cooked meat, does not matter. One of them is enough.
            if len(options) <= 4 and options[0] in self.made:
                visit(options[0], path)

        for options in reversed(materials):
            walk(options, ())
        return [(item,) + self.made[item] for item in reversed(order)]
