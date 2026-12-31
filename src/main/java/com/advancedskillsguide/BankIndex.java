package com.advancedskillsguide;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Everything in the skill guides that can be made from things in the bank. */
class BankIndex
{
	private final GuideIndex guide;
	private final BankRecipes recipes;
	private final IntFunction<String> itemName;

	private List<BankEntry> entries;
	private final Map<String, BankEntry> byKey = new HashMap<>();
	/** The entry that shows how to make an item. */
	private final Map<Integer, BankEntry> makers = new HashMap<>();

	BankIndex(GuideIndex guide, BankRecipes recipes, IntFunction<String> itemName)
	{
		this.guide = guide;
		this.recipes = recipes;
		this.itemName = itemName;
	}

	/** By section, and by level within the section, as in the skill guide. */
	List<BankEntry> of(GuideSkill skill)
	{
		load();
		return entries.stream().filter(entry -> entry.getSkill() == skill).collect(Collectors.toList());
	}

	/** @return the entry with the key, or null */
	BankEntry get(String key)
	{
		load();
		return byKey.get(key);
	}

	/** @return the entry that shows how to make the item, or null */
	BankEntry findMaker(int itemId)
	{
		load();
		return makers.get(itemId);
	}

	/** The entries that have all the words, with those that only have them among their materials last. */
	List<BankEntry> search(String query)
	{
		load();
		return search(entries, query);
	}

	static List<BankEntry> search(List<BankEntry> entries, String query)
	{
		final String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
		final List<BankEntry> found = new ArrayList<>();
		final List<BankEntry> foundByMaterial = new ArrayList<>();
		for (BankEntry entry : entries)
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
		return found;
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

	private void load()
	{
		if (entries != null)
		{
			return;
		}
		entries = read();
		for (BankEntry entry : entries)
		{
			byKey.put(entry.getKey(), entry);
			// Spells have an item as their icon that is not what they make, and logs are not made by burning them
			if (entry.getSkill() != GuideSkill.MAGIC && entry.getSkill() != GuideSkill.FIREMAKING && entry.getSprite() == null
				&& entry.getRecipes().stream().noneMatch(recipe -> uses(recipe, entry.getItemId())))
			{
				makers.putIfAbsent(entry.getItemId(), entry);
			}
		}
	}

	private static boolean uses(BankRecipe recipe, int itemId)
	{
		return recipe.getMaterials().stream().anyMatch(material -> material.getItems().contains(itemId));
	}

	private List<BankEntry> read()
	{
		final Set<String> seen = new HashSet<>();
		final List<BankEntry> result = new ArrayList<>();
		for (GuideEntry entry : guide.getEntries())
		{
			final List<BankRecipe> found = recipes.find(entry.getKey());
			if (found.isEmpty() || !seen.add(entry.getKey()))
			{
				continue;
			}
			// The skill guide shows an ingredient for potions
			final int icon = found.get(0).getIcon();
			// The skill guide can have the level for wearing it
			final Map<GuideSkill, Integer> levels = found.get(0).getLevels().isEmpty() ? Map.of(entry.getSkill(), entry.getLevel())
				: found.get(0).getLevels();
			result.add(new BankEntry(entry.getSkill(), levels.getOrDefault(entry.getSkill(), entry.getLevel()), levels, entry.getTab(), entry.getSection(), entry.getName(),
				icon < 0 ? entry.getItemId() : icon, icon < 0 ? entry.getSprite() : null, entry.getKey(), found,
				entry.getSearchText(), materialText(found)));
		}
		result.sort(Comparator.comparing(BankEntry::getSkill).thenComparingInt(BankEntry::getTab).thenComparingInt(BankEntry::getLevel));
		return result;
	}

	private String materialText(List<BankRecipe> found)
	{
		return found.stream()
			// Going further would find everything made of metal when searching for coal
			.flatMap(recipe -> Stream.concat(Stream.of(recipe.getMaterials()), recipe.getSteps().stream().limit(1).map(BankRecipe.Step::getMaterials)))
			.flatMap(Collection::stream)
			.flatMap(material -> material.getItems().stream())
			.distinct()
			.map(item -> itemName.apply(item).toLowerCase(Locale.ROOT))
			.collect(Collectors.joining(" "));
	}
}
