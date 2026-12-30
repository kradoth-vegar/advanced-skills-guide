package com.advancedskillsguide;

import static org.junit.Assert.assertEquals;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class OwnedItemsTest
{
	@Test
	public void unfinishedPotionsAreOneDoseEach()
	{
		final Map<Integer, Long> potions = new HashMap<>();
		OwnedItems.addDoses(potions, 315, size -> size == 1 ? 99 : -1);
		assertEquals(Map.of(99, 315L), potions);
	}

	@Test
	public void dosesCanBeTakenOutInAnySize()
	{
		final Map<Integer, Long> potions = new HashMap<>();
		OwnedItems.addDoses(potions, 7, size -> 100 + size);
		assertEquals(Map.of(101, 7L, 102, 3L, 103, 2L, 104, 1L), potions);
	}

	@Test
	public void nothingStored()
	{
		final Map<Integer, Long> potions = new HashMap<>();
		// The game answers -1 for a potion that it does not know
		OwnedItems.addDoses(potions, -1, size -> 100 + size);
		OwnedItems.addDoses(potions, 0, size -> 100 + size);
		assertEquals(Map.of(), potions);
	}
}
