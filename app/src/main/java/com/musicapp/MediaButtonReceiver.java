package com.musicapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class MediaButtonReceiver extends BroadcastReceiver {
    private static final String TAG = "MediaButtonReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_MEDIA_BUTTON.equals(intent.getAction())) {
            return;
        }

        int action = intent.getIntExtra("action", -1);
        if (action == -1) return;

        Intent serviceIntent = new Intent(context, PlayerService.class);
        serviceIntent.putExtra("media_button_action", action);
        context.startService(serviceIntent);
    }
}