package com.advancedskillsguide;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.Point;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.LinkBrowser;
import okhttp3.HttpUrl;

/** What has a page on the wiki, and where it is on the screen. The page is only in the menu of the right mouse button. */
class WikiLinks
{
	private static final String OPTION = "Wiki";
	private static final HttpUrl WIKI = HttpUrl.get("https://oldschool.runescape.wiki/w/");

	@Value
	static class Page
	{
		/** The item, or -1 to look for the name. */
		int itemId;
		String name;

		/** What the wiki has for an entry of the skill guide. */
		static Page of(GuideSkill skill, String name, int itemId, boolean sprite)
		{
			// Spells have an item as their icon that is not what they make
			return new Page(sprite || skill == GuideSkill.MAGIC ? -1 : itemId, name);
		}

		String getUrl()
		{
			if (itemId < 0)
			{
				// Goes to the page right away if there is one with this name
				return WIKI.newBuilder().addPathSegment("Special:Search").addQueryParameter("search", name)
					.addQueryParameter("go", "Go").build().toString();
			}
			return WIKI.newBuilder().addPathSegment("Special:Lookup").addQueryParameter("type", "item")
				.addQueryParameter("id", Integer.toString(itemId)).addQueryParameter("name", name).build().toString();
		}
	}

	@Value
	private static class Link
	{
		Widget area;
		Page page;
	}

	private final List<Link> links = new ArrayList<>();

	void clear()
	{
		links.clear();
	}

	void add(Widget area, Page page)
	{
		links.add(new Link(area, page));
	}

	/** @return what is at the point, or null */
	Page find(Point point)
	{
		return links.stream().filter(link -> contains(link.getArea(), point)).map(Link::getPage).findFirst().orElse(null);
	}

	static boolean contains(Widget widget, Point point)
	{
		final Rectangle bounds = widget == null || widget.isHidden() ? null : widget.getBounds();
		return bounds != null && point != null && bounds.contains(point.getX(), point.getY());
	}

	/** @param index where in the menu, counted from the bottom, or from the top if it is negative */
	static void addToMenu(Client client, int index, Page page)
	{
		client.createMenuEntry(index)
			.setOption(OPTION)
			.setTarget("<col=ff9040>" + page.getName() + "</col>")
			.setType(MenuAction.RUNELITE)
			.onClick(e -> LinkBrowser.browse(page.getUrl()));
	}
}
