package com.worldmapplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import com.worldmapplus.ui.ViewerOverlay;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseListener;
import net.runelite.client.input.MouseManager;
import org.junit.Test;

/**
 * The world map's mouse listener goes behind other plugins' listeners each time the world map opens, so a plugin that signs up
 * after this one (because it was restarted, say) still gets its clicks on its own things on the map.
 */
public class ViewerMouseOrderTest
{
	private static <T> T stand(Class<T> type, java.util.function.BiFunction<String, Object[], Object> answer)
	{
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) ->
		{
			Object found = answer.apply(method.getName(), args);
			if (found != null)
			{
				return found;
			}
			Class<?> kind = method.getReturnType();
			if (kind == boolean.class)
			{
				return false;
			}
			if (kind == int.class)
			{
				return 0;
			}
			if (kind == long.class)
			{
				return 0L;
			}
			if (kind == float.class)
			{
				return 0f;
			}
			if (kind == double.class)
			{
				return 0.0;
			}
			return null;
		}));
	}

	@SuppressWarnings("unchecked")
	private static List<MouseListener> listeners(MouseManager manager) throws Exception
	{
		Field field = MouseManager.class.getDeclaredField("mouseListeners");
		field.setAccessible(true);
		return (List<MouseListener>) field.get(manager);
	}

	private static MouseManager mouseManager() throws Exception
	{
		MouseManager manager = InjectionTest.withoutConstructor(MouseManager.class);
		for (String name : new String[] {"mouseListeners", "mouseWheelListeners"})
		{
			Field field = MouseManager.class.getDeclaredField(name);
			field.setAccessible(true);
			field.set(manager, new CopyOnWriteArrayList<>());
		}
		return manager;
	}

	@Test
	public void eachTimeTheWorldMapOpensThisMapGoesBehindOtherPlugins() throws Exception
	{
		Widget area = stand(Widget.class, (name, args) -> name.equals("getBounds") ? new Rectangle(0, 0, 800, 600) : null);
		Client client = stand(Client.class, (name, args) ->
		{
			// The game's map list reads as open too, so the map steps aside and draws nothing: only the order of listeners is looked at.
			if (name.equals("getWidget") && args.length == 1 && (args[0].equals(InterfaceID.Worldmap.MAP_CONTAINER)
				|| args[0].equals(InterfaceID.Worldmap.MAPLIST_CONTAINER)))
			{
				return area;
			}
			return name.equals("getMouseCanvasPosition") ? new net.runelite.api.Point(-1, -1) : null;
		});
		MouseManager mouse = mouseManager();
		ScheduledExecutorService executor = Executors.newScheduledThreadPool(2);
		try
		{
			ViewerOverlay overlay = InjectionTest.injector(InjectionTest.withoutConstructor(KeyManager.class), executor, client, mouse)
				.getInstance(ViewerOverlay.class);
			mouse.registerMouseListener(overlay.getInput());
			Graphics2D g = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB).createGraphics();
			overlay.render(g);
			// Another plugin signs up after this one, as the group ironmen companion does when it is restarted.
			MouseListener other = new MouseAdapter()
			{
			};
			mouse.registerMouseListener(other);
			overlay.render(g);
			assertSame("while the map stays open nothing changes", other, listeners(mouse).get(1));
			overlay.mapClosed();
			overlay.render(g);
			List<MouseListener> order = listeners(mouse);
			assertEquals(2, order.size());
			assertSame("the other plugin is asked first", other, order.get(0));
			assertSame(overlay.getInput(), order.get(1));
			g.dispose();
		}
		finally
		{
			executor.shutdownNow();
		}
	}
}
