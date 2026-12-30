package com.advancedskillsguide;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.ConfigManager;

/** Where the player has put the materials of each recipe. */
@RequiredArgsConstructor
class BankArrangements
{
	static final String KEY_PREFIX = "bankArrangement_";

	private final ConfigManager configManager;

	/** @return the slot of each item, or an empty map if the player has not arranged the recipe */
	Map<Integer, Integer> get(BankPlace place)
	{
		final Map<Integer, Integer> result = new HashMap<>();
		final String saved = configManager.getConfiguration(AdvancedSkillsGuideConfig.GROUP, key(place));
		if (saved != null)
		{
			for (String item : saved.split(","))
			{
				final String[] parts = item.split("-");
				try
				{
					result.put(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
				}
				catch (NumberFormatException | ArrayIndexOutOfBoundsException e)
				{
					// The settings can be edited by hand. The item goes last.
				}
			}
		}
		return result;
	}

	/** Puts an item in a slot. What was there takes its old place. */
	void move(BankPlace place, BankLayout layout, int top, int item, int slot)
	{
		final Map<Integer, Integer> shown = layout.getSlots(top);
		final int from = shown.get(item);
		shown.replaceAll((other, at) -> at == slot ? from : at);
		shown.put(item, slot);

		// Also keeps the place of what is not in the bank right now
		final Map<Integer, Integer> slots = get(place);
		slots.putAll(shown);
		configManager.setConfiguration(AdvancedSkillsGuideConfig.GROUP, key(place), slots.entrySet().stream()
			.map(entry -> entry.getKey() + "-" + entry.getValue())
			.collect(Collectors.joining(",")));
	}

	void reset(BankPlace place)
	{
		configManager.unsetConfiguration(AdvancedSkillsGuideConfig.GROUP, key(place));
	}

	/** Only with characters that are safe in the name of a setting. */
	private static String key(BankPlace place)
	{
		final StringBuilder key = new StringBuilder(KEY_PREFIX);
		for (char c : place.getEntry().getKey().toCharArray())
		{
			if (c < 128 && Character.isLetterOrDigit(c))
			{
				key.append(c);
			}
			else
			{
				key.append('_').append(Integer.toHexString(c));
			}
		}
		return key.append('_').append(place.getVariant()).toString();
	}
}
