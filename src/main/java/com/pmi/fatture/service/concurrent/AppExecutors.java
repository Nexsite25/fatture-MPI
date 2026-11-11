package com.pmi.fatture.service.concurrent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AppExecutors {
    private static final ExecutorService VIRTUAL_EXECUTOR =
            Executors.newVirtualThreadPerTaskExecutor();

    private AppExecutors() {
    }

    public static ExecutorService virtualExecutor() {
        return VIRTUAL_EXECUTOR;
    }
}
