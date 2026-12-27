package io.github.abdulmoueed6alvi.devalue;

import java.util.function.Supplier;

/**
 * Runs deep recursion in steps, so that deeply nested values don't overflow the
 * caller's stack. The caller's thread handles the first {@link #FIRST} levels;
 * past that, each further {@link #NEXT} levels run on a helper thread with its
 * own large stack while the thread below it waits. Shallow values never leave
 * the caller's thread.
 */
final class Deep {
    /** Levels on the caller's own stack, which may be as small as 256 KB. */
    static final int FIRST = 128;
    /** Levels on each helper thread. */
    static final int NEXT = 8_000;
    private static final long HELPER_STACK = 64L << 20;

    private Deep() {
    }

    /** Runs {@code body} on a helper thread and waits for it, passing on what it returns or throws. */
    static <T> T onFreshStack(Supplier<T> body) {
        Object[] result = new Object[1];
        Throwable[] failure = new Throwable[1];
        Thread helper = new Thread(null, () -> {
            try {
                result[0] = body.get();
            } catch (Throwable t) {
                failure[0] = t;
            }
        }, "devalue-deep", HELPER_STACK);
        helper.setDaemon(true);
        helper.start();
        boolean interrupted = false;
        while (true) {
            try {
                helper.join();
                break;
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
        if (failure[0] instanceof RuntimeException) {
            throw (RuntimeException) failure[0];
        }
        if (failure[0] instanceof Error) {
            throw (Error) failure[0];
        }
        if (failure[0] != null) {
            throw new IllegalStateException(failure[0]);
        }
        @SuppressWarnings("unchecked")
        T value = (T) result[0];
        return value;
    }
}
