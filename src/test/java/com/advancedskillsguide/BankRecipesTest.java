package com.advancedskillsguide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.io.IOException;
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
	public void unfinishedPotionsCanBeMadeOnTheSpot() throws IOException
	{
		final BankRecipe recipe = strength();
		assertEquals(KWUARM_UNF, recipe.getMadeItem());
		assertEquals(157, recipe.getIcon());
		assertEquals(List.of(new BankRecipe.Material(List.of(KWUARM, GRIMY_KWUARM), 1), new BankRecipe.Material(List.of(VIAL), 1)),
			recipe.getMadeFrom());
	}

	@Test
	public void costumeNeedleReplacesNeedleAndThread() throws IOException
	{
		final BankRecipe recipe = BankRecipes.load().find(Recipes.key(GuideSkill.CRAFTING.getId(), "11", "Leather vambraces")).get(0);
		assertEquals(List.of(1734, BankRecipe.COSTUME_NEEDLE, 1741, 1733), items(BankLayout.of(recipe, true, 0, i -> true, "")));
		final BankLayout only = BankLayout.of(recipe, true, 0, i -> i == BankRecipe.COSTUME_NEEDLE, "");
		assertEquals(List.of(BankRecipe.COSTUME_NEEDLE, 1741), items(only));
		assertEquals(1, only.getHeadings().size());
	}

	@Test
	public void canBeArranged() throws IOException
	{
		final BankLayout layout = BankLayout.of(strength(), true, 50, i -> false, "");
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
		assertEquals(List.of(KWUARM_UNF, LIMPWURT, KWUARM, VIAL), items(BankLayout.of(strength(), true, 0, i -> false, "")));
		assertEquals(List.of(KWUARM_UNF, LIMPWURT, KWUARM, GRIMY_KWUARM, VIAL),
			items(BankLayout.of(strength(), false, 0, i -> true, "")));
	}

	@Test
	public void showsBagsOnlyIfTheyAreInTheBank() throws IOException
	{
		final int openPouch = 29998;
		final List<Integer> without = items(BankLayout.of(strength(), true, 0, i -> false, ""));
		assertTrue(without.stream().noneMatch(item -> item == 29996 || item == openPouch));
		final BankLayout with = BankLayout.of(strength(), true, 0, i -> i == openPouch, "");
		assertEquals(List.of(KWUARM_UNF, LIMPWURT, KWUARM, VIAL, openPouch), items(with));
		assertEquals("Tools", with.getHeadings().get(2).getText());
		assertEquals(without, items(BankLayout.of(strength(), false, 0, i -> i == openPouch, "")));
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
}
