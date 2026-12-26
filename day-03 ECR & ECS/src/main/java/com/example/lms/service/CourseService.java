package com.example.lms.service;

import com.example.lms.model.Course;
import com.example.lms.model.Lesson;
import com.example.lms.module.LmsModule;
import com.example.lms.repository.InMemoryLmsRepository;

import java.util.List;

public class CourseService {
    private final InMemoryLmsRepository repository;

    public CourseService(InMemoryLmsRepository repository) {
        this.repository = repository;
    }

    public List<Course> listCourses() {
        return repository.findAllCourses();
    }

    public Course getCourse(int courseId) {
        return repository.findCourseById(courseId);
    }

    public Course createCourse(String title, String description, String category, String level, String instructor) {
        String cleanTitle = requireText(title, "Course title is required");
        String cleanDesc = defaultIfBlank(description, "No description provided yet.");
        String cleanCategory = defaultIfBlank(category, "General");
        String cleanLevel = defaultIfBlank(level, "Beginner");
        String cleanInstructor = defaultIfBlank(instructor, "Instructor");
        return repository.createCourse(cleanTitle, cleanDesc, cleanCategory, cleanLevel, cleanInstructor);
    }

    public boolean updateCourse(int id, String title, String description, String category, String level, String instructor) {
        String cleanTitle = requireText(title, "Course title is required");
        String cleanDesc = defaultIfBlank(description, "No description provided yet.");
        String cleanCategory = defaultIfBlank(category, "General");
        String cleanLevel = defaultIfBlank(level, "Beginner");
        String cleanInstructor = defaultIfBlank(instructor, "Instructor");
        return repository.updateCourse(id, cleanTitle, cleanDesc, cleanCategory, cleanLevel, cleanInstructor);
    }

    public boolean deleteCourse(int courseId) {
        return repository.deleteCourse(courseId);
    }

    public Lesson addLesson(int courseId, String title, String content, int durationMinutes) {
        String cleanTitle = requireText(title, "Lesson title is required");
        String cleanContent = defaultIfBlank(content, "Lesson content will be added soon.");
        int safeDuration = Math.max(1, durationMinutes);
        return repository.addLesson(courseId, cleanTitle, cleanContent, safeDuration);
    }

    public boolean deleteLesson(int courseId, int lessonId) {
        return repository.deleteLesson(courseId, lessonId);
    }

    public int countTotalLessons() {
        int total = 0;
        for (Course course : repository.findAllCourses()) {
            total += course.getLessons().size();
        }
        return total;
    }

    public List<LmsModule> listModules() {
        return repository.getModules();
    }

    private static String requireText(String value, String errorMessage) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(errorMessage);
        }
        return value.trim();
    }

    private static String defaultIfBlank(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }
}
