package com.advancedskillsguide;

import lombok.Value;

/** What the skill guide was showing. */
@Value
class Place
{
	int skill;
	int tab;
	int firstLevel;
	int lastLevel;
	/** Empty if it was not showing search results. */
	String query;
	int scroll;
}
