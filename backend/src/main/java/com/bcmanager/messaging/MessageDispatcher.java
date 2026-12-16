package com.bcmanager.messaging;

import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends the queued messages. Runs on its own threads, in batches, so a slow provider never blocks the other scheduled
 * jobs or a web request. A failed message is retried with a growing delay until its retries are used up, then marked
 * FAILED. Several application instances are not supported (one dispatcher is assumed).
 */
@Component
public class MessageDispatcher {

    private static final Logger log = LoggerFactory.getLogger(MessageDispatcher.class);
    private static final Duration STALE_AFTER = Duration.ofMinutes(10);
    private static final long[] BACKOFF_MINUTES = {1, 3, 9, 27, 60};

    private final MessageLogRepository repository;
    private final ChannelRouter router;
    private final MessagingProperties props;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final ExecutorService workers;
    private final ExecutorService coordinator = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "message-dispatcher");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean again = new AtomicBoolean(false);

    public MessageDispatcher(MessageLogRepository repository, ChannelRouter router, MessagingProperties props,
                             PlatformTransactionManager txManager, Clock clock) {
        this.repository = repository;
        this.router = router;
        this.props = props;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
        int n = Math.max(1, props.workers());
        this.workers = Executors.newFixedThreadPool(n, r -> {
            Thread t = new Thread(r, "message-sender");
            t.setDaemon(true);
            return t;
        });
    }

    @PreDestroy
    void stop() {
        coordinator.shutdown();
        workers.shutdown();
    }

    /** Asks the dispatcher to look for work now, without waiting for the next poll. Returns immediately. */
    public void kick() {
        again.set(true);
        coordinator.execute(this::drain);
    }

    /** Safety net: picks up retries that are due and anything left over after a restart. */
    @Scheduled(fixedDelayString = "${app.messaging.poll-ms:15000}", initialDelayString = "${app.messaging.initial-delay-ms:20000}")
    public void poll() {
        kick();
    }

    private void drain() {
        if (!running.compareAndSet(false, true)) {
            return; // the running pass will notice the "again" flag
        }
        try {
            while (again.getAndSet(false)) {
                int sent;
                do {
                    sent = dispatchBatch();
                } while (sent > 0);
            }
        } catch (RuntimeException ex) {
            log.error("The message dispatcher failed.", ex);
        } finally {
            running.set(false);
            if (again.get()) {
                coordinator.execute(this::drain);
            }
        }
    }

    /** Claims and sends one batch. Returns how many messages were handled. */
    int dispatchBatch() {
        Instant now = Instant.now(clock);
        List<MessageLog> batch = tx.execute(status -> {
            List<MessageLog> due = repository.findDispatchable(now, now.minus(STALE_AFTER), PageRequest.of(0, Math.max(1, props.batchSize())));
            due.forEach(m -> {
                m.setStatus(MessageStatus.SENDING);
                m.setLockedAt(now);
            });
            return repository.saveAll(due);
        });
        if (batch == null || batch.isEmpty()) {
            return 0;
        }
        List<CompletableFuture<Void>> futures = batch.stream()
                .map(m -> CompletableFuture.runAsync(() -> process(m), workers))
                .toList();
        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(3, TimeUnit.MINUTES);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            log.warn("A message batch did not finish in time; unfinished messages are retried automatically.", ex);
        }
        return batch.size();
    }

    private void process(MessageLog m) {
        log.info("Notification started: id={} type={} channel={} member={}", m.getId(), m.getMessageType(), m.getChannel(), m.getMemberId());
        SendResult result;
        String provider = null;
        try {
            ChannelSender sender = router.find(m.getChannel()).orElse(null);
            if (sender == null || !sender.isConfigured()) {
                result = SendResult.retry("The " + m.getChannel() + " provider is not configured.");
            } else {
                provider = sender.providerId();
                String to = m.getChannel() == Channel.WHATSAPP ? m.getPhone() : m.getEmail();
                result = sender.send(new OutboundMessage(m.getChannel(), to, m.getMemberName(), m.getSubject(), m.getMessage(),
                        m.getMessageType(), m.getLanguage()));
            }
        } catch (RuntimeException ex) {
            result = SendResult.retry("Unexpected error: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
        record(m.getId(), provider, result);
    }

    private void record(Long id, String provider, SendResult result) {
        tx.executeWithoutResult(status -> {
            MessageLog m = repository.findById(id).orElse(null);
            if (m == null) {
                return;
            }
            Instant now = Instant.now(clock);
            if (provider != null) {
                m.setProvider(provider);
            }
            m.setLockedAt(null);
            if (result.success()) {
                m.setStatus(MessageStatus.SENT);
                m.setSentAt(now);
                m.setProviderMessageId(truncate(result.providerMessageId(), 120));
                m.setErrorMessage(null);
                log.info("Notification sent: id={} type={} channel={}", id, m.getMessageType(), m.getChannel());
            } else {
                m.setErrorMessage(truncate(result.error(), 500));
                if (result.retryable() && m.getRetries() < m.getMaxRetries()) {
                    m.setRetries(m.getRetries() + 1);
                    m.setStatus(MessageStatus.QUEUED);
                    m.setNextAttemptAt(now.plus(Duration.ofMinutes(BACKOFF_MINUTES[Math.min(m.getRetries(), BACKOFF_MINUTES.length) - 1])));
                    log.info("Retry: id={} attempt {} of {} scheduled for {}", id, m.getRetries(), m.getMaxRetries(), m.getNextAttemptAt());
                } else {
                    m.setStatus(MessageStatus.FAILED);
                    log.warn("Notification failed: id={} type={} channel={} retries={} error={}", id, m.getMessageType(),
                            m.getChannel(), m.getRetries(), m.getErrorMessage());
                }
            }
            repository.save(m);
        });
    }

    private static String truncate(String value, int max) {
        return value == null ? null : (value.length() > max ? value.substring(0, max) : value);
    }
}
