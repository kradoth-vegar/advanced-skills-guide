package com.advancedskillsguide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.Test;

public class BankRecipesTest
{
	private static final int KWUARM_UNF = 105;
	private static final int LIMPWURT = 225;
	private static final int KWUARM = 263;
	private static final int GRIMY_KWUARM = 213;
	private static final int VIAL = 227;

	private static BankRecipe strength() throws IOException
	{
		return BankRecipes.load().find(Recipes.key(GuideSkill.HERBLORE.getId(), "55", "Super strength potion")).get(0);
	}

	private static List<Integer> items(BankLayout layout)
	{
		return layout.getCells().stream().map(BankLayout.Cell::getItemId).collect(Collectors.toList());
	}

	@Test
	public void findsEntriesAsTheGuideShowsThem() throws IOException
	{
		final BankRecipes recipes = BankRecipes.load();
		final BankRecipe longsword = recipes.find(Recipes.key(GuideSkill.SMITHING.getId(), "6", "Bronze longswords<br>2 bars")).get(0);
		assertEquals(List.of(new BankRecipe.Material(List.of(2349), 2)), longsword.getMaterials());
		assertTrue(longsword.getTools().get(0).getItems().contains(2347));
		assertEquals(2, recipes.find(Recipes.key(GuideSkill.RUNECRAFT.getId(), "77", "Blood runes")).size());
	}

	@Test
	public void bankedXpIsForEachTimeItIsMade() throws IOException
	{
		final BankRecipes recipes = BankRecipes.load();
		// 15 at a time for 55 experience
		final BankRecipe tar = recipes.find(Recipes.key(GuideSkill.HERBLORE.getId(), "39", "Tarromin tar")).get(0);
		assertEquals(55, tar.getXp(15));
		assertEquals(56980, tar.getXp(15540));
		// 1.3 for each arrow
		assertEquals(1300, recipes.find(Recipes.key(GuideSkill.FLETCHING.getId(), "1", "Bronze arrows")).get(0).getXp(1000));
	}

	@Test
	public void usesTheItemsOfTheGameAndNotOfQuests() throws IOException
	{
		final BankRecipe divine = BankRecipes.load().find(Recipes.key(GuideSkill.HERBLORE.getId(), "70", "Divine super attack potion")).get(0);
		assertTrue(divine.getMaterials().contains(new BankRecipe.Material(List.of(23964), 4)));
	}

	@Test
	public void spiritShieldsNeedMoreThanTheLevelForWearingThem() throws IOException
	{
		final List<BankRecipe> shields = BankRecipes.load().find(Recipes.key(GuideSkill.PRAYER.getId(), "70", "Arcane & Spectral spirit shields"));
		assertEquals(2, shields.size());
		assertEquals("Arcane", shields.get(0).getLabel());
		assertEquals("Spectral", shields.get(1).getLabel());
		assertEquals(Map.of(GuideSkill.PRAYER, 90, GuideSkill.SMITHING, 85), shields.get(1).getLevels());
	}

	@Test
	public void stepsHaveTheTotalForTheWholeBoat() throws IOException
	{
		final BankRecipe sloop = BankRecipes.load().find(Recipes.key(GuideSkill.SAILING.getId(), "1", "Wooden hull")).get(2);
		final List<BankRecipe.Step> steps = sloop.getTotalSteps();
		// 16 large parts of 5 parts of 5 planks
		assertEquals(List.of(32062, 32041, 960), steps.stream().map(BankRecipe.Step::getItem).collect(java.util.stream.Collectors.toList()));
		assertEquals(16, steps.get(0).getMakes());
		assertEquals(80, steps.get(1).getMakes());
		assertEquals(400, steps.get(2).getMakes());
		assertTrue(steps.get(2).getMaterials().contains(new BankRecipe.Material(List.of(1511), 400)));
		assertEquals("3M", BankWindow.shorten(3_000_000));
		assertEquals("600K", BankWindow.shorten(600_000));
	}

	@Test
	public void leavesOutWhatIsNotMade() throws IOException
	{
		final BankRecipes recipes = BankRecipes.load();
		assertTrue(recipes.find(Recipes.key(GuideSkill.PRAYER.getId(), "80", "Elidinis' Ward")).isEmpty());
		// The room, and not the nexus in it
		assertTrue(recipes.find(Recipes.key(GuideSkill.CONSTRUCTION.getId(), "72", "Portal nexus")).isEmpty());
		assertEquals(1, recipes.find(Recipes.key(GuideSkill.CONSTRUCTION.getId(), "72", "Marble portal nexus")).size());
	}

	@Test
	public void levelsOfAllSkills() throws IOException
	{
		final BankRecipes recipes = BankRecipes.load();
		final List<BankRecipe> hulls = recipes.find(Recipes.key(GuideSkill.CONSTRUCTION.getId(), "8", "Oak hull"));
		assertEquals(Map.of(GuideSkill.CONSTRUCTION, 8, GuideSkill.SAILING, 20), hulls.get(0).getLevels());
		// A sloop takes a higher level
		assertEquals(Map.of(GuideSkill.CONSTRUCTION, 8, GuideSkill.SAILING, 50), hulls.get(2).getLevels());
		assertEquals(GuideSkill.CONSTRUCTION, hulls.get(2).getLevels().keySet().iterator().next());
		assertEquals(Map.of(GuideSkill.SMITHING, 70, GuideSkill.CRAFTING, 70),
			recipes.find(Recipes.key(GuideSkill.SMITHING.getId(), "70", "Crystal helm")).get(0).getLevels());
		// There is only room for two
		assertTrue(recipes.all().stream().allMatch(recipe -> recipe.getLevels().size() <= 2));
	}

	@Test
	public void lightingTheLanternTakesALantern() throws IOException
	{
		final BankRecipe recipe = BankRecipes.load()
			.find(Recipes.key(GuideSkill.FIREMAKING.getId(), "75", "Abyssal Lantern (with magic logs)")).get(0);
		assertEquals(0, Stock.countMakeable(recipe, item -> item == 1513 ? 600 : 0));
		// One that is lit with maple logs
		assertEquals(1, Stock.countMakeable(recipe, item -> item == 1513 ? 600 : item == 26840 ? 1 : 0));
	}

	@Test
	public void wikiPages()
	{
		assertEquals("https://oldschool.runescape.wiki/w/Special:Lookup?type=item&id=10144&name=Tarromin%20tar",
			new WikiLinks.Page(10144, "Tarromin tar").getUrl());
		assertEquals("https://oldschool.runescape.wiki/w/Special:Search?search=Wind%20Strike&go=Go",
			WikiLinks.Page.of(GuideSkill.MAGIC, "Wind Strike", 556, false).getUrl());
	}

	@Test
	public void unfinishedPotionsCanBeMadeOnTheSpot() throws IOException
	{
		final BankRecipe recipe = strength();
		assertEquals(1, recipe.getSteps().size());
		assertEquals(KWUARM_UNF, recipe.getSteps().get(0).getItem());
		assertEquals(157, recipe.getIcon());
		assertEquals(List.of(new BankRecipe.Material(List.of(KWUARM, GRIMY_KWUARM), 1), new BankRecipe.Material(List.of(VIAL), 1)),
			recipe.getSteps().get(0).getMaterials());
	}

	@Test
	public void costumeNeedleReplacesNeedleAndThread() throws IOException
	{
		final BankRecipe recipe = BankRecipes.load().find(Recipes.key(GuideSkill.CRAFTING.getId(), "11", "Leather vambraces")).get(0);
		assertEquals(List.of(1734, BankRecipe.COSTUME_NEEDLE, 1741, 995, 1739, 1733), items(BankLayout.of(recipe, true, 0, i -> true, String::valueOf)));
		final BankLayout only = BankLayout.of(recipe, true, 0, i -> i == BankRecipe.COSTUME_NEEDLE, String::valueOf);
		assertEquals(List.of(BankRecipe.COSTUME_NEEDLE, 1741, 995, 1739), items(only));
		assertEquals(2, only.getHeadings().size());
	}

	@Test
	public void canBeArranged() throws IOException
	{
		final BankLayout layout = BankLayout.of(strength(), true, 50, i -> false, String::valueOf);
		assertEquals(Map.of(KWUARM_UNF, 0, LIMPWURT, 1, KWUARM, 8, VIAL, 9), layout.getSlots(50));
		// The vial has no slot, so it comes last
		final BankLayout arranged = layout.arrange(Map.of(KWUARM_UNF, 12, LIMPWURT, 9, KWUARM, 10), 50);
		assertEquals(Map.of(KWUARM_UNF, 12, LIMPWURT, 9, KWUARM, 10, VIAL, 13), arranged.getSlots(50));
		assertEquals(12, BankLayout.slotAt(BankLayout.slotX(12) + 20, BankLayout.slotY(12, 50) + 20, 50));
		assertEquals(-1, BankLayout.slotAt(100, 40, 50));
	}

	@Test
	public void showsAlternativesThatAreInTheBank() throws IOException
	{
		assertEquals(List.of(KWUARM_UNF, LIMPWURT, KWUARM, VIAL), items(BankLayout.of(strength(), true, 0, i -> false, String::valueOf)));
		assertEquals(List.of(KWUARM_UNF, LIMPWURT, KWUARM, GRIMY_KWUARM, VIAL),
			items(BankLayout.of(strength(), false, 0, i -> true, String::valueOf)));
	}

	@Test
	public void showsBagsOnlyIfTheyAreInTheBank() throws IOException
	{
		final int openPouch = 29998;
		final List<Integer> without = items(BankLayout.of(strength(), true, 0, i -> false, String::valueOf));
		assertTrue(without.stream().noneMatch(item -> item == 29996 || item == openPouch));
		final BankLayout with = BankLayout.of(strength(), true, 0, i -> i == openPouch, String::valueOf);
		assertEquals(List.of(KWUARM_UNF, LIMPWURT, KWUARM, VIAL, openPouch), items(with));
		assertEquals("Tools", with.getHeadings().get(2).getText());
		assertEquals(without, items(BankLayout.of(strength(), false, 0, i -> i == openPouch, String::valueOf)));
	}

	@Test
	public void bagsAreWhereTheyAreOfUse() throws IOException
	{
		final BankRecipes recipes = BankRecipes.load();
		assertEquals(List.of(12019, 24480), recipes.find(Recipes.key(GuideSkill.SMITHING.getId(), "30", "Steel")).get(0)
			.getHelpers().get(0).getItems());
		assertEquals(List.of(), recipes.find(Recipes.key(GuideSkill.HERBLORE.getId(), "15", "Serum 207")).get(0).getHelpers());
		assertEquals(5, recipes.find(Recipes.key(GuideSkill.RUNECRAFT.getId(), "65", "Death runes")).get(0).getHelpers().size());
	}

	@Test
	public void showsTheWholeProcess() throws IOException
	{
		final int pie = 22789;
		final int shell = 2315;
		final int dough = 1953;
		final int dish = 2313;
		final int fruit = 22929;
		final int water = 1929;
		final int flour = 1933;
		final BankRecipe recipe = BankRecipes.load().find(Recipes.key(GuideSkill.COOKING.getId(), "73", "Dragonfruit pie")).get(0);
		final BankLayout layout = BankLayout.of(recipe, true, 0, i -> false, String::valueOf);
		assertEquals(List.of("Materials", "Or make the " + pie + " from", "Or make the " + shell + " from", "Or make the " + dough + " from"),
			layout.getHeadings().stream().map(BankLayout.Heading::getText).collect(Collectors.toList()));
		assertEquals(List.of(pie, shell, fruit, dough, dish, water, flour), items(layout));

		final Map<Integer, Long> owned = Map.of(pie, 2L, shell, 1L, fruit, 10L, dish, 5L, 1937, 9L, flour, 4L);
		assertEquals(2 + 1 + 4, Stock.countMakeable(recipe, item -> owned.getOrDefault(item, 0L)));
	}

	@Test
	public void toolsOfAKindAreBelowEachOther() throws IOException
	{
		final BankRecipe recipe = BankRecipes.load().find(Recipes.key(GuideSkill.CONSTRUCTION.getId(), "3", "Clay fireplace")).get(0);
		final BankLayout layout = BankLayout.of(recipe, true, 0, i -> i != 29775, String::valueOf);
		final Map<Integer, BankLayout.Cell> cells = layout.getCells().stream().collect(Collectors.toMap(BankLayout.Cell::getItemId, cell -> cell));
		// Amy's saw, crystal saw, saw
		assertEquals(cells.get(24880).getX(), cells.get(9625).getX());
		assertEquals(cells.get(24880).getX(), cells.get(8794).getX());
		assertTrue(cells.get(24880).getY() < cells.get(9625).getY() && cells.get(9625).getY() < cells.get(8794).getY());
		// The Imcando hammer and the hammer are in the next column
		assertEquals(cells.get(24880).getY(), cells.get(25644).getY());
		assertTrue(cells.get(25644).getX() > cells.get(24880).getX() && cells.get(25644).getY() < cells.get(2347).getY());
	}

	@Test
	public void countsWhatIsSharedOnlyOnce()
	{
		// Two of the material each need one of the same thing
		final BankRecipe.Material shared = new BankRecipe.Material(List.of(3), 1);
		final BankRecipe recipe = new BankRecipe("", 1, List.of(new BankRecipe.Material(List.of(1), 1), new BankRecipe.Material(List.of(2), 1)),
			List.of(), List.of(), List.of(new BankRecipe.Step(1, 1, List.of(shared), List.of()), new BankRecipe.Step(2, 15, List.of(shared), List.of())), -1, 0, Map.of());
		assertEquals(0, Stock.countMakeable(recipe, item -> item == 3 ? 1 : 0));
		// One of it makes fifteen of the second material
		assertEquals(15, Stock.countMakeable(recipe, item -> item == 3 ? 16 : 0));
		assertEquals(14, Stock.countMakeable(recipe, item -> item == 3 ? 15 : 0));
	}

	@Test
	public void everyStepIsNeededBeforeIt() throws IOException
	{
		final BankRecipes recipes = BankRecipes.load();
		int steps = 0;
		for (BankRecipe recipe : recipes.all())
		{
			final List<BankRecipe.Material> before = new ArrayList<>(recipe.getMaterials());
			for (BankRecipe.Step step : recipe.getSteps())
			{
				assertTrue(before.stream().anyMatch(material -> material.getItems().contains(step.getItem())));
				before.addAll(step.getMaterials());
				steps++;
			}
			// Everything without end would never stop counting
			assertTrue(Stock.countMakeable(recipe, item -> 0) == 0);
		}
		assertTrue(steps > 1000);
	}
}
