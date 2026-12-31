package com.advancedskillsguide;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
	/** The levels it takes, or empty if that is only the level of the entry in the skill guide. */
	Map<GuideSkill, Integer> levels;

	/** @param amount how many are made */
	long getXp(long amount)
	{
		return Math.round(xp * amount / makes);
	}

	/**
	 * The steps with everything it takes for making this once: how many each step has to make, and the materials for all of
	 * them. What more than one step takes has the total in each of them.
	 */
	List<Step> getTotalSteps()
	{
		final Map<Integer, Integer> totals = new HashMap<>();
		final List<List<Material>> taken = new ArrayList<>();
		final List<Integer> needed = new ArrayList<>();
		taken.add(materials);
		for (Step step : steps)
		{
			// Everything that needs it comes before it
			final int amount = taken.stream().flatMap(List::stream).filter(material -> material.getItems().contains(step.getItem()))
				.mapToInt(Material::getQuantity).sum();
			final int times = (amount + step.getMakes() - 1) / step.getMakes();
			final List<Material> all = new ArrayList<>();
			for (Material material : step.getMaterials())
			{
				all.add(new Material(material.getItems(), material.getQuantity() * times));
				totals.merge(material.getItems().get(0), material.getQuantity() * times, Integer::sum);
			}
			taken.add(all);
			needed.add(amount);
		}
		final List<Step> result = new ArrayList<>();
		for (int i = 0; i < steps.size(); i++)
		{
			final List<Material> all = new ArrayList<>();
			for (Material material : steps.get(i).getMaterials())
			{
				all.add(new Material(material.getItems(), totals.get(material.getItems().get(0))));
			}
			result.add(new Step(steps.get(i).getItem(), needed.get(i), all, steps.get(i).getTools()));
		}
		return result;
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
