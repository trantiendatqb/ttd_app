package vn.ttd.portal;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import java.util.ArrayList;

/**
 * Vỏ ứng dụng cho TTD Portal: mở trang /m của máy chủ trong WebView.
 * Dữ liệu luôn lấy trực tiếp từ /m (cùng CSDL, cùng phiên đăng nhập với bản web).
 * Việc đồng bộ nền + thông báo do SyncJobService đảm nhiệm (gọi m/api.php?a=sync).
 */
public class MainActivity extends Activity {
    static volatile boolean foreground = false;

    private static final int REQ_FILE = 1, REQ_PERM = 2, REQ_NOTIF = 3;

    private SharedPreferences sp;
    private WebView web;
    private ProgressBar bar;
    private String base = "";
    private ValueCallback<Uri[]> filePathCb;
    private PermissionRequest pendingPerm;
    private boolean errorShowing = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("ttd", MODE_PRIVATE);
        getWindow().setStatusBarColor(Color.parseColor("#0f6cbd"));

        FrameLayout root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setVisibility(View.GONE);
        root.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));
        setContentView(root);

        setupWebView();

        base = sp.getString("base", "");
        if (base.isEmpty()) askBase(false); else start();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /* ------------------------------------------------------------ khởi động */
    private void start() {
        restoreCookies();
        scheduleSync();
        askNotifPermission();
        web.loadUrl(base + "/m/");
    }

    private void askBase(final boolean cancelable) {
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setHint("https://ten-mien-cua-ban.vn");
        et.setText(base.isEmpty() ? "https://" : base);
        et.setSelection(et.getText().length());
        AlertDialog.Builder d = new AlertDialog.Builder(this)
                .setTitle("Địa chỉ máy chủ TTD Portal")
                .setMessage("Nhập tên miền của website (không cần gõ /m).")
                .setView(et)
                .setCancelable(cancelable)
                .setPositiveButton("Lưu", (dlg, w) -> {
                    String nb = normalize(et.getText().toString());
                    if (nb.isEmpty() || Uri.parse(nb).getHost() == null) {
                        Toast.makeText(this, "Địa chỉ không hợp lệ", Toast.LENGTH_LONG).show();
                        askBase(cancelable);
                        return;
                    }
                    boolean changed = !nb.equals(base);
                    base = nb;
                    sp.edit().putString("base", base).apply();
                    if (changed) {
                        sp.edit().remove("cookie").putInt("b_mail", -1).putInt("b_chat", -1).putInt("b_notice", -1).apply();
                        CookieManager.getInstance().removeAllCookies(null);
                    }
                    start();
                });
        if (cancelable) d.setNegativeButton("Hủy", null);
        d.show();
    }

    static String normalize(String s) {
        s = s.trim();
        if (s.isEmpty()) return "";
        if (!s.matches("(?i)^https?://.*")) s = "https://" + s;
        s = s.replaceAll("[?#].*$", "");
        s = s.replaceAll("/+$", "");
        s = s.replaceAll("(?i)/m(/index\\.php)?$", "");
        s = s.replaceAll("/+$", "");
        return s;
    }

    /* ------------------------------------------------------------ WebView */
    private void setupWebView() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUserAgentString(s.getUserAgentString() + " TTDMobileApp/1.0");

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                return handleUrl(req.getUrl());
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                errorShowing = false;
                saveCookies();
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) showError(String.valueOf(err.getDescription()));
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                bar.setProgress(p);
                bar.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (filePathCb != null) filePathCb.onReceiveValue(null);
                filePathCb = cb;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                } catch (ActivityNotFoundException e) {
                    filePathCb = null;
                    return false;
                }
                return true;
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> askMediaPermission(request));
            }
        });

        web.setDownloadListener((url, ua, cd, mime, len) -> {
            try {
                DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
                String ck = CookieManager.getInstance().getCookie(url);
                if (ck != null) r.addRequestHeader("Cookie", ck);
                r.addRequestHeader("User-Agent", ua);
                if (mime != null && !mime.isEmpty()) r.setMimeType(mime);
                String name = URLUtil.guessFileName(url, cd, mime);
                r.setTitle(name);
                r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
                Toast.makeText(this, "Đang tải: " + name, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                openExternal(Uri.parse(url));
            }
        });
    }

    private boolean handleUrl(Uri u) {
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
        if (scheme.equals("http") || scheme.equals("https")) {
            String host = Uri.parse(base).getHost();
            if (host != null && host.equalsIgnoreCase(u.getHost())) return false; // cùng máy chủ: mở trong app
            openExternal(u);
            return true;
        }
        if (scheme.equals("about") || scheme.equals("blob") || scheme.equals("data") || scheme.equals("javascript")) return false;
        openExternal(u);
        return true;
    }

    private void openExternal(Uri u) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (Exception e) {
            Toast.makeText(this, "Không có ứng dụng để mở liên kết này", Toast.LENGTH_SHORT).show();
        }
    }

    private void showError(String msg) {
        if (errorShowing || isFinishing()) return;
        errorShowing = true;
        new AlertDialog.Builder(this)
                .setTitle("Không kết nối được máy chủ")
                .setMessage(msg + "\n\n" + base + "/m/")
                .setCancelable(false)
                .setPositiveButton("Thử lại", (d, w) -> { errorShowing = false; web.loadUrl(base + "/m/"); })
                .setNeutralButton("Đổi máy chủ", (d, w) -> { errorShowing = false; askBase(true); })
                .setNegativeButton("Đóng", (d, w) -> errorShowing = false)
                .show();
    }

    /* ------------------------------------------------------------ cookie / phiên */
    // Cookie phiên PHP là "session cookie" (lifetime = 0) nên WebView bỏ khi app bị tắt hẳn.
    // Lưu lại và nạp lại để không phải đăng nhập mỗi lần mở app (hết hạn do máy chủ thì vẫn phải đăng nhập lại).
    private void saveCookies() {
        if (base.isEmpty()) return;
        CookieManager cm = CookieManager.getInstance();
        cm.flush();
        String c = cm.getCookie(base);
        SharedPreferences.Editor e = sp.edit();
        if (c != null && !c.isEmpty()) e.putString("cookie", c); else e.remove("cookie");
        e.apply();
    }

    private void restoreCookies() {
        String saved = sp.getString("cookie", "");
        CookieManager cm = CookieManager.getInstance();
        String cur = cm.getCookie(base);
        if (!saved.isEmpty() && (cur == null || cur.isEmpty())) {
            boolean https = base.startsWith("https");
            for (String pair : saved.split(";\\s*")) {
                if (pair.contains("=")) {
                    cm.setCookie(base + "/", pair + "; Path=/; Max-Age=2592000" + (https ? "; Secure" : ""));
                }
            }
            cm.flush();
        }
    }

    /* ------------------------------------------------------------ đồng bộ nền */
    private void scheduleSync() {
        JobScheduler js = (JobScheduler) getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null || js.getPendingJob(1) != null) return;
        JobInfo ji = new JobInfo.Builder(1, new ComponentName(this, SyncJobService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build();
        js.schedule(ji);
    }

    private void askNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !sp.getBoolean("askedNotif", false)) {
            sp.edit().putBoolean("askedNotif", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    /* ------------------------------------------------------------ quyền camera / micro (họp, gọi) */
    private void askMediaPermission(PermissionRequest r) {
        ArrayList<String> need = new ArrayList<>();
        for (String res : r.getResources()) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)) need.add(Manifest.permission.CAMERA);
            else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)) need.add(Manifest.permission.RECORD_AUDIO);
        }
        boolean all = true;
        for (String p : need) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) all = false;
        if (all) { r.grant(r.getResources()); return; }
        if (pendingPerm != null) pendingPerm.deny();
        pendingPerm = r;
        requestPermissions(need.toArray(new String[0]), REQ_PERM);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_PERM && pendingPerm != null) {
            boolean ok = results.length > 0;
            for (int r : results) if (r != PackageManager.PERMISSION_GRANTED) ok = false;
            if (ok) pendingPerm.grant(pendingPerm.getResources()); else pendingPerm.deny();
            pendingPerm = null;
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_FILE && filePathCb != null) {
            filePathCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            filePathCb = null;
        }
    }

    /* ------------------------------------------------------------ vòng đời */
    @Override protected void onResume() { super.onResume(); foreground = true; web.onResume(); }
    @Override protected void onPause() { foreground = false; saveCookies(); web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { foreground = false; web.destroy(); super.onDestroy(); }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
