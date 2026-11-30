package com.worldmapplus.unlock;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;

/**
 * A pretend player for tests that says its quests by RuneLite's {@link Quest}: the game's quest table is RuneLite's list, and each
 * quest's state is turned into what the game's quest status script answers (1 not started, 2 finished, 0 under way).
 */
public interface EnumSource extends Unlocks.Source
{
	/** The state of a quest, or null when it cannot be told. */
	@Nullable
	QuestState questState(Quest quest);

	@Override
	default int questState(int id)
	{
		QuestState state = questState(Table.BY_ID.get(id));
		if (state == null)
		{
			// The snapshot takes a read that fails as one that cannot be told.
			throw new IllegalStateException("not told");
		}
		return state == QuestState.NOT_STARTED ? 1 : state == QuestState.FINISHED ? 2 : 0;
	}

	@Override
	default int[] quests()
	{
		return Table.IDS.clone();
	}

	/** RuneLite's name of a quest the data names (by id or by name), or the data's word when RuneLite does not have it. */
	static String name(String quest)
	{
		Quest known = Character.isDigit(quest.charAt(0)) ? Table.BY_ID.get(Integer.parseInt(quest)) : null;
		return known == null ? quest : known.name();
	}

	/** RuneLite's quests by id. */
	final class Table
	{
		static final Map<Integer, Quest> BY_ID = new HashMap<>();
		static final int[] IDS;

		static
		{
			for (Quest quest : Quest.values())
			{
				BY_ID.put(quest.getId(), quest);
			}
			IDS = Arrays.stream(Quest.values()).mapToInt(Quest::getId).sorted().toArray();
		}

		private Table()
		{
		}
	}
}
