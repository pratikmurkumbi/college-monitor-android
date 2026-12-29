package com.prati.collegemonitor;

import android.content.Context;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int JOB_ID = 7319;
    private static final String LOGIN_URL = "http://164.164.197.73/auth/login";
    private WebView webView;
    private TextView status;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        createChannel();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
        }
        buildUi();
        webView.loadUrl(LOGIN_URL);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(12, 10, 12, 8);

        TextView heading = new TextView(this);
        heading.setText("College Monitor");
        heading.setTextSize(21);
        heading.setTextColor(Color.rgb(25, 55, 95));
        heading.setPadding(4, 4, 4, 8);
        root.addView(heading);

        LinearLayout actions = new LinearLayout(this);
        Button monitor = new Button(this);
        monitor.setText("Monitor this page");
        monitor.setOnClickListener(v -> saveAndStart());
        Button stop = new Button(this);
        stop.setText("Stop");
        stop.setOnClickListener(v -> stopMonitoring());
        actions.addView(monitor, new LinearLayout.LayoutParams(0, -2, 1));
        actions.addView(stop, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(actions);

        status = new TextView(this);
        status.setText("Sign in, open the notification tab, then tap Monitor this page. Checks run about every 30 minutes.");
        status.setTextSize(12);
        status.setTextColor(Color.DKGRAY);
        status.setPadding(4, 2, 4, 8);
        root.addView(status);

        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setLoadsImagesAutomatically(true);
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient());
        root.addView(webView, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void saveAndStart() {
        String url = webView.getUrl();
        if (url == null || !url.startsWith("http://164.164.197.73/")) {
            Toast.makeText(this, "Open the college notification page first.", Toast.LENGTH_LONG).show();
            return;
        }
        String cookies = CookieManager.getInstance().getCookie(url);
        if (cookies == null || cookies.trim().isEmpty()) {
            Toast.makeText(this, "No login session found. Sign in first.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            SecureStore.put(this, "monitor_url", url);
            SecureStore.put(this, "session_cookie", cookies);
            getPreferences(MODE_PRIVATE).edit().putString("monitor_url", url).apply();
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(this, MonitorJobService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(30 * 60 * 1000L)
                    .setPersisted(true)
                    .build();
            int result = ((JobScheduler) getSystemService(Context.JOB_SCHEDULER_SERVICE)).schedule(job);
            status.setText(result == JobScheduler.RESULT_SUCCESS
                    ? "Monitoring enabled. Android will check approximately every 30 minutes."
                    : "Android could not schedule monitoring. Check battery restrictions.");
            Toast.makeText(this, "Monitoring scheduled", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not securely save the session: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void stopMonitoring() {
        ((JobScheduler) getSystemService(Context.JOB_SCHEDULER_SERVICE)).cancel(JOB_ID);
        SecureStore.remove(this, "session_cookie");
        status.setText("Monitoring stopped.");
        Toast.makeText(this, "Monitoring stopped", Toast.LENGTH_SHORT).show();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel("college_changes", "College changes", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Alerts when the monitored college notification page changes");
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack(); else super.onBackPressed();
    }
}
