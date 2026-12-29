package com.advancedskillsguide;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Keybind;

@ConfigGroup(AdvancedSkillsGuideConfig.GROUP)
public interface AdvancedSkillsGuideConfig extends Config
{
	String GROUP = "advancedskillsguide";

	@ConfigItem(
		keyName = "showSkills",
		name = "Show all skills",
		description = "Show the icons of all skills in the skill guide, to switch between them without closing it",
		position = 1
	)
	default boolean showSkills()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showMaterials",
		name = "Show materials",
		description = "Show the materials needed for the things you can make, and the runes needed for spells",
		position = 2
	)
	default boolean showMaterials()
	{
		return true;
	}

	@ConfigItem(
		keyName = "openMaterials",
		name = "Open all materials",
		description = "Show the materials of everything right away, instead of when you click on Materials",
		position = 3
	)
	default boolean openMaterials()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showTools",
		name = "Show tools",
		description = "Also show the tools you need but do not use up, such as a hammer or a mould",
		position = 4
	)
	default boolean showTools()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showOwned",
		name = "Show what you have",
		description = "Make materials green when you have enough and red when you do not, counting your inventory, bank and rune pouch.<br>"
			+ "Until you have opened your bank, it only shows what is in your inventory",
		position = 5
	)
	default boolean showOwned()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showSearch",
		name = "Search bar",
		description = "Add a search bar that searches the guides of all skills, by name, section or material",
		position = 6
	)
	default boolean showSearch()
	{
		return true;
	}

	@ConfigItem(
		keyName = "searchHotkey",
		name = "Search hotkey",
		description = "Jumps to the search bar while the skill guide is open. Press it again to clear the search",
		position = 7
	)
	default Keybind searchHotkey()
	{
		return new Keybind(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK);
	}

	@ConfigItem(
		keyName = "replaceOldGuide",
		name = "Always use the new skill guide",
		description = "Open the new-style skill guide, also if the game is set to use the old one. This does not change the setting of the game",
		position = 8
	)
	default boolean replaceOldGuide()
	{
		return true;
	}
}
