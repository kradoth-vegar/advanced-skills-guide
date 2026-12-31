package com.advancedskillsguide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Value;

/** Where the materials of a recipe go in the bank. The bank's own items are moved there, so they can be taken out as usual. */
@Value
class BankLayout
{
	static final int ITEM_WIDTH = 36;
	static final int ITEM_HEIGHT = 32;
	static final int LABEL_HEIGHT = 14;

	private static final int COLUMNS = 8;
	/** The same as the bank uses. */
	private static final int LEFT = 51;
	private static final int COLUMN_WIDTH = 48;
	private static final int HEADING_HEIGHT = 18;
	private static final int GAP = 4;
	/** When the player has arranged the items, tools have as much room as the materials. */
	private static final int ROW_HEIGHT = ITEM_HEIGHT + LABEL_HEIGHT + GAP;

	List<Heading> headings;
	List<Cell> cells;
	int height;

	@Value
	static class Heading
	{
		String text;
		int y;
	}

	@Value
	static class Cell
	{
		int itemId;
		/** How many are needed for making it once, or 0 for a tool. */
		int quantity;
		/** Whether this can be used instead of the one before it. */
		boolean alternative;
		int x;
		int y;
	}

	/**
	 * Moves everything to where the player wants it. There are no headings then, as the items can be anywhere.
	 *
	 * @param slots of the items, counted from left to right and then down. Items without a slot come last.
	 */
	BankLayout arrange(Map<Integer, Integer> slots, int top)
	{
		final Set<Integer> taken = new HashSet<>();
		final Map<Integer, Integer> result = new HashMap<>();
		for (Cell cell : cells)
		{
			final Integer slot = slots.get(cell.getItemId());
			if (slot != null && taken.add(slot))
			{
				result.put(cell.getItemId(), slot);
			}
		}
		int next = taken.stream().mapToInt(slot -> slot + 1).max().orElse(0);
		final List<Cell> moved = new ArrayList<>();
		int last = 0;
		for (Cell cell : cells)
		{
			final int slot = result.containsKey(cell.getItemId()) ? result.get(cell.getItemId()) : next++;
			last = Math.max(last, slot);
			moved.add(new Cell(cell.getItemId(), cell.getQuantity(), cell.isAlternative(), slotX(slot), slotY(slot, top)));
		}
		return new BankLayout(List.of(), moved, slotY(last, top) + ROW_HEIGHT);
	}

	/** Where everything is now, also if the player has not arranged it yet. */
	Map<Integer, Integer> getSlots(int top)
	{
		final Set<Integer> rows = new TreeSet<>();
		cells.forEach(cell -> rows.add(cell.getY()));
		final List<Integer> sorted = new ArrayList<>(rows);
		final Map<Integer, Integer> slots = new HashMap<>();
		for (Cell cell : cells)
		{
			final int row = headings.isEmpty() ? (cell.getY() - top) / ROW_HEIGHT : sorted.indexOf(cell.getY());
			slots.put(cell.getItemId(), row * COLUMNS + (cell.getX() - LEFT) / COLUMN_WIDTH);
		}
		return slots;
	}

	/** @return the slot at a point in the bank, or -1 */
	static int slotAt(int x, int y, int top)
	{
		final int column = Math.floorDiv(x - LEFT + (COLUMN_WIDTH - ITEM_WIDTH) / 2, COLUMN_WIDTH);
		return y < top || column < 0 || column >= COLUMNS ? -1 : (y - top) / ROW_HEIGHT * COLUMNS + column;
	}

	static int slotX(int slot)
	{
		return LEFT + slot % COLUMNS * COLUMN_WIDTH;
	}

	static int slotY(int slot, int top)
	{
		return top + slot / COLUMNS * ROW_HEIGHT;
	}

	/**
	 * @param top where to start, below the bars at the top
	 * @param shown whether to show an item that can be used instead of another one
	 * @param itemName for what the materials themselves can be made from
	 */
	static BankLayout of(BankRecipe recipe, boolean showTools, int top, IntPredicate shown,
		IntFunction<String> itemName)
	{
		final List<Heading> headings = new ArrayList<>();
		final List<Cell> cells = new ArrayList<>();
		int y = add("Materials", recipe.getMaterials(), top, shown, headings, cells);
		for (BankRecipe.Step step : recipe.getTotalSteps())
		{
			y = add("Or make the " + (step.getMakes() > 1 ? String.format("%,d ", step.getMakes()) : "") + itemName.apply(step.getItem()) + " from", step.getMaterials(), y, shown, headings, cells);
		}
		if (showTools)
		{
			final List<List<Integer>> tools = new ArrayList<>();
			Stream.concat(recipe.getTools().stream(), recipe.getSteps().stream().flatMap(step -> step.getTools().stream())).forEach(tool ->
			{
				// The ordinary one is first, as that is what to show if the player has none. The others are better.
				final List<Integer> bestFirst = new ArrayList<>(choose(tool, shown));
				Collections.reverse(bestFirst);
				tools.add(bestFirst);
			});
			recipe.getHelpers().stream().filter(helper -> helper.getItems().stream().anyMatch(shown::test))
				.forEach(helper -> tools.add(choose(helper, shown)));
			y = addTools(tools, y, headings, cells);
		}
		return new BankLayout(headings, cells, y);
	}

	/** @param tools each kind gets a column, with the ones that do the same below each other */
	private static int addTools(List<List<Integer>> tools, int top, List<Heading> headings, List<Cell> cells)
	{
		final Set<Integer> added = new HashSet<>();
		cells.forEach(cell -> added.add(cell.getItemId()));
		int column = 0;
		int y = top + HEADING_HEIGHT;
		int bottom = y;
		for (List<Integer> kind : tools)
		{
			// Several steps can take the same tool
			final List<Integer> items = kind.stream().filter(added::add).collect(Collectors.toList());
			if (items.isEmpty())
			{
				continue;
			}
			if (column == COLUMNS)
			{
				column = 0;
				y = bottom;
			}
			for (int i = 0; i < items.size(); i++)
			{
				cells.add(new Cell(items.get(i), 0, i > 0, LEFT + column * COLUMN_WIDTH, y + i * (ITEM_HEIGHT + GAP)));
			}
			bottom = Math.max(bottom, y + items.size() * (ITEM_HEIGHT + GAP));
			column++;
		}
		if (bottom == top + HEADING_HEIGHT)
		{
			return top;
		}
		headings.add(new Heading("Tools", top));
		return bottom;
	}

	private static int add(String heading, List<BankRecipe.Material> materials, int top, IntPredicate shown,
		List<Heading> headings, List<Cell> cells)
	{
		if (materials.isEmpty())
		{
			return top;
		}
		final int before = cells.size();
		int column = 0;
		int y = top + HEADING_HEIGHT;
		for (BankRecipe.Material material : materials)
		{
			boolean alternative = false;
			for (int item : choose(material, shown))
			{
				if (cells.stream().anyMatch(cell -> cell.getItemId() == item))
				{
					// The bank only has one of each
					continue;
				}
				if (column == COLUMNS)
				{
					column = 0;
					y += ROW_HEIGHT;
				}
				cells.add(new Cell(item, material.getQuantity(), alternative, LEFT + column * COLUMN_WIDTH, y));
				alternative = true;
				column++;
			}
		}
		if (cells.size() == before)
		{
			// All of it is shown already, such as a costume needle, which is also instead of the thread
			return top;
		}
		headings.add(new Heading(heading, top));
		return y + ROW_HEIGHT;
	}

	private static List<Integer> choose(BankRecipe.Material material, IntPredicate shown)
	{
		final List<Integer> result = new ArrayList<>();
		for (int item : material.getItems())
		{
			if (shown.test(item))
			{
				result.add(item);
			}
		}
		return result.isEmpty() ? material.getItems().subList(0, 1) : result;
	}
}
