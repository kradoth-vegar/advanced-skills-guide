package com.advancedskillsguide;

import java.util.List;
import lombok.Value;

/** One way to make something, with everything to take out of the bank for it. */
@Value
class BankRecipe
{
	/** Can be used instead of thread and a needle, and is not used up. */
	static final int COSTUME_NEEDLE = 29920;

	/** What sets it apart from the other ways, such as the size of the boat, or empty. */
	String label;
	/** How many are made at a time. */
	int makes;
	List<Material> materials;
	/** Items that are needed but not used up. */
	List<Material> tools;
	/** Items that save trips to the bank, such as a coal bag. They are not needed, so they only show if they are in the bank. */
	List<Material> helpers;
	/** The material that can be made on the spot, or -1. */
	int madeItem;
	/** What to make that material from. */
	List<Material> madeFrom;
	/** The item to show for what it makes, or -1 for the one of the skill guide. */
	int icon;

	@Value
	static class Material
	{
		/** Only one of these is needed. */
		List<Integer> items;
		int quantity;
	}
}
