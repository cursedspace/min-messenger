package com.example.messenger.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppInfoTest {
    @Test
    void greetingUsesName() {
        assertEquals("Здравствуйте, Аня", AppInfo.greeting(" Аня "));
    }

    @Test
    void greetingWithoutName() {
        assertEquals("Здравствуйте", AppInfo.greeting("  "));
    }
}
