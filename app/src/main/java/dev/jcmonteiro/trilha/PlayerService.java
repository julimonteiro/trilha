package dev.jcmonteiro.trilha;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.*;
import java.io.IOException;

/** Plays one island's cycle, also with the screen off. */
public class PlayerService extends Service {
    private static final String TOGGLE = "toggle", CHANNEL = "player";

    final class LocalBinder extends Binder {
        PlayerService service() {
            return PlayerService.this;
        }
    }

    Runnable listener;
    String key;
    Cycle cycle;
    boolean playing, done, failed;

    private Store store;
    private MediaPlayer player;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private MediaSession session;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable autosave = new Runnable() {
        @Override public void run() {
            if (!playing) return;
            remember();
            handler.postDelayed(this, 3000);
        }
    };

    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            pause();
        }
    };

    @Override public void onCreate() {
        store = new Store(this);
        audio = getSystemService(AudioManager.class);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(change -> {
                    if (change < 0) pause();
                }).build();
        session = new MediaSession(this, "trilha");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() {
                play();
            }

            @Override public void onPause() {
                pause();
            }
        });
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, getString(R.string.channel), NotificationManager.IMPORTANCE_LOW));
        registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }

    @Override public IBinder onBind(Intent intent) {
        return new LocalBinder();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (key == null) {
            stopSelf();
        } else {
            startForeground(1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            if (intent != null && TOGGLE.equals(intent.getAction())) toggle();
        }
        return START_NOT_STICKY;
    }

    /** Loads an island (paused). Reopening the current one changes nothing. */
    void open(String newKey, boolean replayIfDone) {
        if (newKey.equals(key) && !failed && !(done && replayIfDone)) return;
        pause();
        stopForeground(STOP_FOREGROUND_REMOVE);
        release();
        key = newKey;
        done = failed = false;
        cycle = store.cycle(key);
        player = new MediaPlayer();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        try {
            player.setDataSource(store.file(key).getPath());
            player.prepare();
            if (cycle.positionMs > Cycle.RESUMED) player.seekTo(cycle.positionMs);
        } catch (IOException | IllegalStateException e) {
            failed = true;
            release();
            return;
        }
        player.setOnCompletionListener(p -> finishedPlay());
    }

    void toggle() {
        if (playing) pause();
        else play();
    }

    void play() {
        if (player == null || done || cycle.atBooklet()) return;
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
        player.start();
        playing = true;
        session.setActive(true);
        startForegroundService(new Intent(this, PlayerService.class));
        handler.removeCallbacks(autosave);
        handler.post(autosave);
        changed();
    }

    void pause() {
        if (!playing) return;
        player.pause();
        playing = false;
        remember();
        changed();
    }

    void continueAfterBooklet() {
        if (cycle == null || !cycle.atBooklet()) return;
        cycle.resumeFromBooklet();
        store.save(key, cycle);
        play();
    }

    int position() {
        return player == null ? 0 : player.getCurrentPosition();
    }

    int duration() {
        return player == null ? 0 : Math.max(player.getDuration(), 0);
    }

    /** Moves within the current play. */
    void seek(int ms) {
        if (player == null || done || cycle.atBooklet()) return;
        player.seekTo(ms, MediaPlayer.SEEK_CLOSEST);
        // never 0: after the booklet that would mean "show the booklet again"
        cycle.positionMs = Math.max(ms, Cycle.RESUMED);
        store.save(key, cycle);
    }

    /** Called when the lesson screen goes away: keep going only while playing. */
    void leave() {
        if (!playing) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    private void remember() {
        if (player == null || done || !store.file(key).isFile()) return;
        int position = player.getCurrentPosition();
        // at position 0 keep RESUMED, so leaving here doesn't show the booklet again
        if (position > Cycle.RESUMED) cycle.positionMs = position;
        store.save(key, cycle);
    }

    private void finishedPlay() {
        Cycle.Next next = cycle.finishPlay();
        if (next == Cycle.Next.PLAY) {
            store.save(key, cycle);
            player.seekTo(0);
            player.start();
            changed();
            return;
        }
        playing = false;
        player.seekTo(0);
        if (next == Cycle.Next.DONE) {
            done = true;
            store.markDone(key);
        } else {
            store.save(key, cycle);
        }
        audio.abandonAudioFocusRequest(focus);
        changed();
        if (next == Cycle.Next.DONE && listener == null) {
            stopForeground(STOP_FOREGROUND_DETACH);
        }
    }

    private void changed() {
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1).build());
        getSystemService(NotificationManager.class).notify(1, notification());
        if (listener != null) listener.run();
    }

    private Notification notification() {
        Intent open = new Intent(this, LessonActivity.class).putExtra(LessonActivity.KEY, key);
        String text = done ? getString(R.string.island_done)
                : cycle.atBooklet() ? getString(R.string.booklet_title)
                : getString(R.string.play_of, cycle.plays + 1, Cycle.TOTAL);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_play)
                .setContentTitle(key.substring(0, key.indexOf('/')) + " · " + Names.parse(key).label)
                .setContentText(text)
                .setOnlyAlertOnce(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        Notification.MediaStyle style = new Notification.MediaStyle().setMediaSession(session.getSessionToken());
        if (!done && !cycle.atBooklet()) {
            PendingIntent toggle = PendingIntent.getForegroundService(this, 1,
                    new Intent(this, PlayerService.class).setAction(TOGGLE), PendingIntent.FLAG_IMMUTABLE);
            b.addAction(new Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, playing ? R.drawable.ic_pause : R.drawable.ic_play),
                    getString(playing ? R.string.pause : R.string.play), toggle).build());
            style.setShowActionsInCompactView(0);
        }
        return b.setStyle(style).build();
    }

    private void release() {
        if (player != null) player.release();
        player = null;
    }

    @Override public void onDestroy() {
        pause();
        release();
        session.release();
        unregisterReceiver(noisy);
        audio.abandonAudioFocusRequest(focus);
        handler.removeCallbacks(autosave);
        getSystemService(NotificationManager.class).cancel(1);
    }
}
