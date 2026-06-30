package org.example.service;

import org.example.dao.OtpCodeDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Background job that periodically flips overdue ACTIVE codes to EXPIRED.
 * Runs on a single daemon thread at a fixed interval.
 */
public class OtpExpiryScheduler implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(OtpExpiryScheduler.class);

    private final OtpCodeDao otpCodeDao;
    private final int intervalSeconds;
    private final ScheduledExecutorService executor;

    public OtpExpiryScheduler(OtpCodeDao otpCodeDao, int intervalSeconds) {
        this.otpCodeDao = otpCodeDao;
        this.intervalSeconds = intervalSeconds;
        this.executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "otp-expiry-scheduler");
            t.setDaemon(true);
            return t;
        });
    }

    public void start() {
        executor.scheduleAtFixedRate(this::expireOnce, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
        log.info("OTP expiry scheduler started (every {}s)", intervalSeconds);
    }

    private void expireOnce() {
        try {
            int expired = otpCodeDao.expireOverdue(Instant.now());
            if (expired > 0) {
                log.info("Expiry scheduler marked {} code(s) as EXPIRED", expired);
            }
        } catch (RuntimeException e) {
            // Never let an exception kill the scheduled task.
            log.error("Expiry scheduler run failed", e);
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
        log.info("OTP expiry scheduler stopped");
    }
}
