package dev.jcmonteiro.trilha;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** File names like {@code 3A_001-005.mp3}: level, first and last booklet. */
final class Names {
    static final class Track {
        final String unit; // null when the name doesn't follow the pattern
        final String label;
        final int from, to;

        Track(String unit, String label, int from, int to) {
            this.unit = unit;
            this.label = label;
            this.from = from;
            this.to = to;
        }
    }

    private static final Pattern KUMON = Pattern.compile("^(.+?)[ _]+(\\d{1,5})\\s*[-–]\\s*(\\d{1,5})$");
    private static final Pattern CHUNK = Pattern.compile("\\d+|\\D+");
    private static final Pattern LEVEL = Pattern.compile("^(\\d*)([A-Z])(.*)$");

    static Track parse(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        Matcher m = KUMON.matcher(name);
        if (!m.matches()) return new Track(null, name, -1, -1);
        return new Track(m.group(1), m.group(2) + "–" + m.group(3),
                Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
    }

    /** "a2" before "a10". */
    static int compareNatural(String a, String b) {
        Matcher x = CHUNK.matcher(a), y = CHUNK.matcher(b);
        while (true) {
            boolean hx = x.find(), hy = y.find();
            if (!hx || !hy) return hx ? 1 : hy ? -1 : a.compareTo(b);
            String s = x.group(), t = y.group();
            int c = Character.isDigit(s.charAt(0)) && Character.isDigit(t.charAt(0))
                    ? new java.math.BigInteger(s).compareTo(new java.math.BigInteger(t))
                    : s.compareToIgnoreCase(t);
            if (c != 0) return c;
        }
    }

    /** Kumon study order: 7A … 3A, 2A, then A, B, C …; anything else by name. */
    static int compareUnits(String a, String b) {
        Matcher x = LEVEL.matcher(a), y = LEVEL.matcher(b);
        if (x.matches() && y.matches()) {
            int c = Integer.compare(rank(x), rank(y));
            if (c != 0) return c;
        }
        return compareNatural(a, b);
    }

    private static int rank(Matcher m) {
        if (!m.group(1).isEmpty() && m.group(2).equals("A")) return -Integer.parseInt(m.group(1));
        return m.group(2).charAt(0) - 'A';
    }
}
