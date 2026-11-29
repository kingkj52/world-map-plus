package com.worldmapplus;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.junit.Test;

/**
 * The Plugin Hub bot flags large bundled pictures by their decoded size ("Oversized image"; width x height x 4). It flagged the
 * 1536 x 1088 overviews (6,684,672 bytes), then the 768 x 544 ones (1,671,168) and the game icon sheets (1,057,536 and up), and passed
 * every 15 x 15 picture; where between it draws the line is not known. Since round 78 every bundled picture decodes to at most 512,000
 * bytes: the overviews are four quarters of 384 x 272 (417,792 bytes) and the game icons one file a side and look (at most 217,600).
 * This reads the size of every picture under src/main/resources, so a future one that is too large fails here and not in the Hub
 * review.
 */
public class BundledImagesTest
{
	private static final long LIMIT = 512_000L;
	private static final Path RESOURCES = new File("src/main/resources").toPath();

	private static boolean isPicture(Path file)
	{
		String name = file.getFileName().toString().toLowerCase();
		return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".gif") || name.endsWith(".bmp");
	}

	@Test
	public void everyBundledPictureDecodesToAtMost512000Bytes() throws IOException
	{
		List<Path> pictures;
		try (Stream<Path> walk = Files.walk(RESOURCES))
		{
			pictures = walk.filter(Files::isRegularFile).filter(BundledImagesTest::isPicture).collect(Collectors.toList());
		}
		assertFalse("no pictures found, the test looks in the wrong place", pictures.isEmpty());
		List<String> tooBig = new ArrayList<>();
		for (Path file : pictures)
		{
			try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile()))
			{
				Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
				assertTrue(file + " is not a picture ImageIO can read", readers.hasNext());
				ImageReader reader = readers.next();
				try
				{
					reader.setInput(in);
					long bytes = (long) reader.getWidth(0) * reader.getHeight(0) * 4L;
					if (bytes > LIMIT)
					{
						tooBig.add(RESOURCES.relativize(file) + " " + reader.getWidth(0) + "x" + reader.getHeight(0) + " = " + bytes);
					}
				}
				finally
				{
					reader.dispose();
				}
			}
		}
		assertTrue("pictures over " + LIMIT + " bytes decoded: " + tooBig, tooBig.isEmpty());
	}
}
