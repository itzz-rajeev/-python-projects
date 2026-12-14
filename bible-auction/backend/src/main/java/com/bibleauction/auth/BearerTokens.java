package com.bibleauction.auth;

public final class BearerTokens {
    private static final String PREFIX = "Bearer ";

    private BearerTokens() {
    }

    public static String strip(String header) {
        if (header == null || !header.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return null;
        }
        return header.substring(PREFIX.length()).trim();
    }
}
