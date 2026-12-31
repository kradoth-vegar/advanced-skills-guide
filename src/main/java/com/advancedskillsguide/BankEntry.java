package com.advancedskillsguide;

import java.util.List;
import java.util.Map;
import lombok.Value;

/** Something that can be made, from one of the sections of the skill guide. */
@Value
class BankEntry
{
	GuideSkill skill;
	/** The level of its own skill. */
	int level;
	int tab;
	/** The title of the section. */
	String section;
	String name;
	int itemId;
	/** Shown instead of the item, or null. */
	GuideEntry.Sprite sprite;

	/** Identifies the entry, see {@link BankRecipes#key}. */
	String key;
	List<BankRecipe> recipes;
	/** In lower case, for the search. */
	String searchText;
	String materialText;

	/** All levels it takes for one of its recipes, with its own skill first. */
	Map<GuideSkill, Integer> getLevels(BankRecipe recipe)
	{
		return recipe.getLevels().isEmpty() ? Map.of(skill, level) : recipe.getLevels();
	}
}
