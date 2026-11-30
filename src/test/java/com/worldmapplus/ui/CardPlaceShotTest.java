package com.worldmapplus.ui;

import com.google.gson.Gson;
import com.worldmapplus.MapAssets;
import com.worldmapplus.WorldMapPlusConfig;
import com.worldmapplus.bridge.ExternalOverlays;
import com.worldmapplus.bridge.MapActions;
import com.worldmapplus.game.PlayerPosition;
import com.worldmapplus.pins.PinStore;
import com.worldmapplus.prefs.Settings;
import com.worldmapplus.prefs.ViewMemory;
import com.worldmapplus.view.ViewTransform;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.eventbus.EventBus;
import org.junit.Assume;
import org.junit.Test;

/**
 * Pictures of hover cards as the map draws them: beside the icon they are about, kept and expanded with Shift while the pointer is
 * away, and a hunter area whose long list of creatures wraps. The pointer is drawn as a small cross. Only runs when the
 * WORLDMAPPLUS_SHOTS environment variable names a folder.
 */
public class CardPlaceShotTest
{
	private static final Rectangle BOUNDS = new Rectangle(0, 0, 900, 600);
	private static final JPanel SOURCE = new JPanel();

	private int mouseX = -1;
	private int mouseY = -1;
	private long now = 2_000_000;
	private MapSurface surface;
	private final BufferedImage canvas = new BufferedImage(BOUNDS.width, BOUNDS.height, BufferedImage.TYPE_INT_RGB);

	private void frames(int count)
	{
		for (int i = 0; i < count; i++)
		{
			Graphics2D g = canvas.createGraphics();
			now += 16;
			surface.render(g, BOUNDS, new PlayerPosition(3222.5, 3218.5, new WorldPoint(3222, 3218, 0)),
				new MapSurface.Options().followOnOpen(true).openZoom(4.0), now);
			g.dispose();
		}
	}

	private void save(File folder, String name) throws Exception
	{
		Graphics2D g = canvas.createGraphics();
		g.setColor(Color.MAGENTA);
		g.drawLine(mouseX - 5, mouseY, mouseX + 5, mouseY);
		g.drawLine(mouseX, mouseY - 5, mouseX, mouseY + 5);
		g.dispose();
		ImageIO.write(canvas, "png", new File(folder, name));
	}

	private void lookAt(double x, double y) throws Exception
	{
		frames(5);
		surface.viewer().setFollowing(false);
		surface.viewer().showMap(surface.viewer().getMap(), x, y);
		surface.viewer().jumpZoom(8.0);
		for (int i = 0; i < 60; i++)
		{
			frames(1);
			Thread.sleep(15);
		}
	}

	private void pointAt(double worldX, double worldY, int dx, int dy)
	{
		ViewTransform view = surface.currentView();
		mouseX = (int) Math.round(view.screenX(worldX)) + dx;
		mouseY = (int) Math.round(view.screenY(worldY)) + dy;
		frames(30);
	}

	private void shift(boolean down)
	{
		KeyEvent key = new KeyEvent(SOURCE, down ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED, now,
			down ? InputEvent.SHIFT_DOWN_MASK : 0, KeyEvent.VK_SHIFT, KeyEvent.CHAR_UNDEFINED);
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

	@Test
	public void draw() throws Exception
	{
		String folder = System.getenv("WORLDMAPPLUS_SHOTS");
		Assume.assumeTrue(folder != null && !folder.isEmpty());
		ScheduledExecutorService executor = Executors.newScheduledThreadPool(2);
		try
		{
			MapAssets assets = new MapAssets(new Gson(), executor, new com.worldmapplus.tiles.SourceTiles(new Gson()));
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
			SurfaceServices services = new SurfaceServices(memory, pins, external, new MapActions(new EventBus(), external),
				new Settings(null), null, new com.worldmapplus.pins.RouteStore(PinStore.Storage.inMemory(), new Gson(), pins),
				new com.worldmapplus.pins.PanelLauncher());
			surface = new MapSurface(client, assets, new WorldMapPlusConfig()
			{
				@Override
				public String poiLayers()
				{
					return "hunter,mining,teleport";
				}
			}, services);
			File out = new File(folder);

			// Lumbridge Castle's bank icon, pointed at off its middle: the card still sits by the icon's middle.
			lookAt(3208.5, 3220.5);
			pointAt(3208.5, 3220.5, 4, -4);
			save(out, "card-beside-icon.png");

			// The Rellekka hunter area (polar creatures): the list wraps onto indented rows.
			lookAt(2719.5, 3780.5);
			pointAt(2719.5, 3780.5, 0, 0);
			save(out, "card-polar-hunter.png");

			// A teleport card with the long list of diaries and labels cut short.
			lookAt(2689.5, 3547.5);
			pointAt(2689.5, 3547.5, 0, 0);
			save(out, "card-diaries.png");

			// Shift held, the pointer gone far from the icon: the card stays where it was, expanded and wider, nothing cut short.
			shift(true);
			mouseX = 120;
			mouseY = 520;
			frames(10);
			save(out, "card-frozen-expanded.png");
			shift(false);
			frames(2);
			save(out, "card-released.png");

			// A label cut short with dots, then shown whole by a wider card while Shift is held.
			lookAt(3048.5, 2972.5);
			pointAt(3048.5, 2972.5, 0, 0);
			save(out, "card-cut.png");
			shift(true);
			save(out, "card-cut-expanded.png");
			shift(false);
		}
		finally
		{
			executor.shutdownNow();
		}
	}
}
