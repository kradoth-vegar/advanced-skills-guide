package com.advancedskillsguide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class RecipesTest
{
	@Test
	public void findsEntriesAsTheGuideShowsThem() throws IOException
	{
		final Recipes recipes = Recipes.load();
		final int smithing = GuideSkill.SMITHING.getId();
		final List<Recipe> longsword = recipes.find(smithing, "6", "Bronze longswords<br>2 bars");
		assertEquals(1, longsword.size());
		assertEquals(List.of(new Recipe.Material(List.of(new Recipe.Option(2349, null)), 2)), longsword.get(0).getMaterials());
		assertEquals(4, recipes.find(smithing, "5", "Members: Bronze cannonballs<br>1 bar makes 4").get(0).getMakes());
		assertTrue(recipes.find(GuideSkill.AGILITY.getId(), "1", "Anything").isEmpty());
	}

	@Test
	public void readsChoicesNamesAndLabels() throws IOException
	{
		final Recipes recipes = Recipes.load();
		final List<Recipe> ring = recipes.find(GuideSkill.CRAFTING.getId(), "75", "Slayer ring");
		assertEquals(1, ring.size());
		assertEquals(2, ring.get(0).getMaterials().get(1).getOptions().size());
		assertTrue(recipes.find(GuideSkill.CRAFTING.getId(), "35", "Broodoo shield").get(0).getMaterials().stream()
			.anyMatch(material -> "Nails".equals(material.getOptions().get(0).getName())));
		assertEquals(List.of("Raft", "Skiff", "Sloop (level 50)"), recipes.find(GuideSkill.SAILING.getId(), "20", "Oak hull").stream()
			.map(Recipe::getLabel).collect(Collectors.toList()));
	}
}
