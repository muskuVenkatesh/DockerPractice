<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.example.lms.model.Course" %>
<%@ page import="com.example.lms.model.Lesson" %>
<%@ page import="com.example.lms.module.LmsModule" %>
<%@ page import="com.example.lms.util.HtmlUtil" %>
<%@ page import="java.util.List" %>
<%
    String ctx = request.getContextPath();
    @SuppressWarnings("unchecked")
    List<Course> courses = (List<Course>) request.getAttribute("courses");
    @SuppressWarnings("unchecked")
    List<LmsModule> modules = (List<LmsModule>) request.getAttribute("modules");
    int totalLessons = (Integer) request.getAttribute("totalLessons");
    int studentCount = (Integer) request.getAttribute("studentCount");
    Course editCourse = (Course) request.getAttribute("editCourse");
    String message = (String) request.getAttribute("message");
    String error = (String) request.getAttribute("error");
    boolean editing = editCourse != null;
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Admin Dashboard - SimpleLMS</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body>
<nav class="navbar">
    <div class="navbar-inner">
        <a class="brand" href="<%= ctx %>/home">Simple<span>LMS</span></a>
        <div class="nav-links">
            <a href="<%= ctx %>/home">Home</a>
            <a href="<%= ctx %>/student">Student Dashboard</a>
            <a class="active" href="<%= ctx %>/admin">Admin Dashboard</a>
        </div>
    </div>
</nav>

<main class="container">
    <div class="page-header">
        <div>
            <h1>Admin Dashboard</h1>
            <p class="subtitle">Create, edit, or delete courses and manage lessons (stored in memory).</p>
        </div>
        <a class="btn btn-outline" href="<%= ctx %>/student">Preview Student View</a>
    </div>

    <% if (message != null && !message.isBlank()) { %>
        <div class="alert alert-success"><%= HtmlUtil.esc(message) %></div>
    <% } %>
    <% if (error != null && !error.isBlank()) { %>
        <div class="alert alert-error"><%= HtmlUtil.esc(error) %></div>
    <% } %>

    <section class="stats-grid">
        <div class="stat-card">
            <div class="stat-label">Courses</div>
            <div class="stat-value"><%= courses.size() %></div>
        </div>
        <div class="stat-card">
            <div class="stat-label">Lessons</div>
            <div class="stat-value"><%= totalLessons %></div>
        </div>
        <div class="stat-card">
            <div class="stat-label">Demo Students</div>
            <div class="stat-value"><%= studentCount %></div>
        </div>
        <div class="stat-card">
            <div class="stat-label">Registered Modules</div>
            <div class="stat-value"><%= modules.size() %></div>
        </div>
    </section>

    <section class="card" style="margin-bottom:1.5rem;">
        <h3><%= editing ? "Edit Course #" + editCourse.getId() : "Create a New Course" %></h3>
        <form method="post" action="<%= ctx %>/admin/action">
            <input type="hidden" name="action" value="<%= editing ? "updateCourse" : "addCourse" %>">
            <% if (editing) { %>
                <input type="hidden" name="courseId" value="<%= editCourse.getId() %>">
            <% } %>
            <div class="form-grid">
                <div class="form-group">
                    <label for="title">Course Title *</label>
                    <input id="title" name="title" type="text" required placeholder="e.g., Linux Fundamentals"
                           value="<%= editing ? HtmlUtil.esc(editCourse.getTitle()) : "" %>">
                </div>
                <div class="form-group">
                    <label for="category">Category</label>
                    <input id="category" name="category" type="text" placeholder="e.g., DevOps"
                           value="<%= editing ? HtmlUtil.esc(editCourse.getCategory()) : "" %>">
                </div>
                <div class="form-group">
                    <label for="level">Level</label>
                    <select id="level" name="level">
                        <% String currentLevel = editing ? editCourse.getLevel() : "Beginner"; %>
                        <option value="Beginner" <%= "Beginner".equals(currentLevel) ? "selected" : "" %>>Beginner</option>
                        <option value="Intermediate" <%= "Intermediate".equals(currentLevel) ? "selected" : "" %>>Intermediate</option>
                        <option value="Advanced" <%= "Advanced".equals(currentLevel) ? "selected" : "" %>>Advanced</option>
                    </select>
                </div>
                <div class="form-group">
                    <label for="instructor">Instructor</label>
                    <input id="instructor" name="instructor" type="text" placeholder="e.g., Venkatesh"
                           value="<%= editing ? HtmlUtil.esc(editCourse.getInstructor()) : "" %>">
                </div>
                <div class="form-group full">
                    <label for="description">Description</label>
                    <textarea id="description" name="description" placeholder="Short summary of what students will learn"><%= editing ? HtmlUtil.esc(editCourse.getDescription()) : "" %></textarea>
                </div>
            </div>
            <div style="margin-top:0.9rem; display:flex; gap:0.5rem;">
                <button type="submit" class="btn btn-primary"><%= editing ? "Save Changes" : "Create Course" %></button>
                <% if (editing) { %>
                    <a class="btn btn-outline" href="<%= ctx %>/admin">Cancel</a>
                <% } %>
            </div>
        </form>
    </section>

    <h2 class="section-title">Manage Courses &amp; Lessons</h2>
    <div style="display:flex; flex-direction:column; gap:1rem;">
        <% for (Course c : courses) { %>
        <section class="card">
            <div class="admin-course-header">
                <div>
                    <div class="meta-row" style="margin-bottom:0.35rem;">
                        <span class="badge"><%= HtmlUtil.esc(c.getCategory()) %></span>
                        <span class="badge badge-active"><%= HtmlUtil.esc(c.getLevel()) %></span>
                        <span>Instructor: <%= HtmlUtil.esc(c.getInstructor()) %></span>
                    </div>
                    <h3><%= HtmlUtil.esc(c.getTitle()) %></h3>
                    <p><%= HtmlUtil.esc(c.getDescription()) %></p>
                </div>
                <div style="display:flex; gap:0.45rem; flex-wrap:wrap;">
                    <a class="btn btn-outline btn-sm" href="<%= ctx %>/course?id=<%= c.getId() %>">View</a>
                    <a class="btn btn-outline btn-sm" href="<%= ctx %>/admin?editCourse=<%= c.getId() %>">Edit</a>
                    <form method="post" action="<%= ctx %>/admin/action" class="inline-form">
                        <input type="hidden" name="action" value="deleteCourse">
                        <input type="hidden" name="courseId" value="<%= c.getId() %>">
                        <button type="submit" class="btn btn-danger btn-sm">Delete</button>
                    </form>
                </div>
            </div>

            <div>
                <strong style="font-size:0.9rem;">Lessons (<%= c.getLessons().size() %>)</strong>
                <% if (c.getLessons().isEmpty()) { %>
                    <p style="margin-top:0.3rem;">No lessons yet.</p>
                <% } else { %>
                    <div style="margin-top:0.35rem;">
                        <% for (Lesson l : c.getLessons()) { %>
                        <div class="admin-lesson-row">
                            <span><%= HtmlUtil.esc(l.getTitle()) %> <span style="color:var(--muted);">(<%= l.getDurationMinutes() %> min)</span></span>
                            <form method="post" action="<%= ctx %>/admin/action" class="inline-form">
                                <input type="hidden" name="action" value="deleteLesson">
                                <input type="hidden" name="courseId" value="<%= c.getId() %>">
                                <input type="hidden" name="lessonId" value="<%= l.getId() %>">
                                <button type="submit" class="btn btn-danger btn-sm">Remove</button>
                            </form>
                        </div>
                        <% } %>
                    </div>
                <% } %>
            </div>

            <form method="post" action="<%= ctx %>/admin/action" style="border-top:1px solid var(--border); padding-top:0.8rem;">
                <input type="hidden" name="action" value="addLesson">
                <input type="hidden" name="courseId" value="<%= c.getId() %>">
                <div class="form-grid">
                    <div class="form-group">
                        <label>New Lesson Title *</label>
                        <input name="title" type="text" required placeholder="Lesson title">
                    </div>
                    <div class="form-group">
                        <label>Duration (minutes)</label>
                        <input name="duration" type="number" min="1" value="10">
                    </div>
                    <div class="form-group full">
                        <label>Lesson Content</label>
                        <textarea name="content" placeholder="Write the lesson text here..."></textarea>
                    </div>
                </div>
                <button type="submit" class="btn btn-primary btn-sm" style="margin-top:0.65rem;">Add Lesson</button>
            </form>
        </section>
        <% } %>
    </div>
</main>
</body>
</html>
