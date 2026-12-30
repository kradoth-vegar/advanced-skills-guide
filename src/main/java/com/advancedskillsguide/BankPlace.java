package com.advancedskillsguide;

import lombok.Value;
import lombok.With;

/** Where the player is in the window. What is not chosen yet is null. */
@Value
@With
class BankPlace
{
	static final BankPlace START = new BankPlace(null, "", null, 0, 0);

	GuideSkill skill;
	/** What the player searched for, or empty. */
	String query;
	/** The thing to make. */
	BankEntry entry;
	/** Which of the recipes of the entry. */
	int variant;
	/** The first row that is shown of the list. */
	int row;

	BankRecipe getRecipe()
	{
		return entry == null ? null : entry.getRecipes().get(Math.min(variant, entry.getRecipes().size() - 1));
	}
}
