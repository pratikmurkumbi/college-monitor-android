package com.prati.collegemonitor;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

public class MonitorJobService extends JobService {
    private static final String TAG = "CollegeMonitor";
    @Override public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try {
                String page = SecureStore.get(this, "monitor_url");
                String cookie = SecureStore.get(this, "session_cookie");
                if (page == null || cookie == null) { jobFinished(params, false); return; }
                HttpURLConnection c = (HttpURLConnection) new URL(page).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(20000);
                c.setRequestProperty("Cookie", cookie);
                c.setRequestProperty("User-Agent", "CollegeMonitor/1.0 Android");
                int code = c.getResponseCode();
                if (code == 401 || code == 403 || c.getURL().getPath().contains("/auth/login")) {
                    notifyUser("College login may have expired", "Open College Monitor and sign in again.");
                    c.disconnect(); jobFinished(params, false); return;
                }
                InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192]; int n;
                while (in != null && (n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                if (in != null) in.close(); c.disconnect();
                String hash = hex(MessageDigest.getInstance("SHA-256").digest(out.toByteArray()));
                String old = getSharedPreferences("monitor_state", MODE_PRIVATE).getString("last_hash", null);
                if (old == null) {
                    getSharedPreferences("monitor_state", MODE_PRIVATE).edit().putString("last_hash", hash).apply();
                } else if (!old.equals(hash)) {
                    getSharedPreferences("monitor_state", MODE_PRIVATE).edit().putString("last_hash", hash).apply();
                    notifyUser("College notification page changed", "Something on the monitored page has changed. Open College Monitor to review it.");
                }
            } catch (Exception e) {
                Log.e(TAG, "Monitoring check failed", e);
                notifyUser("College check could not complete", "Open College Monitor to check your login and connection.");
            }
            jobFinished(params, false);
        }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params) { return true; }
    private void notifyUser(String title, String message) {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "college_changes") : new Notification.Builder(this);
        Notification notification = b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(message).setAutoCancel(true).setContentIntent(pi).build();
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify((int) System.currentTimeMillis(), notification);
    }
    private static String hex(byte[] bytes) { StringBuilder s = new StringBuilder(); for (byte b : bytes) s.append(String.format("%02x", b)); return s.toString(); }
}
