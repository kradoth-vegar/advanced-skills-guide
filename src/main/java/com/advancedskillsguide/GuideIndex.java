package com.advancedskillsguide;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import net.runelite.api.Client;
import net.runelite.api.gameval.DBTableID;

/** All entries of the skill guides, read from the same tables as the game fills the guide from. */
class GuideIndex
{
	private static final int MAX_LEVEL = 99;

	private final Client client;
	private final Recipes recipes;
	private final IntFunction<String> itemName;

	private List<GuideEntry> entries;
	/** The entry that shows how to make an item. */
	private final Map<Integer, GuideEntry> makers = new HashMap<>();
	private final Map<String, GuideEntry> byKey = new HashMap<>();

	GuideIndex(Client client, Recipes recipes, IntFunction<String> itemName)
	{
		this.client = client;
		this.recipes = recipes;
		this.itemName = itemName;
	}

	List<GuideEntry> getEntries()
	{
		load();
		return entries;
	}

	/** The entries that have all the words, with those that only have them among their materials last. */
	List<GuideEntry> search(String query, int limit)
	{
		load();
		return search(entries, query, limit);
	}

	/** @return the entry with the key, or null */
	GuideEntry get(String key)
	{
		load();
		return byKey.get(key);
	}

	/** @return the entry that shows how to make the item, or null */
	GuideEntry findMaker(int itemId)
	{
		load();
		return makers.get(itemId);
	}

	private void load()
	{
		if (entries != null)
		{
			return;
		}
		entries = read();
		for (GuideEntry entry : entries)
		{
			byKey.putIfAbsent(entry.getKey(), entry);
			// Spells have an item as their icon that is not what they make, and logs are not made by burning them
			final List<Recipe> found = recipes.find(entry.getSkill().getId(), Integer.toString(entry.getLevel()), entry.getText());
			if (entry.getSkill() != GuideSkill.MAGIC && entry.getSkill() != GuideSkill.FIREMAKING && entry.getSprite() == null
				&& !found.isEmpty() && found.stream().noneMatch(recipe -> uses(recipe, entry.getItemId())))
			{
				makers.putIfAbsent(entry.getItemId(), entry);
			}
		}
	}

	private static boolean uses(Recipe recipe, int itemId)
	{
		return recipe.getMaterials().stream()
			.flatMap(material -> material.getOptions().stream())
			.anyMatch(option -> option.getItemId() == itemId);
	}

	static List<GuideEntry> search(List<GuideEntry> entries, String query, int limit)
	{
		final String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
		final List<GuideEntry> found = new ArrayList<>();
		final List<GuideEntry> foundByMaterial = new ArrayList<>();
		for (GuideEntry entry : entries)
		{
			if (hasAll(entry.getSearchText(), words))
			{
				found.add(entry);
			}
			else if (hasAll(entry.getSearchText() + " " + entry.getMaterialText(), words))
			{
				foundByMaterial.add(entry);
			}
		}
		found.addAll(foundByMaterial);
		return found.size() > limit ? found.subList(0, limit) : found;
	}

	/** Whether the entry was only found because of its materials. */
	static boolean isFoundByMaterial(GuideEntry entry, String query)
	{
		return !hasAll(entry.getSearchText(), query.toLowerCase(Locale.ROOT).trim().split("\\s+"));
	}

	private static boolean hasAll(String text, String[] words)
	{
		for (String word : words)
		{
			if (!text.contains(word))
			{
				return false;
			}
		}
		return true;
	}

	private List<GuideEntry> read()
	{
		final Map<Integer, GuideSkill> skills = new HashMap<>();
		for (GuideSkill skill : GuideSkill.values())
		{
			skills.put(skill.getId(), skill);
		}
		final Map<String, String> sections = new HashMap<>();
		for (int row : client.getDBTableRows(DBTableID.SkillGuideSubsections.ID))
		{
			final int skill = number(row, DBTableID.SkillGuideSubsections.COL_SKILL, 0, -1);
			final int tab = number(row, DBTableID.SkillGuideSubsections.COL_ID, 0, -1);
			sections.put(skill + "|" + tab, string(row, DBTableID.SkillGuideSubsections.COL_HEADER));
		}

		final List<GuideEntry> result = new ArrayList<>();
		for (int row : client.getDBTableRows(DBTableID.SkillFeatures.ID))
		{
			final String text = string(row, DBTableID.SkillFeatures.COL_TEXT);
			final Object[] rowSkills = client.getDBTableField(row, DBTableID.SkillFeatures.COL_SKILL, 0);
			final Object[] levels = client.getDBTableField(row, DBTableID.SkillFeatures.COL_SKILL, 1);
			final Object[] tabs = client.getDBTableField(row, DBTableID.SkillFeatures.COL_SKILL, 2);
			for (int i = 0; i < rowSkills.length; i++)
			{
				final GuideSkill skill = skills.get((Integer) rowSkills[i]);
				final int level = (Integer) levels[i];
				final int tab = (Integer) tabs[i];
				final String section = sections.get(rowSkills[i] + "|" + tab);
				// The game uses other levels for explanations, and no section for what is only shown on level-up
				if (skill == null || level < 1 || level > MAX_LEVEL || tab < 1 || section == null || text.isEmpty())
				{
					continue;
				}
				result.add(new GuideEntry(skill, level, tab, section, text,
					number(row, DBTableID.SkillFeatures.COL_ICON, 0, -1), sprite(row),
					Recipes.key(skill.getId(), Integer.toString(level), text),
					(text.replaceAll("<[^>]*>", " ") + " " + skill.getSkill().getName() + " " + section).toLowerCase(Locale.ROOT),
					materials(skill, level, text)));
			}
		}
		result.sort(Comparator.comparing(GuideEntry::getSkill).thenComparingInt(GuideEntry::getLevel));
		return result;
	}

	private String materials(GuideSkill skill, int level, String text)
	{
		return recipes.find(skill.getId(), Integer.toString(level), text).stream()
			.flatMap(recipe -> recipe.getMaterials().stream())
			.flatMap(material -> material.getOptions().stream())
			.map(option -> (option.getName() == null ? itemName.apply(option.getItemId()) : option.getName()).toLowerCase(Locale.ROOT))
			.distinct()
			.collect(Collectors.joining(" "));
	}

	private GuideEntry.Sprite sprite(int row)
	{
		final int column = DBTableID.SkillFeatures.COL_SPRITE;
		final int id = number(row, column, 0, -1);
		return id < 0 ? null : new GuideEntry.Sprite(id, number(row, column, 1, 0), number(row, column, 2, 0),
			number(row, column, 3, 0), number(row, column, 4, 0));
	}

	private int number(int row, int column, int index, int missing)
	{
		final Object[] values = client.getDBTableField(row, column, index);
		return values.length > 0 && values[0] instanceof Integer ? (Integer) values[0] : missing;
	}

	private String string(int row, int column)
	{
		final Object[] values = client.getDBTableField(row, column, 0);
		return values.length > 0 && values[0] instanceof String ? (String) values[0] : "";
	}
}
