package com.pmi.fatture.ui;

import com.pmi.fatture.service.migration.ImportService;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.SwingUtilities;
import java.util.function.Consumer;

final class ImportWizardController {
    private boolean running;

    void start(ImportService.Request request, Consumer<String> progress,
               Consumer<String> log, Consumer<ImportService.Result> completed,
               Consumer<Throwable> failed) {
        synchronized (this) {
            if (running) throw new IllegalStateException("È già in corso un'importazione.");
            running = true;
        }
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                ImportService.Result result = ImportService.run(request,
                        ignored -> { },
                        (dataset, count) -> post(progress,
                                dataset.label() + ": " + count + " righe lette"));
                result.messages().forEach(message -> post(log, message));
                SwingUtilities.invokeLater(() -> {
                    synchronized (ImportWizardController.this) {
                        running = false;
                    }
                    completed.accept(result);
                });
            } catch (Exception error) {
                SwingUtilities.invokeLater(() -> {
                    synchronized (ImportWizardController.this) {
                        running = false;
                    }
                    failed.accept(error);
                });
            }
        });
    }

    private static void post(Consumer<String> target, String message) {
        SwingUtilities.invokeLater(() -> target.accept(message));
    }

    synchronized boolean running() {
        return running;
    }

}
