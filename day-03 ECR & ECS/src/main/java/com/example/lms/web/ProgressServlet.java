package com.example.lms.web;

import com.example.lms.service.LmsContext;
import com.example.lms.service.ProgressService;
import com.example.lms.util.HtmlUtil;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

public class ProgressServlet extends HttpServlet {
    private final ProgressService progressService = LmsContext.progressService();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(true);
        String action = req.getParameter("action");

        if ("switchStudent".equals(action)) {
            String studentId = req.getParameter("studentId");
            if (studentId != null && progressService.getStudents().containsKey(studentId)) {
                session.setAttribute(HtmlUtil.SESSION_STUDENT_ID, studentId);
            }
            resp.sendRedirect(req.getContextPath() + "/student");
            return;
        }

        String studentId = HtmlUtil.getActiveStudentId(session);
        int courseId = HtmlUtil.parseInt(req.getParameter("courseId"), -1);
        int lessonId = HtmlUtil.parseInt(req.getParameter("lessonId"), -1);
        boolean completed = "true".equalsIgnoreCase(req.getParameter("completed"));

        if (lessonId > 0) {
            progressService.setCompleted(studentId, lessonId, completed);
        }

        resp.sendRedirect(req.getContextPath() + "/course?id=" + courseId + "&lesson=" + lessonId);
    }
}
