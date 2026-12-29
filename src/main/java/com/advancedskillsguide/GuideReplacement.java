package com.advancedskillsguide;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntConsumer;
import net.runelite.api.Client;
import net.runelite.api.WidgetNode;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetModalMode;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.api.widgets.WidgetSizeMode;

/**
 * Shows the new skill guide inside the old one, for players whose game uses the old one. As far as the game server knows
 * the old one is open. That is why the close button of the old one is kept, on top of the new one, and the parts of the
 * new one that need the server are taken out.
 */
class GuideReplacement
{
	/** A part of the old guide that is drawn below its close button. */
	private static final int CONTAINER = InterfaceID.SkillGuide.CATEGORIES;

	/** [clientscript,skill_guide_v2_skill_link_op](skill) */
	private static final int SCRIPT_SKILL_LINK = 9190;
	/** [clientscript,skill_guide_v2_quest_link_op](quest) */
	private static final int SCRIPT_QUEST_LINK = 9189;
	/** [clientscript,skill_guide_op_obj](component, type, item): "Check materials" */
	private static final int SCRIPT_CHECK_MATERIALS = 9345;

	private final Client client;
	private final IntConsumer onSkillLink;

	private WidgetNode node;
	/** How the parts of the old guide were placed, to be able to go back to it. */
	private final Map<Integer, int[]> placements = new HashMap<>();

	GuideReplacement(Client client, IntConsumer onSkillLink)
	{
		this.client = client;
		this.onSkillLink = onSkillLink;
	}

	boolean isOpen()
	{
		return node != null && client.getComponentTable().get(CONTAINER) == node;
	}

	/** @return whether the new guide is there now, and can be filled */
	boolean open()
	{
		final Widget window = client.getWidget(InterfaceID.SkillGuide.WINDOW);
		if (window == null)
		{
			return false;
		}
		if (!isOpen())
		{
			if (client.getWidget(InterfaceID.SkillGuideV2.UNIVERSE) != null)
			{
				// The game has opened it by itself
				return false;
			}
			hideOldGuide(window);
			node = client.openInterface(CONTAINER, InterfaceID.SKILL_GUIDE_V2, WidgetModalMode.NON_MODAL);
		}
		else
		{
			// The game has filled the old guide again
			hideOldGuide(window);
		}
		return true;
	}

	private void hideOldGuide(Widget window)
	{
		for (Widget part : window.getStaticChildren())
		{
			part.setHidden(part.getId() != CONTAINER && part.getId() != InterfaceID.SkillGuide.CLOSE);
		}
		final Widget container = client.getWidget(CONTAINER);
		if (container != null)
		{
			for (Widget part : container.getStaticChildren())
			{
				part.setHidden(true);
			}
		}
		layout();
	}

	/** Gives the new guide the whole screen, as it places itself. The game moves the old one when the screen is resized. */
	void layout()
	{
		final Widget window = client.getWidget(InterfaceID.SkillGuide.WINDOW);
		final Widget container = client.getWidget(CONTAINER);
		if (window == null || container == null)
		{
			return;
		}
		fill(window);
		fill(container);
		window.revalidateScroll();
	}

	private void fill(Widget widget)
	{
		keepPlacement(widget);
		widget.setXPositionMode(WidgetPositionMode.ABSOLUTE_LEFT);
		widget.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP);
		widget.setWidthMode(WidgetSizeMode.MINUS);
		widget.setHeightMode(WidgetSizeMode.MINUS);
		widget.setOriginalX(0);
		widget.setOriginalY(0);
		widget.setOriginalWidth(0);
		widget.setOriginalHeight(0);
	}

	private void keepPlacement(Widget widget)
	{
		placements.putIfAbsent(widget.getId(), new int[]{
			widget.getXPositionMode(), widget.getYPositionMode(), widget.getWidthMode(), widget.getHeightMode(),
			widget.getOriginalX(), widget.getOriginalY(), widget.getOriginalWidth(), widget.getOriginalHeight()
		});
	}

	private void restorePlacement(Widget widget)
	{
		final int[] placement = placements.get(widget.getId());
		if (placement != null)
		{
			widget.setXPositionMode(placement[0]);
			widget.setYPositionMode(placement[1]);
			widget.setWidthMode(placement[2]);
			widget.setHeightMode(placement[3]);
			SkillPicker.place(widget, placement[4], placement[5], placement[6], placement[7]);
		}
	}

	/** After the old guide has been closed. */
	void closeWithOldGuide()
	{
		if (client.getWidget(InterfaceID.SkillGuide.WINDOW) == null)
		{
			close();
		}
	}

	/** Goes back to the old guide. The game has to fill it again after this. */
	void restore()
	{
		final Widget window = client.getWidget(InterfaceID.SkillGuide.WINDOW);
		final Widget container = client.getWidget(CONTAINER);
		final Widget close = client.getWidget(InterfaceID.SkillGuide.CLOSE);
		if (window != null && container != null && close != null)
		{
			for (Widget part : window.getStaticChildren())
			{
				part.setHidden(false);
			}
			for (Widget part : container.getStaticChildren())
			{
				part.setHidden(false);
			}
			restorePlacement(window);
			restorePlacement(container);
			restorePlacement(close);
			window.revalidateScroll();
			setCloseSprites(close, SpriteID.CloseButtons._6, SpriteID.CloseButtons._7);
		}
		close();
	}

	private void close()
	{
		if (isOpen())
		{
			client.closeInterface(node, true);
		}
		node = null;
		placements.clear();
	}

	/** After the game has filled the new guide. */
	void adapt()
	{
		if (!isOpen())
		{
			return;
		}
		placeCloseButton();
		adaptChildren(client.getWidget(InterfaceID.SkillGuideV2.LIST));
		adaptChildren(client.getWidget(InterfaceID.SkillGuideV2.OVERVIEW_CONTENT_1));
		adaptChildren(client.getWidget(InterfaceID.SkillGuideV2.OVERVIEW_CONTENT_2));
	}

	/** Puts the close button that the server knows in the place of the one of the new guide. */
	private void placeCloseButton()
	{
		final Widget universe = client.getWidget(InterfaceID.SkillGuideV2.UNIVERSE);
		final Widget newClose = client.getWidget(InterfaceID.SkillGuideV2.CLOSE);
		final Widget close = client.getWidget(InterfaceID.SkillGuide.CLOSE);
		if (universe == null || newClose == null || close == null)
		{
			return;
		}
		keepPlacement(close);
		newClose.setHidden(true);
		SkillPicker.place(close, universe.getRelativeX() + newClose.getRelativeX(), universe.getRelativeY() + newClose.getRelativeY(),
			newClose.getWidth(), newClose.getHeight());
		setCloseSprites(close, SpriteID.CloseButtons._0, SpriteID.CloseButtons._1);
	}

	private static void setCloseSprites(Widget close, int sprite, int hoveredSprite)
	{
		close.setSpriteId(sprite);
		close.setOnMouseOverListener((JavaScriptCallback) e -> close.setSpriteId(hoveredSprite));
		close.setOnMouseLeaveListener((JavaScriptCallback) e -> close.setSpriteId(sprite));
	}

	private void adaptChildren(Widget parent)
	{
		final Widget[] children = parent == null ? null : parent.getChildren();
		if (children == null)
		{
			return;
		}
		for (Widget child : children)
		{
			// Some are inside layers that are children themselves
			if (child != null)
			{
				adapt(child);
				adaptChildren(child);
			}
		}
	}

	private void adapt(Widget widget)
	{
		final Object[] listener = widget.getOnOpListener();
		if (listener == null || listener.length < 2 || !(listener[0] instanceof Integer))
		{
			return;
		}
		switch ((Integer) listener[0])
		{
			case SCRIPT_SKILL_LINK:
				final int skill = (Integer) listener[1];
				widget.setOnOpListener((JavaScriptCallback) e -> onSkillLink.accept(skill));
				break;
			case SCRIPT_QUEST_LINK:
			case SCRIPT_CHECK_MATERIALS:
				widget.clearActions();
				widget.setOnOpListener((Object[]) null);
				break;
		}
	}
}
