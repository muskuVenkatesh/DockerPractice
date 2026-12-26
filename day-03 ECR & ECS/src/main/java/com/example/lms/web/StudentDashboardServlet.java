package com.example.lms.web;

import com.example.lms.service.CourseService;
import com.example.lms.service.LmsContext;
import com.example.lms.service.ProgressService;
import com.example.lms.util.HtmlUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public class StudentDashboardServlet extends HttpServlet {
    private final CourseService courseService = LmsContext.courseService();
    private final ProgressService progressService = LmsContext.progressService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String studentId = HtmlUtil.getActiveStudentId(req.getSession(true));

        req.setAttribute("activeStudentId", studentId);
        req.setAttribute("activeStudentName", progressService.getStudentName(studentId));
        req.setAttribute("students", progressService.getStudents());
        req.setAttribute("courses", courseService.listCourses());
        req.setAttribute("totalLessons", courseService.countTotalLessons());
        req.setAttribute("totalCompleted", progressService.countTotalCompleted(studentId));
        req.setAttribute("completedCourses", progressService.countCompletedCourses(studentId));
        req.setAttribute("overallProgress", progressService.getOverallProgressPercent(studentId));
        req.setAttribute("progressService", progressService);

        req.getRequestDispatcher("/WEB-INF/views/student.jsp").forward(req, resp);
    }
}
