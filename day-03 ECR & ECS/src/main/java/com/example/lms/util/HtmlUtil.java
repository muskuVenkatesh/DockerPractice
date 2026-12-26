package com.example.lms.util;

import jakarta.servlet.http.HttpSession;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class HtmlUtil {
    public static final String SESSION_STUDENT_ID = "activeStudentId";
    public static final String DEFAULT_STUDENT_ID = "stu-1";

    private HtmlUtil() {
    }

    public static String esc(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public static String getActiveStudentId(HttpSession session) {
        if (session == null) {
            return DEFAULT_STUDENT_ID;
        }
        Object value = session.getAttribute(SESSION_STUDENT_ID);
        if (value instanceof String id && !id.isBlank()) {
            return id;
        }
        return DEFAULT_STUDENT_ID;
    }

    public static int parseInt(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String encodeParam(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
