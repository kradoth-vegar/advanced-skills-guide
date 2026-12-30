package com.advancedskillsguide;

import java.util.List;
import java.util.function.Consumer;
import net.runelite.api.Client;
import net.runelite.api.FontID;
import net.runelite.api.FontTypeFace;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;

/** Shows entries of different skills in the list of the skill guide, made from the same parts as the game's own. */
class SearchResults
{
	private static final int PADDING = 6;
	private static final int MIN_HEIGHT = 36;
	private static final int LINE_HEIGHT = 16;
	private static final int ICON_X = PADDING + 25;
	private static final int ICON_WIDTH = 36;
	private static final int ICON_HEIGHT = 32;
	private static final int TEXT_MARGIN = 66;

	private static final int ORANGE = 0xff981f;
	private static final String GRAY = "<col=9f9f9f>";
	private static final int OPACITY_EVEN = 200;
	private static final int OPACITY_ODD = 220;
	private static final int OPACITY_HOVERED = 150;

	private final Client client;
	private final Consumer<GuideEntry> onPick;

	SearchResults(Client client, Consumer<GuideEntry> onPick)
	{
		this.client = client;
		this.onPick = onPick;
	}

	/** @return whether the results are shown */
	boolean show(List<GuideEntry> entries)
	{
		final Widget list = client.getWidget(InterfaceID.SkillGuideV2.LIST);
		final Widget guide = client.getWidget(InterfaceID.SkillGuideV2.GUIDE_DATA);
		final Widget overview = client.getWidget(InterfaceID.SkillGuideV2.OVERVIEW);
		if (list == null || guide == null || overview == null)
		{
			return false;
		}
		overview.setHidden(true);
		guide.setHidden(false);
		list.deleteAllChildren();

		int y = 0;
		for (int i = 0; i < entries.size(); i++)
		{
			y += addEntry(list, entries.get(i), y, i % 2 == 0 ? OPACITY_EVEN : OPACITY_ODD);
		}
		if (entries.isEmpty())
		{
			final Widget message = createText(list, "Nothing found.").setXTextAlignment(WidgetTextAlignment.CENTER);
			SkillPicker.place(message, 0, 0, list.getWidth(), MIN_HEIGHT);
		}
		list.setScrollHeight(y);
		return true;
	}

	private int addEntry(Widget list, GuideEntry entry, int y, int opacity)
	{
		final Widget background = list.createChild(-1, WidgetType.RECTANGLE).setFilled(true).setTextColor(0).setOpacity(opacity);
		background.setName("<col=ff981f>" + entry.getSkill().getSkill().getName() + " - " + entry.getSection() + "</col>");
		background.setAction(0, "Go to");
		background.setOnOpListener((JavaScriptCallback) e -> onPick.accept(entry));
		background.setOnMouseRepeatListener((JavaScriptCallback) e -> background.setOpacity(OPACITY_HOVERED));
		background.setOnMouseLeaveListener((JavaScriptCallback) e -> background.setOpacity(opacity));
		background.setHasListener(true);

		final Widget level = createText(list, Integer.toString(entry.getLevel()));

		final Widget icon = list.createChild(-1, WidgetType.GRAPHIC);
		final GuideEntry.Sprite sprite = entry.getSprite();
		if (sprite == null)
		{
			icon.setItemId(entry.getItemId()).setItemQuantity(-1);
			icon.setBorderType(1);
			SkillPicker.place(icon, ICON_X, y + 3, ICON_WIDTH, ICON_HEIGHT);
		}
		else
		{
			icon.setSpriteId(sprite.getId());
			SkillPicker.place(icon, ICON_X + Math.max(0, (ICON_WIDTH - sprite.getWidth()) / 2 - 3) + sprite.getOffsetX(),
				y + 3 + Math.max(0, (ICON_HEIGHT - sprite.getHeight()) / 2 - 1) + sprite.getOffsetY(),
				sprite.getWidth(), sprite.getHeight());
		}

		final Widget text = createText(list, entry.getText() + "<br>" + GRAY + entry.getSkill().getSkill().getName()
			+ " - " + entry.getSection() + "</col>").setLineHeight(LINE_HEIGHT);
		final int width = list.getWidth() - TEXT_MARGIN - 2 * PADDING;
		final int height = Math.max(MIN_HEIGHT, countLines(text, width) * LINE_HEIGHT + 2 * PADDING);
		// From the right, like the game's own
		text.setXPositionMode(WidgetPositionMode.ABSOLUTE_RIGHT);
		SkillPicker.place(text, PADDING, y + PADDING, width, height - 2 * PADDING);

		SkillPicker.place(background, 0, y, list.getWidth(), height);
		SkillPicker.place(level, PADDING, y, 16, MIN_HEIGHT);
		return height;
	}

	private static Widget createText(Widget list, String value)
	{
		return list.createChild(-1, WidgetType.TEXT).setFontId(FontID.PLAIN_12).setTextShadowed(true).setTextColor(ORANGE)
			.setYTextAlignment(WidgetTextAlignment.CENTER).setText(value);
	}

	/** How many lines the game wraps the text to. */
	private static int countLines(Widget text, int width)
	{
		final FontTypeFace font = text.getFont();
		int lines = 0;
		for (String line : text.getText().split("<br>"))
		{
			lines++;
			if (font == null)
			{
				continue;
			}
			String current = "";
			for (String word : line.replaceAll("<[^>]*>", "").split(" "))
			{
				final String longer = current.isEmpty() ? word : current + " " + word;
				if (!current.isEmpty() && font.getTextWidth(longer) > width)
				{
					lines++;
					current = word;
				}
				else
				{
					current = longer;
				}
			}
		}
		return lines;
	}
}
