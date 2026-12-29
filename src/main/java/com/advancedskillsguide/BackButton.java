package com.advancedskillsguide;

import net.runelite.api.FontID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;

/** Goes back to where the player clicked on a search result or a material. It is next to the search bar. */
class BackButton
{
	static final int WIDTH = 40;

	private static final int ORANGE = 0xff981f;
	private static final int WHITE = 0xffffff;
	private static final int OPACITY = 160;

	private final Widget parent;
	private final Widget background;
	private final Widget outline;
	private final Widget text;

	BackButton(Widget parent, Runnable onBack)
	{
		this.parent = parent;
		background = parent.createChild(-1, WidgetType.RECTANGLE).setFilled(true).setTextColor(0).setOpacity(OPACITY);
		outline = parent.createChild(-1, WidgetType.RECTANGLE).setTextColor(0);
		text = parent.createChild(-1, WidgetType.TEXT).setFontId(FontID.PLAIN_12).setTextShadowed(true).setText("Back")
			.setTextColor(ORANGE).setXTextAlignment(WidgetTextAlignment.CENTER).setYTextAlignment(WidgetTextAlignment.CENTER);
		background.setAction(0, "Back");
		background.setOnOpListener((JavaScriptCallback) e -> onBack.run());
		background.setOnMouseRepeatListener((JavaScriptCallback) e -> text.setTextColor(WHITE));
		background.setOnMouseLeaveListener((JavaScriptCallback) e -> text.setTextColor(ORANGE));
		background.setHasListener(true);
	}

	/** Whether the button is still part of the window, which the game may have closed or built again. */
	boolean isCurrent()
	{
		return parent.getChild(background.getIndex()) == background;
	}

	void place(int x, int y, boolean shown)
	{
		for (Widget widget : new Widget[]{background, outline, text})
		{
			SkillPicker.place(widget, x, y, WIDTH, SearchBar.HEIGHT);
			widget.setHidden(!shown);
		}
	}

	void hide()
	{
		place(0, 0, false);
	}
}
