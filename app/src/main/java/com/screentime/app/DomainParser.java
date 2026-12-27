package com.screentime.app;

import java.net.URI;
import java.util.Locale;

/** Extract only the host of a visible, committed web address. Never return a path or query. */
public final class DomainParser {
    private DomainParser() {}
    public static String fromAddress(String address) {
        if (address == null) return null;
        String input = address.trim();
        if (input.isEmpty() || input.length() > 4096 || input.matches(".*\\s.*")) return null;
        if (!input.contains("://")) input = "https://" + input;
        try {
            URI uri = new URI(input);
            String scheme = uri.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) return null;
            if (uri.getUserInfo() != null) return null;
            String host = uri.getHost();
            if (host == null) return null;
            host = host.toLowerCase(Locale.ROOT);
            if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
            // No local hosts, IP addresses, browser-internal pages, or search strings.
            if (!host.matches("(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]{1,62}")) return null;
            return host;
        } catch (Exception ignored) {
            return null;
        }
    }
}
