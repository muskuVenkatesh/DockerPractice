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

public class AdminDashboardServlet extends HttpServlet {
    private final CourseService courseService = LmsContext.courseService();
    private final ProgressService progressService = LmsContext.progressService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int editId = HtmlUtil.parseInt(req.getParameter("editCourse"), -1);

        req.setAttribute("courses", courseService.listCourses());
        req.setAttribute("totalLessons", courseService.countTotalLessons());
        req.setAttribute("studentCount", progressService.getStudents().size());
        req.setAttribute("modules", courseService.listModules());
        req.setAttribute("editCourse", courseService.getCourse(editId));
        req.setAttribute("message", req.getParameter("msg"));
        req.setAttribute("error", req.getParameter("err"));

        req.getRequestDispatcher("/WEB-INF/views/admin.jsp").forward(req, resp);
    }
}
