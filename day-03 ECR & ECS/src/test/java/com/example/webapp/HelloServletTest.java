package com.example.webapp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HelloServletTest {

    @Test
    void returnsDefaultGreetingWhenNameIsMissing() {
        assertEquals("Hello, World!", HelloServlet.buildGreeting(null));
        assertEquals("Hello, World!", HelloServlet.buildGreeting("   "));
    }

    @Test
    void returnsPersonalizedGreetingWhenNameIsProvided() {
        assertEquals("Hello, Venkatesh!", HelloServlet.buildGreeting(" Venkatesh "));
    }
}
