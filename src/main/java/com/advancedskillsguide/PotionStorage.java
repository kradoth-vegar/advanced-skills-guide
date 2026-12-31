package com.advancedskillsguide;

import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;

/**
 * Takes potions out of the potion storage while the bank shows something else, in the same way as Bank Tags does: what the
 * player clicks has the options of the storage, and the click goes to its button in the storage. One click is one click.
 */
class PotionStorage
{
	/** The options to withdraw are the same as for an item in the bank. */
	static final int WITHDRAW_OPTIONS = 8;
	/** The game makes each potion of these: a row with the options to withdraw, an icon with the sizes, and three more. */
	private static final int PARTS = 5;
	private static final int ICON = 1;
	/** The option on the icon for one dose is number six. */
	private static final int BEFORE_DOSES = 5;
	private static final String WITHDRAW = "Withdraw-";

	private PotionStorage()
	{
	}

	static void setActions(Client client, Widget item, StoredPotion potion)
	{
		if (!potion.isReady())
		{
			item.setAction(0, "Set storage to " + potion.getDoses() + (potion.getDoses() == 1 ? " dose" : " doses"));
			return;
		}
		final int type = client.getVarbitValue(VarbitID.BANK_QUANTITY_TYPE);
		final int requested = client.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY);
		item.setAction(0, WITHDRAW + defaultAmount(type, requested));
		if (type != 0)
		{
			item.setAction(1, WITHDRAW + "1");
		}
		item.setAction(2, WITHDRAW + "5");
		item.setAction(3, WITHDRAW + "10");
		if (requested > 0)
		{
			item.setAction(4, WITHDRAW + requested);
		}
		item.setAction(5, WITHDRAW + "X");
		item.setAction(6, WITHDRAW + "All");
		item.setAction(7, WITHDRAW + "All-but-1");
	}

	/** What the bank is set to withdraw with a left-click. */
	static String defaultAmount(int type, int requested)
	{
		switch (type)
		{
			case 1:
				return "5";
			case 2:
				return "10";
			case 3:
				return Integer.toString(Math.max(1, requested));
			case 4:
				return "All";
			default:
				return "1";
		}
	}

	/** @param potions how many the storage can have */
	static void click(Client client, MenuOptionClicked event, StoredPotion potion, int potions)
	{
		final Widget storage = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
		if (storage == null)
		{
			event.consume();
			return;
		}
		if (storage.getChildren() == null)
		{
			// The game makes them when the storage is opened, and makes them anew then. Until that, there is nothing to click.
			for (int i = 0; i < potions * PARTS; i++)
			{
				storage.createChild(i, WidgetType.GRAPHIC);
			}
		}
		final MenuEntry entry = event.getMenuEntry();
		entry.setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
		if (potion.isReady())
		{
			entry.setParam0(potion.getIndex() * PARTS);
			return;
		}
		entry.setParam0(potion.getIndex() * PARTS + ICON);
		entry.setIdentifier(BEFORE_DOSES + potion.getDoses());
		entry.setType(MenuAction.CC_OP_LOW_PRIORITY);
	}
}
