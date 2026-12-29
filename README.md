# Advanced Skills Guide

The skill guide of the game, with all skills in one window, a search bar and the materials for what you can make.

This uses the new-style skill guide. If the game is set to the old one, the plugin shows the new one in its place. You can
turn that off with **Always use the new skill guide** in the settings of the plugin.

![The materials for a Dragon helm and a Dragon keel, for each size of boat](docs/materials.png)

## All skills in one window

Open the guide of any skill from the skills tab. The icons on the left switch to the guide of another skill, without
closing the window, and go back to the section you looked at last in that skill.

## Materials

Click **Materials** below something you can make to see what you need, with the amounts. This covers Cooking,
Construction, Crafting, Farming, Firemaking, Fletching, Herblore, Runecraft, Sailing and Smithing, and the runes for
spells.

- Boat parts have a separate list for the raft, the skiff and the sloop.
- Construction shows what it takes to upgrade, for what is built on top of something else.
- It only says which kind of nails you need if it matters. The essence for runes is left out.

Click **Amount** to say how many you want to make, and the materials are multiplied. Click a material to see how to make
it in turn, and **Back** to return.

Materials are green when you have enough and red when you do not. That counts your inventory, your bank and your rune
pouch, but not staves that replace runes. The bank is counted after you have opened it once since you logged in. Until
then, only what you have enough of in your inventory gets a colour.

In the settings, **Open all materials** shows them right away, and **Show tools** adds what you need but do not use up,
such as a hammer or a mould.

## Search

Click the search bar or press **Ctrl+F** and type. The search goes through the guides of all skills, and looks at names,
skills, sections and materials: `steel bar` finds everything that is made from steel bars, and opens their materials. Up
to 100 results are shown.

Click a result to go to it and open its materials, and **Back** to return to the results. **Enter** keeps the results,
**Esc** clears the search.

![Search results from different sections](docs/search.png)

## Good to know

- Entries without materials are not made from anything, or the materials are not known yet. Please open an issue if
  something is missing or wrong.
- The materials are part of the plugin. It makes no network requests.

## Credits

The recipe data comes from the [OSRS Wiki](https://oldschool.runescape.wiki) and its contributors, licensed under
[CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/). See `THIRD-PARTY-NOTICES`.
