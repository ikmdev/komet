package dev.ikm.komet.kview.mvvm.view.search.test;

import dev.ikm.komet.kview.mvvm.view.search.BackgroundSearch;
import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.flow.FlowSubscriber;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What the search box tells the user of a search that a server answers, fails or is slow to answer. */
@ExtendWith(ApplicationExtension.class)
class BackgroundSearchUTestFX {

    private final BackgroundSearch search = new BackgroundSearch();
    private final List<String> shown = new CopyOnWriteArrayList<>();

    private final List<AlertObject> alerts = new CopyOnWriteArrayList<>();
    private final FlowSubscriber<AlertObject> alertSubscriber = new FlowSubscriber<>(alerts::add);

    @BeforeEach
    void listen() {
        AlertStreams.getRoot().addSubscriberWithWeakReference(alertSubscriber);
    }

    @AfterEach
    void stopListening() {
        AlertStreams.getRoot().removeSubscriber(alertSubscriber);
    }

    private List<String> listed() {
        return alerts.stream().map(AlertObject::getAlertDescription).toList();
    }

    private void run(Supplier<String> asked) {
        WaitForAsyncUtils.asyncFx(() -> search.run("lung", asked, shown::add, shown::add));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void awaitShown(String... expected) throws Exception {
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> shown.size() >= expected.length);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(expected), shown);
    }

    @Test
    void whatIsFoundIsShown() throws Exception {
        run(() -> "671 results");
        awaitShown("671 results");
    }

    @Test
    void aServerThatIsAwayIsSaidToBe_andListedInWarningsAndErrors() throws Exception {
        run(() -> {
            throw new UncheckedIOException(new IOException("UNAVAILABLE"));
        });
        awaitShown(BackgroundSearch.UNREACHABLE);
        assertEquals(List.of("The search for “lung” could not reach the IKE Service."), listed());
    }

    @Test
    void anyOtherFailureIsShownToo_andListedInWarningsAndErrors() throws Exception {
        run(() -> {
            throw new IllegalStateException("not a query");
        });
        awaitShown(BackgroundSearch.FAILED);
        assertEquals(List.of("The search for “lung” failed: not a query"), listed());
    }

    @Test
    void theWindowIsFreeWhileTheServerIsSlow_andALateAnswerIsDropped() throws Exception {
        CountDownLatch slow = new CountDownLatch(1);
        CountDownLatch answered = new CountDownLatch(1);
        // Returns only if the JavaFX thread is free while the search waits.
        run(() -> {
            try {
                slow.await();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            answered.countDown();
            return "old";
        });
        run(() -> "new");
        awaitShown("new");

        slow.countDown();
        answered.await(5, TimeUnit.SECONDS);
        Thread.sleep(200);
        awaitShown("new");
    }
}
