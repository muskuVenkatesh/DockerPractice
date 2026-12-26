<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.example.lms.module.LmsModule" %>
<%@ page import="com.example.lms.util.HtmlUtil" %>
<%@ page import="java.util.List" %>
<%
    String ctx = request.getContextPath();
    int courseCount = (Integer) request.getAttribute("courseCount");
    int lessonCount = (Integer) request.getAttribute("lessonCount");
    int overallProgress = (Integer) request.getAttribute("overallProgress");
    String studentName = (String) request.getAttribute("studentName");
    @SuppressWarnings("unchecked")
    List<LmsModule> modules = (List<LmsModule>) request.getAttribute("modules");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Simple LMS - Learning Management System</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body>
<nav class="navbar">
    <div class="navbar-inner">
        <a class="brand" href="<%= ctx %>/home">Simple<span>LMS</span></a>
        <div class="nav-links">
            <a class="active" href="<%= ctx %>/home">Home</a>
            <a href="<%= ctx %>/student">Student Dashboard</a>
            <a href="<%= ctx %>/admin">Admin Dashboard</a>
        </div>
    </div>
</nav>

<main class="container">
    <section class="hero">
        <h1>Simple Learning Management System</h1>
        <p>Explore courses, read lessons, track student progress, and manage curriculum from the admin dashboard. Built with Java Servlets, JSP, Maven, and an in-memory store (no database required).</p>
        <div class="hero-actions">
            <a class="btn btn-light" href="<%= ctx %>/student">Open Student Dashboard</a>
            <a class="btn btn-outline" style="color:#fff; border-color:rgba(255,255,255,0.5);" href="<%= ctx %>/admin">Open Admin Dashboard</a>
        </div>
    </section>

    <section class="stats-grid">
        <div class="stat-card">
            <div class="stat-label">Total Courses</div>
            <div class="stat-value"><%= courseCount %></div>
        </div>
        <div class="stat-card">
            <div class="stat-label">Total Lessons</div>
            <div class="stat-value"><%= lessonCount %></div>
        </div>
        <div class="stat-card">
            <div class="stat-label"><%= HtmlUtil.esc(studentName) %>'s Progress</div>
            <div class="stat-value"><%= overallProgress %>%</div>
        </div>
        <div class="stat-card">
            <div class="stat-label">Storage Mode</div>
            <div class="stat-value" style="font-size:1.35rem; margin-top:0.55rem;">In-Memory</div>
        </div>
    </section>

    <h2 class="section-title">Modular Architecture &amp; Future Roadmap</h2>
    <div class="card-grid">
        <% for (LmsModule m : modules) {
            boolean active = "Active".equals(m.getStatus());
        %>
        <div class="card">
            <div style="display:flex; justify-content:space-between; align-items:center; gap:0.5rem;">
                <h3><%= HtmlUtil.esc(m.getName()) %></h3>
                <span class="badge <%= active ? "badge-active" : "badge-planned" %>"><%= HtmlUtil.esc(m.getStatus()) %></span>
            </div>
            <p><%= HtmlUtil.esc(m.getDescription()) %></p>
            <div class="meta-row">
                <code><%= HtmlUtil.esc(m.getPackageName()) %></code>
            </div>
        </div>
        <% } %>
    </div>
</main>

<div class="footer-note">
    SimpleLMS &bull; Running on Apache Tomcat &bull; In-memory data resets when the server restarts.
</div>
</body>
</html>
