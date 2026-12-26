<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.example.lms.model.Course" %>
<%@ page import="com.example.lms.service.ProgressService" %>
<%@ page import="com.example.lms.util.HtmlUtil" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Map" %>
<%
    String ctx = request.getContextPath();
    String activeStudentId = (String) request.getAttribute("activeStudentId");
    String activeStudentName = (String) request.getAttribute("activeStudentName");
    @SuppressWarnings("unchecked")
    Map<String, String> students = (Map<String, String>) request.getAttribute("students");
    @SuppressWarnings("unchecked")
    List<Course> courses = (List<Course>) request.getAttribute("courses");
    int totalLessons = (Integer) request.getAttribute("totalLessons");
    int totalCompleted = (Integer) request.getAttribute("totalCompleted");
    int completedCourses = (Integer) request.getAttribute("completedCourses");
    int overallProgress = (Integer) request.getAttribute("overallProgress");
    ProgressService progressService = (ProgressService) request.getAttribute("progressService");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Student Dashboard - SimpleLMS</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body>
<nav class="navbar">
    <div class="navbar-inner">
        <a class="brand" href="<%= ctx %>/home">Simple<span>LMS</span></a>
        <div class="nav-links">
            <a href="<%= ctx %>/home">Home</a>
            <a class="active" href="<%= ctx %>/student">Student Dashboard</a>
            <a href="<%= ctx %>/admin">Admin Dashboard</a>
        </div>
    </div>
</nav>

<main class="container">
    <div class="page-header">
        <div>
            <h1>Welcome back, <%= HtmlUtil.esc(activeStudentName) %></h1>
            <p class="subtitle">Track your learning progress and jump back into your lessons.</p>
        </div>
        <form class="inline-form" method="post" action="<%= ctx %>/progress">
            <input type="hidden" name="action" value="switchStudent">
            <label for="studentSelect" style="font-weight:500; color:var(--muted);">Demo student:</label>
            <select id="studentSelect" name="studentId" style="width:auto;" onchange="this.form.submit()">
                <% for (Map.Entry<String, String> entry : students.entrySet()) { %>
                <option value="<%= HtmlUtil.esc(entry.getKey()) %>" <%= entry.getKey().equals(activeStudentId) ? "selected" : "" %>>
                    <%= HtmlUtil.esc(entry.getValue()) %>
                </option>
                <% } %>
            </select>
        </form>
    </div>

    <section class="stats-grid">
        <div class="stat-card">
            <div class="stat-label">Available Courses</div>
            <div class="stat-value"><%= courses.size() %></div>
        </div>
        <div class="stat-card">
            <div class="stat-label">Lessons Completed</div>
            <div class="stat-value"><%= totalCompleted %> / <%= totalLessons %></div>
        </div>
        <div class="stat-card">
            <div class="stat-label">Courses Completed</div>
            <div class="stat-value"><%= completedCourses %></div>
        </div>
        <div class="stat-card">
            <div class="stat-label">Overall Progress</div>
            <div class="stat-value"><%= overallProgress %>%</div>
        </div>
    </section>

    <h2 class="section-title">Your Courses</h2>
    <% if (courses.isEmpty()) { %>
    <div class="card">
        <h3>No courses available yet</h3>
        <p>Ask an admin to create a course in the <a href="<%= ctx %>/admin">Admin Dashboard</a>.</p>
    </div>
    <% } else { %>
    <div class="card-grid">
        <% for (Course c : courses) {
            int done = progressService.countCompletedLessons(activeStudentId, c);
            int total = c.getLessons().size();
            int pct = progressService.getCourseProgressPercent(activeStudentId, c);
        %>
        <div class="card">
            <div class="meta-row">
                <span class="badge"><%= HtmlUtil.esc(c.getCategory()) %></span>
                <span class="badge badge-active"><%= HtmlUtil.esc(c.getLevel()) %></span>
            </div>
            <h3><%= HtmlUtil.esc(c.getTitle()) %></h3>
            <p><%= HtmlUtil.esc(c.getDescription()) %></p>
            <div class="meta-row">
                <span>Instructor: <%= HtmlUtil.esc(c.getInstructor()) %></span>
                <span>&bull; <%= total %> lessons (<%= c.getTotalDurationMinutes() %> min)</span>
            </div>
            <div class="progress-wrap">
                <div class="progress-meta">
                    <span><%= done %> of <%= total %> lessons completed</span>
                    <strong><%= pct %>%</strong>
                </div>
                <div class="progress-bar">
                    <div class="progress-fill" style="width: <%= pct %>%;"></div>
                </div>
            </div>
            <div class="card-footer">
                <a class="btn btn-primary btn-sm" href="<%= ctx %>/course?id=<%= c.getId() %>">
                    <%= pct == 100 ? "Review Course" : (done > 0 ? "Continue Learning" : "Start Course") %>
                </a>
            </div>
        </div>
        <% } %>
    </div>
    <% } %>
</main>
</body>
</html>
