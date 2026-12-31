package com.advancedskillsguide;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Skill;
import net.runelite.api.gameval.SpriteID;

/** The skills in the order of the skills tab, one column after the other, with the numbers the skill guide uses. */
@Getter
@RequiredArgsConstructor
enum GuideSkill
{
	ATTACK(1, Skill.ATTACK, SpriteID.Staticons.ATTACK),
	STRENGTH(2, Skill.STRENGTH, SpriteID.Staticons.STRENGTH),
	DEFENCE(5, Skill.DEFENCE, SpriteID.Staticons.DEFENCE),
	RANGED(3, Skill.RANGED, SpriteID.Staticons.RANGED),
	PRAYER(7, Skill.PRAYER, SpriteID.Staticons.PRAYER),
	MAGIC(4, Skill.MAGIC, SpriteID.Staticons.MAGIC),
	RUNECRAFT(12, Skill.RUNECRAFT, SpriteID.Staticons2.RUNECRAFT),
	CONSTRUCTION(22, Skill.CONSTRUCTION, SpriteID.Staticons2.CONSTRUCTION),
	HITPOINTS(6, Skill.HITPOINTS, SpriteID.Staticons.HITPOINTS),
	AGILITY(8, Skill.AGILITY, SpriteID.Staticons.AGILITY),
	HERBLORE(9, Skill.HERBLORE, SpriteID.Staticons.HERBLORE),
	THIEVING(10, Skill.THIEVING, SpriteID.Staticons.THIEVING),
	CRAFTING(11, Skill.CRAFTING, SpriteID.Staticons.CRAFTING),
	FLETCHING(19, Skill.FLETCHING, SpriteID.Staticons.FLETCHING),
	SLAYER(20, Skill.SLAYER, SpriteID.Staticons2.SLAYER),
	HUNTER(23, Skill.HUNTER, SpriteID.Staticons2.HUNTER),
	MINING(13, Skill.MINING, SpriteID.Staticons.MINING),
	SMITHING(14, Skill.SMITHING, SpriteID.Staticons.SMITHING),
	FISHING(15, Skill.FISHING, SpriteID.Staticons.FISHING),
	COOKING(16, Skill.COOKING, SpriteID.Staticons.COOKING),
	FIREMAKING(17, Skill.FIREMAKING, SpriteID.Staticons.FIREMAKING),
	WOODCUTTING(18, Skill.WOODCUTTING, SpriteID.Staticons.WOODCUTTING),
	FARMING(21, Skill.FARMING, SpriteID.Staticons2.FARMING),
	SAILING(24, Skill.SAILING, SpriteID.Staticons2.SAILING);

	private final int id;
	private final Skill skill;
	private final int spriteId;

	static GuideSkill of(int id)
	{
		for (GuideSkill skill : values())
		{
			if (skill.id == id)
			{
				return skill;
			}
		}
		throw new IllegalArgumentException("No skill " + id);
	}
}
