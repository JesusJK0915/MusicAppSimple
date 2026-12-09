package com.musicapp;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.MediaStore;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final int PERMISSION_REQUEST = 100;

    private ListView songListView;
    private SongAdapter songAdapter;
    private List<Song> songs = new ArrayList<>();
    private ExecutorService executor = Executors.newSingleThreadExecutor();

    // Mini Player Views
    private View miniPlayer;
    private ImageView miniArtwork;
    private TextView miniTitle;
    private TextView miniArtist;
    private ImageButton miniPlayPause;
    private ImageButton miniNext;

    // Now Playing Views (hidden initially)
    private View nowPlayingPanel;
    private ImageView npArtwork;
    private TextView npTitle;
    private TextView npArtist;
    private TextView npCurrentTime;
    private TextView npTotalTime;
    private SeekBar npSeekBar;
    private ImageButton npPrev;
    private ImageButton npPlayPause;
    private ImageButton npNext;

    private PlayerService playerService;
    private boolean isBound = false;
    private boolean isNowPlayingVisible = false;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            PlayerService.LocalBinder binder = (PlayerService.LocalBinder) service;
            playerService = binder.getService();
            isBound = true;
            updateMiniPlayer();
            if (isNowPlayingVisible) updateNowPlaying();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            isBound = false;
            playerService = null;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        checkPermissionAndLoad();
        startPlayerService();
    }

    private void initViews() {
        songListView = findViewById(R.id.songListView);
        songAdapter = new SongAdapter();
        songListView.setAdapter(songAdapter);
        songListView.setOnItemClickListener((parent, view, position, id) -> {
            if (isBound && playerService != null) {
                playerService.playSong(songs.get(position), position);
                showNowPlaying();
            }
        });

        // Mini Player
        miniPlayer = findViewById(R.id.miniPlayer);
        miniArtwork = findViewById(R.id.miniArtwork);
        miniTitle = findViewById(R.id.miniTitle);
        miniArtist = findViewById(R.id.miniArtist);
        miniPlayPause = findViewById(R.id.miniPlayPause);
        miniNext = findViewById(R.id.miniNext);

        miniPlayer.setOnClickListener(v -> showNowPlaying());
        miniPlayPause.setOnClickListener(v -> togglePlayPause());
        miniNext.setOnClickListener(v -> skipNext());

        // Now Playing Panel
        nowPlayingPanel = findViewById(R.id.nowPlayingPanel);
        npArtwork = findViewById(R.id.npArtwork);
        npTitle = findViewById(R.id.npTitle);
        npArtist = findViewById(R.id.npArtist);
        npCurrentTime = findViewById(R.id.npCurrentTime);
        npTotalTime = findViewById(R.id.npTotalTime);
        npSeekBar = findViewById(R.id.npSeekBar);
        npPrev = findViewById(R.id.npPrev);
        npPlayPause = findViewById(R.id.npPlayPause);
        npNext = findViewById(R.id.npNext);

        npSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && isBound && playerService != null) {
                    playerService.seekTo(progress);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        npPlayPause.setOnClickListener(v -> togglePlayPause());
        npPrev.setOnClickListener(v -> skipPrev());
        npNext.setOnClickListener(v -> skipNext());

        findViewById(R.id.npClose).setOnClickListener(v -> hideNowPlaying());
    }

    private void checkPermissionAndLoad() {
        String permission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;

        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{permission}, PERMISSION_REQUEST);
        } else {
            loadSongs();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadSongs();
            } else {
                Toast.makeText(this, "Permiso necesario para acceder a la música", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void loadSongs() {
        executor.execute(() -> {
            List<Song> loadedSongs = new ArrayList<>();
            String[] projection = {
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.ALBUM_ID,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.ALBUM_ART_URI
            };

            try (Cursor cursor = getContentResolver().query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    MediaStore.Audio.Media.IS_MUSIC + "=1",
                    null,
                    MediaStore.Audio.Media.TITLE + " ASC"
            )) {
                if (cursor != null) {
                    int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                    int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                    int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
                    int albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
                    int albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
                    int durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                    int dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA);
                    int artCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ART_URI);

                    while (cursor.moveToNext()) {
                        loadedSongs.add(new Song(
                                cursor.getLong(idCol),
                                cursor.getString(titleCol),
                                cursor.getString(artistCol),
                                cursor.getString(albumCol),
                                cursor.getLong(albumIdCol),
                                cursor.getLong(durCol),
                                cursor.getString(dataCol),
                                cursor.getString(artCol)
                        ));
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading songs", e);
            }

            runOnUiThread(() -> {
                songs.clear();
                songs.addAll(loadedSongs);
                songAdapter.notifyDataSetChanged();
                if (songs.isEmpty()) {
                    Toast.makeText(this, "No se encontraron canciones", Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void startPlayerService() {
        Intent intent = new Intent(this, PlayerService.class);
        startService(intent);
        bindService(intent, serviceConnection, BIND_AUTO_CREATE);
    }

    private void updateMiniPlayer() {
        if (!isBound || playerService == null) return;
        Song current = playerService.getCurrentSong();
        boolean playing = playerService.isPlaying();

        if (current != null) {
            miniPlayer.setVisibility(View.VISIBLE);
            miniTitle.setText(current.title);
            miniArtist.setText(current.artist);
            miniPlayPause.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
            loadArtwork(miniArtwork, current.artworkUri);
        } else {
            miniPlayer.setVisibility(View.GONE);
        }
    }

    private void showNowPlaying() {
        if (!isBound || playerService == null) return;
        isNowPlayingVisible = true;
        nowPlayingPanel.setVisibility(View.VISIBLE);
        miniPlayer.setVisibility(View.GONE);
        updateNowPlaying();
    }

    private void hideNowPlaying() {
        isNowPlayingVisible = false;
        nowPlayingPanel.setVisibility(View.GONE);
        if (isBound && playerService != null && playerService.getCurrentSong() != null) {
            miniPlayer.setVisibility(View.VISIBLE);
        }
    }

    private void updateNowPlaying() {
        if (!isBound || playerService == null) return;
        Song current = playerService.getCurrentSong();
        boolean playing = playerService.isPlaying();

        if (current != null) {
            npTitle.setText(current.title);
            npArtist.setText(current.artist);
            npTotalTime.setText(current.getFormattedDuration());
            npPlayPause.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
            loadArtwork(npArtwork, current.artworkUri);

            int duration = (int) current.duration;
            npSeekBar.setMax(duration);
            npSeekBar.setProgress(playerService.getCurrentPosition());

            updateCurrentTime(playerService.getCurrentPosition());
        }
    }

    private void updateCurrentTime(int pos) {
        int mins = pos / 60000;
        int secs = (pos % 60000) / 1000;
        npCurrentTime.setText(String.format("%d:%02d", mins, secs));
    }

    private void loadArtwork(ImageView view, String uri) {
        if (uri != null) {
            view.setImageURI(Uri.parse(uri));
        } else {
            view.setImageResource(R.drawable.ic_music_note);
        }
    }

    private void togglePlayPause() {
        if (isBound && playerService != null) {
            if (playerService.isPlaying()) {
                playerService.pause();
            } else {
                playerService.play();
            }
            updateMiniPlayer();
            if (isNowPlayingVisible) updateNowPlaying();
        }
    }

    private void skipNext() {
        if (isBound && playerService != null) {
            playerService.next();
            updateMiniPlayer();
            if (isNowPlayingVisible) updateNowPlaying();
        }
    }

    private void skipPrev() {
        if (isBound && playerService != null) {
            playerService.prev();
            updateMiniPlayer();
            if (isNowPlayingVisible) updateNowPlaying();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isBound && playerService != null) {
            updateMiniPlayer();
            if (isNowPlayingVisible) updateNowPlaying();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isBound) {
            unbindService(serviceConnection);
            isBound = false;
        }
        executor.shutdown();
    }

    // ===== SongAdapter =====
    private class SongAdapter extends BaseAdapter {
        @Override public int getCount() { return songs.size(); }
        @Override public Object getItem(int position) { return songs.get(position); }
        @Override public long getItemId(int position) { return songs.get(position).id; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder holder;
            if (convertView == null) {
                convertView = LayoutInflater.from(MainActivity.this)
                        .inflate(R.layout.item_song, parent, false);
                holder = new ViewHolder(convertView);
                convertView.setTag(holder);
            } else {
                holder = (ViewHolder) convertView.getTag();
            }

            Song song = songs.get(position);
            holder.title.setText(song.title);
            holder.artist.setText(song.artist);
            holder.duration.setText(song.getFormattedDuration());
            loadArtwork(holder.artwork, song.artworkUri);
            return convertView;
        }
    }

    static class ViewHolder {
        ImageView artwork;
        TextView title;
        TextView artist;
        TextView duration;

        ViewHolder(View v) {
            artwork = v.findViewById(R.id.songArtwork);
            title = v.findViewById(R.id.songTitle);
            artist = v.findViewById(R.id.songArtist);
            duration = v.findViewById(R.id.songDuration);
        }
    }
}