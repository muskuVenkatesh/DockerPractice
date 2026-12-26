<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.example.lms.model.Course" %>
<%@ page import="com.example.lms.model.Lesson" %>
<%@ page import="com.example.lms.service.ProgressService" %>
<%@ page import="com.example.lms.util.HtmlUtil" %>
<%@ page import="java.util.List" %>
<%
    String ctx = request.getContextPath();
    Course course = (Course) request.getAttribute("course");
    Lesson activeLesson = (Lesson) request.getAttribute("activeLesson");
    String activeStudentId = (String) request.getAttribute("activeStudentId");
    String activeStudentName = (String) request.getAttribute("activeStudentName");
    int completedCount = (Integer) request.getAttribute("completedCount");
    int progressPercent = (Integer) request.getAttribute("progressPercent");
    ProgressService progressService = (ProgressService) request.getAttribute("progressService");
    List<Lesson> lessons = course.getLessons();
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title><%= HtmlUtil.esc(course.getTitle()) %> - SimpleLMS</title>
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
    <div style="margin-bottom:0.85rem;">
        <a href="<%= ctx %>/student">&larr; Back to Student Dashboard</a>
    </div>

    <div class="page-header">
        <div>
            <div class="meta-row" style="margin-bottom:0.4rem;">
                <span class="badge"><%= HtmlUtil.esc(course.getCategory()) %></span>
                <span class="badge badge-active"><%= HtmlUtil.esc(course.getLevel()) %></span>
                <span>Instructor: <%= HtmlUtil.esc(course.getInstructor()) %></span>
            </div>
            <h1><%= HtmlUtil.esc(course.getTitle()) %></h1>
            <p class="subtitle"><%= HtmlUtil.esc(course.getDescription()) %></p>
        </div>
        <div class="card" style="min-width:230px; padding:0.9rem 1rem;">
            <div class="progress-meta" style="margin-bottom:0.35rem;">
                <span><%= HtmlUtil.esc(activeStudentName) %>: <%= completedCount %>/<%= lessons.size() %></span>
                <strong><%= progressPercent %>%</strong>
            </div>
            <div class="progress-bar">
                <div class="progress-fill" style="width: <%= progressPercent %>%;"></div>
            </div>
        </div>
    </div>

    <div class="course-layout">
        <aside class="card">
            <h3>Lessons (<%= lessons.size() %>)</h3>
            <% if (lessons.isEmpty()) { %>
            <p>No lessons added yet. An admin can add lessons in the <a href="<%= ctx %>/admin">Admin Dashboard</a>.</p>
            <% } else { %>
            <ul class="lesson-list">
                <% int idx = 1;
                   for (Lesson lesson : lessons) {
                       boolean done = progressService.isCompleted(activeStudentId, lesson.getId());
                       boolean selected = activeLesson != null && activeLesson.getId() == lesson.getId();
                %>
                <li>
                    <a class="lesson-item <%= selected ? "active" : "" %>"
                       href="<%= ctx %>/course?id=<%= course.getId() %>&lesson=<%= lesson.getId() %>">
                        <span><%= idx++ %>. <%= HtmlUtil.esc(lesson.getTitle()) %></span>
                        <span class="badge <%= done ? "badge-active" : "" %>" style="flex-shrink:0;">
                            <%= done ? "Done" : lesson.getDurationMinutes() + "m" %>
                        </span>
                    </a>
                </li>
                <% } %>
            </ul>
            <% } %>
        </aside>

        <section class="card" style="padding:1.5rem;">
            <% if (activeLesson == null) { %>
                <h3>No lesson selected</h3>
                <p>Add lessons from the <a href="<%= ctx %>/admin">Admin Dashboard</a> to begin learning.</p>
            <% } else {
                boolean isDone = progressService.isCompleted(activeStudentId, activeLesson.getId());
            %>
                <div class="meta-row">
                    <span class="badge <%= isDone ? "badge-active" : "" %>">
                        <%= isDone ? "Completed" : "In Progress" %>
                    </span>
                    <span>Estimated time: <%= activeLesson.getDurationMinutes() %> minutes</span>
                </div>
                <h2 style="margin:0.3rem 0 0;"><%= HtmlUtil.esc(activeLesson.getTitle()) %></h2>
                <div class="lesson-content"><%= HtmlUtil.esc(activeLesson.getContent()) %></div>

                <div style="display:flex; gap:0.75rem; flex-wrap:wrap; align-items:center;">
                    <form method="post" action="<%= ctx %>/progress">
                        <input type="hidden" name="courseId" value="<%= course.getId() %>">
                        <input type="hidden" name="lessonId" value="<%= activeLesson.getId() %>">
                        <input type="hidden" name="completed" value="<%= isDone ? "false" : "true" %>">
                        <button type="submit" class="btn <%= isDone ? "btn-outline" : "btn-success" %>">
                            <%= isDone ? "Mark as Incomplete" : "Mark Lesson Complete" %>
                        </button>
                    </form>
                    <a class="btn btn-outline" href="<%= ctx %>/student">All Courses</a>
                </div>
            <% } %>
        </section>
    </div>
</main>
</body>
</html>
