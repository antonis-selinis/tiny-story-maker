package io.github.antonisselinis.tinystory;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Shows the page packed in the app's assets and saves the videos it makes. */
public class MainActivity extends Activity {
    // Reserved by Google for in-app content. HTTPS is what makes the video encoder available.
    private static final String HOST = "appassets.androidplatform.net";
    private static final int PICK = 1;

    private static long lastStop;
    private WebView web;
    private ValueCallback<Uri[]> picking;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.ground));
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.ground));
        root.addView(web);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, all) -> {
                Insets i = all.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            });
        }

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        web.setWebViewClient(new Pages());
        web.setWebChromeClient(new Chooser());
        web.loadUrl("https://" + HOST + "/index.html");
    }

    /** Serves the app's own files and refuses everything else. */
    private class Pages extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            String scheme = u.getScheme();
            if ("blob".equals(scheme) || "data".equals(scheme)) return null;
            String path = u.getPath();
            if (HOST.equals(u.getHost()) && path != null && path.length() > 1) {
                String type = path.endsWith(".html") ? "text/html"
                        : path.endsWith(".css") ? "text/css" : "text/javascript";
                try {
                    return new WebResourceResponse(type, "utf-8", getAssets().open(path.substring(1)));
                } catch (IOException e) {
                    // Falls through to "not found".
                }
            }
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null,
                    new ByteArrayInputStream(new byte[0]));
        }

        /** If Android stops the page, open it again; the project is saved. Twice in a minute means give up. */
        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            long now = SystemClock.elapsedRealtime();
            if (lastStop != 0 && now - lastStop < 60_000) {
                Toast.makeText(MainActivity.this, R.string.page_stopped, Toast.LENGTH_LONG).show();
                finish();
            } else {
                recreate();
            }
            lastStop = now;
            return true;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            return !HOST.equals(r.getUrl().getHost());
        }
    }

    /** Opens the system file picker for pictures and music. */
    private class Chooser extends WebChromeClient {
        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (picking != null) picking.onReceiveValue(null);
            picking = cb;
            String[] accept = p.getAcceptTypes();
            Intent i = new Intent(Intent.ACTION_GET_CONTENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(accept.length > 0 && !accept[0].isEmpty() ? accept[0] : "*/*")
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
            try {
                startActivityForResult(i, PICK);
            } catch (ActivityNotFoundException e) {
                picking = null;
                return false;
            }
            return true;
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK || picking == null) return;
        Uri[] uris = null;
        if (result == RESULT_OK && data != null) {
            ClipData clip = data.getClipData();
            if (clip != null) {
                uris = new Uri[clip.getItemCount()];
                for (int i = 0; i < uris.length; i++) uris[i] = clip.getItemAt(i).getUri();
            } else if (data.getData() != null) {
                uris = new Uri[]{data.getData()};
            }
        }
        picking.onReceiveValue(uris);
        picking = null;
    }

    /** What the page can ask of the phone. The page sends a video in base64 pieces. */
    private class Bridge {
        private Uri file;
        private OutputStream out;

        @JavascriptInterface
        public synchronized boolean begin(String name) {
            drop();
            ContentValues v = new ContentValues();
            v.put(MediaStore.Video.Media.DISPLAY_NAME, name.replaceAll("[^A-Za-z0-9._-]", "_"));
            v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            v.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Tiny Story");
            v.put(MediaStore.Video.Media.IS_PENDING, 1);
            try {
                file = getContentResolver().insert(
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
                if (file == null) return false;
                out = getContentResolver().openOutputStream(file);
                if (out != null) return true;
            } catch (IOException | RuntimeException e) {
                // Falls through.
            }
            drop();
            return false;
        }

        @JavascriptInterface
        public synchronized boolean chunk(String base64) {
            if (out == null) return false;
            try {
                out.write(Base64.decode(base64, Base64.DEFAULT));
                return true;
            } catch (IOException | IllegalArgumentException e) {
                drop();
                return false;
            }
        }

        @JavascriptInterface
        public synchronized boolean end() {
            if (out == null) return false;
            try {
                out.close();
                out = null;
                ContentValues v = new ContentValues();
                v.put(MediaStore.Video.Media.IS_PENDING, 0);
                getContentResolver().update(file, v, null, null);
                return true;
            } catch (IOException | RuntimeException e) {
                drop();
                return false;
            }
        }

        /** Removes a half-written file; a finished one is left alone. */
        private void drop() {
            if (out == null) return;
            try {
                out.close();
            } catch (IOException ignored) {
            }
            out = null;
            getContentResolver().delete(file, null, null);
            file = null;
        }

        @JavascriptInterface
        public synchronized void share() {
            if (file == null || out != null) return;
            Intent i = new Intent(Intent.ACTION_SEND).setType("video/mp4")
                    .putExtra(Intent.EXTRA_STREAM, file)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("", file));
            runOnUiThread(() -> startActivity(Intent.createChooser(i, null)));
        }

        /** Keeps the screen on while a video is being made. */
        @JavascriptInterface
        public void awake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
