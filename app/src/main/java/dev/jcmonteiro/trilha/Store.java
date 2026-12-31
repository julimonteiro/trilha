package dev.jcmonteiro.trilha;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.time.LocalDate;
import java.util.*;

/** Audio lives in the app's private storage; progress in SharedPreferences. */
final class Store {
    static final class Island {
        final String key, label;
        final File file;
        final int from, to;
        final boolean done;
        boolean open;

        Island(String key, File file, Names.Track t, boolean done) {
            this.key = key;
            this.file = file;
            this.label = t.label;
            this.from = t.from;
            this.to = t.to;
            this.done = done;
        }
    }

    static final class Unit {
        final String name;
        final List<Island> islands = new ArrayList<>();

        Unit(String name) {
            this.name = name;
        }

        int doneCount() {
            return (int) islands.stream().filter(i -> i.done).count();
        }
    }

    private final File root;
    private final SharedPreferences prefs;

    Store(Context c) {
        root = new File(c.getFilesDir(), "units");
        prefs = c.getSharedPreferences("progress", Context.MODE_PRIVATE);
    }

    List<Unit> units() {
        List<Unit> units = new ArrayList<>();
        String[] names = root.list();
        if (names == null) return units;
        Arrays.sort(names, Names::compareUnits);
        Set<String> done = prefs.getStringSet("done", Collections.emptySet());
        for (String name : names) {
            String[] files = new File(root, name).list();
            if (files == null || files.length == 0) continue;
            Arrays.sort(files, Names::compareNatural);
            Unit unit = new Unit(name);
            boolean previousDone = true;
            for (String f : files) {
                String key = name + "/" + f;
                Island island = new Island(key, new File(root, key), Names.parse(f), done.contains(key));
                island.open = previousDone || island.done;
                previousDone = island.done;
                unit.islands.add(island);
            }
            units.add(unit);
        }
        return units;
    }

    File file(String key) {
        return new File(root, key);
    }

    Cycle cycle(String key) {
        return new Cycle(prefs.getInt("plays:" + key, 0), prefs.getInt("pos:" + key, 0));
    }

    void save(String key, Cycle c) {
        prefs.edit().putInt("plays:" + key, c.plays).putInt("pos:" + key, c.positionMs).apply();
    }

    void markDone(String key) {
        Set<String> done = new HashSet<>(prefs.getStringSet("done", Collections.emptySet()));
        done.add(key);
        Set<String> days = new HashSet<>(prefs.getStringSet("days", Collections.emptySet()));
        days.add(Long.toString(LocalDate.now().toEpochDay()));
        prefs.edit().putStringSet("done", done).putStringSet("days", days)
                .remove("plays:" + key).remove("pos:" + key).apply();
    }

    Set<Long> days() {
        Set<Long> days = new HashSet<>();
        for (String d : prefs.getStringSet("days", Collections.emptySet())) days.add(Long.parseLong(d));
        return days;
    }

    int doneTotal() {
        return units().stream().mapToInt(Unit::doneCount).sum();
    }

    /** Returns the number of audios added; the library is untouched if the zip is bad. */
    int importZip(InputStream zip, String fallbackUnit) throws IOException {
        File tmp = new File(root.getParentFile(), "import");
        delete(tmp);
        try {
            int added = 0;
            for (Map.Entry<String, Integer> e : ZipImport.extract(zip, tmp, fallbackUnit).entrySet()) {
                File dir = new File(root, e.getKey());
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("mkdir " + dir);
                for (File f : new File(tmp, e.getKey()).listFiles()) {
                    if (!f.renameTo(new File(dir, f.getName()))) throw new IOException("move " + f);
                    added++;
                }
            }
            return added;
        } finally {
            delete(tmp);
        }
    }

    /** Removes the audio and the unit's island progress; studied days stay. */
    void deleteUnit(String name) {
        SharedPreferences.Editor edit = prefs.edit();
        Set<String> done = new HashSet<>(prefs.getStringSet("done", Collections.emptySet()));
        done.removeIf(k -> k.startsWith(name + "/"));
        for (String k : prefs.getAll().keySet()) {
            if (k.startsWith("plays:" + name + "/") || k.startsWith("pos:" + name + "/")) edit.remove(k);
        }
        edit.putStringSet("done", done).apply();
        delete(new File(root, name));
    }

    private static void delete(File f) {
        File[] children = f.listFiles();
        if (children != null) for (File c : children) delete(c);
        f.delete();
    }
}
