package dev.jcmonteiro.trilha;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** One island: ● ● ● ✎ ● ●. */
public class LessonActivity extends Activity {
    static final String KEY = "key";

    private PlayerService service;
    private String key;
    private boolean bound, started;

    private final LinearLayout[] dots = new LinearLayout[Cycle.TOTAL + 1];
    private TextView status, hint;
    private ImageView buttonIcon;
    private FrameLayout button;
    private TextView action;
    private SeekBar bar;
    private TextView elapsed, total;
    private LinearLayout timeline;
    private boolean dragging;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (service != null && !dragging) {
                bar.setMax(service.duration());
                bar.setProgress(service.position());
                elapsed.setText(time(service.position()));
                total.setText(time(service.duration()));
            }
            handler.postDelayed(this, 250);
        }
    };

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((PlayerService.LocalBinder) binder).service();
            boolean fresh = !started && (!key.equals(service.key) || service.done);
            service.listener = LessonActivity.this::update;
            service.open(key, !started);
            if (service.failed) {
                Toast.makeText(LessonActivity.this, R.string.play_failed, Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            if (fresh) service.play();
            started = true;
            update();
        }

        @Override public void onServiceDisconnected(ComponentName name) {
            service = null;
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        key = getIntent().getStringExtra(KEY);
        if (key == null || !new Store(this).file(key).isFile()) {
            finish();
            return;
        }
        build();
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override protected void onStart() {
        super.onStart();
        if (isFinishing()) return;
        bound = bindService(new Intent(this, PlayerService.class), connection, BIND_AUTO_CREATE);
        handler.post(tick);
    }

    @Override protected void onStop() {
        super.onStop();
        handler.removeCallbacks(tick);
        if (service != null) {
            service.listener = null;
            // going back to the trail stops the audio; screen off or another app doesn't
            if (isFinishing()) service.pause();
            if (!isChangingConfigurations()) service.leave();
        }
        if (bound) unbindService(connection);
        bound = false;
        service = null;
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);
        LinearLayout page = Ui.column(this);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(Ui.dp(this, 24), Ui.dp(this, 12), Ui.dp(this, 24), Ui.dp(this, 36));

        LinearLayout top = Ui.row(this);
        FrameLayout back = new FrameLayout(this);
        Ui.press(back, Ui.round(this, Ui.SURFACE, 24));
        back.addView(Ui.icon(this, R.drawable.ic_back, Ui.WHITE),
                new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24), Gravity.CENTER));
        back.setContentDescription(getString(R.string.back));
        back.setOnClickListener(v -> finish());
        top.addView(back, Ui.lp(this, 48, 48));
        TextView title = Ui.text(this, key.substring(0, key.indexOf('/')) + " · " + Names.parse(key).label, 20, Ui.WHITE, true);
        title.setPadding(Ui.dp(this, 16), 0, 0, 0);
        top.addView(title);
        page.addView(top, Ui.lp(this, -1, -2));

        LinearLayout steps = Ui.row(this);
        steps.setGravity(Gravity.CENTER);
        for (int i = 0; i < dots.length; i++) {
            dots[i] = Ui.row(this);
            dots[i].setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams p = Ui.lp(this, 42, 42);
            p.setMargins(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
            steps.addView(dots[i], p);
        }
        LinearLayout.LayoutParams sp = Ui.lp(this, -1, -2);
        sp.topMargin = Ui.dp(this, 36);
        page.addView(steps, sp);

        page.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        status = Ui.text(this, "", 28, Ui.WHITE, true);
        status.setGravity(Gravity.CENTER);
        page.addView(status);
        hint = Ui.text(this, "", 16, Ui.GRAY, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 40));
        page.addView(hint);

        button = new FrameLayout(this);
        buttonIcon = Ui.icon(this, R.drawable.ic_play, Ui.WHITE);
        button.addView(buttonIcon, new FrameLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64), Gravity.CENTER));
        button.setOnClickListener(v -> {
            if (service != null && !service.done && !service.cycle.atBooklet()) service.toggle();
        });
        page.addView(button, Ui.lp(this, 160, 160));

        page.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        timeline = Ui.column(this);
        bar = new SeekBar(this);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.BLUE));
        bar.setThumbTintList(ColorStateList.valueOf(Ui.WHITE));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.GRAY));
        bar.setContentDescription(getString(R.string.position));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar s) {
                dragging = true;
            }

            @Override public void onProgressChanged(SeekBar s, int ms, boolean fromUser) {
                if (!fromUser) return;
                elapsed.setText(time(ms));
                if (!dragging && service != null) service.seek(ms); // accessibility steps
            }

            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                if (service != null) service.seek(s.getProgress());
            }
        });
        timeline.addView(bar, Ui.lp(this, -1, 48)); // tall enough to grab with a thumb
        LinearLayout times = Ui.row(this);
        times.setPadding(bar.getPaddingLeft(), 0, bar.getPaddingRight(), 0);
        elapsed = Ui.text(this, time(0), 13, Ui.GRAY, true);
        total = Ui.text(this, time(0), 13, Ui.GRAY, true);
        times.addView(elapsed);
        times.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        times.addView(total);
        timeline.addView(times, Ui.lp(this, -1, -2));
        page.addView(timeline, Ui.lp(this, -1, -2));

        action = Ui.text(this, "", 17, Ui.WHITE, true);
        action.setGravity(Gravity.CENTER);
        action.setOnClickListener(v -> {
            if (service == null) return;
            if (service.done) finish();
            else service.continueAfterBooklet();
        });
        LinearLayout.LayoutParams ap = Ui.lp(this, -1, 58);
        ap.topMargin = Ui.dp(this, 24);
        page.addView(action, ap);

        root.addView(page);
        setContentView(root);
    }

    private static String time(int ms) {
        return String.format(java.util.Locale.ROOT, "%d:%02d", ms / 60000, ms / 1000 % 60);
    }

    private void update() {
        if (service == null || service.cycle == null) return;
        Cycle c = service.cycle;
        boolean booklet = !service.done && c.atBooklet();
        for (int i = 0; i < dots.length; i++) {
            boolean isBooklet = i == Cycle.FIRST;
            int play = i > Cycle.FIRST ? i - 1 : i;
            boolean past = service.done || (isBooklet ? c.plays >= Cycle.FIRST && !booklet : play < c.plays);
            boolean now = !service.done && (isBooklet ? booklet : !booklet && play == c.plays);
            dots[i].setBackground(Ui.round(this, past ? Ui.GOLD : now ? Ui.BLUE : Ui.SURFACE, isBooklet ? 12 : 21));
            dots[i].removeAllViews();
            if (isBooklet) dots[i].addView(Ui.icon(this, R.drawable.ic_pencil, past || now ? Ui.WHITE : Ui.GRAY), Ui.lp(this, 22, 22));
            else if (past) dots[i].addView(Ui.icon(this, R.drawable.ic_check, Ui.WHITE), Ui.lp(this, 22, 22));
            else dots[i].addView(Ui.text(this, String.valueOf(play + 1), 15, now ? Ui.WHITE : Ui.GRAY, true));
        }

        status.setText(service.done ? getString(R.string.island_done)
                : booklet ? getString(R.string.booklet_title)
                : getString(R.string.play_of, c.plays + 1, Cycle.TOTAL));
        hint.setText(service.done ? R.string.done_hint : booklet ? R.string.booklet_hint
                : service.playing ? R.string.listening : R.string.paused);

        int icon = service.done ? R.drawable.ic_check : booklet ? R.drawable.ic_pencil
                : service.playing ? R.drawable.ic_pause : R.drawable.ic_play;
        buttonIcon.setImageResource(icon);
        Ui.press(button, Ui.round(this, service.done ? Ui.GOLD : booklet ? Ui.SURFACE : Ui.BLUE, 48));
        button.setContentDescription(getString(service.playing ? R.string.pause : R.string.play));

        boolean showAction = service.done || booklet;
        action.setVisibility(showAction ? View.VISIBLE : View.INVISIBLE);
        action.setText(service.done ? R.string.back_to_trail : R.string.continue_after);
        Ui.press(action, Ui.round(this, service.done ? Ui.GOLD : Ui.BLUE, 29));
        timeline.setVisibility(showAction ? View.INVISIBLE : View.VISIBLE);
    }
}
