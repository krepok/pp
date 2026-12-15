package washing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class BackgroundTaskTest {
    @Test
    @Timeout(10)
    void successCallbackRunsOnEdt() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicInteger result = new AtomicInteger();
        AtomicBoolean onEdt = new AtomicBoolean(false);

        BackgroundTask<Integer> task = new BackgroundTask<>("calc", () -> 40 + 2,
                value -> {
                    result.set(value);
                    onEdt.set(SwingUtilities.isEventDispatchThread());
                    done.countDown();
                },
                error -> done.countDown());

        task.start();

        assertTrue(done.await(5, TimeUnit.SECONDS), "колбэк не вызван");
        assertEquals(42, result.get());
        assertTrue(onEdt.get(), "onSuccess должен выполняться на EDT");
        assertEquals("calc", task.getName());
        assertTrue(task.isDone());
        assertNull(task.getError());
    }

    @Test
    @Timeout(10)
    void errorCallbackReceivesException() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        AtomicInteger success = new AtomicInteger();

        BackgroundTask<Integer> task = new BackgroundTask<>("fail",
                () -> {
                    throw new IllegalStateException("boom");
                },
                value -> {
                    success.incrementAndGet();
                    done.countDown();
                },
                throwable -> {
                    error.set(throwable);
                    done.countDown();
                });

        task.start();

        assertTrue(done.await(5, TimeUnit.SECONDS), "колбэк ошибки не вызван");
        assertEquals(0, success.get());
        assertTrue(error.get() instanceof IllegalStateException);
        assertEquals("boom", error.get().getMessage());
        assertTrue(task.isDone());
    }

    @Test
    @Timeout(10)
    void finishCallbackRunsAfterSuccess() throws Exception {
        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<String> order = new AtomicReference<>("");

        BackgroundTask<String> task = new BackgroundTask<>("order", () -> "ok",
                value -> order.set(order.get() + "success:" + value),
                error -> order.set("error"),
                () -> {
                    order.set(order.get() + "|finish");
                    finished.countDown();
                });

        task.start();

        assertTrue(finished.await(5, TimeUnit.SECONDS), "onFinish не вызван");
        assertEquals("success:ok|finish", order.get());
    }

    @Test
    @Timeout(10)
    void taskWithoutCallbacksStillCompletes() throws Exception {
        BackgroundTask<String> task = new BackgroundTask<>("silent", () -> "value", null, null);
        task.start();
        task.join(5000);

        assertFalse(task.isAlive());
        assertTrue(task.isDone());
        assertEquals("value", task.getResult());
    }
}
