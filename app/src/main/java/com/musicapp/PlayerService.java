package com.musicapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PlayerService extends Service {

    private static final String TAG = "PlayerService";
    private static final String CHANNEL_ID = "music_playback";
    private static final int NOTIFICATION_ID = 1;

    private MediaPlayer mediaPlayer;
    private MediaSessionCompat mediaSession;
    private PlaybackStateCompat.Builder stateBuilder;
    private List<Song> playlist = new ArrayList<>();
    private int currentIndex = -1;
    private boolean isPrepared = false;
    private ExecutorService executor = Executors.newSingleThreadExecutor();

    private final IBinder binder = new LocalBinder();

    public class LocalBinder extends Binder {
        PlayerService getService() { return PlayerService.this; }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        initMediaSession();
        initMediaPlayer();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Music Playback", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Music playback controls");
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    private void initMediaSession() {
        mediaSession = new MediaSessionCompat(this, "MusicAppSession");
        mediaSession.setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS |
                MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS);

        mediaSession.setCallback(new MediaSessionCompat.Callback() {
            @Override
            public void onPlay() { play(); }
            @Override
            public void onPause() { pause(); }
            @Override
            public void onSkipToNext() { next(); }
            @Override
            public void onSkipToPrevious() { prev(); }
            @Override
            public void onSeekTo(long pos) { seekTo((int) pos); }
        });

        mediaSession.setActive(true);
        stateBuilder = new PlaybackStateCompat.Builder()
                .setActions(PlaybackStateCompat.ACTION_PLAY |
                        PlaybackStateCompat.ACTION_PAUSE |
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT |
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS |
                        PlaybackStateCompat.ACTION_SEEK_TO);
    }

    private void initMediaPlayer() {
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setWakeMode(this, android.os.PowerManager.PARTIAL_WAKE_LOCK);
        mediaPlayer.setOnPreparedListener(mp -> {
            isPrepared = true;
            mediaPlayer.start();
            updatePlaybackState(PlaybackStateCompat.STATE_PLAYING);
            updateNotification();
        });
        mediaPlayer.setOnCompletionListener(mp -> next());
        mediaPlayer.setOnErrorListener((mp, what, extra) -> {
            Log.e(TAG, "MediaPlayer error: " + what);
            return true;
        });
    }

    public void setPlaylist(List<Song> songs, int startIndex) {
        playlist = new ArrayList<>(songs);
        currentIndex = startIndex;
        playCurrentSong();
    }

    public void playSong(Song song, int index) {
        if (playlist.isEmpty() || index != currentIndex || getCurrentSong() == null || !song.path.equals(getCurrentSong().path)) {
            // Rebuild playlist from current song onwards
            // For simplicity, just play this song
            playlist.clear();
            playlist.add(song);
            currentIndex = 0;
        }
        playCurrentSong();
    }

    private void playCurrentSong() {
        if (currentIndex < 0 || currentIndex >= playlist.size()) return;

        Song song = playlist.get(currentIndex);
        executor.execute(() -> {
            try {
                resetMediaPlayer();
                mediaPlayer.setDataSource(this, Uri.parse(song.path));
                mediaPlayer.prepareAsync();
            } catch (IOException e) {
                Log.e(TAG, "Error setting data source", e);
            }
        });
    }

    private void resetMediaPlayer() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.reset();
            } catch (Exception e) {
                Log.e(TAG, "Error resetting MediaPlayer", e);
            }
        }
    }

    public void play() {
        if (mediaPlayer != null && isPrepared && !mediaPlayer.isPlaying()) {
            mediaPlayer.start();
            updatePlaybackState(PlaybackStateCompat.STATE_PLAYING);
            updateNotification();
        }
    }

    public void pause() {
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            updatePlaybackState(PlaybackStateCompat.STATE_PAUSED);
            updateNotification();
        }
    }

    public void next() {
        if (playlist.isEmpty()) return;
        currentIndex = (currentIndex + 1) % playlist.size();
        playCurrentSong();
    }

    public void prev() {
        if (playlist.isEmpty()) return;
        currentIndex = (currentIndex - 1 + playlist.size()) % playlist.size();
        playCurrentSong();
    }

    public void seekTo(int pos) {
        if (mediaPlayer != null && isPrepared) {
            mediaPlayer.seekTo(pos);
        }
    }

    public int getCurrentPosition() {
        if (mediaPlayer != null && isPrepared) {
            return mediaPlayer.getCurrentPosition();
        }
        return 0;
    }

    public Song getCurrentSong() {
        if (currentIndex >= 0 && currentIndex < playlist.size()) {
            return playlist.get(currentIndex);
        }
        return null;
    }

    public boolean isPlaying() {
        return mediaPlayer != null && mediaPlayer.isPlaying();
    }

    private void updatePlaybackState(int state) {
        if (mediaSession != null) {
            stateBuilder.setState(state, getCurrentPosition(), 1.0f);
            mediaSession.setPlaybackState(stateBuilder.build());
        }
    }

    private void updateNotification() {
        Song current = getCurrentSong();
        if (current == null) return;

        Bitmap artwork = getArtworkBitmap(current.artworkUri);

        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Action playPauseAction = new NotificationCompat.Action.Builder(
                isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play,
                isPlaying() ? "Pausar" : "Reproducir",
                getPendingIntent(1))
                .build();

        NotificationCompat.Action nextAction = new NotificationCompat.Action.Builder(
                R.drawable.ic_next, "Siguiente", getPendingIntent(2)).build();
        NotificationCompat.Action prevAction = new NotificationCompat.Action.Builder(
                R.drawable.ic_prev, "Anterior", getPendingIntent(3)).build();

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(current.title)
                .setContentText(current.artist)
                .setSmallIcon(R.drawable.ic_music_note)
                .setLargeIcon(artwork)
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .addAction(prevAction)
                .addAction(playPauseAction)
                .addAction(nextAction)
                .setStyle(new androidx.media.app.NotificationCompat.MediaStyle()
                        .setMediaSession(mediaSession.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2))
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(isPlaying())
                .build();

        startForeground(NOTIFICATION_ID, notification);
    }

    private PendingIntent getPendingIntent(int action) {
        Intent intent = new Intent(this, MediaButtonReceiver.class);
        intent.putExtra("action", action);
        return PendingIntent.getBroadcast(this, action, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    private Bitmap getArtworkBitmap(String uri) {
        if (uri == null) return null;
        try {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            retriever.setDataSource(this, Uri.parse(uri));
            byte[] art = retriever.getEmbeddedPicture();
            retriever.release();
            if (art != null) {
                return BitmapFactory.decodeByteArray(art, 0, art.length);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting artwork", e);
        }
        return null;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        executor.shutdown();
        stopForeground(true);
    }
}