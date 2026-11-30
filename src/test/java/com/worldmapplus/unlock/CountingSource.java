package com.worldmapplus.unlock;

import net.runelite.api.Skill;

/** A source that counts the reads of the game asked of it, for tests that hold a tick to a bound of reads. */
final class CountingSource implements Unlocks.Source
{
	private final Unlocks.Source inner;
	/** Reads since the test last set it to 0. */
	int reads;

	CountingSource(Unlocks.Source inner)
	{
		this.inner = inner;
	}

	@Override
	public boolean loggedIn()
	{
		return inner.loggedIn();
	}

	@Override
	public int realLevel(Skill skill)
	{
		reads++;
		return inner.realLevel(skill);
	}

	@Override
	public int questState(int id)
	{
		reads++;
		return inner.questState(id);
	}

	@Override
	public int[] quests()
	{
		return inner.quests();
	}

	@Override
	public int combatLevel()
	{
		reads++;
		return inner.combatLevel();
	}

	@Override
	public int totalLevel()
	{
		reads++;
		return inner.totalLevel();
	}

	@Override
	public int diaryValue(int varbit)
	{
		reads++;
		return inner.diaryValue(varbit);
	}

	@Override
	public int questPoints()
	{
		reads++;
		return inner.questPoints();
	}
}
