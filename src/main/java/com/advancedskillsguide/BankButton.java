package com.advancedskillsguide;

import net.runelite.api.gameval.SpriteID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;

/** The button on the edge of the bank that opens and closes the skills. */
class BankButton
{
	private static final int SIZE = 36;
	/** How far down the edge of the bank. */
	private static final int TOP = 92;
	/** For when there is no room next to the bank, as in fixed mode: in the title bar, after the buttons of the game. */
	private static final int SMALL_SIZE = 21;
	private static final int SMALL_X = 84;
	private static final int SMALL_Y = 7;

	private static final int BROWN = 0x3e3529;
	private static final int BROWN_HOVERED = 0x5a4e3c;
	private static final int BROWN_OPEN = 0x6b2b1b;
	private static final int DARK = 0x0e0e0c;
	private static final int LIGHT = 0x726451;
	private static final int ORANGE = 0xff981f;

	private final Widget parent;
	private final Widget background;
	private final Widget outline;
	private final Widget inline;
	private final Widget icon;

	BankButton(Widget parent, Runnable onClick)
	{
		this.parent = parent;
		background = parent.createChild(-1, WidgetType.RECTANGLE).setFilled(true);
		background.setName("<col=ff9040>Skills</col>");
		background.setOnOpListener((JavaScriptCallback) e -> onClick.run());
		background.setNoClickThrough(true);
		background.setHasListener(true);
		outline = parent.createChild(-1, WidgetType.RECTANGLE).setTextColor(DARK);
		inline = parent.createChild(-1, WidgetType.RECTANGLE);
		icon = parent.createChild(-1, WidgetType.GRAPHIC).setSpriteId(SpriteID.SideIcons._1);
	}

	/** Whether the button is still part of the interface, which may have been made anew. */
	boolean isCurrent(Widget parent)
	{
		return this.parent == parent && parent.getChild(background.getIndex()) == background;
	}

	/**
	 * The bank is in a part of the screen that is hardly wider than itself, and nothing shows outside of it. So the button
	 * goes in what is around that, if there is room.
	 *
	 * @param infinite the part of the bank that holds all of it
	 */
	static Widget findParent(Widget infinite, Widget bank)
	{
		final Widget modal = infinite.getParent();
		final Widget around = modal == null ? null : modal.getParent();
		return around != null && fits(around, modal.getRelativeX() + infinite.getRelativeX(), bank) ? around : infinite;
	}

	private static boolean fits(Widget parent, int offsetX, Widget bank)
	{
		return parent.getWidth() - offsetX - bank.getRelativeX() - bank.getWidth() >= SIZE;
	}

	void draw(Widget infinite, Widget bank, boolean open)
	{
		final boolean outside = parent != infinite;
		final int offsetX = outside ? infinite.getParent().getRelativeX() + infinite.getRelativeX() : 0;
		final int offsetY = outside ? infinite.getParent().getRelativeY() + infinite.getRelativeY() : 0;
		final int right = offsetX + bank.getRelativeX() + bank.getWidth();
		final boolean fits = fits(parent, offsetX, bank);
		final int size = fits ? SIZE : SMALL_SIZE;
		final int x = fits ? right - 1 : offsetX + bank.getRelativeX() + SMALL_X;
		final int y = offsetY + bank.getRelativeY() + (fits ? TOP : SMALL_Y);

		final int color = open ? BROWN_OPEN : BROWN;
		WidgetPool.place(background, x, y, size, size);
		background.setTextColor(color);
		background.setAction(0, open ? "Close" : "Open");
		background.setOnMouseRepeatListener((JavaScriptCallback) e -> background.setTextColor(BROWN_HOVERED));
		background.setOnMouseLeaveListener((JavaScriptCallback) e -> background.setTextColor(color));
		WidgetPool.place(outline, x, y, size, size);
		WidgetPool.place(inline, x + 1, y + 1, size - 2, size - 2);
		inline.setTextColor(open ? ORANGE : LIGHT);
		// The icon is that of the skills tab
		final int iconSize = fits ? 33 : 19;
		WidgetPool.place(icon, x + (size - iconSize) / 2, y + (size - iconSize) / 2, iconSize, iconSize);
		setHidden(false);
	}

	void setHidden(boolean hidden)
	{
		for (Widget widget : new Widget[]{background, outline, inline, icon})
		{
			widget.setHidden(hidden);
		}
	}
}
