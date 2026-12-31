package com.advancedskillsguide;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.FontID;
import net.runelite.api.FontTypeFace;
import net.runelite.api.Point;
import net.runelite.api.ScriptEvent;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.widgets.ItemQuantityMode;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;

/**
 * What is drawn over the bank: the skills, what can be made, or the names and amounts around the materials. The materials
 * themselves are the bank's own items, see {@link BankLayout}.
 */
class BankWindow
{
	/** The skills with a button. The few things that can be made with the others are found by searching. */
	private static final GuideSkill[] SKILLS = {
		GuideSkill.SMITHING, GuideSkill.CRAFTING, GuideSkill.FLETCHING, GuideSkill.HERBLORE,
		GuideSkill.COOKING, GuideSkill.FIREMAKING, GuideSkill.RUNECRAFT, GuideSkill.MAGIC,
		GuideSkill.CONSTRUCTION, GuideSkill.FARMING, GuideSkill.SAILING, GuideSkill.PRAYER,
	};

	/** The tag tabs are to the left of this. */
	private static final int ITEMS_LEFT = 46;
	private static final int BAR_HEIGHT = SearchBar.HEIGHT + 6;
	private static final int TITLE_HEIGHT = 18;
	private static final int HINT_HEIGHT = 14;
	private static final int VARIANT_HEIGHT = 20;
	private static final int BACK_WIDTH = 46;
	private static final int SCROLLBAR_WIDTH = 16;
	private static final int GAP = 3;

	private static final int SKILL_COLUMNS = 4;
	private static final int MAX_SKILL_HEIGHT = 84;
	private static final int SKILL_ICON_SIZE = 25;
	private static final int CARD_HEIGHT = 36;
	private static final int SECTION_HEIGHT = 20;
	private static final int STAR_SIZE = 14;
	private static final int STAR_OPACITY = 150;
	private static final int STAR_OPACITY_HOVERED = 40;
	private static final String FAVOURITES = "Favourites";

	private static final int MAX_RECTANGLES = 190;
	/** An icon and a star for each. */
	private static final int MAX_GRAPHICS = 190;
	private static final int MAX_TEXTS = 170;

	private static final int ORANGE = 0xff981f;
	private static final int YELLOW = 0xffff00;
	private static final int GREEN = 0x0dc10d;
	private static final int RED = 0xff3f3f;
	private static final int GRAY = 0x9f9f9f;
	private static final int WHITE = 0xffffff;
	private static final int DARK_RED = 0x500000;
	private static final int DARK_YELLOW = 0x463c00;

	private static final int OPACITY = 185;
	private static final int OPACITY_SELECTED = 90;
	private static final int OPACITY_MISSING = 130;

	interface Listener
	{
		void onSkill(GuideSkill skill);

		void onEntry(BankEntry entry);

		/** The player wants to know how to make a material. */
		void onMaker(BankEntry entry);

		void onVariant(int variant);

		void onScroll(int row);

		/** @param rows how far to scroll down */
		void onWheel(int rows);

		void onSection();

		void onFavourite(BankEntry entry);

		void onBack();

		void onSearch();

		void onClearSearch();

		/** The player wants the materials back where they were at first. */
		void onReset();
	}

	private final Client client;
	private final BankIndex index;
	private final OwnedItems ownedItems;
	private final IntFunction<String> itemName;
	private final Listener listener;

	private final Widget parent;
	private final Widget background;
	private final WidgetPool rectangles;
	private final WidgetPool graphics;
	private final WidgetPool texts;
	/** Where an item goes when the player lets go of it. */
	private final Widget target;
	private final Widget track;
	private final Widget thumb;
	/** Never shown, only for the width of texts. */
	private final Widget measure;
	private final SearchBar searchBar;
	@Getter
	private final WikiLinks links = new WikiLinks();
	/** The items that are drawn for potions in the potion storage, by their place in the bank. */
	private final Map<Integer, StoredPotion> storedPotions = new HashMap<>();

	/** The sections the player has closed, by their skill and title. */
	private final Set<String> closedSections;

	private int left;
	private int top;
	private int right;
	private int bottom;
	@Getter
	private int lastRow;
	private int thumbHeight;
	private int firstRow;
	/** Whether the player holds the scrollbar. It follows the mouse until they let go, also next to it. */
	private boolean scrolling;
	/** Where on the thumb the player holds it. */
	private int grabbedAt;
	private boolean hidden;
	/** The keys of the entries that are also at the top. */
	private Set<String> favourites = Set.of();

	/** A row of the list: the title of a section, or up to two things to make. */
	@Value
	private static class Row
	{
		BankEntry first;
		BankEntry second;
		/** The title of the section, or null for things to make. */
		String title;

		boolean isSection()
		{
			return title != null;
		}

		int getHeight()
		{
			return (isSection() ? SECTION_HEIGHT : CARD_HEIGHT) + GAP;
		}
	}

	BankWindow(Client client, BankIndex index, OwnedItems ownedItems, IntFunction<String> itemName, Set<String> closedSections,
		Widget parent, Listener listener)
	{
		this.client = client;
		this.index = index;
		this.ownedItems = ownedItems;
		this.itemName = itemName;
		this.closedSections = closedSections;
		this.parent = parent;
		this.listener = listener;

		background = parent.createChild(-1, WidgetType.GRAPHIC).setSpriteId(SpriteID.TRADEBACKING).setSpriteTiling(true);
		background.setNoClickThrough(true);
		background.setNoScrollThrough(true);
		background.setOnScrollWheelListener((JavaScriptCallback) this::onWheel);
		background.setHasListener(true);
		rectangles = new WidgetPool(parent, WidgetType.RECTANGLE, MAX_RECTANGLES);
		graphics = new WidgetPool(parent, WidgetType.GRAPHIC, MAX_GRAPHICS);
		texts = new WidgetPool(parent, WidgetType.TEXT, MAX_TEXTS);
		target = parent.createChild(-1, WidgetType.RECTANGLE).setTextColor(ORANGE).setHidden(true);
		track = parent.createChild(-1, WidgetType.RECTANGLE).setFilled(true).setTextColor(0).setOpacity(OPACITY);
		track.setOnClickListener((JavaScriptCallback) this::onTrack);
		track.setOnScrollWheelListener((JavaScriptCallback) this::onWheel);
		track.setHasListener(true);
		thumb = parent.createChild(-1, WidgetType.GRAPHIC).setSpriteId(SpriteID.ScrollbarDraggerV2.MIDDLE);
		measure = parent.createChild(-1, WidgetType.TEXT).setHidden(true);
		searchBar = new SearchBar(parent, 130, listener::onSearch, listener::onClearSearch);
		hide();
	}

	/** Whether this is still part of the bank, which is made anew when it is opened. */
	boolean isCurrent(Widget parent)
	{
		return this.parent == parent && parent.getChild(background.getIndex()) == background;
	}

	void hide()
	{
		if (hidden)
		{
			return;
		}
		hidden = true;
		background.setHidden(true);
		begin();
		end();
		track.setHidden(true);
		thumb.setHidden(true);
		target.setHidden(true);
		searchBar.hide();
	}

	/** How much of the bank is covered at the top while the materials are shown. */
	static int headerHeight(BankPlace place)
	{
		return BAR_HEIGHT + TITLE_HEIGHT + HINT_HEIGHT + (place.getEntry().getRecipes().size() > 1 ? VARIANT_HEIGHT : 0) + GAP;
	}

	/**
	 * @param layout of the materials, or null if the place has none
	 * @param placed the items of the layout that the bank shows itself
	 * @param favourites the keys of the entries that are also at the top
	 */
	void draw(BankPlace place, BankLayout layout, Set<Integer> placed, Set<String> favourites)
	{
		this.favourites = favourites;
		final Widget container = client.getWidget(InterfaceID.Bankmain.ITEMS_CONTAINER);
		final Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		final Widget scrollbar = client.getWidget(InterfaceID.Bankmain.SCROLLBAR);
		if (container == null || items == null || scrollbar == null)
		{
			return;
		}
		hidden = false;
		left = container.getRelativeX() + items.getRelativeX() + ITEMS_LEFT;
		top = container.getRelativeY() + items.getRelativeY();
		bottom = top + items.getHeight();
		right = container.getRelativeX() + scrollbar.getRelativeX() + scrollbar.getWidth();

		begin();
		track.setHidden(true);
		thumb.setHidden(true);
		if (place.getEntry() != null)
		{
			right -= scrollbar.getWidth();
			drawBackground(headerHeight(place));
			drawMaterials(place, layout, placed, items);
		}
		else
		{
			drawBackground(bottom - top);
			if (!place.getQuery().isEmpty())
			{
				drawResults(place);
			}
			else if (place.getSkill() == null)
			{
				drawSkills();
			}
			else
			{
				drawSkill(place);
			}
		}
		drawBar(layout != null && layout.getHeadings().isEmpty());
		end();
	}

	/** @return the potion in the potion storage that the part of the bank shows, or null */
	StoredPotion getStoredPotion(int child)
	{
		return storedPotions.get(child);
	}

	/** Has to be done all the time, for the cursor. */
	void drawSearch(String query, SearchInput input, String placeholder)
	{
		if (!hidden)
		{
			searchBar.draw(query, input, placeholder);
		}
	}

	private void begin()
	{
		links.clear();
		storedPotions.clear();
		rectangles.begin();
		graphics.begin();
		texts.begin();
	}

	private void end()
	{
		rectangles.end();
		graphics.end();
		texts.end();
	}

	private void drawBackground(int height)
	{
		WidgetPool.place(background, left, top, right - left, height);
		background.setHidden(false);
	}

	private void drawBar(boolean arranged)
	{
		final int resetWidth = arranged ? BACK_WIDTH + GAP : 0;
		if (arranged)
		{
			button(right - BACK_WIDTH - GAP, top + GAP, BACK_WIDTH, SearchBar.HEIGHT, "Reset", "", false, listener::onReset);
		}
		button(left + GAP, top + GAP, BACK_WIDTH, SearchBar.HEIGHT, "Back", "", false, listener::onBack);
		searchBar.place(left + BACK_WIDTH + 2 * GAP, top + GAP, right - left - BACK_WIDTH - 3 * GAP - resetWidth);
	}

	private void button(int x, int y, int width, int height, String option, String name, boolean selected, Runnable onClick)
	{
		rectangles.nextButton(x, y, width, height, selected ? OPACITY_SELECTED : OPACITY, option, name, onClick);
		outline(x, y, width, height, selected ? ORANGE : 0);
		texts.nextText(x, y, width, height, name.isEmpty() ? option : fit(name, width - 6, FontID.PLAIN_11), ORANGE)
			.setXTextAlignment(WidgetTextAlignment.CENTER);
	}

	private void outline(int x, int y, int width, int height, int color)
	{
		rectangles.next(x, y, width, height).setFilled(false).setTextColor(color);
	}

	private void drawSkills()
	{
		final int rows = SKILLS.length / SKILL_COLUMNS;
		final int areaTop = top + BAR_HEIGHT + GAP;
		final int width = (right - left - (SKILL_COLUMNS + 1) * GAP) / SKILL_COLUMNS;
		final int height = Math.min(MAX_SKILL_HEIGHT, (bottom - areaTop) / rows - GAP);
		for (int i = 0; i < SKILLS.length; i++)
		{
			final GuideSkill skill = SKILLS[i];
			final int x = left + GAP + i % SKILL_COLUMNS * (width + GAP);
			final int y = areaTop + i / SKILL_COLUMNS * (height + GAP);
			rectangles.nextButton(x, y, width, height, OPACITY, "Open", skill.getSkill().getName(), () -> listener.onSkill(skill));
			outline(x, y, width, height, 0);
			final int contentTop = y + (height - SKILL_ICON_SIZE - 28) / 2;
			graphics.next(x + (width - SKILL_ICON_SIZE) / 2, contentTop, SKILL_ICON_SIZE, SKILL_ICON_SIZE)
				.setSpriteId(skill.getSpriteId());
			texts.nextText(x, contentTop + SKILL_ICON_SIZE, width, 15, skill.getSkill().getName(), ORANGE)
				.setFontId(FontID.BOLD_12).setXTextAlignment(WidgetTextAlignment.CENTER);
			texts.nextText(x, contentTop + SKILL_ICON_SIZE + 14, width, 13, "Level " + level(skill), YELLOW)
				.setXTextAlignment(WidgetTextAlignment.CENTER);
		}
	}

	private void drawSkill(BankPlace place)
	{
		final List<Row> rows = favouriteRows(place.getSkill());
		String section = null;
		List<BankEntry> entries = new ArrayList<>();
		for (BankEntry entry : index.of(place.getSkill()))
		{
			if (!entry.getSection().equals(section))
			{
				addRows(rows, entries);
				entries = new ArrayList<>();
				section = entry.getSection();
				rows.add(new Row(entry, null, section));
			}
			if (!closedSections.contains(sectionKey(entry, section)))
			{
				entries.add(entry);
			}
		}
		addRows(rows, entries);
		drawList(rows, place.getRow(), false);
	}

	/** They are in their own section as well. */
	private List<Row> favouriteRows(GuideSkill skill)
	{
		final List<Row> rows = new ArrayList<>();
		final List<BankEntry> entries = index.of(skill).stream().filter(entry -> favourites.contains(entry.getKey()))
			.collect(Collectors.toList());
		if (!entries.isEmpty())
		{
			rows.add(new Row(entries.get(0), null, FAVOURITES));
			if (!closedSections.contains(sectionKey(entries.get(0), FAVOURITES)))
			{
				addRows(rows, entries);
			}
		}
		return rows;
	}

	/** How many rows the favourites take, which the rest of the list moves down by. */
	int countFavouriteRows(GuideSkill skill, Set<String> favourites)
	{
		this.favourites = favourites;
		return favouriteRows(skill).size();
	}

	private void drawResults(BankPlace place)
	{
		final List<Row> rows = new ArrayList<>();
		addRows(rows, index.search(place.getQuery()));
		if (rows.isEmpty())
		{
			texts.nextText(left, top + BAR_HEIGHT, right - left, CARD_HEIGHT, "Nothing found.", ORANGE)
				.setXTextAlignment(WidgetTextAlignment.CENTER);
		}
		drawList(rows, place.getRow(), true);
	}

	private static void addRows(List<Row> rows, List<BankEntry> entries)
	{
		for (int i = 0; i < entries.size(); i += 2)
		{
			rows.add(new Row(entries.get(i), i + 1 < entries.size() ? entries.get(i + 1) : null, null));
		}
	}

	private void drawList(List<Row> rows, int wantedRow, boolean showSkill)
	{
		final int areaTop = top + BAR_HEIGHT + GAP;
		int room = bottom - areaTop;
		lastRow = rows.size();
		while (lastRow > 0 && room >= rows.get(lastRow - 1).getHeight())
		{
			room -= rows.get(--lastRow).getHeight();
		}
		final int firstRow = Math.max(0, Math.min(wantedRow, lastRow));
		final int width = (right - left - SCROLLBAR_WIDTH - 3 * GAP) / 2;

		int y = areaTop;
		int row = firstRow;
		for (; row < rows.size() && y + rows.get(row).getHeight() <= bottom && !rectangles.isFull(); row++)
		{
			final Row current = rows.get(row);
			if (current.isSection())
			{
				drawSection(current, y, 2 * width + GAP);
			}
			else
			{
				drawCard(current.getFirst(), left + GAP, y, width, showSkill);
				if (current.getSecond() != null)
				{
					drawCard(current.getSecond(), left + 2 * GAP + width, y, width, showSkill);
				}
			}
			y += current.getHeight();
		}
		if (lastRow > 0)
		{
			drawScrollbar(areaTop, firstRow, row - firstRow, rows.size());
		}
	}

	private static String sectionKey(BankEntry entry, String title)
	{
		return entry.getSkill() + "|" + title;
	}

	private void drawSection(Row row, int y, int width)
	{
		final String key = sectionKey(row.getFirst(), row.getTitle());
		final boolean closed = closedSections.contains(key);
		final int x = left + GAP;
		rectangles.nextButton(x, y, width, SECTION_HEIGHT, OPACITY_SELECTED, closed ? "Show" : "Hide", row.getTitle(), () ->
		{
			if (!closedSections.remove(key))
			{
				closedSections.add(key);
			}
			listener.onSection();
		});
		texts.nextText(x + 6, y, width - 30, SECTION_HEIGHT, row.getTitle(), ORANGE).setFontId(FontID.BOLD_12);
		texts.nextText(x + width - 20, y, 14, SECTION_HEIGHT, closed ? "+" : "-", ORANGE)
			.setFontId(FontID.BOLD_12).setXTextAlignment(WidgetTextAlignment.CENTER);
	}

	private void drawCard(BankEntry entry, int x, int y, int width, boolean showSkill)
	{
		final boolean able = entry.getRecipes().stream().anyMatch(recipe -> isAble(entry, recipe));
		// Only another skill is too low
		final boolean partly = !able && level(entry.getSkill()) >= entry.getLevel();
		final int levelColor = able ? GREEN : partly ? YELLOW : RED;
		final Widget card = rectangles.nextButton(x, y, width, CARD_HEIGHT, able ? OPACITY : OPACITY_MISSING, "Materials",
			entry.getName(), () -> listener.onEntry(entry));
		links.add(card, pageOf(entry, -1));
		card.setTextColor(able ? 0 : partly ? DARK_YELLOW : DARK_RED);
		rectangles.next(x, y, 3, CARD_HEIGHT).setTextColor(levelColor);

		drawIcon(entry, x + 5, y + 2, able ? 0 : 130);
		drawStar(entry, x + width - STAR_SIZE - 3, y + 3);
		final int textX = x + 45;
		final int textWidth = width - 48;
		final int nameWidth = textWidth - STAR_SIZE - 2;
		texts.nextText(textX, y + 3, nameWidth, 15, fit(entry.getName(), nameWidth, FontID.PLAIN_12), able ? WHITE : GRAY)
			.setFontId(FontID.PLAIN_12);
		texts.nextText(textX, y + 18, textWidth, 14, (showSkill ? entry.getSkill().getSkill().getName() : "Level")
			+ " " + entry.getLevel(), levelColor);
		final long makeable = makeable(entry);
		if (makeable > 0)
		{
			texts.nextText(textX, y + 18, textWidth, 14, "Can make " + format(makeable), able ? YELLOW : GRAY)
				.setXTextAlignment(WidgetTextAlignment.RIGHT);
		}
	}

	/** @param made what it makes, or -1 for what is shown for the entry */
	private static WikiLinks.Page pageOf(BankEntry entry, int made)
	{
		return made < 0 ? WikiLinks.Page.of(entry.getSkill(), entry.getName(), entry.getItemId(), entry.getSprite() != null)
			: new WikiLinks.Page(made, entry.getName());
	}

	/** Filled for a favourite. Clicking it changes that. */
	private void drawStar(BankEntry entry, int x, int y)
	{
		final boolean favourite = favourites.contains(entry.getKey());
		final int opacity = favourite ? 0 : STAR_OPACITY;
		final Widget star = graphics.next(x, y, STAR_SIZE, STAR_SIZE)
			.setSpriteId(favourite ? SpriteID.WorldswitcherStars.MEMBERS : SpriteID.WorldswitcherStars.FREE).setOpacity(opacity);
		star.setName("<col=ff9040>" + entry.getName() + "</col>");
		star.setAction(0, favourite ? "Unfavourite" : "Favourite");
		star.setOnOpListener((JavaScriptCallback) e -> listener.onFavourite(entry));
		star.setOnMouseRepeatListener((JavaScriptCallback) e -> star.setOpacity(favourite ? 0 : STAR_OPACITY_HOVERED));
		star.setOnMouseLeaveListener((JavaScriptCallback) e -> star.setOpacity(opacity));
		star.setHasListener(true);
	}

	private void drawIcon(BankEntry entry, int x, int y, int opacity)
	{
		final GuideEntry.Sprite sprite = entry.getSprite();
		if (sprite == null)
		{
			graphics.nextItem(x, y, entry.getItemId(), opacity);
			return;
		}
		graphics.next(x + Math.max(0, (BankLayout.ITEM_WIDTH - sprite.getWidth()) / 2),
			y + Math.max(0, (BankLayout.ITEM_HEIGHT - sprite.getHeight()) / 2), sprite.getWidth(), sprite.getHeight())
			.setSpriteId(sprite.getId()).setOpacity(opacity);
	}

	private long makeable(BankEntry entry)
	{
		return entry.getRecipes().stream().mapToLong(ownedItems::countMakeable).max().orElse(0);
	}

	private void drawMaterials(BankPlace place, BankLayout layout, Set<Integer> placed, Widget items)
	{
		final BankEntry entry = place.getEntry();
		final BankRecipe recipe = place.getRecipe();
		final int titleY = top + BAR_HEIGHT;
		final int width = right - left - 2 * GAP;

		final long makeable = ownedItems.countMakeable(recipe);
		final int levelWidth = drawLevels(entry.getLevels(recipe), titleY, width);
		final String amount = "Can make " + format(makeable) + "  -  ";
		texts.nextText(left + GAP, titleY, width - levelWidth, TITLE_HEIGHT, amount, makeable > 0 ? YELLOW : GRAY)
			.setXTextAlignment(WidgetTextAlignment.RIGHT);
		final int nameWidth = width - levelWidth - textWidth(amount, FontID.PLAIN_11) - 8 - STAR_SIZE - 3;
		drawStar(entry, left + GAP + 1, titleY + 2);
		final Widget name = texts.nextText(left + GAP + 2 + STAR_SIZE + 3, titleY, nameWidth, TITLE_HEIGHT,
			fit(entry.getName(), nameWidth, FontID.BOLD_12), ORANGE).setFontId(FontID.BOLD_12);
		links.add(name, pageOf(entry, recipe.getIcon()));

		texts.nextText(left + GAP + 2, titleY + TITLE_HEIGHT - 2, width, HINT_HEIGHT, "Drag materials to reorder tab", GRAY);
		if (recipe.getXp() > 0)
		{
			// Next to the second level, if there is one
			final boolean beside = entry.getLevels(recipe).size() > 1;
			texts.nextText(left + GAP, titleY + TITLE_HEIGHT - 2, beside ? width - levelWidth : width, HINT_HEIGHT,
				"Banked XP: " + format(recipe.getXp(makeable)) + (beside ? "  -  " : ""),
				makeable > 0 ? YELLOW : GRAY).setXTextAlignment(WidgetTextAlignment.RIGHT);
		}

		final int variants = entry.getRecipes().size();
		if (variants > 1)
		{
			final int variantWidth = Math.min(130, (width - (variants - 1) * GAP) / variants);
			for (int i = 0; i < variants; i++)
			{
				final int variant = i;
				final String label = entry.getRecipes().get(i).getLabel();
				button(left + GAP + i * (variantWidth + GAP), titleY + TITLE_HEIGHT + HINT_HEIGHT, variantWidth, VARIANT_HEIGHT - 2, "Choose",
					label.isEmpty() ? "Recipe " + (i + 1) : label, entry.getRecipes().get(i) == recipe,
					() -> listener.onVariant(variant));
			}
		}

		if (layout == null)
		{
			return;
		}
		final int itemsX = left - ITEMS_LEFT;
		final int offsetY = top - items.getScrollY();
		final int visibleTop = top + headerHeight(place);
		for (BankLayout.Heading heading : layout.getHeadings())
		{
			final int y = heading.getY() + offsetY;
			if (y >= visibleTop && y + BankLayout.LABEL_HEIGHT <= bottom)
			{
				texts.nextText(itemsX + 51, y, width, BankLayout.LABEL_HEIGHT, heading.getText(), ORANGE);
			}
		}
		for (BankLayout.Cell cell : layout.getCells())
		{
			final int x = itemsX + cell.getX();
			final int y = cell.getY() + offsetY;
			if (y >= visibleTop && y + BankLayout.ITEM_HEIGHT <= bottom && !placed.contains(cell.getItemId()))
			{
				drawMissing(cell, x, y);
			}
			final int labelY = y + BankLayout.ITEM_HEIGHT;
			if (cell.getQuantity() > 0 && labelY >= visibleTop && labelY + BankLayout.LABEL_HEIGHT <= bottom)
			{
				final boolean enough = ownedItems.count(cell.getItemId()) >= cell.getQuantity();
				texts.nextText(x - 6, labelY, BankLayout.ITEM_WIDTH + 12, BankLayout.LABEL_HEIGHT,
					label(cell), enough ? GREEN : RED)
					.setXTextAlignment(WidgetTextAlignment.CENTER);
			}
		}
	}

	/**
	 * Below each other, each in the colour of whether the player has it.
	 *
	 * @return the width of the longest
	 */
	private int drawLevels(Map<GuideSkill, Integer> levels, int titleY, int width)
	{
		int y = titleY;
		int height = TITLE_HEIGHT;
		int longest = 0;
		for (Map.Entry<GuideSkill, Integer> needed : levels.entrySet())
		{
			final String text = needed.getKey().getSkill().getName() + " " + needed.getValue();
			texts.nextText(left + GAP, y, width, height, text, level(needed.getKey()) >= needed.getValue() ? GREEN : RED)
				.setXTextAlignment(WidgetTextAlignment.RIGHT);
			longest = Math.max(longest, textWidth(text, FontID.PLAIN_11));
			// The second is on the line of the banked experience
			y = titleY + TITLE_HEIGHT - 2;
			height = HINT_HEIGHT;
		}
		return longest;
	}

	/** @param slot see {@link BankLayout#slotAt}, or -1 to hide it */
	void showTarget(BankPlace place, int slot)
	{
		final Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		final int y = items == null || slot < 0 ? 0 : top - items.getScrollY() + BankLayout.slotY(slot, headerHeight(place));
		final boolean shown = slot >= 0 && !hidden && y + BankLayout.ITEM_HEIGHT <= bottom;
		if (shown)
		{
			WidgetPool.place(target, left - ITEMS_LEFT + BankLayout.slotX(slot) - 2, y - 1,
				BankLayout.ITEM_WIDTH + 4, BankLayout.ITEM_HEIGHT + 2);
		}
		target.setHidden(!shown);
	}

	private static String label(BankLayout.Cell cell)
	{
		if (cell.getItemId() == BankRecipe.COSTUME_NEEDLE)
		{
			return "or this";
		}
		return (cell.isAlternative() ? "or " : "") + "x" + shorten(cell.getQuantity());
	}

	/** Something that is not in the bank itself, so there is no item to show there. */
	private void drawMissing(BankLayout.Cell cell, int x, int y)
	{
		final BankEntry maker = index.findMaker(cell.getItemId());
		rectangles.next(x, y, BankLayout.ITEM_WIDTH, BankLayout.ITEM_HEIGHT).setTextColor(0).setOpacity(215);
		final long stored = ownedItems.countInPotionStorage(cell.getItemId());
		final Widget item = graphics.nextItem(x, y, cell.getItemId(), stored > 0 ? 0 : 150);
		if (stored > 0)
		{
			item.setItemQuantity((int) Math.min(stored, Integer.MAX_VALUE));
			item.setItemQuantityMode(ItemQuantityMode.ALWAYS);
		}
		item.setName("<col=ff9040>" + itemName.apply(cell.getItemId()) + "</col>");
		links.add(item, new WikiLinks.Page(cell.getItemId(), itemName.apply(cell.getItemId())));
		final StoredPotion potion = stored > 0 ? ownedItems.getStoredPotion(cell.getItemId()) : null;
		final int makerOption = potion == null ? 0 : PotionStorage.WITHDRAW_OPTIONS;
		if (potion != null)
		{
			PotionStorage.setActions(client, item, potion);
			storedPotions.put(item.getIndex(), potion);
		}
		if (maker != null || potion == null)
		{
			item.setAction(makerOption, maker != null ? "How to make" : stored > 0 ? "In your potion storage:" : "Not in your bank:");
		}
		item.setOnOpListener((JavaScriptCallback) e ->
		{
			// Counted from 1. The others go to the potion storage.
			if (maker != null && e.getOp() == makerOption + 1)
			{
				listener.onMaker(maker);
			}
		});
		// So that it can be arranged too
		item.setDragParent(parent);
		item.setDragDeadZone(5);
		item.setDragDeadTime(5);
		item.setHasListener(true);
	}

	private void drawScrollbar(int areaTop, int firstRow, int shownRows, int rows)
	{
		this.firstRow = firstRow;
		final int x = right - SCROLLBAR_WIDTH;
		final int height = bottom - areaTop;
		WidgetPool.place(track, x, areaTop, SCROLLBAR_WIDTH, height);
		track.setHidden(false);
		thumbHeight = Math.max(20, height * shownRows / rows);
		WidgetPool.place(thumb, x, areaTop + (height - thumbHeight) * firstRow / lastRow, SCROLLBAR_WIDTH, thumbHeight);
		thumb.setHidden(false);
	}

	private void onTrack(ScriptEvent event)
	{
		final int onThumb = event.getMouseY() - (thumb.getRelativeY() - track.getRelativeY());
		// Next to the thumb, its middle goes to the mouse
		grabbedAt = onThumb >= 0 && onThumb < thumbHeight ? onThumb : thumbHeight / 2;
		scrolling = true;
		scrollTo(event.getMouseY());
	}

	/** Scrolls along with the mouse while the player holds the scrollbar. */
	void trackScroll()
	{
		if (!scrolling)
		{
			return;
		}
		if (hidden || track.isSelfHidden() || client.getMouseCurrentButton() == 0)
		{
			scrolling = false;
			return;
		}
		final Point origin = track.getCanvasLocation();
		final Point mouse = client.getMouseCanvasPosition();
		// The mouse has no position outside the game
		if (origin != null && mouse != null && mouse.getX() >= 0 && mouse.getY() >= 0)
		{
			scrollTo(mouse.getY() - origin.getY());
		}
	}

	/** @param y of the mouse on the track */
	private void scrollTo(int y)
	{
		final int room = track.getHeight() - thumbHeight;
		if (lastRow > 0 && room > 0)
		{
			final int row = Math.max(0, Math.min(Math.round((float) (y - grabbedAt) * lastRow / room), lastRow));
			if (row != firstRow)
			{
				listener.onScroll(row);
			}
		}
	}

	private void onWheel(ScriptEvent event)
	{
		listener.onWheel(event.getMouseY());
	}

	private boolean isAble(BankEntry entry, BankRecipe recipe)
	{
		return entry.getLevels(recipe).entrySet().stream().allMatch(needed -> level(needed.getKey()) >= needed.getValue());
	}

	private int level(GuideSkill skill)
	{
		if (skill == GuideSkill.PRAYER)
		{
			// The other one is how many prayer points are left
			return client.getRealSkillLevel(skill.getSkill());
		}
		return client.getBoostedSkillLevel(skill.getSkill());
	}

	/** Large amounts of coins have no room below an item. */
	static String shorten(int amount)
	{
		if (amount < 100_000)
		{
			return format(amount);
		}
		final boolean millions = amount >= 1_000_000;
		return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ENGLISH)).format(amount / (millions ? 1e6 : 1e3))
			+ (millions ? "M" : "K");
	}

	private static String format(long amount)
	{
		return String.format("%,d", amount);
	}

	private int textWidth(String text, int fontId)
	{
		final FontTypeFace font = measure.setFontId(fontId).getFont();
		return font == null ? text.length() * 6 : font.getTextWidth(text);
	}

	/** Shortens the text if there is no room for all of it. */
	private String fit(String text, int width, int fontId)
	{
		if (textWidth(text, fontId) <= width)
		{
			return text;
		}
		int end = text.length();
		while (end > 0 && textWidth(text.substring(0, end) + "...", fontId) > width)
		{
			end--;
		}
		return text.substring(0, end).trim() + "...";
	}
}
