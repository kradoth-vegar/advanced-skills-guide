package com.advancedskillsguide;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.ScriptID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;

/** What the player has in the inventory, the rune pouch, the potion storage, and the bank as it was when it was open. */
class OwnedItems
{
	/** What the materials call nails if any kind will do. */
	private static final String NAILS = "Nails";
	private static final int[] ALL_NAILS = {
		ItemID.NAILS_BRONZE, ItemID.NAILS_IRON, ItemID.NAILS, ItemID.NAILS_BLACK, ItemID.NAILS_MITHRIL, ItemID.NAILS_ADAMANT,
		ItemID.NAILS_RUNE, ItemID.NAILS_DRAGON
	};
	private static final int[][] RUNE_POUCH = {
		{VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_QUANTITY_1},
		{VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_QUANTITY_2},
		{VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_QUANTITY_3},
		{VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_QUANTITY_4},
		{VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_QUANTITY_5},
		{VarbitID.RUNE_POUCH_TYPE_6, VarbitID.RUNE_POUCH_QUANTITY_6},
	};

	private static final int[] POTION_STORAGE = {EnumID.POTIONSTORE_POTIONS, EnumID.POTIONSTORE_UNFINISHED_POTIONS};
	private static final int MAX_DOSES = 4;

	private final Client client;
	private final ItemManager itemManager;

	private Map<Integer, Long> inventory;
	private Map<Integer, Long> bank;
	private Map<Integer, Long> potions = new HashMap<>();
	/** The same potions, for taking them out. */
	private Map<Integer, StoredPotion> storedPotions = new HashMap<>();
	private int potionKinds;
	private boolean potionsChanged = true;

	OwnedItems(Client client, ItemManager itemManager)
	{
		this.client = client;
		this.itemManager = itemManager;
	}

	void clear()
	{
		inventory = null;
		bank = null;
		potions = new HashMap<>();
		storedPotions = new HashMap<>();
		potionsChanged = true;
	}

	void onVarpChanged(int varp)
	{
		// The potion storage has a few for the sizes, and one for each potion. This includes others too, so that it works for new potions.
		if (varp >= VarPlayerID.POTIONSTORE_BASE_VAR_1)
		{
			potionsChanged = true;
		}
	}

	/**
	 * Reads the potion storage if it may have changed. This runs scripts, so it can not be done while the game runs one.
	 *
	 * @return whether there is something else in it now
	 */
	boolean updatePotions()
	{
		if (!potionsChanged || client.getGameState() != GameState.LOGGED_IN)
		{
			return false;
		}
		potionsChanged = false;
		final Map<Integer, Long> result = new HashMap<>();
		final int vials = client.getVarpValue(VarPlayerID.POTIONSTORE_VIALS);
		if (vials > 0)
		{
			result.put(ItemID.VIAL_EMPTY, (long) vials);
		}
		final Map<Integer, StoredPotion> stored = new HashMap<>();
		int index = 0;
		for (int list : POTION_STORAGE)
		{
			for (int potion : client.getEnum(list).getIntVals())
			{
				client.runScript(ScriptID.POTIONSTORE_DOSES, potion);
				final int doses = client.getIntStack()[0];
				client.runScript(ScriptID.POTIONSTORE_WITHDRAW_DOSES, potion);
				final int withdrawDoses = client.getIntStack()[0];
				final EnumComposition items = client.getEnum(potion);
				addDoses(result, doses, items::getIntValue);
				for (int size = 1; size <= MAX_DOSES && size <= doses; size++)
				{
					stored.put(items.getIntValue(size), new StoredPotion(index, size, withdrawDoses));
				}
				index++;
			}
		}
		final boolean changed = !result.equals(potions) || !stored.equals(storedPotions);
		potions = result;
		storedPotions = stored;
		potionKinds = index;
		return changed;
	}

	/**
	 * The storage only knows how many doses there are, and they can be taken out in any size.
	 *
	 * @param itemWithDoses the item for a number of doses, or -1. Unfinished potions have one dose.
	 */
	static void addDoses(Map<Integer, Long> potions, int doses, IntUnaryOperator itemWithDoses)
	{
		for (int size = 1; size <= MAX_DOSES && size <= doses; size++)
		{
			final int item = itemWithDoses.applyAsInt(size);
			if (item > 0)
			{
				potions.merge(item, (long) (doses / size), Long::sum);
			}
		}
	}

	long countInPotionStorage(int itemId)
	{
		return potions.getOrDefault(itemId, 0L);
	}

	/** @return the potion in the potion storage, or null. Vials are not taken out like potions. */
	StoredPotion getStoredPotion(int itemId)
	{
		return itemId > 0 ? storedPotions.get(itemId) : null;
	}

	/** How many potions the potion storage can have. */
	int getPotionKinds()
	{
		return potionKinds;
	}

	void update(int containerId, ItemContainer container)
	{
		if (containerId == InventoryID.BANK)
		{
			bank = read(container);
		}
		else
		{
			inventory = read(container);
		}
	}

	/** Without the bank, it is not known whether something is missing. */
	boolean isBankKnown()
	{
		return bank != null;
	}

	/** Some materials stand for one of several items, and it is not known which. */
	boolean canCount(Recipe.Option option)
	{
		return option.getName() == null || NAILS.equals(option.getName());
	}

	long count(Recipe.Option option)
	{
		if (option.getName() == null)
		{
			return count(option.getItemId());
		}
		long total = 0;
		for (int nails : ALL_NAILS)
		{
			total += count(nails);
		}
		return total;
	}

	/** How many can be made, counting what the materials can be made from. */
	long countMakeable(BankRecipe recipe)
	{
		return Stock.countMakeable(recipe, this::count);
	}

	long count(int itemId)
	{
		if (inventory == null)
		{
			// The plugin was turned on after logging in
			inventory = read(client.getItemContainer(InventoryID.INV));
		}
		return inventory.getOrDefault(itemId, 0L) + (bank == null ? 0 : bank.getOrDefault(itemId, 0L))
			+ countInPouch(itemId) + countInPotionStorage(itemId);
	}

	private long countInPouch(int itemId)
	{
		final EnumComposition runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
		long total = 0;
		for (int[] slot : RUNE_POUCH)
		{
			final int type = client.getVarbitValue(slot[0]);
			if (type > 0 && runes.getIntValue(type) == itemId)
			{
				total += client.getVarbitValue(slot[1]);
			}
		}
		return total;
	}

	private Map<Integer, Long> read(ItemContainer container)
	{
		final Map<Integer, Long> result = new HashMap<>();
		if (container == null)
		{
			return result;
		}
		for (Item item : container.getItems())
		{
			if (item.getId() <= 0 || item.getQuantity() <= 0)
			{
				continue;
			}
			final ItemComposition composition = itemManager.getItemComposition(item.getId());
			if (composition.getPlaceholderTemplateId() == -1)
			{
				result.merge(itemManager.canonicalize(item.getId()), (long) item.getQuantity(), Long::sum);
			}
		}
		return result;
	}
}
