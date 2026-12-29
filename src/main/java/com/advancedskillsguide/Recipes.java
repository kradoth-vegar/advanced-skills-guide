package com.advancedskillsguide;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The recipes of the entries in the skill guide, from the materials.tsv that tools/build_materials.py makes. */
class Recipes
{
	private static final String FILE = "materials.tsv";
	private static final String MEMBERS = "Members: ";

	private final Map<String, List<Recipe>> recipes = new HashMap<>();

	static Recipes load() throws IOException
	{
		final Recipes result = new Recipes();
		try (InputStream in = Recipes.class.getResourceAsStream(FILE))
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
		final List<Recipe.Material> materials = new ArrayList<>();
		for (String material : fields[5].split(","))
		{
			final String[] parts = material.split(":");
			final List<Recipe.Option> options = new ArrayList<>();
			for (String option : parts[0].split("\\|"))
			{
				final String[] item = option.split("=");
				options.add(new Recipe.Option(Integer.parseInt(item[0]), item.length > 1 ? item[1] : null));
			}
			materials.add(new Recipe.Material(options, Integer.parseInt(parts[1])));
		}
		final List<Integer> tools = new ArrayList<>();
		if (!fields[6].isEmpty())
		{
			for (String tool : fields[6].split(","))
			{
				tools.add(Integer.parseInt(tool));
			}
		}
		recipes.computeIfAbsent(key(Integer.parseInt(fields[0]), fields[1], fields[2]), k -> new ArrayList<>())
			.add(new Recipe(fields[3], Integer.parseInt(fields[4]), materials, tools));
	}

	/**
	 * @param skill the number the skill guide uses for the skill
	 * @param level as shown in the guide
	 * @param text of the entry, as shown in the guide
	 */
	List<Recipe> find(int skill, String level, String text)
	{
		return recipes.getOrDefault(key(skill, level, text), List.of());
	}

	/** Identifies an entry, in the same way for the guide and the file. */
	static String key(int skill, String level, String text)
	{
		// The first line is the name. Below it are the requirements, which change with the player's levels.
		final int lineEnd = text.indexOf("<br>");
		String name = (lineEnd < 0 ? text : text.substring(0, lineEnd)).trim();
		if (name.startsWith(MEMBERS))
		{
			name = name.substring(MEMBERS.length());
		}
		return skill + "|" + level + "|" + name;
	}
}
