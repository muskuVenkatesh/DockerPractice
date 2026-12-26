package com.example.lms.service;

import com.example.lms.model.Course;
import com.example.lms.model.Lesson;
import com.example.lms.repository.InMemoryLmsRepository;

import java.util.Map;

public class ProgressService {
    private final InMemoryLmsRepository repository;

    public ProgressService(InMemoryLmsRepository repository) {
        this.repository = repository;
    }

    public boolean isCompleted(String studentId, int lessonId) {
        return repository.isLessonCompleted(studentId, lessonId);
    }

    public void setCompleted(String studentId, int lessonId, boolean completed) {
        repository.markLessonComplete(studentId, lessonId, completed);
    }

    public int countCompletedLessons(String studentId, Course course) {
        int completed = 0;
        for (Lesson lesson : course.getLessons()) {
            if (repository.isLessonCompleted(studentId, lesson.getId())) {
                completed++;
            }
        }
        return completed;
    }

    public int getCourseProgressPercent(String studentId, Course course) {
        int total = course.getLessons().size();
        if (total == 0) {
            return 0;
        }
        int completed = countCompletedLessons(studentId, course);
        return (int) Math.round((completed * 100.0) / total);
    }

    public int countTotalCompleted(String studentId) {
        int total = 0;
        for (Course course : repository.findAllCourses()) {
            total += countCompletedLessons(studentId, course);
        }
        return total;
    }

    public int getOverallProgressPercent(String studentId) {
        int totalLessons = 0;
        int totalCompleted = 0;
        for (Course course : repository.findAllCourses()) {
            totalLessons += course.getLessons().size();
            totalCompleted += countCompletedLessons(studentId, course);
        }
        if (totalLessons == 0) {
            return 0;
        }
        return (int) Math.round((totalCompleted * 100.0) / totalLessons);
    }

    public int countCompletedCourses(String studentId) {
        int done = 0;
        for (Course course : repository.findAllCourses()) {
            if (!course.getLessons().isEmpty() && getCourseProgressPercent(studentId, course) == 100) {
                done++;
            }
        }
        return done;
    }

    public Map<String, String> getStudents() {
        return repository.getStudents();
    }

    public String getStudentName(String studentId) {
        return repository.getStudentName(studentId);
    }
}
