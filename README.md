# Skill Recipes

The skill guides of the game in one window, with the materials for everything you can make. The same recipes are in your
bank: pick a skill, pick what to make, and withdraw the materials.

This plugin was called Advanced Skills Guide before.

- [**In the skill guide**](#in-the-skill-guide): switch between all skills, search them all, and see the materials.
- [**In your bank**](#in-your-bank): everything you can make with a skill, and a tab with the materials for it.

This covers Cooking, Construction, Crafting, Farming, Firemaking, Fletching, Herblore, Runecraft, Sailing and Smithing, the
runes for Magic spells, and the few things that are made with other skills.

## In the skill guide

This uses the new-style skill guide. If the game is set to the old one, the plugin shows the new one in its place. You can
turn that off with **Always use the new skill guide** in the settings of the plugin.

![The materials for a Dragon helm and a Dragon keel, for each size of boat](docs/materials.png)

### All skills in one window

Open the guide of any skill from the skills tab. The icons on the left switch to the guide of another skill, without
closing the window, and go back to the section you looked at last in that skill.

### Materials

Click **Materials** below something you can make to see what you need, with the amounts.

- Boat parts have a separate list for the raft, the skiff and the sloop.
- Construction shows what it takes to upgrade, for what is built on top of something else.
- It only says which kind of nails you need if it matters. The essence for runes is left out.

Click **Amount** to say how many you want to make, and the materials are multiplied. Click a material to see how to make
it in turn, and **Back** to return. Right-click **Materials** and choose **Show in bank** to have the materials ready the
next time you open your bank.

Materials are green when you have enough and red when you do not. That counts your inventory, your bank and your rune
pouch, but not staves that replace runes. The bank is counted after you have opened it once since you logged in. Until
then, only what you have enough of in your inventory gets a colour.

In the settings, **Open all materials** shows them right away, and **Show tools** adds what you need but do not use up,
such as a hammer or a mould.

### Search

Click the search bar or press **Ctrl+F** and type. The search goes through the guides of all skills, and looks at names,
skills, sections and materials: `steel bar` finds everything that is made from steel bars, and opens their materials. Up
to 100 results are shown.

Click a result to go to it and open its materials, and **Back** to return to the results. **Enter** keeps the results,
**Esc** clears the search.

![Search results from different sections](docs/search.png)

## In your bank

Click the button on the edge of your bank to open the skills. In fixed mode it is in the title bar.

![The skills in the bank, and the button on its edge](docs/bank_skills.png)

### Pick what to make

Pick a skill to see everything you can make with it. Green means that you have the level, red that you do not. It also says
how many you can make with what you have. Click the title of a section to hide it.

Click the star of something to make it a favourite. Favourites are also at the top of the list of their skill.

![What can be made with Herblore: green with the level for it, red without](docs/bank_list.png)

The search bar, or **Ctrl+F**, searches all skills by name, skill, section and material.

### Withdraw the materials

Click something to see only its materials and tools. They are the items in your bank, so you withdraw them as usual.

- Below each material is how many you need. What you do not have is faded. Click it to see how to make it, if you can.
- Something is green if you have all the levels for it, yellow if only another skill is too low, and red if the skill itself
  is. The recipe shows all the levels, with those you have in green.
- Below **Can make** is the experience for making all of that. It is only for the last step, and without bonuses such as
  outfits. For Farming it is for planting, and for checking the health of trees and bushes. It is left out where it is not
  known, such as for boat parts.
- Below them is how to make the materials themselves, step by step. A dragonfruit pie also shows the pie shell, the pastry
  dough, and the flour and water for it. **Can make** counts all of it.
  The amounts are the total for making it once, such as all the logs for the hull of a sloop.
- Potions also show the herb and the vial of water for the unfinished potion, and runes show the essence and the talisman
  or tiara.
- Bags and pouches that save you trips show among the tools if they are in your bank: the reagent pouch, coal bag, plank
  sack, gem bags, log basket, essence pouches, rune pouch, seed box and bottomless compost bucket. What is inside them is
  not counted.
- Tools that do the same are below each other, with the best one at the top.
- A costume needle, jeweller's chisel, fletching knife, crystal saw and Imcando hammer count as the tools they replace.

![The materials for a Prayer restore potion in the bank](docs/bank_materials.png)

### Arrange the materials

Drag the materials to where you want them. This is saved for each recipe, and nothing moves in your real bank. **Reset**
puts them back.

### Close it

- **Back** goes back one step at a time.
- **Shift+Esc** or the button on the edge goes back to the items in your bank. You can choose another key in the settings.
- **Esc** closes the bank as usual. The next time, it opens where you left off.

If you only want the skill guide, turn off **Show skills in the bank** in the settings.

## Good to know

- Entries without materials are not made from anything, or the materials are not known yet. Please open an issue if
  something is missing or wrong.
- Levels in the bank include boosts.
- Potions in the potion storage count as yours, and you withdraw them like the items in your bank. If the storage is set to
  another number of doses than the recipe needs, the first click changes that. If you have the potion in the bank itself
  too, those come first. Close the storage before you open the skills in your bank.
- The materials are part of the plugin. It makes no network requests. **Wiki** opens the page in your browser.
- Right-click something to make, or a material, and choose **Wiki** to open its page on the OSRS Wiki. This works in the
  skill guide and in the bank.

## Credits

The recipe data comes from the [OSRS Wiki](https://oldschool.runescape.wiki) and its contributors, licensed under
[CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/). See `THIRD-PARTY-NOTICES`.
