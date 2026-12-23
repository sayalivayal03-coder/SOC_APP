package com.soc.attendance;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.*;
import android.os.*;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.*;
import java.util.Calendar;

public class TrackService extends Service implements LocationListener {
    static final String API = "https://script.google.com/macros/s/AKfycbx2UMkNzGlG5Os70-OJZGqGqRMbu0nAoinr8Sh-HKTEJ3vCJrGrwFTZWe8yA4Rhonpn/exec";
    static final int STOP_HOUR = 24;
    String name;
    long lastSent;
    LocationManager lm;
    static final int START_HOUR = 0; // Clock Out paryant 24 tas

    boolean offHours() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h < START_HOUR || h >= STOP_HOUR;
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (i == null) { stopSelf(); return START_NOT_STICKY; }
        name = i.getStringExtra("name");
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("t", "Tracking", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "t")
                .setContentTitle("Location tracking chalu aahe")
                .setContentText(name + " - Clock Out kelyavar band hoil")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation).setOngoing(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            else startForeground(1, n);
            lm = getSystemService(LocationManager.class);
            lm.removeUpdates(this);
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER})
                if (lm.getAllProviders().contains(p)) lm.requestLocationUpdates(p, 120000, 0, this);
        } catch (SecurityException e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    @Override
    public void onLocationChanged(Location l) {
        if (offHours()) return;
        if (l.getAccuracy() > 100 || SystemClock.elapsedRealtime() - lastSent < 110000) return;
        lastSent = SystemClock.elapsedRealtime();
        new Thread(() -> {
            try {
                JSONObject j = new JSONObject().put("action", "liveTracking").put("name", name)
                        .put("lat", l.getLatitude()).put("lng", l.getLongitude());
                HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
                c.setDoOutput(true);
                c.setInstanceFollowRedirects(false);
                try (OutputStream o = c.getOutputStream()) { o.write(j.toString().getBytes("UTF-8")); }
                c.getResponseCode();
                c.disconnect();
            } catch (Exception ignored) { }
        }).start();
    }

    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onDestroy() {
        if (lm != null) lm.removeUpdates(this);
        super.onDestroy();
    }
}
