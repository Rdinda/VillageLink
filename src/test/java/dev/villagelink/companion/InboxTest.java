package dev.villagelink.companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class InboxTest {
    private static final Duration LONG = Duration.ofSeconds(30);

    private volatile long now = 1_000_000;
    private final Inbox inbox = new Inbox(() -> now);

    @Test
    void refusesMessagesWhileNobodyListens() {
        assertFalse(inbox.offer("oi"));
        assertFalse(inbox.giveUp());
    }

    @Test
    void wakesTheListener() throws Exception {
        CompletableFuture<List<String>> heard = listen();
        assertTrue(inbox.offer("oi"));
        assertEquals(List.of("oi"), heard.get(5, TimeUnit.SECONDS));
    }

    @Test
    void keepsMessagesBetweenListens() throws Exception {
        assertEquals(List.of(), inbox.listen(Duration.ZERO));
        assertTrue(inbox.offer("um"));
        assertTrue(inbox.offer("dois"));
        assertEquals(List.of("um", "dois"), inbox.listen(LONG));
        assertEquals(List.of(), inbox.listen(Duration.ofMillis(20)));
    }

    @Test
    void forgetsAnAbsentListener() throws Exception {
        inbox.listen(Duration.ZERO);
        now += Inbox.PRESENCE_MILLIS;
        assertFalse(inbox.offer("oi"));
    }

    @Test
    void givesUpOnceWhenTheAnswerIsLate() throws Exception {
        inbox.listen(Duration.ZERO);
        inbox.offer("oi");
        now += Inbox.ANSWER_MILLIS - 1;
        assertFalse(inbox.giveUp());
        now++;
        assertTrue(inbox.giveUp());
        assertFalse(inbox.giveUp());
        assertFalse(inbox.offer("tudo bem?"), "a IA que não respondeu conta como ausente");
        assertEquals(List.of(), inbox.listen(Duration.ZERO), "a mensagem já foi respondida pelo jogo");
    }

    @Test
    void doesNotGiveUpAfterAnAnswer() throws Exception {
        inbox.listen(Duration.ZERO);
        inbox.offer("oi");
        inbox.answered();
        now += Inbox.ANSWER_MILLIS;
        assertFalse(inbox.giveUp());
    }

    @Test
    void aNewListenerReplacesThePreviousOne() throws Exception {
        CompletableFuture<List<String>> first = listen();
        CompletableFuture<List<String>> second = CompletableFuture.supplyAsync(this::listenLong);
        assertEquals(List.of(), first.get(5, TimeUnit.SECONDS));
        assertTrue(inbox.offer("oi"));
        assertEquals(List.of("oi"), second.get(5, TimeUnit.SECONDS));
    }

    @Test
    void closingReleasesTheListener() throws Exception {
        CompletableFuture<List<String>> heard = listen();
        inbox.close();
        assertEquals(List.of(), heard.get(5, TimeUnit.SECONDS));
        assertFalse(inbox.offer("oi"));
    }

    /** Volta só quando a escuta já começou. */
    private CompletableFuture<List<String>> listen() throws InterruptedException {
        CompletableFuture<List<String>> heard = CompletableFuture.supplyAsync(this::listenLong);
        while (!inbox.isAttended()) {
            Thread.sleep(5);
        }
        return heard;
    }

    private List<String> listenLong() {
        try {
            return inbox.listen(LONG);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
