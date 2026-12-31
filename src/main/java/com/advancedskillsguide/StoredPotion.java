package com.advancedskillsguide;

import lombok.Value;

/** A potion in the potion storage of the bank, in one of the sizes it can be taken out in. */
@Value
class StoredPotion
{
	/** Where it is among all potions the storage can have. */
	int index;
	int doses;
	/** The size that the player has set the storage to give this potion in. */
	int withdrawDoses;

	/** Whether it can be taken out in this size right away. */
	boolean isReady()
	{
		return doses == withdrawDoses;
	}
}
