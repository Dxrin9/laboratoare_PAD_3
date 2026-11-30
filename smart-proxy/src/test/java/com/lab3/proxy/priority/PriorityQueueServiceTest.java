package com.lab3.proxy.priority;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

@Timeout(10)
class PriorityQueueServiceTest {

    @ParameterizedTest
    @EnumSource(Priority.class)
    void wakesAnIdleWorkerForEveryPriority(Priority priority) throws Exception {
        var queue = new PriorityQueueService();
        var dequeued = new FutureTask<>(queue::dequeue);
        var worker = new Thread(dequeued);
        worker.setDaemon(true);
        worker.start();

        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (worker.getState() != Thread.State.WAITING && System.nanoTime() < deadline) {
                Thread.sleep(5);
            }
            assertEquals(Thread.State.WAITING, worker.getState());

            var request = request(priority);
            queue.enqueue(request);

            assertSame(request, dequeued.get(2, TimeUnit.SECONDS));
        } finally {
            worker.interrupt();
        }
    }

    @Test
    void dequeuesByPriorityAndKeepsFifoWithinEachPriority() throws InterruptedException {
        var queue = new PriorityQueueService();
        var low = request(Priority.LOW);
        var firstHigh = request(Priority.HIGH);
        var normal = request(Priority.NORMAL);
        var secondHigh = request(Priority.HIGH);
        List.of(low, firstHigh, normal, secondHigh).forEach(queue::enqueue);

        assertSame(firstHigh, queue.dequeue());
        assertSame(secondHigh, queue.dequeue());
        assertSame(normal, queue.dequeue());
        assertSame(low, queue.dequeue());
    }

    private PrioritizedRequest request(Priority priority) {
        return new PrioritizedRequest("GET", "/api/posts", null, null, priority);
    }
}
