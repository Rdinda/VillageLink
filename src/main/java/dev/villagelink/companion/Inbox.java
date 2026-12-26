package dev.villagelink.companion;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * O que o jogador disse e a IA ainda vai responder. A escuta espera fora da thread do jogo. Os prazos são de relógio
 * real, porque o jogo pausa quando o jogador troca de janela.
 */
public final class Inbox implements AutoCloseable {
    /** Tempo para a IA pensar entre uma escuta e outra sem ser dada como ausente. */
    static final long PRESENCE_MILLIS = 90_000;
    static final long ANSWER_MILLIS = 30_000;
    /** Consultar o pack dá mais tempo à IA, mas só até aqui. */
    static final long MAX_ANSWER_MILLIS = 120_000;

    private final LongSupplier clock;
    private final List<String> waiting = new ArrayList<>();
    /** Muda a cada escuta, para a anterior perceber que foi substituída. */
    private int listener;
    private boolean listening;
    private boolean closed;
    private long presentUntil;
    /** Quando a mensagem mais antiga sem resposta chegou. */
    private Long unansweredSince;
    private long answerBy;

    public Inbox() {
        this(() -> System.nanoTime() / 1_000_000);
    }

    Inbox(LongSupplier clock) {
        this.clock = clock;
        this.presentUntil = clock.getAsLong();
    }

    /** @param replaced outra escuta tomou o lugar desta */
    public record Heard(List<String> messages, boolean replaced) {}

    /** Espera o jogador falar. Sem mensagens quando o prazo acaba, outra escuta começa ou o mundo fecha. */
    public synchronized Heard listen(Duration timeout) throws InterruptedException {
        int self = ++listener;
        listening = true;
        notifyAll();
        long deadline = System.nanoTime() + timeout.toNanos();
        try {
            while (waiting.isEmpty() && !closed && self == listener) {
                long left = (deadline - System.nanoTime()) / 1_000_000;
                if (left <= 0) {
                    break;
                }
                wait(left);
            }
            if (self != listener) {
                return new Heard(List.of(), true);
            }
            Heard heard = new Heard(List.copyOf(waiting), false);
            waiting.clear();
            return heard;
        } finally {
            if (self == listener) {
                listening = false;
                presentUntil = clock.getAsLong() + PRESENCE_MILLIS;
            }
        }
    }

    /** Há uma IA ouvindo, ou que ouviu há pouco. */
    public synchronized boolean isAttended() {
        return !closed && (listening || clock.getAsLong() < presentUntil);
    }

    /** Entrega a mensagem à IA. Falso quando não há nenhuma. */
    public synchronized boolean offer(String message) {
        if (!isAttended()) {
            return false;
        }
        waiting.add(message);
        if (unansweredSince == null) {
            unansweredSince = clock.getAsLong();
            answerBy = unansweredSince + ANSWER_MILLIS;
        }
        notifyAll();
        return true;
    }

    /** A IA está consultando o jogo para responder. */
    public synchronized void working() {
        long now = clock.getAsLong();
        stay();
        if (unansweredSince != null) {
            answerBy = Math.min(unansweredSince + MAX_ANSWER_MILLIS, now + ANSWER_MILLIS);
        }
    }

    /** A IA falou. */
    public synchronized void answered() {
        unansweredSince = null;
        stay();
    }

    /** Só para quem já estava ouvindo: uma IA que fala uma vez, sem escutar, não receberia as próximas mensagens. */
    private void stay() {
        if (isAttended()) {
            presentUntil = Math.max(presentUntil, clock.getAsLong() + PRESENCE_MILLIS);
        }
    }

    /** Verdadeiro uma vez, quando a IA demorou demais. O que ela não buscou é descartado. */
    public synchronized boolean giveUp() {
        if (unansweredSince == null || clock.getAsLong() < answerBy) {
            return false;
        }
        unansweredSince = null;
        waiting.clear();
        presentUntil = clock.getAsLong();
        return true;
    }

    @Override
    public synchronized void close() {
        closed = true;
        notifyAll();
    }
}
