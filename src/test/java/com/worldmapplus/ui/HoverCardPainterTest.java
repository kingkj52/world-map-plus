package com.worldmapplus.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.worldmapplus.layers.HoverCard;
import com.worldmapplus.map.MapInfo;
import com.worldmapplus.view.ViewTransform;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import org.junit.Test;

public class HoverCardPainterTest
{
	private static final Rectangle LIMIT = new Rectangle(100, 50, 800, 600);

	private static Graphics2D graphics()
	{
		return new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB).createGraphics();
	}

	@Test
	public void aCardGrowsWithItsContent()
	{
		Graphics2D g = graphics();
		Dimension small = HoverCardPainter.measure(g, HoverCard.builder("Title").build(), false);
		Dimension rows = HoverCardPainter.measure(g,
			HoverCard.builder("Title").row("Bronze axe", "16 coins").row("Iron axe", "56 coins").build(), false);
		Dimension preview = HoverCardPainter.measure(g, HoverCard.builder("Title").preview(3).build(), false);
		assertTrue(rows.height > small.height);
		assertTrue(preview.height >= small.height + HoverCardPainter.PREVIEW_HEIGHT);
		assertTrue(preview.width >= HoverCardPainter.PREVIEW_WIDTH);
	}

	@Test
	public void aFocusedPreviewIsZoomedInOnTheDestination()
	{
		MapInfo map = new MapInfo(6, "Dwarven Mines", 2880, 9600, 3328, 9920, 3040, 9824);
		Rectangle frame = new Rectangle(10, 10, 240, 150);
		ViewTransform whole = HoverCardPainter.previewTransform(map, HoverCard.builder("A").preview(6).build(), frame);
		ViewTransform near = HoverCardPainter.previewTransform(map,
			HoverCard.builder("A").preview(6, 3019.5, 9850.5).build(), frame);
		assertTrue(near.getPixelsPerTile() >= HoverCardPainter.FOCUS_SCALE);
		assertTrue(near.getPixelsPerTile() > whole.getPixelsPerTile());
		assertEquals(frame.x + frame.width / 2.0, near.screenX(3019.5), 1e-6);
		assertEquals(frame.y + frame.height / 2.0, near.screenY(9850.5), 1e-6);
	}

	@Test
	public void aColumnNeverStartsOnAnIndentedRow()
	{
		java.util.List<HoverCard.Row> rows = new java.util.ArrayList<>();
		for (int i = 0; i < 30; i++)
		{
			rows.add(new HoverCard.Row("Way " + i, "free"));
			rows.add(new HoverCard.Row("   needs", "A quest"));
		}
		java.util.List<java.util.List<HoverCard.Row>> columns = HoverCardPainter.columns(rows);
		assertTrue(columns.size() > 1);
		int total = 0;
		for (java.util.List<HoverCard.Row> column : columns)
		{
			assertTrue(!column.get(0).getLabel().startsWith(" "));
			assertTrue(column.size() <= HoverCardPainter.MAX_COLUMN_ROWS + 1);
			total += column.size();
		}
		assertEquals(rows.size(), total);
	}

	@Test
	public void aLongIndentedRunIsSplitWhereTheColumnIsFull()
	{
		// A quest start's shop section: one header row, then many indented stock rows.
		java.util.List<HoverCard.Row> rows = new java.util.ArrayList<>();
		rows.add(new HoverCard.Row("Shop", "General store"));
		for (int i = 0; i < 60; i++)
		{
			rows.add(new HoverCard.Row("  Item " + i, i + " coins"));
		}
		java.util.List<java.util.List<HoverCard.Row>> columns = HoverCardPainter.columns(rows);
		assertEquals(3, columns.size());
		for (java.util.List<HoverCard.Row> column : columns)
		{
			assertTrue(column.size() > 1);
		}
	}

	@Test
	public void aLongRowIsWiderThanTheTitle()
	{
		Graphics2D g = graphics();
		Dimension plain = HoverCardPainter.measure(g, HoverCard.builder("A").build(), false);
		Dimension wide = HoverCardPainter.measure(g,
			HoverCard.builder("A").row("A fairly long label", "12,345 coins").build(), false);
		assertTrue(wide.width > plain.width);
	}

	private static Point place(Dimension size, int x, int y)
	{
		return new Point(HoverCardPainter.placeAxis(size.width, x, LIMIT.x, LIMIT.width),
			HoverCardPainter.placeAxis(size.height, y, LIMIT.y, LIMIT.height));
	}

	@Test
	public void theCardSitsJustPastTheLowerRightOfThePointItIsAbout()
	{
		Dimension size = new Dimension(200, 100);
		Point at = place(size, 300, 200);
		assertEquals(300 + HoverCardPainter.OFFSET, at.x);
		assertEquals(200 + HoverCardPainter.OFFSET, at.y);
	}

	@Test
	public void theCardFlipsAtTheRightAndBottomEdges()
	{
		Dimension size = new Dimension(200, 100);
		Point at = place(size, 850, 620);
		assertTrue(at.x + size.width <= LIMIT.x + LIMIT.width);
		assertTrue(at.y + size.height <= LIMIT.y + LIMIT.height);
		assertEquals(850 - HoverCardPainter.OFFSET - size.width, at.x);
		assertEquals(620 - HoverCardPainter.OFFSET - size.height, at.y);
	}

	@Test
	public void aCardThatJustOverrunsTheEdgeMovesBackInsteadOfFlippingWhileItClearsThePoint()
	{
		// The right edge of LIMIT is 900: a card 300 wide beside a point at 590 would end at 906.
		assertEquals(600, place(new Dimension(300, 100), 590, 200).x);
		// With the point at 600 moving back would put the card over it: it goes to the other side.
		assertEquals(600 - HoverCardPainter.OFFSET - 300, place(new Dimension(300, 100), 600, 200).x);
	}

	@Test
	public void theCardNeverLeavesTheLimit()
	{
		Dimension size = new Dimension(700, 500);
		for (int mx = 90; mx < 910; mx += 80)
		{
			for (int my = 40; my < 660; my += 80)
			{
				Point at = place(size, mx, my);
				assertTrue(at.x >= LIMIT.x && at.y >= LIMIT.y);
				assertTrue(at.x + size.width <= LIMIT.x + LIMIT.width);
				assertTrue(at.y + size.height <= LIMIT.y + LIMIT.height);
			}
		}
	}

	@Test
	public void aLongValueGoesOnInIndentedRowsAtItsCommas()
	{
		String creatures = "Polar Kebbit, Cerulean Twitch, Sapphire Glacialis, Snowy Knight, Sabre Toothed Kebbit, Sabre Toothed Kyatt";
		HoverCard card = HoverCard.builder("Hunter area").row("Creatures", creatures).row("Floor", "1st floor").build();
		java.util.List<HoverCard.Row> rows = card.getRows();
		assertEquals(4, rows.size());
		assertEquals("Creatures", rows.get(0).getLabel());
		assertEquals("Polar Kebbit, Cerulean Twitch,", rows.get(0).getValue());
		assertEquals("Sabre Toothed Kebbit, Sabre Toothed Kyatt", rows.get(2).getValue());
		StringBuilder joined = new StringBuilder();
		for (int i = 0; i < 3; i++)
		{
			HoverCard.Row row = rows.get(i);
			assertTrue(row.getValue(), row.getValue().length() <= HoverCard.WRAP + 1);
			assertTrue("the rows after the first are indented", i == 0 || row.getLabel().startsWith(" "));
			joined.append(i == 0 ? "" : " ").append(row.getValue());
		}
		assertEquals("nothing is lost", creatures, joined.toString());
		assertEquals("Floor", rows.get(3).getLabel());
		// A short value, and a long one with no comma to break at, stay on one row.
		assertEquals(1, HoverCard.builder("A").row("Needs", "Elite Ardougne Diary").build().getRows().size());
		assertEquals(1, HoverCard.builder("A").overflowRow("Note", "x".repeat(80)).build().getOverflow().size());
		// Rows added to a card after it is built wrap too.
		assertEquals(3, card.withRow("Also here", creatures).getRows().size() - rows.size());
	}

	@Test
	public void theBuildToolWrapsTheCardsItWritesAtTheSameLength() throws Exception
	{
		java.nio.file.Path tool = java.nio.file.Paths.get("tools", "build_cards.py");
		org.junit.Assume.assumeTrue("tools/ is left out of the published copy", java.nio.file.Files.exists(tool));
		String text = new String(java.nio.file.Files.readAllBytes(tool), java.nio.charset.StandardCharsets.UTF_8);
		assertTrue(text.contains("\nWRAP = " + HoverCard.WRAP + "\n") || text.contains("\nWRAP = " + HoverCard.WRAP + "\r\n"));
	}

	@Test
	public void anExpandedCardMayBeWiderThanACollapsedOneSoNothingIsCutShort()
	{
		Graphics2D g = graphics();
		HoverCard card = HoverCard.builder("Teleports here").row("Max cape: Other Teleports: The Pandemonium", "Max Total, no charges used")
			.row("Achievement diary cape: 6. Pirate Jackie the Fruit", "no charges used").build();
		assertEquals(HoverCardPainter.MAX_TEXT_WIDTH + 2 * HoverCardPainter.PADDING, HoverCardPainter.measure(g, card, false).width);
		assertTrue(HoverCardPainter.measure(g, card, true).width > HoverCardPainter.MAX_TEXT_WIDTH + 2 * HoverCardPainter.PADDING);
	}

	@Test
	public void longListsSplitIntoColumnsWhenExpanded()
	{
		java.util.List<HoverCard.Row> rows = new java.util.ArrayList<>();
		for (int i = 0; i < 50; i++)
		{
			rows.add(new HoverCard.Row("Item " + i, "10 coins"));
		}
		java.util.List<java.util.List<HoverCard.Row>> columns = HoverCardPainter.columns(rows);
		assertEquals(3, columns.size());
		int total = 0;
		for (java.util.List<HoverCard.Row> column : columns)
		{
			assertTrue(column.size() <= HoverCardPainter.MAX_COLUMN_ROWS);
			total += column.size();
		}
		assertEquals(50, total);
		assertEquals(1, HoverCardPainter.columns(rows.subList(0, 10)).size());
		assertTrue(HoverCardPainter.columns(new java.util.ArrayList<>()).isEmpty());
	}

	@Test
	public void anExpandedCardIsWiderButNoTaller()
	{
		HoverCard.Builder builder = HoverCard.builder("Big shop");
		for (int i = 0; i < 14; i++)
		{
			builder.row("Item " + i, "10 coins");
		}
		for (int i = 14; i < 60; i++)
		{
			builder.overflowRow("Item " + i, "10 coins");
		}
		HoverCard card = builder.build();
		Graphics2D g = graphics();
		Dimension collapsed = HoverCardPainter.measure(g, card, false);
		Dimension expanded = HoverCardPainter.measure(g, card, true);
		assertTrue(expanded.width > collapsed.width);
		assertTrue(expanded.height > collapsed.height);
		assertTrue(expanded.height < collapsed.height + 25 * 20);
	}
}
