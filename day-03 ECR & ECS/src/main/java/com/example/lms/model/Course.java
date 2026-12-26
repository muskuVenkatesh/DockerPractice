package com.example.lms.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class Course {
    private final int id;
    private String title;
    private String description;
    private String category;
    private String level;
    private String instructor;
    private final List<Lesson> lessons = new CopyOnWriteArrayList<>();

    public Course(int id, String title, String description, String category, String level, String instructor) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.category = category;
        this.level = level;
        this.instructor = instructor;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getInstructor() {
        return instructor;
    }

    public void setInstructor(String instructor) {
        this.instructor = instructor;
    }

    public List<Lesson> getLessons() {
        return Collections.unmodifiableList(new ArrayList<>(lessons));
    }

    public void addLesson(Lesson lesson) {
        lessons.add(lesson);
    }

    public boolean removeLesson(int lessonId) {
        return lessons.removeIf(lesson -> lesson.getId() == lessonId);
    }

    public Lesson findLessonById(int lessonId) {
        for (Lesson lesson : lessons) {
            if (lesson.getId() == lessonId) {
                return lesson;
            }
        }
        return null;
    }

    public int getTotalDurationMinutes() {
        int total = 0;
        for (Lesson lesson : lessons) {
            total += lesson.getDurationMinutes();
        }
        return total;
    }
}
