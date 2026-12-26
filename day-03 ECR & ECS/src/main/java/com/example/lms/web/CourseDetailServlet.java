package com.example.lms.web;

import com.example.lms.model.Course;
import com.example.lms.model.Lesson;
import com.example.lms.service.CourseService;
import com.example.lms.service.LmsContext;
import com.example.lms.service.ProgressService;
import com.example.lms.util.HtmlUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

public class CourseDetailServlet extends HttpServlet {
    private final CourseService courseService = LmsContext.courseService();
    private final ProgressService progressService = LmsContext.progressService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int courseId = HtmlUtil.parseInt(req.getParameter("id"), -1);
        Course course = courseService.getCourse(courseId);
        if (course == null) {
            resp.sendRedirect(req.getContextPath() + "/student");
            return;
        }

        String studentId = HtmlUtil.getActiveStudentId(req.getSession(true));
        List<Lesson> lessons = course.getLessons();
        int requestedLessonId = HtmlUtil.parseInt(req.getParameter("lesson"), -1);
        Lesson activeLesson = course.findLessonById(requestedLessonId);
        if (activeLesson == null && !lessons.isEmpty()) {
            activeLesson = lessons.get(0);
        }

        req.setAttribute("course", course);
        req.setAttribute("activeLesson", activeLesson);
        req.setAttribute("activeStudentId", studentId);
        req.setAttribute("activeStudentName", progressService.getStudentName(studentId));
        req.setAttribute("completedCount", progressService.countCompletedLessons(studentId, course));
        req.setAttribute("progressPercent", progressService.getCourseProgressPercent(studentId, course));
        req.setAttribute("progressService", progressService);

        req.getRequestDispatcher("/WEB-INF/views/course.jsp").forward(req, resp);
    }
}
