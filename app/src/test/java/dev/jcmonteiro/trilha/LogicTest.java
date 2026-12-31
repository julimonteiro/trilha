package dev.jcmonteiro.trilha;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
import org.junit.Test;

public class LogicTest {
    @Test public void parsesKumonName() {
        Names.Track t = Names.parse("3A/3A_001-005.mp3");
        assertEquals("3A", t.unit);
        assertEquals("001–005", t.label);
        assertEquals(1, t.from);
        assertEquals(5, t.to);
    }

    @Test public void oddNameKeepsFileName() {
        Names.Track t = Names.parse("x/intro song.mp3");
        assertNull(t.unit);
        assertEquals("intro song", t.label);
        assertEquals(-1, t.from);
    }

    @Test public void naturalOrder() {
        List<String> l = new ArrayList<>(Arrays.asList("a10.mp3", "a2.mp3", "a1.mp3"));
        l.sort(Names::compareNatural);
        assertEquals(Arrays.asList("a1.mp3", "a2.mp3", "a10.mp3"), l);
    }

    @Test public void kumonLevelOrder() {
        List<String> l = new ArrayList<>(Arrays.asList("B", "2A", "A", "7A", "3A"));
        l.sort(Names::compareUnits);
        assertEquals(Arrays.asList("7A", "3A", "2A", "A", "B"), l);
    }

    @Test public void cycleStopsForBookletAfterThirdPlay() {
        Cycle c = new Cycle(0, 0);
        assertEquals(Cycle.Next.PLAY, c.finishPlay());
        assertEquals(Cycle.Next.PLAY, c.finishPlay());
        assertEquals(Cycle.Next.BOOKLET, c.finishPlay());
        assertTrue(c.atBooklet());
        c.resumeFromBooklet();
        assertFalse(c.atBooklet());
        assertEquals(Cycle.Next.PLAY, c.finishPlay());
        assertEquals(Cycle.Next.DONE, c.finishPlay());
    }

    @Test public void cycleRestoresWhereItStopped() {
        Cycle c = new Cycle(1, 4200);
        assertEquals(1, c.plays);
        assertEquals(4200, c.positionMs);
        assertFalse(c.atBooklet());
        assertTrue(new Cycle(3, 0).atBooklet());
        assertFalse(new Cycle(3, Cycle.RESUMED).atBooklet());
    }

    @Test public void streak() {
        assertEquals(0, Stats.streak(new HashSet<>(), 100));
        assertEquals(3, Stats.streak(new HashSet<>(Arrays.asList(98L, 99L, 100L)), 100));
        assertEquals(2, Stats.streak(new HashSet<>(Arrays.asList(98L, 99L)), 100));
        assertEquals(0, Stats.streak(new HashSet<>(Arrays.asList(98L)), 100));
    }

    private static InputStream zip(String... names) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(b)) {
            for (String n : names) {
                z.putNextEntry(new ZipEntry(n));
                z.write(1);
                z.closeEntry();
            }
        }
        return new ByteArrayInputStream(b.toByteArray());
    }

    @Test public void extractsOnlyAudioAndNeverOutside() throws IOException {
        File root = Files.createTempDirectory("t").toFile();
        File dest = new File(root, "out");
        Map<String, Integer> got = ZipImport.extract(zip("3A/3A_001-005.mp3", "__MACOSX/3A/._3A_001-005.mp3",
                "3A/._x.mp3", "3A/notes.txt", "../../evil.mp3"), dest, "Fallback");
        assertEquals(Integer.valueOf(1), got.get("3A"));
        assertEquals(Integer.valueOf(1), got.get("Fallback"));
        assertTrue(new File(dest, "3A/3A_001-005.mp3").isFile());
        assertTrue(new File(dest, "Fallback/evil.mp3").isFile());
        assertArrayEquals(new String[] {"out"}, root.list());
    }

    @Test public void dangerousUnitNamesStayInside() throws IOException {
        File root = Files.createTempDirectory("t").toFile();
        File dest = new File(root, "out");
        ZipImport.extract(zip("a.mp3"), dest, "../..");
        assertArrayEquals(new String[] {"out"}, root.list());
    }

    @Test public void noAudioGivesEmptyResult() throws IOException {
        File dest = Files.createTempDirectory("t").toFile();
        assertTrue(ZipImport.extract(zip("a.txt"), dest, "x").isEmpty());
        assertTrue(ZipImport.extract(new ByteArrayInputStream(new byte[] {1, 2, 3}), dest, "x").isEmpty());
    }
}
