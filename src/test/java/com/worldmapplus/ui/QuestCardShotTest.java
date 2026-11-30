package com.worldmapplus.ui;

import com.google.gson.Gson;
import com.worldmapplus.MapAssets;
import com.worldmapplus.layers.GameIconLayer;
import com.worldmapplus.layers.GameIconSet;
import com.worldmapplus.layers.HoverCard;
import com.worldmapplus.layers.Hotspot;
import com.worldmapplus.layers.IconCards;
import com.worldmapplus.map.MapInfo;
import com.worldmapplus.unlock.EnumSource;
import com.worldmapplus.unlock.Unlocks;
import com.worldmapplus.view.ViewTransform;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.runelite.api.GameState;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import org.junit.Assume;
import org.junit.Test;

/**
 * Pictures of the cards of round 80C, for a person to look at: Ali Morrisane's quest and shop card, the Lighthouse quest icon and
 * the dungeon icon beside it, a minigame card, and Ali's icon once The Feud is done and finished quests are hidden (the shop icon with
 * the shop's card). Only runs when the WORLDMAPPLUS_SHOTS environment variable names a folder, and writes nothing otherwise.
 */
public class QuestCardShotTest
{
	private static final double[][] CARDS = {{3301.5, 3211.5}, {2507.5, 3635.5}, {2508.5, 3644.5}, {3811.5, 3021.5}, {2660.5, 2637.5}};

	@Test
	public void draw() throws Exception
	{
		String folder = System.getenv("WORLDMAPPLUS_SHOTS");
		Assume.assumeTrue(folder != null && !folder.isEmpty());
		MapAssets assets = new MapAssets(new Gson(), Executors.newSingleThreadScheduledExecutor(), new com.worldmapplus.tiles.SourceTiles(new Gson()));
		HoverCardPainter painter = new HoverCardPainter(assets.getCatalog(), assets.getRenderer());
		GameIconSet.MapIcons icons = assets.getGameIcons().on(0);
		for (double[] at : CARDS)
		{
			for (int i = 0; i < icons.size(); i++)
			{
				if (Math.abs(icons.x(i) - at[0]) < 0.01 && Math.abs(icons.y(i) - at[1]) < 0.01 && icons.card(i) != null)
				{
					HoverCard card = IconCards.compose(icons.card(i).getCard(), icons.floor(i), icons.extras(i), Collections.emptySet());
					BufferedImage image = new BufferedImage(700, 520, BufferedImage.TYPE_INT_RGB);
					Graphics2D g = image.createGraphics();
					g.setColor(new Color(40, 60, 40));
					g.fillRect(0, 0, 700, 520);
					painter.paint(g, card, 10, 10, new Rectangle(0, 0, 700, 520), false, null);
					g.dispose();
					ImageIO.write(image, "png", new File(folder, "card-" + (int) at[0] + "-" + (int) at[1] + ".png"));
					break;
				}
			}
		}
		switched(assets, painter, folder);
	}

	/** Ali Morrisane's icon before and after The Feud with Hide finished quests on, drawn over the map. */
	private static void switched(MapAssets assets, HoverCardPainter painter, String folder) throws Exception
	{
		Unlocks unlocks = new Unlocks(new EnumSource()
		{
			@Override
			public boolean loggedIn()
			{
				return true;
			}

			@Override
			public int realLevel(Skill skill)
			{
				return 99;
			}

			@Override
			public QuestState questState(Quest quest)
			{
				return quest == Quest.THE_FEUD ? QuestState.FINISHED : QuestState.NOT_STARTED;
			}
		});
		unlocks.want(true, true);
		unlocks.onGameStateChanged(GameState.LOGGED_IN);
		for (int i = 0; i < 20; i++)
		{
			unlocks.onGameTick();
		}
		MapInfo surface = assets.getCatalog().surface();
		GameIconLayer layer = assets.getGameIconLayer();
		ViewTransform view = new ViewTransform(3301.5, 3211.5, 12, 0, 0, 700, 520);
		for (boolean hide : new boolean[] {false, true})
		{
			layer.setUnlocks(unlocks, hide, false, false, true);
			BufferedImage image = new BufferedImage(700, 520, BufferedImage.TYPE_INT_RGB);
			for (int pass = 0; pass < 40; pass++)
			{
				Graphics2D g = image.createGraphics();
				assets.getRenderer().paint(g, view, surface, 0);
				g.dispose();
				Thread.sleep(20);
			}
			Graphics2D g = image.createGraphics();
			layer.paint(g, view, surface, 0);
			int slot = layer.hit(view, 0, 0, view.screenX(3301.5), view.screenY(3211.5));
			Hotspot card = layer.cardAt(slot);
			if (card != null)
			{
				painter.paint(g, IconCards.compose(card.getCard(), 0, Collections.emptyList(), Collections.emptySet()),
					(int) view.screenX(3301.5), (int) view.screenY(3211.5), new Rectangle(0, 0, 700, 520), false, null);
			}
			g.dispose();
			ImageIO.write(image, "png", new File(folder, "ali-" + (hide ? "after-the-feud" : "before") + ".png"));
		}
	}
}
