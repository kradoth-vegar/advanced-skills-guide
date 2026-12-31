package com.advancedskillsguide;

import net.runelite.api.FontID;
import net.runelite.api.widgets.ItemQuantityMode;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;

/**
 * Widgets of one kind that are used again each time the window is drawn. The game draws them in the order they were made,
 * so having a pool for each kind keeps text above icons, and icons above backgrounds.
 */
class WidgetPool
{
	private final Widget[] widgets;
	private final int type;
	private int used;

	WidgetPool(Widget parent, int type, int size)
	{
		this.type = type;
		widgets = new Widget[size];
		for (int i = 0; i < size; i++)
		{
			widgets[i] = parent.createChild(-1, type).setHidden(true);
		}
	}

	Widget first()
	{
		return widgets[0];
	}

	void begin()
	{
		used = 0;
	}

	/** Hides what was not needed this time. */
	void end()
	{
		for (int i = used; i < widgets.length; i++)
		{
			widgets[i].setHidden(true);
		}
	}

	boolean isFull()
	{
		return used >= widgets.length;
	}

	Widget next(int x, int y, int width, int height)
	{
		// Drawing over the last one is better than failing, but there are enough for the tallest bank
		final Widget widget = widgets[Math.min(used++, widgets.length - 1)];
		widget.setHidden(false);
		widget.setOpacity(0);
		if (type == WidgetType.RECTANGLE)
		{
			widget.setFilled(true);
			widget.setName("");
			widget.clearActions();
			widget.setOnOpListener((Object[]) null);
			widget.setOnMouseRepeatListener((Object[]) null);
			widget.setOnMouseLeaveListener((Object[]) null);
			widget.setHasListener(false);
		}
		else if (type == WidgetType.GRAPHIC)
		{
			widget.setSpriteId(-1);
			widget.setItemId(-1);
			widget.setName("");
			widget.clearActions();
			widget.setOnOpListener((Object[]) null);
			widget.setOnMouseRepeatListener((Object[]) null);
			widget.setOnMouseLeaveListener((Object[]) null);
			widget.setDragParent(null);
			widget.setHasListener(false);
		}
		else if (type == WidgetType.TEXT)
		{
			widget.setFontId(FontID.PLAIN_11);
			widget.setTextShadowed(true);
			widget.setXTextAlignment(WidgetTextAlignment.LEFT);
			widget.setYTextAlignment(WidgetTextAlignment.CENTER);
		}
		place(widget, x, y, width, height);
		return widget;
	}

	/** A rectangle that can be clicked, and lights up under the mouse. */
	Widget nextButton(int x, int y, int width, int height, int opacity, String option, String name, Runnable onClick)
	{
		final Widget widget = next(x, y, width, height);
		widget.setTextColor(0);
		widget.setOpacity(opacity);
		widget.setName(name.isEmpty() ? "" : "<col=ff9040>" + name + "</col>");
		widget.setAction(0, option);
		widget.setOnOpListener((JavaScriptCallback) e -> onClick.run());
		widget.setOnMouseRepeatListener((JavaScriptCallback) e -> widget.setOpacity(opacity - 60));
		widget.setOnMouseLeaveListener((JavaScriptCallback) e -> widget.setOpacity(opacity));
		widget.setHasListener(true);
		return widget;
	}

	Widget nextItem(int x, int y, int itemId, int opacity)
	{
		final Widget widget = next(x, y, BankLayout.ITEM_WIDTH, BankLayout.ITEM_HEIGHT);
		widget.setItemId(itemId);
		widget.setItemQuantity(1);
		widget.setItemQuantityMode(ItemQuantityMode.NEVER);
		widget.setBorderType(1);
		widget.setOpacity(opacity);
		return widget;
	}

	Widget nextText(int x, int y, int width, int height, String text, int color)
	{
		final Widget widget = next(x, y, width, height);
		widget.setText(text);
		widget.setTextColor(color);
		return widget;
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
