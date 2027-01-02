package com.qcl.launcher.launcher.dialogs.account;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.PersistableBundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.qcl.launcher.R;
import com.qcl.launcher.auth.Account;
import com.qcl.launcher.auth.microsoft.Msa;
import com.qcl.launcher.auth.microsoft.MsaDeviceCode;

import java.util.Locale;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Device grant and Microsoft-hosted sign-in are separate: the page never receives the device
 * token. There are no JavaScript bridges, form injection, TLS exceptions or account fields in QCL.
 */
final class DeviceCodeLoginDialog implements View.OnAttachStateChangeListener {
    private final Activity a;
    private final String client;
    private final AddMicrosoftAccountDialog.OnMicrosoftAccountAddListener listener;
    private volatile boolean closed;
    private Dialog dialog;
    private Thread worker;
    private LinearLayout page;
    private TextView code, countdown, address, status, origin;
    private Button copy, external, again, reopen;
    private ProgressBar spinner;
    private WebView web;
    private MsaDeviceCode.DeviceCode pending;
    // Never reload a page automatically: the user could be completing a sign-in.
    private final Runnable stalled = () -> {
        if (!closed && web != null && pending != null && pending.remainingMillis() > 0)
            reopen.setVisibility(View.VISIBLE);
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (closed || pending == null) return;
            long left = (pending.remainingMillis() + 999) / 1000;
            countdown.setText(a.getString(R.string.q2m_count,
                    String.format(Locale.ROOT, "%d:%02d", left / 60, left % 60)));
            if (left > 0) countdown.postDelayed(this, 1000);
        }
    };

    DeviceCodeLoginDialog(Activity a, String client, AddMicrosoftAccountDialog.OnMicrosoftAccountAddListener listener) {
        this.a = a;
        this.client = client;
        this.listener = listener;
    }

    private int dp(int n) { return Math.round(n * a.getResources().getDisplayMetrics().density); }

    private TextView label(LinearLayout parent, int size, int color) {
        TextView t = new TextView(a);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(dp(3),dp(3),dp(3),dp(3));
        t.setSaveEnabled(false);
        parent.addView(t,MATCH_PARENT,WRAP_CONTENT);
        return t;
    }

    private Button button(LinearLayout parent, int resource, boolean primary) {
        Button b = new Button(a);
        b.setText(resource);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(primary ? 0xff0b3032 : 0xffebfafa);
        b.setStateListAnimator(null);
        b.setBackgroundResource(primary ? R.drawable.q2_launch : R.drawable.q2_minor);
        b.setFilterTouchesWhenObscured(true);
        b.setPadding(dp(8),dp(6),dp(8),dp(6));
        b.setMinHeight(dp(46));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(6);
        parent.addView(b, params);
        return b;
    }

    void show() {
        if (a.isFinishing() || a.isDestroyed()) return;
        dialog = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
        Window window = dialog.getWindow();
        window.requestFeature(Window.FEATURE_NO_TITLE);
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(d -> stop());
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundResource(R.drawable.q2_tile);
        row.setPadding(dp(10),dp(10),dp(10),dp(10));
        ScrollView side = new ScrollView(a);
        LinearLayout stack = new LinearLayout(a);
        stack.setOrientation(LinearLayout.VERTICAL);
        stack.setPadding(dp(5),dp(3),dp(13),dp(5));
        side.addView(stack,MATCH_PARENT,WRAP_CONTENT);
        TextView title = label(stack,18,0xfff1ffff);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setText(R.string.q2m_launch);
        code = label(stack,23,0xff8cfcdb);
        code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        code.setSingleLine(true);
        code.setTextIsSelectable(false);
        if (Build.VERSION.SDK_INT >= 26) code.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        countdown = label(stack,12,0xffc3d7dc);
        copy = button(stack,R.string.q2m_copy,true);
        copy.setOnClickListener(v -> copyCode());
        status = label(stack,13,0xffccedec);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        address = label(stack,12,0xff8cfcdb);
        reopen = button(stack,R.string.q2m_page,false);
        reopen.setOnClickListener(v -> openPage(pending));
        external = button(stack,R.string.q2m_external,false);
        external.setOnClickListener(v -> outside());
        again = button(stack,R.string.q2m_later,true);
        again.setOnClickListener(v -> begin());
        button(stack,android.R.string.cancel,false).setOnClickListener(v -> dialog.cancel());
        label(stack,12,0xffffd79d).setText(R.string.q2m_safety);
        row.addView(side,new LinearLayout.LayoutParams(0,MATCH_PARENT, .36f));
        page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setBackgroundResource(R.drawable.q2_host_well);
        origin = label(page,13,0xffb8edda);
        origin.setGravity(Gravity.CENTER);
        origin.setPadding(dp(6),dp(6),dp(6),dp(6));
        spinner = new ProgressBar(a);
        page.addView(spinner,dp(32),dp(32));
        row.addView(page,new LinearLayout.LayoutParams(0,MATCH_PARENT,.64f));
        dialog.setContentView(row);
        dialog.show();
        View root = a.getWindow().getDecorView();
        window.setLayout(Math.min(dp(990), (int)(root.getWidth()*.98f)), (int)(root.getHeight()*.96f));
        root.addOnAttachStateChangeListener(this);
        begin();
    }

    private void begin() {
        if (closed || (worker != null && worker.isAlive())) return;
        hideCode();
        again.setVisibility(View.GONE);
        origin.setText(R.string.q2_msa_start);
        spinner.setVisibility(View.VISIBLE);
        status.setText(R.string.q2m_ms);
        worker = new Thread(this::run,"QCL2-device-login");
        worker.start();
    }

    private void stop() {
        if (closed) return;
        closed = true;
        if (worker != null) worker.interrupt();
        hideCode();
        a.getWindow().getDecorView().removeOnAttachStateChangeListener(this);
    }

    private void hideCode() {
        pending = null;
        countdown.removeCallbacks(tick);
        code.setText("");
        for (View v : new View[]{countdown,code,address,copy,external}) v.setVisibility(View.GONE);
        destroyPage();
    }

    private void destroyPage() {
        page.removeCallbacks(stalled);
        reopen.setVisibility(View.GONE);
        WebView v = web;
        web = null;
        if (v != null) {
            page.removeView(v);
            v.stopLoading();
            v.setWebViewClient(new WebViewClient());
            v.destroy();
        }
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) { stop(); }

    private void post(Runnable action) {
        if (!closed) a.runOnUiThread(() -> {
            if (!closed && !a.isFinishing() && !a.isDestroyed() && dialog.isShowing()) action.run();
        });
    }

    private void message(int res, boolean failed) {
        post(() -> {
            hideCode();
            spinner.setVisibility(failed ? View.GONE : View.VISIBLE);
            status.setText(R.string.q2m_ms);
            origin.setText(res);
            again.setVisibility(failed ? View.VISIBLE : View.GONE);
        });
    }

    private void present(MsaDeviceCode.DeviceCode next) {
        pending = next;
        code.setText(next.userCode);
        address.setText(next.verificationUri);
        status.setText(R.string.q2m_confirm);
        for (View v : new View[]{countdown,code,address,copy,external}) v.setVisibility(View.VISIBLE);
        tick.run();
        openPage(next);
    }

    private void openPage(MsaDeviceCode.DeviceCode next) {
        if (closed || next == null || next != pending || next.remainingMillis() <= 0) return;
        // Reuse the active device grant. Never start a second polling thread.
        destroyPage();
        String host = MicrosoftPages.host(next.verificationUri);
        if (host == null) {
            webError();
            return;
        }
        try {
            origin.setText(host);
            WebView view = new WebView(a);
            web = view;
            view.setSaveEnabled(false);
            view.setFilterTouchesWhenObscured(true);
            WebSettings options = view.getSettings();
            options.setAllowFileAccess(false);
            options.setAllowContentAccess(false);
            options.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            options.setJavaScriptCanOpenWindowsAutomatically(false);
            options.setSupportMultipleWindows(false);
            options.setGeolocationEnabled(false);
            options.setSaveFormData(false);
            options.setCacheMode(WebSettings.LOAD_NO_CACHE);
            options.setDomStorageEnabled(true);
            options.setJavaScriptEnabled(true); // Required by the Microsoft page. No injected script.
            CookieManager.getInstance().setAcceptThirdPartyCookies(view,false);
            view.setDownloadListener((url,agent,name,mime,size) -> {});
            view.setWebViewClient(Build.VERSION.SDK_INT >= 26 ? new ModernClient() : new Client());
            spinner.setVisibility(View.GONE);
            page.addView(view,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
            page.postDelayed(stalled, 25_000);
            view.loadUrl(next.verificationUri);
        } catch (RuntimeException | LinkageError missingWebView) {
            webError();
        }
    }

    private void webError() {
        destroyPage();
        spinner.setVisibility(View.GONE);
        origin.setText(R.string.q2m_webfail);
        if (pending != null) reopen.setVisibility(View.VISIBLE);
    }

    private class Client extends WebViewClient {
        private void reject(WebView v) {
            if (web == v) v.post(() -> { if (web == v) webError(); });
        }
        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            if (!r.isForMainFrame()) return false;
            boolean deny = MicrosoftPages.host(r.getUrl().toString()) == null;
            if (deny) reject(v);
            return deny;
        }
        @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
            boolean deny = MicrosoftPages.host(url) == null;
            if (deny) reject(v);
            return deny;
        }
        @Override public void onPageStarted(WebView v, String url, Bitmap icon) {
            if (web != v) return;
            String host = MicrosoftPages.host(url);
            if (host == null) {
                v.stopLoading();
                reject(v);
            } else origin.setText(host);
        }
        @Override public void onPageCommitVisible(WebView v, String url) {
            if (v == web && MicrosoftPages.host(url) != null) {
                page.removeCallbacks(stalled);
                reopen.setVisibility(View.GONE);
            }
        }
        @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError error) {
            if (r.isForMainFrame()) reject(v);
        }
        @Override public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse error) {
            if (r.isForMainFrame() && error.getStatusCode() >= 400) reject(v);
        }
    }

    @android.annotation.TargetApi(26)
    private final class ModernClient extends Client {
        @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
            if (v == web) {
                page.removeView(v);
                web = null;
                v.destroy();
                webError();
            }
            return true;
        }
    }

    private void outside() {
        if (pending == null) return;
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(pending.verificationUri))
                    .addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException | SecurityException error) {
            Toast.makeText(a,R.string.q2_msa_no_browser,Toast.LENGTH_LONG).show();
        }
    }

    private void copyCode() {
        if (pending == null) return;
        ClipboardManager manager = a.getSystemService(ClipboardManager.class);
        if (manager == null) return;
        ClipData clip = ClipData.newPlainText("Microsoft",pending.userCode);
        if (Build.VERSION.SDK_INT >= 33) {
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE,true);
            clip.getDescription().setExtras(extras);
        }
        manager.setPrimaryClip(clip);
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(a,R.string.q2_msa_copied,Toast.LENGTH_SHORT).show();
    }

    private void run() {
        try {
            MsaDeviceCode flow = new MsaDeviceCode(client);
            MsaDeviceCode.DeviceCode ticket = flow.start();
            if (closed) return;
            post(() -> present(ticket));
            MsaDeviceCode.Tokens tokens = flow.await(ticket);
            if (closed) return;
            message(R.string.q2_msa_profile,false);
            Account account = Msa.account(a.getApplicationContext(),tokens,null);
            post(() -> {
                stop();
                dialog.dismiss();
                listener.onPositive(account);
            });
        } catch (InterruptedException cancelled) {
            Thread.currentThread().interrupt();
        } catch (Msa.NoMinecraftJavaEditionProfileException missing) {
            message(R.string.q2_msa_no_profile,true);
        } catch (MsaDeviceCode.Failure e) {
            switch (e.reason) {
                case APP_ID: message(R.string.q2_msa_denied_id,true); break;
                case EXPIRED: message(R.string.q2_msa_expired,true); break;
                case DENIED: message(R.string.q2_msa_denied,true); break;
                case NO_PROFILE: message(R.string.q2_msa_no_profile,true); break;
                case XBOX: message(R.string.q2m_xbox,true); break;
                case XSTS: message(R.string.q2m_xsts,true); break;
                case MINECRAFT: message(R.string.q2m_mc,true); break;
                case PROFILE: message(R.string.q2m_profile,true); break;
                case NETWORK: message(R.string.q2_msa_network,true); break;
                default: message(R.string.q2_msa_service,true);
            }
        } catch (Exception failure) {
            message(R.string.q2_msa_network,true);
        }
    }
}
