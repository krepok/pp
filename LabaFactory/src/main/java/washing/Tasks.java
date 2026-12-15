package washing;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/**
 * Фоновый поток с результатом: работа выполняется вне EDT, а колбэки
 * onSuccess/onError/onFinish всегда вызываются в потоке диспетчеризации событий.
 */
class BackgroundTask<T> extends Thread {
    private final Callable<T> work;
    private final Consumer<T> onSuccess;
    private final Consumer<Throwable> onError;
    private final Runnable onFinish;

    private volatile T result;
    private volatile Throwable error;
    private volatile boolean done;

    BackgroundTask(String name, Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        this(name, work, onSuccess, onError, null);
    }

    BackgroundTask(String name, Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError, Runnable onFinish) {
        super(name);
        this.work = work;
        this.onSuccess = onSuccess;
        this.onError = onError;
        this.onFinish = onFinish;
        setDaemon(true);
    }

    @Override
    public void run() {
        try {
            T value = work.call();
            result = value;
            if (onSuccess != null) {
                SwingUtilities.invokeLater(() -> onSuccess.accept(value));
            }
        } catch (Throwable throwable) {
            error = throwable;
            if (onError != null) {
                SwingUtilities.invokeLater(() -> onError.accept(throwable));
            }
        } finally {
            done = true;
            if (onFinish != null) {
                SwingUtilities.invokeLater(onFinish);
            }
        }
    }

    T getResult() {
        return result;
    }

    Throwable getError() {
        return error;
    }

    boolean isDone() {
        return done;
    }
}

/** Запускает набор задач одновременно и ждёт завершения всех в отдельном потоке-координаторе. */
class ParallelIo {
    private ParallelIo() {
    }

    static Thread runAll(String name, List<BackgroundTask<?>> tasks, Runnable onDone) {
        Thread coordinator = new Thread(() -> {
            for (BackgroundTask<?> task : tasks) {
                task.start();
            }
            for (BackgroundTask<?> task : tasks) {
                try {
                    task.join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            if (onDone != null) {
                SwingUtilities.invokeLater(onDone);
            }
        }, name);
        coordinator.setDaemon(true);
        coordinator.start();
        return coordinator;
    }
}
