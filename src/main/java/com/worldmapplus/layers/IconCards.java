package com.worldmapplus.layers;

import java.util.*;

/**
 * The card shown for one of the game's icons: the icon's own card, the floor it is on, and what the plugin's points of interest
 * that were merged into the icon add while their layers are on.
 * <p>
 * A bare icon card with one point of interest is made about that point at build time ({@code tools/build_cards.py}: a rare tree's
 * species, a minigame's name), so what is left here are rows. Where the point's name is only the place it is at (a fishing spot, a
 * hunting area, a mining site), the card gets a row for what is there: the fish, the creatures, the ore. Several points make several
 * rows. The points' details come without the words that only repeat their kind, which the build leaves out.
 * <p>
 * The floor is named in the game's UK words ({@link FloorNames}): nothing for the ground floor, and 1st floor, 2nd floor or 3rd
 * floor for an icon of a floor above.
 */
public final class IconCards
{
	/** The label of the row that names the floor. */
	public static final String FLOOR_LABEL = "Floor";


	/** What the row of a layer whose points are named for their place is called when it is the only one. */
	private static String rowLabel(String layer)
	{
		if ("fishing".equals(layer))
		{
			return "Fish";
		}
		if ("hunter".equals(layer))
		{
			return "Creatures";
		}
		if ("mining".equals(layer))
		{
			return "Ore";
		}
		return null;
	}


	/** Rows an icon's card shows before the rest wait for Shift. */
	static final int MAX_ROWS = 12;

	private IconCards()
	{
	}

	/**
	 * The card to show for an icon.
	 *
	 * @param base the icon's own card (or, for a farming patch, its live card)
	 * @param floor the floor the icon is on
	 * @param extras what was merged into the icon, or null
	 * @param enabled the layers that are on
	 * @return {@code base} itself when there is nothing to add
	 */
	public static HoverCard compose(HoverCard base, int floor, List<IconExtra> extras, Set<String> enabled)
	{
		List<IconExtra> active = active(extras, enabled);
		String floorText = FloorNames.label(floor);
		if (active.isEmpty() && floorText.isEmpty())
		{
			return base;
		}
		HoverCard.Builder card = base.toBuilder();
		if (!active.isEmpty())
		{
			add(card, base, active);
		}
		if (!floorText.isEmpty())
		{
			card.row(FLOOR_LABEL, floorText);
		}
		return card.build();
	}

	/** The extras that are shown now, with the repeats left out. */
	static List<IconExtra> active(List<IconExtra> extras, Set<String> enabled)
	{
		List<IconExtra> active = new ArrayList<>();
		if (extras == null)
		{
			return active;
		}
		for (IconExtra extra : extras)
		{
			if (extra.getLayer() != null && !enabled.contains(extra.getLayer()))
			{
				continue;
			}
			boolean repeat = false;
			for (IconExtra seen : active)
			{
				repeat |= seen.sameAs(extra);
			}
			if (!repeat)
			{
				active.add(extra);
			}
		}
		return active;
	}

	private static void add(HoverCard.Builder card, HoverCard base, List<IconExtra> active)
	{
		int shown = base.getRows().size();
		if (active.size() == 1 && rowLabel(active.get(0).getLayer()) != null)
		{
			// The name is the place, which the card already gives when it says it is near it.
			String place = active.get(0).getName();
			String subtitle = base.getSubtitle();
			if (!place.isEmpty() && (subtitle == null || !subtitle.toLowerCase(Locale.ROOT).contains(place.toLowerCase(Locale.ROOT))))
			{
				card.row("Where", place);
				shown++;
			}
		}
		for (IconExtra extra : active)
		{
			String label = active.size() == 1 && rowLabel(extra.getLayer()) != null ? rowLabel(extra.getLayer()) : extra.getName();
			if (shown++ < MAX_ROWS)
			{
				card.row(label, detailOf(extra));
			}
			else
			{
				card.overflowRow(label, detailOf(extra));
			}
		}
	}

	/** What a point says about itself, or empty: the build leaves out the words that repeat its layer or only name the kind of icon. */
	public static String detailOf(IconExtra extra)
	{
		return extra.getDetail() == null ? "" : extra.getDetail();
	}
}
