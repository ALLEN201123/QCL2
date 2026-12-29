package com.qcl.launcher.launcher.download.game;

import java.util.regex.Pattern;

/**
 * QCL-CE / WEEB123321 VersionKind, blob 04533a3e. QCL 2: numeric appearance is
 * only a fallback for missing metadata. Never reclassify a pre-release as stable.
 */
public final class VersionKind {

    /** 正式版的版本号形状：纯数字 + 点，至少两段（1.5 / 1.12.2 / 26.1.1）。 */
    private static final Pattern RELEASE_ID = Pattern.compile("^\\d+\\.\\d+(\\.\\d+)?$");

    private VersionKind() {
    }

    /** id 的形状像不像正式版（不看 type 字段）。 */
    public static boolean looksLikeRelease(String id) {
        return id != null && RELEASE_ID.matcher(id).matches();
    }

    public static String classify(String id, String type, boolean april) {
        if (april) return "april";
        if (type != null && !type.trim().isEmpty()) return type;
        return looksLikeRelease(id) ? "release" : "unknown";
    }
}
