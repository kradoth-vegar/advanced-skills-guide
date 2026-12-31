package com.advancedskillsguide;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;
import net.runelite.api.Client;
import net.runelite.api.FontID;
import net.runelite.api.FontTypeFace;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.ItemQuantityMode;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.util.QuantityFormatter;

/** Adds the materials below the entries in the list of the skill guide, behind a header that opens and closes them. */
class MaterialRows
{
	/** The game makes each entry of a background, the level, an icon and the text. */
	private static final int PARTS = 4;

	private static final int LINE_HEIGHT = 20;
	private static final int TEXT_LINE_HEIGHT = 12;
	private static final int ICON_WIDTH = 22;
	private static final int ICON_HEIGHT = 19;
	private static final int ICON_GAP = 3;
	private static final int GAP = 9;
	private static final int OR_GAP = 5;
	private static final int BOTTOM_PADDING = 5;
	private static final int INDENT = 11;
	/** The arrow is this wide when it points down, and as high when it points right. */
	private static final int ARROW_SIZE = 7;

	private static final int ORANGE = 0xff981f;
	private static final int GRAY = 0x9f9f9f;
	private static final int WHITE = 0xffffff;
	private static final int GREEN = 0x4bc34b;
	private static final int RED = 0xef5050;
	private static final int OPACITY_HOVERED = 225;

	private final Client client;
	private final Recipes recipes;
	private final BankRecipes bankRecipes;
	private final IntFunction<String> itemName;
	private final GuideIndex index;
	private final OwnedItems ownedItems;
	private final Listener listener;

	/** How many of each entry the player wants to make, if they have said so. */
	private final Map<String, Integer> amounts = new HashMap<>();
	/** Where each entry is in the list. */
	private final Map<String, Integer> positions = new HashMap<>();

	/** The headers that the player has clicked, which are the other way around from how they start. */
	private final Set<String> toggled = new HashSet<>();

	private final WikiLinks links = new WikiLinks();

	private Widget list;
	/** Where the next material goes. */
	private int x;
	private int y;
	private int left;
	private int right;
	private boolean showOwned;
	/** Whether any of the materials in the list depend on what the player has. */
	private boolean showingOwned;

	/** Called while the game is running a script. */
	interface Listener
	{
		/** The list has to be built again. */
		void onChange();

		/** The player wants to say how many to make. */
		void onSetAmount(String key, int amount);

		/** The player wants to know how to make a material. */
		void onShowMaker(GuideEntry entry);

		/** Whether the bank can show the materials of an entry. */
		boolean canShowInBank(String key);

		void onShowInBank(String key);
	}

	MaterialRows(Client client, Recipes recipes, BankRecipes bankRecipes, IntFunction<String> itemName, GuideIndex index,
		OwnedItems ownedItems, Listener listener)
	{
		this.client = client;
		this.recipes = recipes;
		this.bankRecipes = bankRecipes;
		this.itemName = itemName;
		this.index = index;
		this.ownedItems = ownedItems;
		this.listener = listener;
	}

	/** @param amount 0 to only show the materials for making it once */
	void setAmount(String key, int amount)
	{
		if (amount > 0)
		{
			amounts.put(key, amount);
		}
		else
		{
			amounts.remove(key);
		}
	}

	/** Opens the materials of an entry, for when the list is built the next time. */
	void open(String key, boolean startsOpen)
	{
		if (startsOpen)
		{
			toggled.remove(key + "|true");
		}
		else
		{
			toggled.add(key + "|false");
		}
	}

	/** @return where the entry is in the list, or -1 */
	int getPosition(String key)
	{
		return positions.getOrDefault(key, -1);
	}

	/** Before the list is built again. */
	void clearLinks()
	{
		links.clear();
	}

	/**
	 * @param skillOf the skill of each entry
	 * @return the material or the entry at the point, or null
	 */
	WikiLinks.Page findPage(Point point, IntUnaryOperator skillOf)
	{
		final Widget shown = client.getWidget(InterfaceID.SkillGuideV2.LIST);
		final Widget[] parts = shown == null ? null : shown.getChildren();
		if (parts == null || !WikiLinks.contains(shown, point))
		{
			return null;
		}
		final WikiLinks.Page material = links.find(point);
		if (material != null)
		{
			return material;
		}
		for (int i = 0; i + PARTS <= parts.length && isEntry(parts, i); i += PARTS)
		{
			if (WikiLinks.contains(parts[i], point))
			{
				final GuideEntry entry = index.get(Recipes.key(skillOf.applyAsInt(i / PARTS), parts[i + 1].getText(), parts[i + 3].getText()));
				return entry == null ? null : pageOf(entry);
			}
		}
		return null;
	}

	private WikiLinks.Page pageOf(GuideEntry entry)
	{
		// The skill guide shows an ingredient for potions
		final int made = bankRecipes.find(entry.getKey()).stream().findFirst().map(BankRecipe::getIcon).orElse(-1);
		return made < 0 ? WikiLinks.Page.of(entry.getSkill(), entry.getName(), entry.getItemId(), entry.getSprite() != null)
			: new WikiLinks.Page(made, entry.getName());
	}

	/** Whether the list looks different when the player gets or loses items. */
	boolean isShowingOwned()
	{
		return showingOwned;
	}

	/**
	 * Right after the game has built the list, which removes what was added to it before.
	 *
	 * @param skillOf the skill of each entry
	 * @param startsOpen whether the materials of an entry are shown until the player closes them
	 * @return whether the list has become longer
	 */
	boolean add(IntUnaryOperator skillOf, IntPredicate startsOpen, boolean showTools, boolean showOwned)
	{
		this.showOwned = showOwned;
		showingOwned = false;
		positions.clear();
		list = client.getWidget(InterfaceID.SkillGuideV2.LIST);
		final Widget guide = client.getWidget(InterfaceID.SkillGuideV2.GUIDE_DATA);
		if (list == null || guide == null || guide.isSelfHidden())
		{
			return false;
		}
		final Widget[] children = list.getChildren();
		if (children == null)
		{
			return false;
		}

		final Widget[] parts = children.clone();
		int added = 0;
		int i = 0;
		for (; i + PARTS <= parts.length && isEntry(parts, i); i += PARTS)
		{
			for (int part = i; part < i + PARTS; part++)
			{
				move(parts[part], added);
			}
			final Widget background = parts[i];
			final Widget text = parts[i + 3];
			final int skill = skillOf.applyAsInt(i / PARTS);
			final String key = Recipes.key(skill, parts[i + 1].getText(), text.getText());
			positions.putIfAbsent(key, background.getOriginalY());
			final List<Recipe> found = recipes.find(skill, parts[i + 1].getText(), text.getText());
			if (!found.isEmpty())
			{
				// The game places the text from the right
				right = list.getWidth() - text.getOriginalX();
				left = right - text.getOriginalWidth();
				final int bottom = background.getOriginalY() + background.getOriginalHeight();
				y = bottom;
				addRecipes(found, key, startsOpen.test(i / PARTS), showTools, skill != GuideSkill.HERBLORE.getId());
				final int extra = y + BOTTOM_PADDING - bottom;
				background.setOriginalHeight(background.getOriginalHeight() + extra);
				background.revalidate();
				added += extra;
			}
		}
		if (added == 0)
		{
			return false;
		}
		// What is left is the background below the last entry
		for (; i < parts.length; i++)
		{
			if (parts[i] != null)
			{
				move(parts[i], added);
			}
		}
		list.setScrollHeight(list.getScrollHeight() + added);
		return true;
	}

	private static boolean isEntry(Widget[] parts, int i)
	{
		return parts[i] != null && parts[i].getType() == WidgetType.RECTANGLE
			&& parts[i + 1] != null && parts[i + 1].getType() == WidgetType.TEXT
			&& parts[i + 2] != null && parts[i + 2].getType() == WidgetType.GRAPHIC
			&& parts[i + 3] != null && parts[i + 3].getType() == WidgetType.TEXT;
	}

	private static void move(Widget widget, int distance)
	{
		if (distance != 0)
		{
			widget.setOriginalY(widget.getOriginalY() + distance);
			widget.revalidate();
		}
	}

	private void addRecipes(List<Recipe> found, String key, boolean startsOpen, boolean showTools, boolean showSteps)
	{
		final int makes = found.get(0).getMakes();
		final boolean sameMakes = found.stream().allMatch(recipe -> recipe.getMakes() == makes);
		final int amount = amounts.getOrDefault(key, 0);
		final int headerY = y;
		final String title = amount > 0 ? "Materials for " + QuantityFormatter.formatNumber(amount)
			: "Materials" + (sameMakes && makes > 1 ? " (makes " + makes + ")" : "");
		if (!addHeader(title, key, startsOpen))
		{
			return;
		}
		addAmountButton(key, amount, headerY);

		left += INDENT;
		for (int i = 0; i < found.size(); i++)
		{
			final Recipe recipe = found.get(i);
			if (!recipe.getLabel().isEmpty())
			{
				// Each of these is for something else, so it has a header of its own
				if (addHeader(recipe.getLabel(), key + "|" + recipe.getLabel(), startsOpen))
				{
					left += INDENT;
					addMaterials(recipe, "", amount);
					addTools(recipe, showTools);
					left -= INDENT;
				}
				continue;
			}
			// With an amount, it is for that many either way
			final boolean sayMakes = !sameMakes && amount == 0;
			final String number = sayMakes ? "Makes " + recipe.getMakes() + ":" : "";
			addMaterials(recipe, i == 0 ? number : sayMakes ? "Or makes " + recipe.getMakes() + ":" : "Or:", amount);
			// Different ways mostly take the same tools, so only repeat them when they differ
			if (i == found.size() - 1 || !recipe.getTools().equals(found.get(i + 1).getTools()))
			{
				addTools(recipe, showTools);
			}
		}
		if (showSteps && found.get(0).getLabel().isEmpty())
		{
			bankRecipes.find(key).stream().findFirst().ifPresent(recipe -> addSteps(recipe, key, amount, showTools));
		}
	}

	/** How to make the materials themselves, which is closed until the player opens it. */
	private void addSteps(BankRecipe recipe, String key, int amount, boolean showTools)
	{
		if (recipe.getSteps().isEmpty() || !addHeader("How to make the materials", key + "|steps", false))
		{
			return;
		}
		left += INDENT;
		final Map<Integer, Long> needed = new HashMap<>();
		addNeeded(needed, recipe.getMaterials(), (amount + recipe.getMakes() - 1) / recipe.getMakes());
		final Set<Integer> tools = new LinkedHashSet<>();
		for (BankRecipe.Step step : recipe.getSteps())
		{
			final int number = (int) Math.min(Integer.MAX_VALUE, needed.getOrDefault(step.getItem(), 0L));
			final List<Recipe.Material> materials = new ArrayList<>();
			for (BankRecipe.Material material : step.getMaterials())
			{
				materials.add(new Recipe.Material(material.getItems().stream().map(item -> new Recipe.Option(item, null))
					.collect(Collectors.toList()), material.getQuantity()));
			}
			addMaterials(new Recipe("", step.getMakes(), materials, List.of()), itemName.apply(step.getItem())
				+ (amount == 0 && step.getMakes() > 1 ? " (makes " + step.getMakes() + "):" : ":"), number);
			addNeeded(needed, step.getMaterials(), ((long) number + step.getMakes() - 1) / step.getMakes());
			step.getTools().forEach(tool -> tools.add(tool.getItems().get(0)));
		}
		addTools(new Recipe("", 1, List.of(), new ArrayList<>(tools)), showTools);
		left -= INDENT;
	}

	private static void addNeeded(Map<Integer, Long> needed, List<BankRecipe.Material> materials, long times)
	{
		materials.forEach(material -> needed.merge(material.getItems().get(0), material.getQuantity() * times, Long::sum));
	}

	/** @return whether what is below it is open */
	private boolean addHeader(String title, String entryKey, boolean startsOpen)
	{
		// The same entry can start open in the search results and closed in its section
		final String key = entryKey + "|" + startsOpen;
		final boolean open = startsOpen != toggled.contains(key);
		final Widget area = list.createChild(-1, WidgetType.RECTANGLE).setFilled(true).setTextColor(WHITE).setOpacity(255);
		area.setName("<col=ff981f>" + title + "</col>");
		area.setAction(0, open ? "Hide" : "Show");
		if (listener.canShowInBank(entryKey))
		{
			area.setAction(1, "Show in bank");
		}
		area.setOnOpListener((JavaScriptCallback) e ->
		{
			// Counted from 1
			if (e.getOp() == 2)
			{
				listener.onShowInBank(entryKey);
				return;
			}
			if (!toggled.remove(key))
			{
				toggled.add(key);
			}
			listener.onChange();
		});
		area.setOnMouseRepeatListener((JavaScriptCallback) e -> area.setOpacity(OPACITY_HOVERED));
		area.setOnMouseLeaveListener((JavaScriptCallback) e -> area.setOpacity(255));
		area.setHasListener(true);

		addArrow(left, y + (LINE_HEIGHT - ARROW_SIZE) / 2, open);
		final Widget label = createLabel(title, ORANGE);
		final int width = widthOf(label, title);
		SkillPicker.place(label, left + INDENT, y, width, LINE_HEIGHT);
		SkillPicker.place(area, left - 2, y + 1, INDENT + width + 4, LINE_HEIGHT - 2);
		y += LINE_HEIGHT;
		return open;
	}

	/** At the end of the line of the header. */
	private void addAmountButton(String key, int amount, int headerY)
	{
		final Widget button = createLabel("Amount", GRAY);
		final int width = widthOf(button, "Amount");
		SkillPicker.place(button, right - width, headerY, width, LINE_HEIGHT);
		button.setAction(0, "Set amount");
		button.setOnOpListener((JavaScriptCallback) e -> listener.onSetAmount(key, amount));
		highlightOnHover(button, button, GRAY);
	}

	private static void highlightOnHover(Widget area, Widget label, int color)
	{
		area.setOnMouseRepeatListener((JavaScriptCallback) e -> label.setTextColor(WHITE));
		area.setOnMouseLeaveListener((JavaScriptCallback) e -> label.setTextColor(color));
		area.setHasListener(true);
	}

	/** The font has no arrows, so this makes one of lines that get shorter. */
	private void addArrow(int arrowX, int arrowY, boolean down)
	{
		for (int i = 0; i <= ARROW_SIZE / 2; i++)
		{
			final int length = ARROW_SIZE - 2 * i;
			final Widget line = list.createChild(-1, WidgetType.RECTANGLE).setFilled(true).setTextColor(ORANGE);
			if (down)
			{
				SkillPicker.place(line, arrowX + i, arrowY + 2 + i, length, 1);
			}
			else
			{
				SkillPicker.place(line, arrowX + 1 + i, arrowY + i, 1, length);
			}
		}
	}

	private void addMaterials(Recipe recipe, String title, int amount)
	{
		x = left;
		addText(title, ORANGE, GAP);
		// It has to be made a whole number of times
		final long times = amount == 0 ? 1 : (amount + recipe.getMakes() - 1) / recipe.getMakes();
		for (Recipe.Material material : recipe.getMaterials())
		{
			final long needed = material.getQuantity() * times;
			for (int i = 0; i < material.getOptions().size(); i++)
			{
				addMaterial(material.getOptions().get(i), needed, i > 0);
			}
		}
		y += LINE_HEIGHT;
	}

	private void addMaterial(Recipe.Option option, long needed, boolean or)
	{
		final String name = option.getName() == null ? itemName.apply(option.getItemId()) : option.getName();
		String quantity = QuantityFormatter.formatNumber(needed);
		int color = GRAY;
		if (showOwned && ownedItems.canCount(option))
		{
			showingOwned = true;
			final long owned = ownedItems.count(option);
			if (owned >= needed)
			{
				color = GREEN;
			}
			else if (ownedItems.isBankKnown())
			{
				color = RED;
				quantity = QuantityFormatter.formatNumber(owned) + "/" + quantity;
			}
		}
		addItem(option.getItemId(), quantity + " x " + name, or, color, option.getName() == null ? index.findMaker(option.getItemId()) : null);
	}

	private void addTools(Recipe recipe, boolean show)
	{
		if (!show || recipe.getTools().isEmpty())
		{
			return;
		}
		x = left;
		addText("Tools:", ORANGE, GAP);
		for (int tool : recipe.getTools())
		{
			addItem(tool, itemName.apply(tool), false, GRAY, null);
		}
		y += LINE_HEIGHT;
	}

	private void addText(String value, int color, int gap)
	{
		if (!value.isEmpty())
		{
			final Widget label = createLabel(value, color);
			final int width = widthOf(label, value);
			SkillPicker.place(label, x, y, width, LINE_HEIGHT);
			x += width + gap;
		}
	}

	/**
	 * @param or whether it can be used instead of the one before it
	 * @param maker what shows how to make it, or null
	 */
	private void addItem(int itemId, String value, boolean or, int color, GuideEntry maker)
	{
		final Widget icon = list.createChild(-1, WidgetType.GRAPHIC).setItemId(itemId).setItemQuantity(1)
			.setItemQuantityMode(ItemQuantityMode.NEVER);
		icon.setBorderType(1);
		final Widget label = createLabel(value, color);
		final int width = widthOf(label, value);
		final int orWidth = or ? widthOf(label, "or") + OR_GAP : 0;
		if (x > left && x + orWidth + ICON_WIDTH + ICON_GAP + width > right)
		{
			x = left;
			y += LINE_HEIGHT;
		}
		if (or)
		{
			addText("or", ORANGE, OR_GAP);
		}
		final int room = right - x - ICON_WIDTH - ICON_GAP;
		// A long name gets a line more, which the game wraps it to
		final int height = width > room ? LINE_HEIGHT + TEXT_LINE_HEIGHT : LINE_HEIGHT;
		SkillPicker.place(icon, x, y + (height - ICON_HEIGHT) / 2, ICON_WIDTH, ICON_HEIGHT);
		SkillPicker.place(label, x + ICON_WIDTH + ICON_GAP, y, Math.min(width, room), height);
		final WikiLinks.Page page = new WikiLinks.Page(itemId, itemName.apply(itemId));
		links.add(icon, page);
		links.add(label, page);
		if (maker != null)
		{
			final Widget area = list.createChild(-1, WidgetType.RECTANGLE).setFilled(true).setTextColor(WHITE).setOpacity(255);
			SkillPicker.place(area, x, y, ICON_WIDTH + ICON_GAP + Math.min(width, room), height);
			area.setName("<col=ff9040>" + itemName.apply(itemId) + "</col>");
			area.setAction(0, "How to make");
			area.setOnOpListener((JavaScriptCallback) e -> listener.onShowMaker(maker));
			highlightOnHover(area, label, color);
		}
		x += ICON_WIDTH + ICON_GAP + width + GAP;
		y += height - LINE_HEIGHT;
	}

	private Widget createLabel(String value, int color)
	{
		return list.createChild(-1, WidgetType.TEXT).setFontId(FontID.PLAIN_12).setTextShadowed(true).setTextColor(color)
			.setLineHeight(TEXT_LINE_HEIGHT).setYTextAlignment(WidgetTextAlignment.CENTER).setText(value);
	}

	private static int widthOf(Widget label, String value)
	{
		final FontTypeFace font = label.getFont();
		// The font is there as soon as the game has shown any text with it. If not, guess rather than overlap.
		return font == null ? value.length() * 7 : font.getTextWidth(value) + 1;
	}
}
