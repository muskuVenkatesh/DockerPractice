package com.example.lms.web;

import com.example.lms.service.CourseService;
import com.example.lms.service.LmsContext;
import com.example.lms.util.HtmlUtil;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public class AdminActionServlet extends HttpServlet {
    private final CourseService courseService = LmsContext.courseService();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String action = req.getParameter("action");
        String redirectBase = req.getContextPath() + "/admin";

        try {
            if ("addCourse".equals(action)) {
                courseService.createCourse(
                        req.getParameter("title"),
                        req.getParameter("description"),
                        req.getParameter("category"),
                        req.getParameter("level"),
                        req.getParameter("instructor")
                );
                resp.sendRedirect(redirectBase + "?msg=" + HtmlUtil.encodeParam("Course created successfully."));
            } else if ("updateCourse".equals(action)) {
                int courseId = HtmlUtil.parseInt(req.getParameter("courseId"), -1);
                boolean updated = courseService.updateCourse(
                        courseId,
                        req.getParameter("title"),
                        req.getParameter("description"),
                        req.getParameter("category"),
                        req.getParameter("level"),
                        req.getParameter("instructor")
                );
                if (updated) {
                    resp.sendRedirect(redirectBase + "?msg=" + HtmlUtil.encodeParam("Course updated successfully."));
                } else {
                    resp.sendRedirect(redirectBase + "?err=" + HtmlUtil.encodeParam("Course not found."));
                }
            } else if ("deleteCourse".equals(action)) {
                int courseId = HtmlUtil.parseInt(req.getParameter("courseId"), -1);
                courseService.deleteCourse(courseId);
                resp.sendRedirect(redirectBase + "?msg=" + HtmlUtil.encodeParam("Course deleted."));
            } else if ("addLesson".equals(action)) {
                int courseId = HtmlUtil.parseInt(req.getParameter("courseId"), -1);
                int duration = HtmlUtil.parseInt(req.getParameter("duration"), 10);
                courseService.addLesson(
                        courseId,
                        req.getParameter("title"),
                        req.getParameter("content"),
                        duration
                );
                resp.sendRedirect(redirectBase + "?msg=" + HtmlUtil.encodeParam("Lesson added successfully."));
            } else if ("deleteLesson".equals(action)) {
                int courseId = HtmlUtil.parseInt(req.getParameter("courseId"), -1);
                int lessonId = HtmlUtil.parseInt(req.getParameter("lessonId"), -1);
                courseService.deleteLesson(courseId, lessonId);
                resp.sendRedirect(redirectBase + "?msg=" + HtmlUtil.encodeParam("Lesson removed."));
            } else {
                resp.sendRedirect(redirectBase + "?err=" + HtmlUtil.encodeParam("Unknown admin action."));
            }
        } catch (IllegalArgumentException ex) {
            resp.sendRedirect(redirectBase + "?err=" + HtmlUtil.encodeParam(ex.getMessage()));
        }
    }
}
