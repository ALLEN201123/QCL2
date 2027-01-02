package com.qcl.launcher.launcher.starling;


import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.IOException;
import java.util.zip.ZipFile;

import static com.qcl.launcher.launcher.starling.StarlingCatalog.*;
import static com.qcl.launcher.launcher.starling.StarlingTrust.*;

/** Narrow, signed Android interop. No access to private folders, tokens, or the game process. */
final class StarlingPackage implements StarlingNetwork.Inspector {
    private final Context context;
    private final PackageManager pm;
    private static final int FLAGS = PackageManager.GET_ACTIVITIES | (Build.VERSION.SDK_INT >= 28
            ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES);
    static final String ENTRY = ACTIVITY_PREFIX + "StarlingActivity";
    private static final String RECEIVE = ACTIVITY_PREFIX + "LauncherActivity";
    private static final String DIAGNOSTICS = ACTIVITY_PREFIX + "DiagnosticsActivity";

    StarlingPackage(Context context) {
        this.context = context.getApplicationContext();
        pm = context.getPackageManager();
    }

    File directory() { return new File(context.getCacheDir(), "starling/packages"); }

    private boolean signed(Source source, PackageInfo info) {
        if (info == null || info.applicationInfo == null) return false;
        Signature[] signatures;
        if (Build.VERSION.SDK_INT >= 28) {
            signatures = info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
        } else {
            signatures = info.signatures;
        }
        return signatures != null && signatures.length == 1
                && accepts(source, info.packageName, hex(sha256().digest(signatures[0].toByteArray())));
    }

    private static boolean exports(PackageInfo info, String name) {
        if (info.activities == null || !info.applicationInfo.enabled) return false;
        for (ActivityInfo a : info.activities) {
            if (a.enabled && a.exported && name.equals(a.name)) return true;
        }
        return false;
    }

    PackageInfo installed(Source s) {
        PackageInfo local;
        try {
            local = pm.getPackageInfo(packageName(s), FLAGS);
        } catch (PackageManager.NameNotFoundException missing) {
            return null;
        }
        if (!signed(s, local) || !exports(local, ENTRY)) throw new SecurityException("Untrusted Starling");
        return local;
    }

    private static long code(PackageInfo p) {
        return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
    }

    @Override public void check(File apk, Release release) throws IOException {
        try {
            PackageInfo candidate = pm.getPackageArchiveInfo(apk.getAbsolutePath(), FLAGS);
            PackageInfo old = installed(release.source);
            if (!signed(release.source, candidate) || !exports(candidate, ENTRY)
                    || candidate.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT
                    || !release.abi.equals(release.source.abi(Build.SUPPORTED_ABIS)))
                throw new IOException("Package");
            if (old != null && code(old) > code(candidate)) throw new IOException("Downgrade");
            try (ZipFile zip = new ZipFile(apk)) {
                String lib = "lib/" + release.abi + "/";
                if (zip.getEntry(lib + "libsunrise_android.so") == null &&
                        zip.getEntry(lib + "libhorizon_android.so") == null) throw new IOException("ABI");
            }
        } catch (RuntimeException malformed) {
            throw new IOException("Package");
        }
    }

    boolean installerAllowed() {
        return Build.VERSION.SDK_INT >= 26 && pm.canRequestPackageInstalls();
    }

    Intent installation(File file) {
        if (!installerAllowed()) return new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + context.getPackageName()));
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".starling.files", file);
        // QCL's legacy control-layout importer accepts application/* via ACTION_VIEW.
        // Resolve the system installer explicitly so the APK can never be handed to that importer.
        for (String action : new String[]{Intent.ACTION_INSTALL_PACKAGE, Intent.ACTION_VIEW}) {
            Intent intent = new Intent(action).setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            for (ResolveInfo handler : pm.queryIntentActivities(intent,
                    PackageManager.GET_RESOLVED_FILTER | PackageManager.MATCH_DEFAULT_ONLY | PackageManager.MATCH_SYSTEM_ONLY)) {
                ActivityInfo a = handler.activityInfo;
                if (a == null || !a.exported || !a.enabled || a.packageName.equals(context.getPackageName())) continue;
                if (Intent.ACTION_VIEW.equals(action) && !handlesPackage(handler)) continue;
                return intent.setClassName(a.packageName, a.name);
            }
        }
        throw new android.content.ActivityNotFoundException("No system APK installer");
    }

    private static boolean handlesPackage(ResolveInfo item) {
        // On OEMs without INSTALL_PACKAGE, refuse a catch-all file viewer.
        if (item.filter == null) return false;
        for (int i = 0; i < item.filter.countDataTypes(); i++) {
            if ("application/vnd.android.package-archive".equals(item.filter.getDataType(i))) return true;
        }
        return false;
    }

    private Intent target(Source source, String name, String action) {
        PackageInfo local = installed(source);
        if (local == null || !exports(local, name)) throw new SecurityException("Missing entry point");
        return new Intent(action).setComponent(new ComponentName(local.packageName, name));
    }

    Intent launch(Source s) {
        // Go through the launcher alias: it handles interrupted startup and existing sessions.
        return target(s, ENTRY, Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    Intent diagnostics(Source s) {
        return target(s, DIAGNOSTICS, Intent.ACTION_VIEW);
    }

    Intent documents(Source s) {
        if (installed(s) == null) throw new SecurityException("Missing provider");
        Uri root = DocumentsContract.buildRootUri(packageName(s) + ".documents", "starling");
        return new Intent(Intent.ACTION_VIEW).setDataAndType(root, DocumentsContract.Root.MIME_TYPE_ITEM);
    }

    Intent pick(Source source, boolean gameDirectory) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        if (gameDirectory && Build.VERSION.SDK_INT >= 26) {
            i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                    DocumentsContract.buildDocumentUri(packageName(source) + ".documents", "starling"));
        }
        return i;
    }

    Intent handOff(Source s, Uri uri, boolean share) {
        if (uri == null || !"content".equals(uri.getScheme()) || uri.getAuthority() == null
                || uri.getAuthority().startsWith(context.getPackageName() + "."))
            throw new SecurityException("Expected one external document");
        Intent i = target(s, RECEIVE, share ? Intent.ACTION_SEND : Intent.ACTION_VIEW);
        if (share) {
            i.setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, uri);
            i.setClipData(ClipData.newRawUri("Starling", uri));
        } else {
            i.setDataAndType(uri, "application/octet-stream");
        }
        return i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }
}
