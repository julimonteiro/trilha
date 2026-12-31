package dev.jcmonteiro.trilha;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** The trail. */
public class MainActivity extends Activity {
    private static final int PICK = 1;
    /** Horizontal zig-zag of the islands, in steps from the center. */
    private static final int[] ZIGZAG = {0, -1, -2, -1, 0, 1, 2, 1};

    private Store store;
    private FrameLayout root;
    private ScrollView scroll;
    private boolean importing;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);
        setContentView(root);
        if (state == null) handle(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        handle(intent);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void handle(Intent intent) {
        Uri uri = Intent.ACTION_VIEW.equals(intent.getAction()) ? intent.getData()
                : Intent.ACTION_SEND.equals(intent.getAction()) ? intent.getParcelableExtra(Intent.EXTRA_STREAM) : null;
        if (uri != null) importZips(List.of(uri), true);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK || result != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        importZips(uris, false);
    }

    private void importZips(List<Uri> uris, boolean fromIntent) {
        importing = true;
        render();
        new Thread(() -> {
            int added = 0, bad = 0;
            for (Uri uri : uris) {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    int n = store.importZip(in, baseName(uri));
                    if (n == 0) bad++;
                    added += n;
                } catch (SecurityException e) {
                    // Android replays an old "Open with" after an update, without the read permission
                    if (!fromIntent) bad++;
                } catch (Exception e) {
                    bad++;
                }
            }
            String message = bad == 0 && added == 0 ? null : bad > 0 ? getString(R.string.import_failed)
                    : getResources().getQuantityString(R.plurals.imported, added, added);
            runOnUiThread(() -> {
                importing = false;
                if (message != null) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                render();
            });
        }).start();
    }

    private String baseName(Uri uri) {
        String name = "Audio";
        try (Cursor c = getContentResolver().query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (Exception ignored) {
            // some providers don't answer; the default name is fine
        }
        return name.replaceFirst("(?i)\\.zip$", "");
    }

    private void render() {
        int scrollY = scroll == null ? -1 : scroll.getScrollY();
        root.removeAllViews();
        List<Store.Unit> units = store.units();

        LinearLayout page = Ui.column(this);
        page.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 110));
        page.addView(stats(units), Ui.lp(this, -2, 52));

        if (units.isEmpty()) {
            TextView empty = Ui.text(this, getString(importing ? R.string.importing : R.string.empty), 17, Ui.GRAY, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 160), 0, 0);
            page.addView(empty, Ui.lp(this, -1, -2));
        }

        View current = null;
        for (int u = 0; u < units.size(); u++) {
            Store.Unit unit = units.get(u);
            LinearLayout.LayoutParams card = Ui.lp(this, -1, -2);
            card.topMargin = Ui.dp(this, u == 0 ? 18 : 30);
            card.bottomMargin = Ui.dp(this, 14);
            page.addView(card(u + 1, unit), card);
            int i = 0;
            for (Store.Island island : unit.islands) {
                View v = island(island);
                v.setTranslationX(Ui.dp(this, 58) * ZIGZAG[i++ % ZIGZAG.length]);
                LinearLayout.LayoutParams p = Ui.lp(this, -2, -2);
                p.gravity = Gravity.CENTER_HORIZONTAL;
                p.topMargin = Ui.dp(this, 14);
                page.addView(v, p);
                if (current == null && island.open && !island.done) current = v;
            }
        }

        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.addView(page);
        root.addView(scroll);
        root.addView(addButton(), addButtonParams());

        ScrollView s = scroll;
        View target = current;
        if (scrollY >= 0) s.post(() -> s.scrollTo(0, scrollY));
        else if (target != null) s.post(() -> s.scrollTo(0, target.getTop() - s.getHeight() / 2));
    }

    private View stats(List<Store.Unit> units) {
        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.round(this, Ui.SURFACE, 26));
        bar.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 4), 0);
        int done = units.stream().mapToInt(Store.Unit::doneCount).sum();
        stat(bar, R.drawable.ic_flame, Ui.BLUE, Stats.streak(store.days(), LocalDate.now().toEpochDay()), R.string.streak);
        stat(bar, R.drawable.ic_calendar, Ui.GRAY, store.days().size(), R.string.days);
        stat(bar, R.drawable.ic_star, Ui.GOLD, done, R.string.islands);
        return bar;
    }

    private void stat(LinearLayout bar, int icon, int tint, int value, int description) {
        LinearLayout item = Ui.row(this);
        item.addView(Ui.icon(this, icon, tint), Ui.lp(this, 20, 20));
        TextView t = Ui.text(this, String.valueOf(value), 17, Ui.WHITE, true);
        t.setPadding(Ui.dp(this, 7), 0, 0, 0);
        item.addView(t);
        item.setContentDescription(getString(description) + ": " + value);
        item.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 18), 0);
        bar.addView(item);
    }

    private View card(int number, Store.Unit unit) {
        FrameLayout card = new FrameLayout(this);
        card.setBackground(Ui.round(this, Ui.BLUE, 26));

        LinearLayout body = Ui.column(this);
        body.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 18));
        boolean booklets = unit.islands.stream().allMatch(i -> i.from >= 0);
        String header = getString(R.string.unit, number) + (booklets ? " · " + unit.name : "");
        String title = unit.name;
        if (booklets) {
            int from = unit.islands.stream().mapToInt(i -> i.from).min().getAsInt();
            int to = unit.islands.stream().mapToInt(i -> i.to).max().getAsInt();
            title = getString(R.string.booklets, from, to);
        }
        TextView h = Ui.text(this, header, 13, 0xDDFFFFFF, true);
        h.setAllCaps(true);
        h.setLetterSpacing(0.08f);
        TextView name = Ui.text(this, title, 22, Ui.WHITE, true);
        h.setPadding(0, 0, Ui.dp(this, 48), 0); // room for the delete button
        name.setPadding(0, 0, Ui.dp(this, 48), 0);
        body.addView(h);
        body.addView(name);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(unit.islands.size());
        bar.setProgress(unit.doneCount());
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.WHITE));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x99FFFFFF));
        LinearLayout.LayoutParams p = Ui.lp(this, -1, 12);
        p.topMargin = Ui.dp(this, 8);
        body.addView(bar, p);
        body.addView(Ui.text(this, getString(R.string.progress, unit.doneCount(), unit.islands.size()), 14, 0xEEFFFFFF, true));
        card.addView(body, new FrameLayout.LayoutParams(-1, -2));

        FrameLayout trash = new FrameLayout(this);
        Ui.press(trash, Ui.round(this, 0x26FFFFFF, 20));
        trash.addView(Ui.icon(this, R.drawable.ic_trash, Ui.WHITE),
                new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
        trash.setContentDescription(getString(R.string.delete));
        trash.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(getString(R.string.delete_title, unit.name))
                .setMessage(R.string.delete_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    stopService(new Intent(this, PlayerService.class));
                    store.deleteUnit(unit.name);
                    render();
                }).show());
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40),
                Gravity.TOP | Gravity.END);
        corner.setMargins(0, Ui.dp(this, 14), Ui.dp(this, 14), 0);
        card.addView(trash, corner);
        return card;
    }

    private View island(Store.Island island) {
        boolean current = island.open && !island.done;
        LinearLayout column = Ui.column(this);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout tile = new FrameLayout(this);
        Ui.press(tile, Ui.round(this, island.done ? Ui.GOLD : current ? Ui.BLUE : Ui.SURFACE, 22));
        tile.setElevation(Ui.dp(this, island.open ? 8 : 0));
        int icon = island.done ? R.drawable.ic_check : current ? R.drawable.ic_play : R.drawable.ic_lock;
        tile.addView(Ui.icon(this, icon, island.open ? Ui.WHITE : Ui.GRAY),
                new FrameLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34), Gravity.CENTER));
        tile.setContentDescription(island.label + ", "
                + getString(island.done ? R.string.state_done : current ? R.string.state_next : R.string.state_locked));
        tile.setOnClickListener(v -> {
            if (island.open) startActivity(new Intent(this, LessonActivity.class).putExtra(LessonActivity.KEY, island.key));
            else Toast.makeText(this, R.string.locked, Toast.LENGTH_SHORT).show();
        });
        column.addView(tile, Ui.lp(this, 80, 80));
        TextView label = Ui.text(this, island.label, 14, Ui.GRAY, true);
        label.setPadding(0, Ui.dp(this, 6), 0, 0);
        label.setMaxWidth(Ui.dp(this, 180));
        label.setGravity(Gravity.CENTER);
        column.addView(label);
        return column;
    }

    private View addButton() {
        LinearLayout button = Ui.row(this);
        button.setPadding(Ui.dp(this, 22), 0, Ui.dp(this, 26), 0);
        Ui.press(button, Ui.round(this, Ui.NAVY, 28));
        button.setElevation(Ui.dp(this, 10));
        button.addView(Ui.icon(this, R.drawable.ic_add, 0), Ui.lp(this, 24, 24));
        TextView t = Ui.text(this, getString(importing ? R.string.importing : R.string.add), 16, Ui.WHITE, true);
        t.setPadding(Ui.dp(this, 10), 0, 0, 0);
        button.addView(t);
        button.setEnabled(!importing);
        button.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"application/zip", "application/x-zip-compressed"})
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), PICK));
        return button;
    }

    private FrameLayout.LayoutParams addButtonParams() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, Ui.dp(this, 56),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = Ui.dp(this, 24);
        return p;
    }
}
