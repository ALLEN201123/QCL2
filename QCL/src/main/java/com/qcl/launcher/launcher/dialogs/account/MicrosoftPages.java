package com.qcl.launcher.launcher.dialogs.account;

import java.net.URI;
import java.util.Locale;

/** Only Microsoft-operated HTTPS account pages. No custom schemes or implicit intent redirects. */
final class MicrosoftPages {
    static String host(String url) {
        if (url == null || url.length() > 16384 || url.indexOf('\\') >= 0) return null;
        try {
            URI u = URI.create(url);
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getRawUserInfo() != null
                    || u.getPort() != -1 || !u.getHost().equalsIgnoreCase(u.getRawAuthority())) return null;
            String name = u.getHost().toLowerCase(Locale.ROOT);
            switch (name) {
                case "microsoft.com":
                case "www.microsoft.com":
                    return "/link".equals(u.getPath()) || "/devicelogin".equals(u.getPath()) ? name : null;
                case "login.microsoftonline.com":
                case "login.microsoft.com":
                case "login.live.com":
                case "account.live.com":
                case "account.microsoft.com":
                case "signup.live.com":
                case "consent.live.com":
                    return name;
                default:
                    return null;
            }
        } catch (IllegalArgumentException unsafe) {
            return null;
        }
    }

    private MicrosoftPages() {}
}
