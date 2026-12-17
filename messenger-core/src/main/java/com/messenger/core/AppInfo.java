package com.example.messenger.core;

public final class AppInfo {
    public static final String NAME = "MIN";

    private AppInfo() {
    }

    public static String greeting(String name) {
        if (name == null || name.isBlank()) {
            return "Здравствуйте";
        }
        return "Здравствуйте, " + name.trim();
    }
}
