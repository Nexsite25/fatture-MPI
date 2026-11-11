package com.pmi.fatture.ui;

import javax.swing.JFrame;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.Objects;
import java.util.function.IntConsumer;
import java.util.function.Consumer;

final class ResponsiveController extends ComponentAdapter {
    enum Breakpoint {
        COMPACT, STANDARD, ULTRA_WIDE
    }

    private final JFrame window;
    private final Consumer<Breakpoint> listener;
    private final IntConsumer widthListener;
    private Breakpoint current;
    private int lastWidth = -1;

    ResponsiveController(JFrame window, Consumer<Breakpoint> listener, IntConsumer widthListener) {
        this.window = Objects.requireNonNull(window);
        this.listener = Objects.requireNonNull(listener);
        this.widthListener = Objects.requireNonNull(widthListener);
        applyCurrentWidth();
    }

    @Override
    public void componentResized(ComponentEvent event) {
        applyCurrentWidth();
    }

    static Breakpoint breakpointForWidth(int width) {
        if (width < 0) throw new IllegalArgumentException("La larghezza della finestra non può essere negativa.");
        return width < 1100 ? Breakpoint.COMPACT
                : width <= 1920 ? Breakpoint.STANDARD : Breakpoint.ULTRA_WIDE;
    }

    private void applyCurrentWidth() {
        int width = window.getWidth();
        Breakpoint next = breakpointForWidth(width);
        if (next != current) {
            current = next;
            listener.accept(next);
        }
        if (width != lastWidth) {
            lastWidth = width;
            widthListener.accept(width);
        }
    }
}
