package com.advancedskillsguide;

import lombok.Value;

/** An entry in one of the sections of the skill guide. */
@Value
class GuideEntry
{
	GuideSkill skill;
	int level;
	int tab;
	/** The title of the tab. */
	String section;
	/** What the game shows, without the requirements. */
	String text;
	int itemId;
	/** Shown instead of the item, or null. */
	Sprite sprite;

	/** Identifies the entry, see {@link Recipes#key}. */
	String key;
	/** The first line of the text. */
	String getName()
	{
		return key.substring(key.indexOf('|', key.indexOf('|') + 1) + 1).replaceAll("<[^>]*>", "");
	}

	/** In lower case, for the search. */
	String searchText;
	String materialText;

	@Value
	static class Sprite
	{
		int id;
		int width;
		int height;
		int offsetX;
		int offsetY;
	}
}
