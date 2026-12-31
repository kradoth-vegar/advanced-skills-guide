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
	/** How to make the materials themselves. Each comes after everything that needs what it makes. */
	List<Step> steps;
	/** The item to show for what it makes, or -1 for the one of the skill guide. */
	int icon;
	/** The experience for making it once, which can be more than one item, or 0 if it is not known. */
	double xp;

	/** @param amount how many are made */
	long getXp(long amount)
	{
		return Math.round(xp * amount / makes);
	}

	@Value
	static class Step
	{
		/** What it makes. */
		int item;
		int makes;
		List<Material> materials;
		List<Material> tools;
	}

	@Value
	static class Material
	{
		/** Only one of these is needed. */
		List<Integer> items;
		int quantity;
	}
}
