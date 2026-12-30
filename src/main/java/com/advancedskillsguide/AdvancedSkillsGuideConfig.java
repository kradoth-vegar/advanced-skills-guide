package com.advancedskillsguide;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;

@ConfigGroup(AdvancedSkillsGuideConfig.GROUP)
public interface AdvancedSkillsGuideConfig extends Config
{
	String GROUP = "advancedskillsguide";
	/** What was open in the bank, for each account. */
	String BANK_PLACE_KEY = "bankPlace";

	@ConfigSection(
		name = "Skill guide",
		description = "The skill guide that opens from the skills tab",
		position = 1
	)
	String GUIDE_SECTION = "guide";

	@ConfigSection(
		name = "Skills in your bank",
		description = "The skills that open from the button on the edge of your bank",
		position = 2
	)
	String BANK_SECTION = "bank";

	@ConfigItem(
		keyName = "showSkills",
		name = "Show all skills",
		description = "Show the icons of all skills in the skill guide, to switch between them without closing it",
		position = 1,
		section = GUIDE_SECTION
	)
	default boolean showSkills()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showMaterials",
		name = "Show materials",
		description = "Show the materials needed for the things you can make, and the runes needed for spells",
		position = 2,
		section = GUIDE_SECTION
	)
	default boolean showMaterials()
	{
		return true;
	}

	@ConfigItem(
		keyName = "openMaterials",
		name = "Open all materials",
		description = "Show the materials of everything right away, instead of when you click on Materials",
		position = 3,
		section = GUIDE_SECTION
	)
	default boolean openMaterials()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showTools",
		name = "Show tools",
		description = "Also show the tools you need but do not use up, such as a hammer or a mould",
		position = 4,
		section = GUIDE_SECTION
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
		position = 5,
		section = GUIDE_SECTION
	)
	default boolean showOwned()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showSearch",
		name = "Search bar",
		description = "Add a search bar that searches the guides of all skills, by name, section or material",
		position = 6,
		section = GUIDE_SECTION
	)
	default boolean showSearch()
	{
		return true;
	}

	@ConfigItem(
		keyName = "searchHotkey",
		name = "Search hotkey",
		description = "Jumps to the search bar while the skill guide or the skills in your bank are open. Press it again in the skill guide to clear the search",
		position = 0
	)
	default Keybind searchHotkey()
	{
		return new Keybind(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK);
	}

	@ConfigItem(
		keyName = "replaceOldGuide",
		name = "Always use the new skill guide",
		description = "Open the new-style skill guide, also if the game is set to use the old one. This does not change the setting of the game",
		position = 8,
		section = GUIDE_SECTION
	)
	default boolean replaceOldGuide()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showInBank",
		name = "Show skills in the bank",
		description = "Add a button to the edge of your bank that opens everything you can make with each skill, to take out the materials",
		position = 1,
		section = BANK_SECTION
	)
	default boolean showInBank()
	{
		return true;
	}

	@ConfigItem(
		keyName = "bankRemember",
		name = "Remember what was open",
		description = "Open the bank with the same materials or list as when you closed it",
		position = 2,
		section = BANK_SECTION
	)
	default boolean bankRemember()
	{
		return true;
	}

	@ConfigItem(
		keyName = "bankShowTools",
		name = "Show tools",
		description = "Also show the tools you need but do not use up, such as a hammer or a mould,<br>and bags that help if you have them, such as a coal bag or a reagent pouch",
		position = 3,
		section = BANK_SECTION
	)
	default boolean bankShowTools()
	{
		return true;
	}

	@ConfigItem(
		keyName = "bankCloseHotkey",
		name = "Close hotkey",
		description = "Closes the skills and shows the items in your bank. Esc on its own closes the bank as usual",
		position = 4,
		section = BANK_SECTION
	)
	default Keybind bankCloseHotkey()
	{
		return new Keybind(KeyEvent.VK_ESCAPE, InputEvent.SHIFT_DOWN_MASK);
	}
}
