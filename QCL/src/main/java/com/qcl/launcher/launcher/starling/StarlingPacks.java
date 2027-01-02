package com.qcl.launcher.launcher.starling;


import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import java.io.*;
import java.util.UUID;

import static com.qcl.launcher.launcher.starling.StarlingCatalog.Source;
import static com.qcl.launcher.launcher.starling.StarlingTrust.packageName;

/** Direct resource-pack option when the receiving launcher defers inbox processing until Play.
 * Starling's own provider creates a new file. The folder grant is temporary and never persisted. */
final class StarlingPacks {
    private static final String FOLDER = "starling/resourcepacks";

    private static String authority(Source s) {
        return packageName(s) + ".documents";
    }

    static Intent destination(Source s) {
        return new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                        DocumentsContract.buildDocumentUri(authority(s), FOLDER))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
    }

    static boolean accepts(Source s, Uri tree) {
        return tree != null && "content".equals(tree.getScheme()) && authority(s).equals(tree.getAuthority())
                && tree.getQuery() == null && tree.getFragment() == null
                && DocumentsContract.isTreeUri(tree) && FOLDER.equals(DocumentsContract.getTreeDocumentId(tree));
    }

    private static boolean child(Uri uri, Source s) {
        if (uri == null || !authority(s).equals(uri.getAuthority()) || !"content".equals(uri.getScheme())) return false;
        String id = DocumentsContract.getDocumentId(uri);
        return id.startsWith(FOLDER + "/") && id.indexOf('/', FOLDER.length() + 1) == -1;
    }

    private static String title(ContentResolver r, Uri file) throws IOException {
        try (Cursor c = r.query(file, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String name = StarlingZip.name(c.getString(0));
                if (name != null) return name;
            }
        }
        throw new IOException("ZIP name");
    }

    static void copy(Context context, StarlingPackage bridge, Source s, Uri file, Uri tree) throws IOException {
        if (bridge.installed(s) == null || !accepts(s, tree) || file == null ||
                !"content".equals(file.getScheme()) || file.getAuthority() == null ||
                file.getAuthority().startsWith(context.getPackageName() + "."))
            throw new IOException("Folder");
        android.content.pm.ProviderInfo provider = context.getPackageManager().resolveContentProvider(authority(s), 0);
        if (provider == null || !packageName(s).equals(provider.packageName))
            throw new IOException("Missing provider");
        ContentResolver r = context.getContentResolver();
        String name = title(r, file);
        Uri dir = DocumentsContract.buildDocumentUriUsingTree(tree, FOLDER);
        File local = File.createTempFile("pack-", ".zip", context.getCacheDir());
        Uri created = null;
        boolean success = false;
        try {
            String sum;
            try (InputStream in = r.openInputStream(file); OutputStream out = new FileOutputStream(local)) {
                sum = StarlingZip.copy(in, out);
            }
            StarlingZip.inspect(local);
            StarlingZip.check();
            created = DocumentsContract.createDocument(r, dir, "application/octet-stream",
                    "qcl-" + UUID.randomUUID() + ".part");
            if (!child(created, s)) throw new IOException("Create");
            try (InputStream in = new FileInputStream(local); OutputStream out = r.openOutputStream(created, "w")) {
                if (out == null || !sum.equals(StarlingZip.copy(in, out))) throw new IOException("Copy");
            }
            try (InputStream in = r.openInputStream(created)) {
                if (!sum.equals(StarlingZip.copy(in, null))) throw new IOException("Read back");
            }
            StarlingZip.check();
            // GameFolder.rename chooses an unused name or fails; never replace a user's files.
            Uri result = DocumentsContract.renameDocument(r, created, name);
            success = child(result, s);
            if (!success) throw new IOException("Rename");
        } finally {
            if (!local.delete()) local.deleteOnExit();
            if (!success && created != null) {
                try {
                    if (child(created, s)) DocumentsContract.deleteDocument(r, created);
                } catch (Exception ignored) { /* the grant may have been revoked */ }
            }
        }
    }
    private StarlingPacks() {}
}
