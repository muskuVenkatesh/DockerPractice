package com.example.lms.model;

public class Lesson {
    private final int id;
    private String title;
    private String content;
    private int durationMinutes;

    public Lesson(int id, String title, String content, int durationMinutes) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.durationMinutes = durationMinutes;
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

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }
}
