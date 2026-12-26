package com.example.lms.module;

public class LmsModule {
    private final String key;
    private final String name;
    private final String packageName;
    private final String description;
    private final String status;

    public LmsModule(String key, String name, String packageName, String description, String status) {
        this.key = key;
        this.name = name;
        this.packageName = packageName;
        this.description = description;
        this.status = status;
    }

    public String getKey() {
        return key;
    }

    public String getName() {
        return name;
    }

    public String getPackageName() {
        return packageName;
    }

    public String getDescription() {
        return description;
    }

    public String getStatus() {
        return status;
    }
}
