package app.smartworkforce;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final String APP_URL = "https://elsharaey.github.io/smart-workforce/";
    private static final String APP_HOST = "elsharaey.github.io";
    private static final String CHANNEL_ID = "smart_workforce_requests";
    private static final String EXTRA_OPEN_REQUESTS = "open_requests";
    private static final int REQ_NOTIF = 1001;

    private WebView webView;
    private boolean pendingOpenRequests = false;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        createNotificationChannel();
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_OPEN_REQUESTS, false)) {
            pendingOpenRequests = true;
        }

        webView = new WebView(this);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setUserAgentString(s.getUserAgentString() + " SmartWorkforceAndroid/1.0");

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidApp");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost();
                if (host != null && host.equalsIgnoreCase(APP_HOST)) {
                    return false;
                }
                if ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {}
                    return true;
                }
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (pendingOpenRequests && url != null && url.startsWith(APP_URL)) {
                    pendingOpenRequests = false;
                    view.evaluateJavascript("if(window.__openRequests)window.__openRequests();", null);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    showOfflinePage(view);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("قوى العمل")
                        .setMessage(message)
                        .setPositiveButton("حسنًا", (d, w) -> result.confirm())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("تأكيد")
                        .setMessage(message)
                        .setPositiveButton("موافق", (d, w) -> result.confirm())
                        .setNegativeButton("إلغاء", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
                EditText input = new EditText(MainActivity.this);
                input.setText(defaultValue == null ? "" : defaultValue);
                int pad = (int) (18 * getResources().getDisplayMetrics().density);
                input.setPadding(pad, pad / 2, pad, pad / 2);
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("قوى العمل")
                        .setMessage(message)
                        .setView(input)
                        .setPositiveButton("حسنًا", (d, w) -> result.confirm(input.getText().toString()))
                        .setNegativeButton("إلغاء", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }
        });

        webView.loadUrl(pendingOpenRequests ? APP_URL + "#req" : APP_URL);
        requestNotifPermissionIfNeeded();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra(EXTRA_OPEN_REQUESTS, false)) {
            if (webView != null) {
                webView.evaluateJavascript("if(window.__openRequests)window.__openRequests();", null);
            } else {
                pendingOpenRequests = true;
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private void showOfflinePage(WebView view) {
        String html = "<!DOCTYPE html><html lang='ar' dir='rtl'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{margin:0;background:#edf2f4;color:#12262b;font:16px/1.6 Tahoma,sans-serif;"
                + "display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px;text-align:center}"
                + ".card{background:#fff;border:1px solid #d3dee1;border-radius:14px;padding:24px;max-width:340px;width:100%}"
                + "h2{margin:0 0 8px;color:#0f5c6e}p{color:#5d7479;margin:0 0 18px}"
                + "button{background:#0f5c6e;color:#fff;border:0;border-radius:8px;padding:12px 22px;font:600 15px Tahoma,sans-serif;width:100%}</style>"
                + "</head><body><div class='card'><h2>لا يوجد اتصال بالإنترنت</h2>"
                + "<p>تأكد من اتصالك بالإنترنت ثم حاول مرة أخرى.</p>"
                + "<button onclick=\"location.replace('" + APP_URL + "')\">إعادة المحاولة</button></div></body></html>";
        view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "طلبات الإجازات والأذونات",
                    NotificationManager.IMPORTANCE_HIGH
            );
            ch.setDescription("تنبيهات فورية عند إرسال موظف طلب إجازة أو إذن جديد");
            ch.enableVibration(true);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(ch);
            }
        }
    }

    private boolean hasNotifPerm() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private void requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm()) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF && webView != null) {
            webView.evaluateJavascript("if(typeof render==='function')render();", null);
        }
    }

    private void showNativeNotification(String title, String body, String tag) {
        if (!hasNotifPerm()) return;
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra(EXTRA_OPEN_REQUESTS, true);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent, flags);

        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        nb.setSmallIcon(R.drawable.ic_stat_notify)
                .setContentTitle(title == null ? "قوى العمل" : title)
                .setContentText(body == null ? "" : body)
                .setStyle(new Notification.BigTextStyle().bigText(body == null ? "" : body))
                .setAutoCancel(true)
                .setContentIntent(pi);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            nb.setPriority(Notification.PRIORITY_HIGH);
            nb.setDefaults(Notification.DEFAULT_ALL);
        }

        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            int id = (tag == null || tag.isEmpty()) ? (int) (System.currentTimeMillis() & 0x7fffffff) : tag.hashCode();
            nm.notify(id, nb.build());
        }
    }

    private void saveFileToDownloads(String fileName, String mimeType, String content) {
        String safeName = (fileName == null || fileName.trim().isEmpty()) ? "report.csv" : fileName.replaceAll("[\\\\/:*?\"<>|]", "_");
        String safeMime = (mimeType == null || mimeType.trim().isEmpty()) ? "text/csv" : mimeType;
        byte[] bytes = (content == null ? "" : content).getBytes(StandardCharsets.UTF_8);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, safeName);
                values.put(MediaStore.Downloads.MIME_TYPE, safeMime);
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new Exception("insert failed");
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new Exception("stream null");
                    os.write(bytes);
                }
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, safeName);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(bytes);
                }
            }
            Toast.makeText(this, "تم حفظ الملف في التنزيلات: " + safeName, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "تعذر حفظ الملف: " + safeName, Toast.LENGTH_LONG).show();
        }
    }

    private void startPrintJob() {
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (pm == null || webView == null) {
            Toast.makeText(this, "الطباعة غير متاحة على هذا الجهاز", Toast.LENGTH_SHORT).show();
            return;
        }
        PrintDocumentAdapter adapter = webView.createPrintDocumentAdapter("قوى العمل - الجدول الأسبوعي");
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                .build();
        pm.print("قوى العمل - الجدول الأسبوعي", adapter, attrs);
    }

    private class AndroidBridge {
        @JavascriptInterface
        public boolean isNative() {
            return true;
        }

        @JavascriptInterface
        public boolean hasNotificationPermission() {
            return hasNotifPerm();
        }

        @JavascriptInterface
        public void requestNotificationPermission() {
            runOnUiThread(MainActivity.this::requestNotifPermissionIfNeeded);
        }

        @JavascriptInterface
        public void notify(String title, String body, String tag) {
            runOnUiThread(() -> showNativeNotification(title, body, tag));
        }

        @JavascriptInterface
        public void saveFile(String fileName, String mimeType, String content) {
            runOnUiThread(() -> saveFileToDownloads(fileName, mimeType, content));
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(MainActivity.this::startPrintJob);
        }
    }
}
