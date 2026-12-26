package com.example.webapp;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.Instant;

public class HelloServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");

        String name = req.getParameter("name");
        String greeting = buildGreeting(name);

        try (PrintWriter out = resp.getWriter()) {
            out.println("<!DOCTYPE html>");
            out.println("<html lang=\"en\">");
            out.println("<head><meta charset=\"UTF-8\"><title>Hello Servlet</title></head>");
            out.println("<body style=\"font-family: sans-serif; padding: 2rem;\">");
            out.println("<h1>" + escapeHtml(greeting) + "</h1>");
            out.println("<p>Served by <strong>HelloServlet</strong> running on Apache Tomcat.</p>");
            out.println("<p>Server time (UTC): " + Instant.now() + "</p>");
            out.println("<p><a href=\"" + req.getContextPath() + "/\">Back to Home</a></p>");
            out.println("</body>");
            out.println("</html>");
        }
    }

    public static String buildGreeting(String name) {
        if (name == null || name.isBlank()) {
            return "Hello, World!";
        }
        return "Hello, " + name.trim() + "!";
    }

    private static String escapeHtml(String input) {
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
