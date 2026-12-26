package com.example.lms.service;

import com.example.lms.repository.InMemoryLmsRepository;

/**
 * Simple application context that wires the repository and services together.
 * In a larger app, this could be replaced by Spring DI or CDI.
 */
public final class LmsContext {
    private static final InMemoryLmsRepository REPOSITORY = new InMemoryLmsRepository();
    private static final CourseService COURSE_SERVICE = new CourseService(REPOSITORY);
    private static final ProgressService PROGRESS_SERVICE = new ProgressService(REPOSITORY);

    private LmsContext() {
    }

    public static CourseService courseService() {
        return COURSE_SERVICE;
    }

    public static ProgressService progressService() {
        return PROGRESS_SERVICE;
    }
}
