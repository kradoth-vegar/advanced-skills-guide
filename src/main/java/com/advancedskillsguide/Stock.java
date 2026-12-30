package com.advancedskillsguide;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntToLongFunction;
import net.runelite.api.gameval.ItemID;

/** What is left of the player's items while working out whether a recipe can be made a number of times. */
class Stock
{
	private static final int USES_OF_THREAD = 5;
	/** The most the game can have of an item. */
	private static final long MOST = Integer.MAX_VALUE;

	private final List<BankRecipe.Step> steps;
	private final IntToLongFunction owned;
	private final Map<Integer, Long> left = new HashMap<>();

	private Stock(List<BankRecipe.Step> steps, IntToLongFunction owned)
	{
		this.steps = steps;
		this.owned = owned;
	}

	/** @param owned how many the player has of an item */
	static long countMakeable(BankRecipe recipe, IntToLongFunction owned)
	{
		final Map<Integer, Long> counts = new HashMap<>();
		final IntToLongFunction counted = item -> counts.computeIfAbsent(item, owned::applyAsLong);
		long enough = 0;
		long tooMany = 1;
		while (tooMany < MOST && canMake(recipe, tooMany, counted))
		{
			enough = tooMany;
			tooMany *= 2;
		}
		while (tooMany - enough > 1)
		{
			final long middle = (enough + tooMany) / 2;
			if (canMake(recipe, middle, counted))
			{
				enough = middle;
			}
			else
			{
				tooMany = middle;
			}
		}
		return enough * recipe.getMakes();
	}

	private static boolean canMake(BankRecipe recipe, long times, IntToLongFunction owned)
	{
		return new Stock(recipe.getSteps(), owned).takeAll(recipe.getMaterials(), times);
	}

	private boolean takeAll(List<BankRecipe.Material> materials, long times)
	{
		for (BankRecipe.Material material : materials)
		{
			if (!take(material, material.getQuantity() * times))
			{
				return false;
			}
		}
		return true;
	}

	private boolean take(BankRecipe.Material material, long needed)
	{
		if (material.getItems().contains(BankRecipe.COSTUME_NEEDLE) && owned.applyAsLong(BankRecipe.COSTUME_NEEDLE) > 0)
		{
			// It takes no thread
			return true;
		}
		// The one there is most of, as they can not always be mixed
		int item = material.getItems().get(0);
		for (int other : material.getItems())
		{
			if (getLeft(other) > getLeft(item))
			{
				item = other;
			}
		}
		final long taken = Math.min(needed, getLeft(item));
		left.put(item, getLeft(item) - taken);
		final long missing = needed - taken;
		if (missing == 0)
		{
			return true;
		}
		for (BankRecipe.Step step : steps)
		{
			if (material.getItems().contains(step.getItem()))
			{
				final long times = (missing + step.getMakes() - 1) / step.getMakes();
				if (!takeAll(step.getMaterials(), times))
				{
					return false;
				}
				left.put(step.getItem(), getLeft(step.getItem()) + times * step.getMakes() - missing);
				return true;
			}
		}
		return false;
	}

	private long getLeft(int item)
	{
		return left.computeIfAbsent(item, id -> owned.applyAsLong(id) * (id == ItemID.THREAD ? USES_OF_THREAD : 1));
	}
}
