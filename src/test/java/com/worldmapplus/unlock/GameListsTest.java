package com.worldmapplus.unlock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import org.junit.Assume;
import org.junit.Test;

/**
 * Since round 70 the build tools turn the requirement words into checks that name the game's quests and skills
 * ({@code tools/requirement_checks.py}), so they need RuneLite's lists: {@code tools/input/game-lists.json}. This keeps that file equal
 * to the {@link Quest} and {@link Skill} of the RuneLite this plugin is built against. Since round 80 a quest is named by its id, the
 * row of the game's quest table that {@link Quest#getId} gives, and the file has a third list, {@code later}: quests the game has
 * that this RuneLite does not name yet, with the id RuneLite's next release gives them. The plugin reads every quest of the game's
 * table, so those work too. After a RuneLite update that changes the lists, the list as it is now is in
 * {@code build/game-lists-actual.json}: copy it over the input (keeping the {@code later} quests the new RuneLite still lacks) and run
 * {@code tools/update.py refresh --only cards} (the cards and the search are written again).
 */
public class GameListsTest
{
	static String lists()
	{
		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		List<String> quests = new ArrayList<>();
		for (Quest quest : Quest.values())
		{
			quests.add(gson.toJson(new Object[] {quest.name(), quest.getName(), quest.getId()}));
		}
		List<String> skills = new ArrayList<>();
		for (Skill skill : Skill.values())
		{
			skills.add(gson.toJson(new String[] {skill.name(), skill.getName()}));
		}
		return "{\"quests\": [\n" + String.join(",\n", quests) + "\n],\n\"skills\": [\n" + String.join(",\n", skills) + "\n],\n"
			+ "\"later\": []}\n";
	}

	@Test
	public void theToolsKnowTheQuestsAndSkillsOfThisRuneLite() throws IOException
	{
		String text = lists();
		Path actual = Paths.get("build", "game-lists-actual.json");
		Files.createDirectories(actual.getParent());
		Files.write(actual, text.getBytes(StandardCharsets.UTF_8));
		Path input = Paths.get("tools", "input", "game-lists.json");
		// The published copy leaves the tools and their inputs out.
		Assume.assumeTrue("tools/input is not in this copy", Files.isDirectory(input.getParent()));
		JsonObject want = new JsonParser().parse(text).getAsJsonObject();
		JsonObject got = new JsonParser().parse(new String(Files.readAllBytes(input), StandardCharsets.UTF_8)).getAsJsonObject();
		assertEquals("the quests of tools/input/game-lists.json are RuneLite's", want.get("quests"), got.get("quests"));
		assertEquals("the skills of tools/input/game-lists.json are RuneLite's", want.get("skills"), got.get("skills"));
		Set<String> names = new HashSet<>();
		Set<Integer> ids = new HashSet<>();
		for (Quest quest : Quest.values())
		{
			names.add(quest.name());
			ids.add(quest.getId());
		}
		JsonArray later = got.getAsJsonArray("later");
		for (JsonElement quest : later)
		{
			JsonArray q = quest.getAsJsonArray();
			assertEquals(3, q.size());
			assertFalse(q.get(0).getAsString() + " is in RuneLite now: move it out of later", names.contains(q.get(0).getAsString()));
			assertFalse("id " + q.get(2).getAsInt() + " is RuneLite's", ids.contains(q.get(2).getAsInt()));
			assertTrue(q.get(2).getAsInt() > 0);
		}
	}
}
