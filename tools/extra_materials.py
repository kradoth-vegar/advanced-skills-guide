"""Materials of entries that the recipe data has nothing for, from the OSRS Wiki (checked December 2026).

skill, guide text (without what is in brackets after it): makes, [(item ids to choose from, quantity)], tools
or a list of ways: label, makes, materials, tools
"""
HAMMER, SAW, TINDERBOX, CHISEL, KNIFE = 2347, 8794, 590, 1755, 946
OAK_PLANK, TEAK_PLANK, MAHOGANY_PLANK = 8778, 8780, 8782
BUILD = (SAW, HAMMER)
WATERING_CAN = 5340
BONES = (11338, 11337)

EXTRA = {
    ("Construction", "Small portrait"): (1, [((TEAK_PLANK,), 2), ((7995, 7996, 7997), 1)], BUILD),
    ("Construction", "Large portrait"): (1, [((MAHOGANY_PLANK,), 2), ((7998,), 1)], BUILD),
    ("Construction", "Small landscape"): (1, [((TEAK_PLANK,), 3), ((8002, 7999, 8003), 1)], BUILD),
    ("Construction", "Large landscape"): (1, [((MAHOGANY_PLANK,), 3), ((8001, 8000), 1)], BUILD),
    ("Construction", "Small map"): (1, [((TEAK_PLANK,), 2), ((8004,), 1)], BUILD),
    ("Construction", "Medium map"): (1, [((MAHOGANY_PLANK,), 3), ((8005,), 1)], BUILD),
    ("Construction", "Large map"): (1, [((MAHOGANY_PLANK,), 4), ((8006,), 1)], BUILD),
    ("Construction", "Mounted sword"): (1, [((TEAK_PLANK,), 2), ((2402, 35, 6746), 1)], BUILD),
    ("Construction", "Oak mounted fish display"): (1, [((OAK_PLANK,), 2)], BUILD),
    ("Construction", "Mounted Vorkath head"): (1, [((21909,), 1), ((30653,), 1)], BUILD),
    ("Construction", "Mounted Alchemical Hydra head"): (1, [((23079,), 1), ((30653,), 1)], BUILD),
    ("Construction", "Low-level plant"): (1, [((8431,), 1)], (WATERING_CAN,)),
    ("Construction", "Mid-level plants"): (1, [((8433,), 1)], (WATERING_CAN,)),
    ("Construction", "High-level plants"): (1, [((8435,), 1)], (WATERING_CAN,)),
    ("Construction", "Camphor hull & hull parts"): (1, [((None, "Camphor plank"), 5)], BUILD),
    ("Prayer", "Arcane & Spectral spirit shields"): [("Arcane", 1, [((12827,), 1), ((12831,), 1)], (HAMMER,)),
                                                     ("Spectral", 1, [((12823,), 1), ((12831,), 1)], (HAMMER,))],
    ("Prayer", "Fortify Elidinis' Ward"): (1, [((566,), 10000), ((12827,), 1), ((25985,), 1)], ()),
    ("Cooking", "Cheese and tomato batta"): (1, [((2171,), 1), ((1985,), 1), ((1982,), 1), ((2128,), 1)], (2164,)),
    ("Cooking", "Spider"): (1, [((6293, 6295), 1)], ()),
    ("Cooking", "Giant crab meat"): (1, [((7518,), 1)], ()),
    ("Cooking", "Red crab"): (1, [((31686,), 1)], ()),
    ("Cooking", "Blue crab"): (1, [((31692,), 1)], ()),
    ("Cooking", "Rainbow crab"): (1, [((31700,), 1)], ()),
    ("Cooking", "Fried mushroom and onion"): (1, [((None, "Fried mushrooms"), 1), ((None, "Fried onions"), 1)], ()),
    ("Crafting", "Red topaz amulet"): (1, [((None, "Red topaz"), 1), ((None, "Silver bar"), 1)], (1595,)),
    ("Crafting", "Toxic Staff of the Dead"): (1, [((None, "Staff of the Dead"), 1), ((12932,), 1)], (CHISEL,)),
    ("Farming", "Belladonna"): (1, [((5281,), 1)], ()),
    ("Farming", "Hespori"): (1, [((22875,), 1)], ()),
    ("Farming", "Anima: Kronos"): (1, [((22885,), 1)], ()),
    ("Farming", "Anima: Iasor"): (1, [((22883,), 1)], ()),
    ("Farming", "Anima: Attas"): (1, [((22881,), 1)], ()),
    ("Farming", "Golpar"): (1, [((20906,), 1)], ()),
    ("Farming", "Buchu leaf"): (1, [((20909,), 1)], ()),
    ("Farming", "Noxifer"): (1, [((20903,), 1)], ()),
    ("Firemaking", "Torches"): (1, [((596,), 1)], (TINDERBOX,)),
    ("Firemaking", "Candles"): (1, [((36,), 1)], (TINDERBOX,)),
    ("Firemaking", "Oil lamps"): (1, [((4525,), 1), ((1939,), 1)], (TINDERBOX,)),
    ("Firemaking", "Oil lanterns"): (1, [((4535,), 1), ((1939,), 1)], (TINDERBOX,)),
    ("Firemaking", "Bullseye lanterns"): (1, [((4546,), 1), ((1939,), 1)], (TINDERBOX,)),
    ("Firemaking", "Sapphire lanterns"): (1, [((4548,), 1), ((1607,), 1)], (TINDERBOX,)),
    ("Firemaking", "Emerald lanterns"): (1, [((4548,), 1), ((9066,), 1)], (TINDERBOX,)),
    ("Firemaking", "Harpie bug lanterns"): (1, [((7051,), 1)], (TINDERBOX,)),
    ("Fletching", "Mithril grapple-tipped bolts"): (1, [((9142,), 1), ((9416,), 1)], ()),
    ("Fletching", "Ascension bolts"): (10, [((34669,), 1)], (CHISEL,)),
    ("Fletching", "Wasp darts"): (10, [((314,), 10), ((34779,), 10)], ()),
    ("Fletching", "Killer wasp darts"): (10, [((314,), 10), ((34781,), 10)], ()),
}
for hedge, item in (("Thorny", 8437), ("Nice", 8439), ("Small box", 8441), ("Topiary", 8443), ("Fancy", 8445),
                    ("Tall fancy", 8447), ("Tall box", 8449)):
    EXTRA["Construction", hedge + " hedge"] = (1, [((item,), 1)], (WATERING_CAN,))
for wood in "Normal Achey Oak Willow Teak Arctic_Pine Maple Mahogany Yew Camphor Magic Ironwood Redwood Rosewood".split():
    wood = wood.replace("_", " ")
    logs = {"Normal": "Logs", "Achey": "Achey tree logs"}.get(wood, wood.capitalize() + " logs")
    for guide in ("Crafting", "Firemaking"):
        EXTRA[guide, wood + " pyre ships"] = (1, [((None, logs), 1), (BONES, 1)], (TINDERBOX,))
for wood in "normal oak willow maple yew blisterwood magic redwood".split():
    logs = "Logs" if wood == "normal" else wood.capitalize() + " logs"
    EXTRA["Firemaking", "Abyssal Lantern (with %s logs)" % wood] = (1, [((26822,), 1), ((None, logs), 6)], (TINDERBOX,))

# Entries with the name of something else that is made: the plain ward is a drop, and the recipe is for fortifying it. The
# other one is the room, which costs coins, and not the nexus in it.
NOT_MADE = {("Prayer", "Elidinis' Ward"), ("Construction", "Portal nexus")}

# What it makes, for entries whose picture shows something else or that make more than one thing
MADE = {
    ("Prayer", "Arcane & Spectral spirit shields", "Arcane"): 12825,
    ("Prayer", "Arcane & Spectral spirit shields", "Spectral"): 12821,
    ("Prayer", "Fortify Elidinis' Ward", ""): 27251,
    ("Cooking", "Cheese and tomato batta", ""): 2259,
}

# The levels for making it, where the skill guide has the level for wearing it or other skills are needed too
LEVELS = {
    ("Prayer", "Blessed spirit shield"): (("Prayer", 85),),
    ("Prayer", "Arcane & Spectral spirit shields"): (("Prayer", 90), ("Smithing", 85)),
    ("Prayer", "Elysian spirit shield"): (("Prayer", 90), ("Smithing", 85)),
    ("Prayer", "Fortify Elidinis' Ward"): (("Prayer", 90), ("Smithing", 90)),
}
