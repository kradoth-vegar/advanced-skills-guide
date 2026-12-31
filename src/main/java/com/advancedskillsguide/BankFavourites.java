package com.advancedskillsguide;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.ConfigManager;

/** What the player wants at the top of the list of its skill. */
@RequiredArgsConstructor
class BankFavourites
{
	static final String KEY = "bankFavourites";
	private static final String SEPARATOR = "\t";

	private final ConfigManager configManager;

	/** @return the keys of the entries, see {@link Recipes#key} */
	Set<String> get()
	{
		final String saved = configManager.getConfiguration(AdvancedSkillsGuideConfig.GROUP, KEY);
		return saved == null || saved.isEmpty() ? new LinkedHashSet<>() : new LinkedHashSet<>(Arrays.asList(saved.split(SEPARATOR)));
	}

	void toggle(BankEntry entry)
	{
		final Set<String> favourites = get();
		if (!favourites.remove(entry.getKey()))
		{
			favourites.add(entry.getKey());
		}
		if (favourites.isEmpty())
		{
			configManager.unsetConfiguration(AdvancedSkillsGuideConfig.GROUP, KEY);
		}
		else
		{
			configManager.setConfiguration(AdvancedSkillsGuideConfig.GROUP, KEY, String.join(SEPARATOR, favourites));
		}
	}
}
