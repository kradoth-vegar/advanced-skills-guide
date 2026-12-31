package com.advancedskillsguide;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The recipes of the entries in the skill guide, from the bank_recipes.tsv that tools/build_bank_recipes.py and build_xp.py make. */
class BankRecipes
{
	private static final String FILE = "bank_recipes.tsv";

	private final Map<String, List<BankRecipe>> recipes = new HashMap<>();

	static BankRecipes load() throws IOException
	{
		final BankRecipes result = new BankRecipes();
		try (InputStream in = BankRecipes.class.getResourceAsStream(FILE))
		{
			if (in == null)
			{
				throw new IOException(FILE + " is missing");
			}
			final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			for (String line = reader.readLine(); line != null; line = reader.readLine())
			{
				if (!line.isEmpty() && !line.startsWith("#"))
				{
					result.add(line.split("\t", -1));
				}
			}
		}
		return result;
	}

	private void add(String[] fields)
	{
		recipes.computeIfAbsent(Recipes.key(Integer.parseInt(fields[0]), fields[1], fields[2]), k -> new ArrayList<>())
			.add(new BankRecipe(fields[3], Integer.parseInt(fields[4]), materials(fields[5]), materials(fields[6]), materials(fields[9]),
				steps(fields[7]), fields[8].isEmpty() ? -1 : Integer.parseInt(fields[8]),
				fields[10].isEmpty() ? 0 : Double.parseDouble(fields[10]), levels(fields[11])));
	}

	private static Map<GuideSkill, Integer> levels(String field)
	{
		final Map<GuideSkill, Integer> result = new LinkedHashMap<>();
		for (BankRecipe.Material level : materials(field))
		{
			result.put(GuideSkill.of(level.getItems().get(0)), level.getQuantity());
		}
		return result;
	}

	private static List<BankRecipe.Step> steps(String field)
	{
		final List<BankRecipe.Step> result = new ArrayList<>();
		if (!field.isEmpty())
		{
			for (String step : field.split(";"))
			{
				final String[] parts = step.split(">", -1);
				final String[] made = parts[0].split("\\*");
				result.add(new BankRecipe.Step(Integer.parseInt(made[0]), Integer.parseInt(made[1]), materials(parts[1]), materials(parts[2])));
			}
		}
		return result;
	}

	private static List<BankRecipe.Material> materials(String field)
	{
		final List<BankRecipe.Material> result = new ArrayList<>();
		if (field.isEmpty())
		{
			return result;
		}
		for (String material : field.split(","))
		{
			final String[] parts = material.split(":");
			final List<Integer> items = new ArrayList<>();
			for (String item : parts[0].split("\\|"))
			{
				items.add(Integer.parseInt(item));
			}
			result.add(new BankRecipe.Material(items, parts.length > 1 ? Integer.parseInt(parts[1]) : 1));
		}
		return result;
	}

	/** Everything there is a recipe for. */
	List<BankRecipe> all()
	{
		return recipes.values().stream().flatMap(List::stream).collect(Collectors.toList());
	}

	/** @param key see {@link Recipes#key} */
	List<BankRecipe> find(String key)
	{
		return recipes.getOrDefault(key, List.of());
	}
}
