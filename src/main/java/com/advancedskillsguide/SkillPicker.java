package com.advancedskillsguide;

import java.util.function.IntConsumer;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;

/** Two columns with the icons of all skills, to the left of the sections of the skill guide. */
class SkillPicker
{
	private static final int COLUMNS = 2;
	private static final int ROWS = GuideSkill.values().length / COLUMNS;
	private static final int CELL_WIDTH = 25;
	private static final int MAX_CELL_HEIGHT = 30;
	private static final int ICON_SIZE = 25;
	private static final int MARGIN = 3;
	/** How much room the columns take from the rest of the window. */
	private static final int WIDTH = COLUMNS * CELL_WIDTH + MARGIN;

	/** The game's own placing of the parts of the window that have to give room. */
	private static final int TABS_X = 3;
	private static final int TAB_CONTENT_MARGIN = 152;
	private static final int PAGE_MARGIN = 174;
	private static final int PAGE_HEIGHT_MARGIN = 28;
	/** The pages are placed from the bottom, so this is above them. */
	private static final int SEARCH_HEIGHT = SearchBar.HEIGHT + 4;

	private static final int ORANGE = 0xff981f;
	private static final int OPACITY = 200;
	private static final int OPACITY_SELECTED = 110;
	private static final int OPACITY_HOVERED = 150;

	private final Client client;
	private final IntConsumer onPick;

	private Widget[] backgrounds;
	private Widget[] outlines;
	private Widget[] icons;

	SkillPicker(Client client, IntConsumer onPick)
	{
		this.client = client;
		this.onPick = onPick;
	}

	/**
	 * Makes room for the columns and the search bar, or takes it back. This has to be done before the game fills the
	 * window, as it fits everything to the room there is.
	 */
	void reserve(boolean show, boolean search)
	{
		final Widget content = client.getWidget(InterfaceID.SkillGuideV2.CONTENT);
		if (content == null)
		{
			return;
		}
		final int room = show ? WIDTH : 0;
		final Widget tabs = client.getWidget(InterfaceID.SkillGuideV2.TABS);
		if (tabs != null)
		{
			tabs.setOriginalX(TABS_X + room);
		}
		setMargin(InterfaceID.SkillGuideV2.TAB_CONTENT, TAB_CONTENT_MARGIN + room);
		setMargin(InterfaceID.SkillGuideV2.OVERVIEW, PAGE_MARGIN + room);
		setMargin(InterfaceID.SkillGuideV2.GUIDE_DATA, PAGE_MARGIN + room);
		final int height = PAGE_HEIGHT_MARGIN + (search ? SEARCH_HEIGHT : 0);
		setHeightMargin(InterfaceID.SkillGuideV2.OVERVIEW, height);
		setHeightMargin(InterfaceID.SkillGuideV2.GUIDE_DATA, height);
		content.revalidateScroll();
	}

	/** These are as wide as the window, minus their original width. */
	private void setMargin(int component, int margin)
	{
		final Widget widget = client.getWidget(component);
		if (widget != null)
		{
			widget.setOriginalWidth(margin);
		}
	}

	private void setHeightMargin(int component, int margin)
	{
		final Widget widget = client.getWidget(component);
		if (widget != null)
		{
			widget.setOriginalHeight(margin);
		}
	}

	void draw(boolean show, int currentSkill)
	{
		final Widget content = client.getWidget(InterfaceID.SkillGuideV2.CONTENT);
		if (content == null)
		{
			return;
		}
		if (!isCurrent(content))
		{
			if (!show)
			{
				return;
			}
			create(content);
		}

		final int cellHeight = Math.min(MAX_CELL_HEIGHT, (content.getHeight() - 2 * MARGIN) / ROWS);
		final GuideSkill[] skills = GuideSkill.values();
		for (int i = 0; i < skills.length; i++)
		{
			final boolean selected = skills[i].getId() == currentSkill;
			final int x = MARGIN + i / ROWS * CELL_WIDTH;
			final int y = MARGIN + i % ROWS * cellHeight;
			place(backgrounds[i], x, y, CELL_WIDTH - 1, cellHeight - 1);
			place(outlines[i], x, y, CELL_WIDTH - 1, cellHeight - 1);
			place(icons[i], x + (CELL_WIDTH - 1 - ICON_SIZE) / 2, y + (cellHeight - 1 - ICON_SIZE) / 2, ICON_SIZE, ICON_SIZE);

			final int opacity = selected ? OPACITY_SELECTED : OPACITY;
			final Widget background = backgrounds[i];
			background.setOpacity(opacity);
			background.setOnMouseRepeatListener((JavaScriptCallback) e -> background.setOpacity(Math.min(opacity, OPACITY_HOVERED)));
			background.setOnMouseLeaveListener((JavaScriptCallback) e -> background.setOpacity(opacity));

			background.setHidden(!show);
			outlines[i].setHidden(!show || !selected);
			icons[i].setHidden(!show);
		}
	}

	private void create(Widget content)
	{
		final GuideSkill[] skills = GuideSkill.values();
		backgrounds = new Widget[skills.length];
		outlines = new Widget[skills.length];
		icons = new Widget[skills.length];
		for (int i = 0; i < skills.length; i++)
		{
			final GuideSkill skill = skills[i];
			backgrounds[i] = content.createChild(-1, WidgetType.RECTANGLE).setFilled(true).setTextColor(0);
			backgrounds[i].setName("<col=ff981f>" + skill.getSkill().getName() + "</col>");
			backgrounds[i].setAction(0, "View");
			backgrounds[i].setOnOpListener((JavaScriptCallback) e -> onPick.accept(skill.getId()));
			backgrounds[i].setHasListener(true);
			outlines[i] = content.createChild(-1, WidgetType.RECTANGLE).setTextColor(ORANGE);
			icons[i] = content.createChild(-1, WidgetType.GRAPHIC).setSpriteId(skill.getSpriteId());
		}
	}

	/** Whether the icons are still in the window, which is made anew when it is opened. */
	private boolean isCurrent(Widget content)
	{
		return backgrounds != null && content.getChild(backgrounds[0].getIndex()) == backgrounds[0];
	}

	static void place(Widget widget, int x, int y, int width, int height)
	{
		widget.setOriginalX(x);
		widget.setOriginalY(y);
		widget.setOriginalWidth(width);
		widget.setOriginalHeight(height);
		widget.revalidate();
	}
}
