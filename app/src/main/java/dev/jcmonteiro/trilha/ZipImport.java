package dev.jcmonteiro.trilha;

import java.io.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Copies the audio files of a zip into {@code dest/<unit>/<file>}. */
final class ZipImport {
    private static final List<String> AUDIO = Arrays.asList(".mp3", ".m4a", ".aac", ".ogg", ".opus", ".wav", ".flac");

    static Map<String, Integer> extract(InputStream in, File dest, String fallbackUnit) throws IOException {
        Map<String, Set<String>> units = new HashMap<>();
        byte[] buffer = new byte[64 * 1024];
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(in))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                String path = e.getName().replace('\\', '/');
                // only the last segment is ever used as a file name, so entries can't escape dest
                String file = path.substring(path.lastIndexOf('/') + 1);
                if (e.isDirectory() || file.startsWith(".") || path.startsWith("__MACOSX/") || !isAudio(file)) continue;
                String unit = Names.parse(file).unit;
                unit = safe(unit != null ? unit : fallbackUnit);
                File dir = new File(dest, unit);
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("mkdir " + dir);
                try (OutputStream out = new FileOutputStream(new File(dir, file))) {
                    for (int n; (n = zip.read(buffer)) > 0; ) out.write(buffer, 0, n);
                }
                units.computeIfAbsent(unit, k -> new HashSet<>()).add(file);
            }
        }
        Map<String, Integer> counts = new HashMap<>();
        units.forEach((unit, files) -> counts.put(unit, files.size()));
        return counts;
    }

    private static boolean isAudio(String file) {
        String f = file.toLowerCase(Locale.ROOT);
        return AUDIO.stream().anyMatch(f::endsWith);
    }

    private static String safe(String unit) {
        String s = unit.replace('/', ' ').replaceAll("^[.\\s]+", "").trim();
        return s.isEmpty() ? "Audio" : s;
    }
}
