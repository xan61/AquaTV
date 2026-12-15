package dev.aquatv.launcher;

import java.net.URI;
import java.util.Locale;

/** Validate the address without resolving DNS or modifying credentials/query. */
final class StreamUrl {
    static String scheme(String text) {
        if (text == null) return "";
        int i = text.indexOf(':');
        return i > 0 ? text.substring(0,i).toLowerCase(Locale.ROOT) : "";
    }
    static boolean valid(String text) {
        if (text == null || text.isEmpty() || text.length() > 4096) return false;
        try {
            URI u = new URI(text);
            String s = scheme(text);
            if (!(s.equals("udp") || s.equals("rtp") || s.equals("rtsp") || s.equals("rtsps") || s.equals("http") || s.equals("https"))) return false;
            if (u.getHost() == null || u.getHost().isEmpty() || u.getFragment() != null) return false;
            int port = u.getPort();
            if (port == 0 || port > 65535) return false;
            if (u.getRawAuthority().endsWith(":")) return false;
            if (s.equals("udp") || s.equals("rtp")) {
                if (port < 1 || (u.getRawUserInfo() != null && !u.getRawUserInfo().isEmpty())) return false;
                if (u.getRawPath() != null && !u.getRawPath().isEmpty()) return false;
            }
            return true;
        } catch (Exception e) { return false; }
    }
}
