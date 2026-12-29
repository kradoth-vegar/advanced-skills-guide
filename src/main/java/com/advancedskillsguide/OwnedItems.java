package com.advancedskillsguide;

import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;

/** What the player has in the inventory, the rune pouch, and the bank as it was when it was open. */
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

	private final Client client;
	private final ItemManager itemManager;

	private Map<Integer, Long> inventory;
	private Map<Integer, Long> bank;

	OwnedItems(Client client, ItemManager itemManager)
	{
		this.client = client;
		this.itemManager = itemManager;
	}

	void clear()
	{
		inventory = null;
		bank = null;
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

	private long count(int itemId)
	{
		if (inventory == null)
		{
			// The plugin was turned on after logging in
			inventory = read(client.getItemContainer(InventoryID.INV));
		}
		return inventory.getOrDefault(itemId, 0L) + (bank == null ? 0 : bank.getOrDefault(itemId, 0L)) + countInPouch(itemId);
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
