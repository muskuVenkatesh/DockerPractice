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

public class HomeServlet extends HttpServlet {
    private final CourseService courseService = LmsContext.courseService();
    private final ProgressService progressService = LmsContext.progressService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String studentId = HtmlUtil.getActiveStudentId(req.getSession(true));

        req.setAttribute("courseCount", courseService.listCourses().size());
        req.setAttribute("lessonCount", courseService.countTotalLessons());
        req.setAttribute("overallProgress", progressService.getOverallProgressPercent(studentId));
        req.setAttribute("studentName", progressService.getStudentName(studentId));
        req.setAttribute("modules", courseService.listModules());

        req.getRequestDispatcher("/WEB-INF/views/home.jsp").forward(req, resp);
    }
}
