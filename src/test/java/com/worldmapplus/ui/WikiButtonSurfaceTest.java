package com.worldmapplus.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.worldmapplus.MapAssets;
import com.worldmapplus.WorldMapPlusConfig;
import com.worldmapplus.bridge.ExternalOverlays;
import com.worldmapplus.bridge.MapActions;
import com.worldmapplus.game.PlayerPosition;
import com.worldmapplus.layers.GameIconSet;
import com.worldmapplus.map.MapInfo;
import com.worldmapplus.pins.PinStore;
import com.worldmapplus.prefs.Settings;
import com.worldmapplus.prefs.ViewMemory;
import com.worldmapplus.view.ViewTransform;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import javax.swing.JPanel;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.eventbus.EventBus;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The Wiki button on a card and the menu entry that does the same: reachable while Shift holds the card for the pointer to cross the gap, absent
 * where there is no page, and handing a title to the opener and nothing more.
 */
public class WikiButtonSurfaceTest
{
	private static final Rectangle BOUNDS = new Rectangle(100, 80, 900, 600);
	private static final JPanel SOURCE = new JPanel();

	private static ScheduledExecutorService executor;
	private static MapAssets assets;

	private int mouseX = -1;
	private int mouseY = -1;
	private MapSurface surface;
	private BufferedImage canvas;
	private long now = 2_000_000;
	private final List<String> opened = new ArrayList<>();
	private boolean wikiOn = true;

	@BeforeClass
	public static void assemble()
	{
		executor = Executors.newScheduledThreadPool(2);
		assets = new MapAssets(new Gson(), executor);
	}

	@AfterClass
	public static void shutDown()
	{
		executor.shutdownNow();
	}

	@Before
	public void setUp()
	{
		opened.clear();
		canvas = new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB);
		Client client = (Client) Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[] {Client.class},
			(proxy, method, args) ->
			{
				if (method.getName().equals("getMouseCanvasPosition"))
				{
					return new net.runelite.api.Point(mouseX, mouseY);
				}
				Class<?> type = method.getReturnType();
				return type == boolean.class ? (Object) false : type.isPrimitive() ? (Object) 0 : null;
			});
		ViewMemory memory = new ViewMemory(null)
		{
			@Override
			public void save(String slot, int mapId, double x, double y, double ppt)
			{
			}

			@Override
			public Saved load(String slot)
			{
				return null;
			}
		};
		PinStore pins = new PinStore(PinStore.Storage.inMemory(), new Gson());
		ExternalOverlays external = new ExternalOverlays();
		com.worldmapplus.pins.RouteStore routes = new com.worldmapplus.pins.RouteStore(PinStore.Storage.inMemory(), new Gson(), pins);
		SurfaceServices services = new SurfaceServices(memory, pins, external, new MapActions(new EventBus(), external),
			new Settings(null), null, routes, new com.worldmapplus.pins.PanelLauncher());
		surface = new MapSurface(client, assets, new WorldMapPlusConfig()
		{
			@Override
			public String poiLayers()
			{
				return "";
			}

			@Override
			public boolean showWikiButtons()
			{
				return wikiOn;
			}
		}, services);
		searched.clear();
		surface.wikiBrowser(address ->
		{
			(address.contains("Special:Search") ? searched : opened).add(address);
			return true;
		});
	}

	private final java.util.List<String> searched = new java.util.ArrayList<>();

	private static PlayerPosition lumbridge()
	{
		return new PlayerPosition(3222.5, 3218.5, new WorldPoint(3222, 3218, 0));
	}

	private void frames(int count)
	{
		for (int i = 0; i < count; i++)
		{
			Graphics2D g = canvas.createGraphics();
			now += 16;
			surface.render(g, BOUNDS, lumbridge(), new MapSurface.Options().followOnOpen(true).openZoom(4.0), now);
			g.dispose();
		}
	}

	private void lookAt(double x, double y, double zoom)
	{
		frames(10);
		surface.viewer().setFollowing(false);
		surface.viewer().showMap(assets.getCatalog().surface(), x, y);
		surface.viewer().jumpZoom(zoom);
		frames(5);
	}

	private void hover(double worldX, double worldY)
	{
		ViewTransform view = surface.currentView();
		mouseX = (int) Math.round(view.screenX(worldX));
		mouseY = (int) Math.round(view.screenY(worldY));
		frames(2);
	}

	private void moveTo(int x, int y)
	{
		mouseX = x;
		mouseY = y;
		frames(2);
	}

	/** Whether Shift is held, which the mouse events of a click say too, as real ones do. */
	private boolean shiftDown;

	private int modifiers()
	{
		return shiftDown ? InputEvent.SHIFT_DOWN_MASK : 0;
	}

	private void click(int x, int y, int button)
	{
		surface.getInput().mousePressed(new MouseEvent(SOURCE, MouseEvent.MOUSE_PRESSED, now, modifiers(), x, y, 1, false, button));
		now += 16;
		surface.getInput().mouseReleased(new MouseEvent(SOURCE, MouseEvent.MOUSE_RELEASED, now, modifiers(), x, y, 1, false, button));
		frames(2);
	}

	/** Presses or lets go of Shift, as a key. */
	private void shift(boolean down)
	{
		shiftDown = down;
		KeyEvent key = new KeyEvent(SOURCE, down ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED, now, modifiers(), KeyEvent.VK_SHIFT,
			KeyEvent.CHAR_UNDEFINED);
		if (down)
		{
			surface.getInput().keyPressed(key);
		}
		else
		{
			surface.getInput().keyReleased(key);
		}
		frames(2);
	}

	/** The Wiki button of the card on show, or null when there is no card or it has no button. */
	private Rectangle button()
	{
		Rectangle button = surface.lastCard() == null ? null : surface.painter().lastButton();
		return button == null ? null : new Rectangle(button);
	}

	private Rectangle card()
	{
		return new Rectangle(surface.painter().lastBounds());
	}

	/** An icon that is alone near Lumbridge, whose card names a wiki page (or, with false, one whose card names none). */
	private GameIconSet.Spec anIcon(boolean withPage)
	{
		for (GameIconSet.Spec spec : assets.getElements().getGameIcons())
		{
			if (spec.getMapId() != assets.getCatalog().surface().getId() || spec.getFloor() != 0 || spec.getCard() == null
				|| spec.getX() < 3000 || spec.getX() > 3400 || spec.getY() < 3000 || spec.getY() > 3300
				|| (spec.getCard().getCard().getWiki() != null) != withPage || spec.getCard().getTarget() != null)
			{
				continue;
			}
			boolean alone = true;
			for (GameIconSet.Spec other : assets.getElements().getGameIcons())
			{
				if (other != spec && other.getMapId() == spec.getMapId() && Math.abs(other.getX() - spec.getX()) < 12
					&& Math.abs(other.getY() - spec.getY()) < 12)
				{
					alone = false;
					break;
				}
			}
			if (alone)
			{
				return spec;
			}
		}
		throw new AssertionError("no such icon near Lumbridge: " + withPage);
	}

	@Test
	public void aCardAboutSomethingWithAPageHasAWikiButtonAndOneWithoutASearchButton()
	{
		GameIconSet.Spec quest = anIcon(true);
		lookAt(quest.getX(), quest.getY(), 8.0);
		hover(quest.getX(), quest.getY());
		assertEquals(quest.getCard().getCard().getWiki(), surface.lastCard().getWiki());
		assertNotNull("a button", button());
		assertTrue("inside the card", button().width > 0);
		assertTrue(opened.isEmpty());

		GameIconSet.Spec plain = anIcon(false);
		lookAt(plain.getX(), plain.getY(), 8.0);
		hover(plain.getX(), plain.getY());
		assertNotNull(surface.lastCard());
		assertNull(surface.lastCard().getWiki());
		// No page that is certain to exist: the button searches the wiki for the name, so there is never a missing page.
		assertEquals(surface.lastCard().getTitle(), surface.lastCard().getWikiSearch());
		shift(true);
		Rectangle button = button();
		assertNotNull("a search button where there is no page", button);
		assertEquals(HoverCardPainter.SEARCH_BUTTON_WIDTH, button.width);
		moveTo(button.x + button.width / 2, button.y + button.height / 2);
		click(button.x + button.width / 2, button.y + button.height / 2, MouseEvent.BUTTON1);
		assertTrue("no page was opened", opened.isEmpty());
		assertEquals(java.util.Collections.singletonList(com.worldmapplus.wiki.WikiLinks.searchUrl(surface.lastCard().getTitle())), searched);
	}

	@Test
	public void theCardSitsBesideItsIconWhereverThePointerIsOnIt()
	{
		GameIconSet.Spec quest = anIcon(true);
		// The icon up and to the left of the middle, so the card has room below it and to its right.
		lookAt(quest.getX() + 30, quest.getY() - 20, 8.0);
		ViewTransform view = surface.currentView();
		int iconX = (int) Math.round(view.screenX(quest.getX()));
		int iconY = (int) Math.round(view.screenY(quest.getY()));
		moveTo(iconX - 4, iconY - 4);
		assertNotNull(surface.lastCard());
		Rectangle card = card();
		assertTrue("just past the icon's middle, to the lower right: " + card, Math.abs(card.x - iconX - HoverCardPainter.OFFSET) <= 1
			&& Math.abs(card.y - iconY - HoverCardPainter.OFFSET) <= 1);
		moveTo(iconX + 4, iconY + 3);
		assertEquals("the pointer moving on the icon does not move the card", card, card());
	}

	@Test
	public void withShiftHeldThePointerCanCrossTheGapToTheCardAndPressTheButton()
	{
		GameIconSet.Spec quest = anIcon(true);
		String title = quest.getCard().getCard().getWiki();
		lookAt(quest.getX(), quest.getY(), 8.0);
		hover(quest.getX(), quest.getY());
		shift(true);
		Rectangle button = button();
		assertNotNull(button);
		// Off the icon, on the side away from the card: the card is still there, where it was.
		moveTo(mouseX - 40, mouseY - 40);
		assertNotNull("Shift keeps the card", surface.lastCard());
		assertEquals(button, button());
		// On the button.
		moveTo(button.x + button.width / 2, button.y + button.height / 2);
		assertEquals(button, button());
		click(button.x + button.width / 2, button.y + button.height / 2, MouseEvent.BUTTON1);
		assertEquals(java.util.Collections.singletonList(com.worldmapplus.wiki.WikiLinks.url(title)), opened);
		// The card stays and a second press opens it again.
		assertNotNull(button());
		// Letting go of Shift with the pointer on the card, away from the icon, closes it.
		shift(false);
		assertNull(surface.lastCard());
	}

	@Test
	public void withoutShiftTheCardGoesAtOnceAndCannotBePressedAfterwards()
	{
		GameIconSet.Spec quest = anIcon(true);
		lookAt(quest.getX(), quest.getY(), 8.0);
		hover(quest.getX(), quest.getY());
		Rectangle button = button();
		assertNotNull(button);
		// A step off the icon, in the very next frame.
		mouseX -= 40;
		mouseY -= 40;
		frames(1);
		assertNull("no moment of lingering", surface.lastCard());
		click(button.x + button.width / 2, button.y + button.height / 2, MouseEvent.BUTTON1);
		assertTrue("nothing opened", opened.isEmpty());
	}

	@Test
	public void shiftExpandsAndFreezesTheCardUntilItIsLetGoOf()
	{
		GameIconSet.Spec quest = anIcon(true);
		lookAt(quest.getX(), quest.getY(), 8.0);
		hover(quest.getX(), quest.getY());
		shift(true);
		Rectangle before = card();
		moveTo(BOUNDS.x + 30, BOUNDS.y + BOUNDS.height - 30);
		assertNotNull("kept with the pointer far away", surface.lastCard());
		assertEquals("where it was", before.getLocation(), card().getLocation());
		// Back on the icon, Shift let go: the card stays, as the icon's own.
		hover(quest.getX(), quest.getY());
		shift(false);
		assertNotNull(surface.lastCard());
		// Shift held again, and the map dragged: the card goes.
		shift(true);
		int x = BOUNDS.x + 150;
		int y = BOUNDS.y + BOUNDS.height - 150;
		surface.getInput().mousePressed(new MouseEvent(SOURCE, MouseEvent.MOUSE_PRESSED, now, modifiers(), x, y, 1, false,
			MouseEvent.BUTTON1));
		for (int step = 1; step <= 5; step++)
		{
			now += 16;
			mouseX = x + step * 20;
			surface.getInput().mouseDragged(new MouseEvent(SOURCE, MouseEvent.MOUSE_DRAGGED, now, modifiers(), mouseX, y, 0, false,
				MouseEvent.BUTTON1));
			frames(1);
		}
		assertNull("dragging the map clears it", surface.lastCard());
		surface.getInput().mouseReleased(new MouseEvent(SOURCE, MouseEvent.MOUSE_RELEASED, now, modifiers(), mouseX, y, 1, false,
			MouseEvent.BUTTON1));
	}

	@Test
	public void shiftSeenOnlyInTheMouseEventsFreezesTheCardToo()
	{
		GameIconSet.Spec quest = anIcon(true);
		lookAt(quest.getX(), quest.getY(), 8.0);
		hover(quest.getX(), quest.getY());
		// No key event at all, as when another plugin takes Shift first: the mouse says Shift is down.
		surface.getInput().mouseMoved(new MouseEvent(SOURCE, MouseEvent.MOUSE_MOVED, now, InputEvent.SHIFT_DOWN_MASK, mouseX, mouseY, 0,
			false));
		moveTo(mouseX - 40, mouseY - 40);
		assertNotNull(surface.lastCard());
		surface.getInput().mouseMoved(new MouseEvent(SOURCE, MouseEvent.MOUSE_MOVED, now, 0, mouseX, mouseY, 0, false));
		frames(1);
		assertNull("and that it is up again", surface.lastCard());
	}

	@Test
	public void aClickOnTheRestOfTheCardOpensNothing()
	{
		GameIconSet.Spec quest = anIcon(true);
		lookAt(quest.getX(), quest.getY(), 8.0);
		hover(quest.getX(), quest.getY());
		shift(true);
		Rectangle button = button();
		moveTo(button.x - 12, button.y + button.height + 6);
		int before = surface.viewer().getMap().getId();
		click(button.x - 12, button.y + button.height + 6, MouseEvent.BUTTON1);
		assertTrue(opened.isEmpty());
		assertEquals("and does not drag the map", before, surface.viewer().getMap().getId());
	}

	@Test
	public void theMenuOfAnIconOffersToOpenItsWikiPage()
	{
		GameIconSet.Spec quest = anIcon(true);
		String title = quest.getCard().getCard().getWiki();
		lookAt(quest.getX(), quest.getY(), 8.0);
		ViewTransform view = surface.currentView();
		int x = (int) Math.round(view.screenX(quest.getX()));
		int y = (int) Math.round(view.screenY(quest.getY()));
		mouseX = x;
		mouseY = y;
		click(x, y, MouseEvent.BUTTON3);
		assertTrue("the menu is open", surface.menu().isOpen());
		ContextMenu.Item item = null;
		for (ContextMenu.Item candidate : surface.menu().getItems())
		{
			if (candidate.getAction() == ContextMenu.Action.OPEN_WIKI)
			{
				item = candidate;
			}
		}
		assertNotNull("an entry to open the wiki page", item);
		assertEquals("Open wiki page: " + title, item.getLabel());
		Rectangle menu = surface.menu().getBounds();
		int[] at = null;
		for (int py = menu.y; py < menu.y + menu.height && at == null; py++)
		{
			if (surface.menu().hit(menu.x + 10, py) == item)
			{
				at = new int[] {menu.x + 10, py};
			}
		}
		assertNotNull(at);
		click(at[0], at[1], MouseEvent.BUTTON1);
		assertEquals(java.util.Collections.singletonList(com.worldmapplus.wiki.WikiLinks.url(title)), opened);
		assertFalse(surface.menu().isOpen());
	}

	@Test
	public void withTheSettingOffThereIsNoButtonAndNoMenuEntry()
	{
		wikiOn = false;
		GameIconSet.Spec quest = anIcon(true);
		lookAt(quest.getX(), quest.getY(), 8.0);
		hover(quest.getX(), quest.getY());
		assertNotNull(surface.lastCard());
		assertNull(surface.lastCard().getWiki());
		assertNull(button());
		ViewTransform view = surface.currentView();
		int x = (int) Math.round(view.screenX(quest.getX()));
		int y = (int) Math.round(view.screenY(quest.getY()));
		click(x, y, MouseEvent.BUTTON3);
		for (ContextMenu.Item candidate : surface.menu().getItems())
		{
			assertTrue(candidate.getAction() != ContextMenu.Action.OPEN_WIKI);
			assertTrue(candidate.getAction() != ContextMenu.Action.SEARCH_WIKI);
		}
		// Nor a search button on a card with no page.
		surface.menu().close();
		GameIconSet.Spec plain = anIcon(false);
		lookAt(plain.getX(), plain.getY(), 8.0);
		hover(plain.getX(), plain.getY());
		assertNull(surface.lastCard().getWikiSearch());
		assertNull(button());
	}

	@Test
	public void theMenuOfAnIconWithNoPageOffersTheWikisSearchInstead()
	{
		GameIconSet.Spec plain = anIcon(false);
		lookAt(plain.getX(), plain.getY(), 8.0);
		ViewTransform view = surface.currentView();
		int x = (int) Math.round(view.screenX(plain.getX()));
		int y = (int) Math.round(view.screenY(plain.getY()));
		mouseX = x;
		mouseY = y;
		click(x, y, MouseEvent.BUTTON3);
		assertTrue(surface.menu().isOpen());
		ContextMenu.Item search = null;
		for (ContextMenu.Item candidate : surface.menu().getItems())
		{
			assertTrue(candidate.getLabel(), candidate.getAction() != ContextMenu.Action.OPEN_WIKI);
			if (candidate.getAction() == ContextMenu.Action.SEARCH_WIKI)
			{
				search = candidate;
			}
		}
		assertNotNull("an entry that searches the wiki instead", search);
		assertTrue(search.getLabel(), search.getLabel().startsWith("Search the wiki for "));
	}

	@Test
	public void aSearchResultsMenuOffersTheWikiPageOfAQuest()
	{
		frames(10);
		surface.searchBox().focus();
		for (char c : "cook's assistant".toCharArray())
		{
			surface.searchBox().type(c);
		}
		frames(30);
		assertFalse(surface.searchBox().getResults().isEmpty());
		Rectangle results = surface.searchBarResults();
		int x = results.x + 30;
		int y = -1;
		for (int py = results.y; py < results.y + results.height; py++)
		{
			if (surface.searchBar().hit(x, py).getRow() == 0)
			{
				y = py;
				break;
			}
		}
		assertTrue("the first result is on screen", y >= 0);
		mouseX = x;
		mouseY = y;
		click(x, y, MouseEvent.BUTTON3);
		assertTrue(surface.menu().isOpen());
		boolean offered = false;
		for (ContextMenu.Item item : surface.menu().getItems())
		{
			offered |= item.getAction() == ContextMenu.Action.OPEN_WIKI;
		}
		assertEquals("the first result is the quest itself", "Cook's Assistant", surface.searchBox().getResults().get(0).getName());
		assertTrue(offered);
	}
}
