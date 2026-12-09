package com.musicapp;

import android.os.Parcel;
import android.os.Parcelable;

public class Song implements Parcelable {
    public final long id;
    public final String title;
    public final String artist;
    public final String album;
    public final long albumId;
    public final long duration;
    public final String path;
    public final String artworkUri;

    public Song(long id, String title, String artist, String album, long albumId, long duration, String path, String artworkUri) {
        this.id = id;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.albumId = albumId;
        this.duration = duration;
        this.path = path;
        this.artworkUri = artworkUri;
    }

    protected Song(Parcel in) {
        id = in.readLong();
        title = in.readString();
        artist = in.readString();
        album = in.readString();
        albumId = in.readLong();
        duration = in.readLong();
        path = in.readString();
        artworkUri = in.readString();
    }

    public static final Creator<Song> CREATOR = new Creator<Song>() {
        @Override
        public Song createFromParcel(Parcel in) {
            return new Song(in);
        }

        @Override
        public Song[] newArray(int size) {
            return new Song[size];
        }
    };

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeLong(id);
        dest.writeString(title);
        dest.writeString(artist);
        dest.writeString(album);
        dest.writeLong(albumId);
        dest.writeLong(duration);
        dest.writeString(path);
        dest.writeString(artworkUri);
    }

    public String getFormattedDuration() {
        long mins = duration / 60000;
        long secs = (duration % 60000) / 1000;
        return String.format("%d:%02d", mins, secs);
    }
}