package com.advancedskillsguide;

import java.util.List;
import lombok.Value;

/** One way to make something. */
@Value
class Recipe
{
	/** What it is for, such as the size of the boat, or empty. */
	String label;
	/** How many are made at a time. */
	int makes;
	List<Material> materials;
	/** Items that are needed but not used up. */
	List<Integer> tools;

	@Value
	static class Material
	{
		/** Only one of these is needed. */
		List<Option> options;
		int quantity;
	}

	@Value
	static class Option
	{
		int itemId;
		/** To show instead of the name of the item, or null. */
		String name;
	}
}
