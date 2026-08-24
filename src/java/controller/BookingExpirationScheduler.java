package controller;

import java.util.Date;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;

import dao.BookingJpaController;
import dao.SystemConfigJpaController;
import dto.SystemConfig;

import utils.JpaFactory;

/**
 * Runs background booking maintenance while the web application is active.
 *
 * <p>Lifecycle endpoint: this {@link ServletContextListener} starts with the
 * application and has no HTTP URL pattern. Each execution expires no-show
 * bookings, releases unused reserved slots, and recalculates active overstay
 * durations through the JPA booking DAO.</p>
 *
 * @author SmartParking Team
 */
@WebListener
public class BookingExpirationScheduler implements ServletContextListener {

    private BookingJpaController bookingDao;
    private SystemConfigJpaController systemConfigDao;

    private synchronized BookingJpaController getBookingDao() {
        if (bookingDao == null) {
            bookingDao = JpaFactory.getBookingController();
        }
        return bookingDao;
    }

    private synchronized SystemConfigJpaController getSystemConfigDao() {
        if (systemConfigDao == null) {
            systemConfigDao = JpaFactory.getSystemConfigController();
        }
        return systemConfigDao;
    }

    private static final Logger LOGGER = Logger.getLogger(BookingExpirationScheduler.class.getName());
    private static final String GRACE_PERIOD_CONFIG_KEY = "GRACE_PERIOD_MINUTES";
    private static final int DEFAULT_GRACE_PERIOD_MINUTES = 30;
    private static final long INITIAL_DELAY_SECONDS = 0L;
    private static final long RUN_INTERVAL_SECONDS = 60L;
    private static final long SHUTDOWN_WAIT_SECONDS = 10L;

    private ScheduledExecutorService scheduler;

    // Servlet lifecycle handlers

    /**
     * Starts the single background maintenance task after application startup.
     *
     * @param event the servlet-context startup event
     */
    @Override
    public void contextInitialized(ServletContextEvent event) {
        try {
            scheduler = Executors.newSingleThreadScheduledExecutor(new SchedulerThreadFactory());
            scheduler.scheduleWithFixedDelay(new ExpirationTask(), INITIAL_DELAY_SECONDS,
                    RUN_INTERVAL_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE, "Unable to start booking expiration scheduler.", exception);
        }
    }

    /**
     * Stops the maintenance task when the application is shutting down.
     *
     * @param event the servlet-context shutdown event
     */
    @Override
    public void contextDestroyed(ServletContextEvent event) {
        try {
            if (scheduler == null) {
                return;
            }
            scheduler.shutdown();
            if (!scheduler.awaitTermination(SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            if (scheduler != null) {
                scheduler.shutdownNow();
            }
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING, "Unable to stop booking expiration scheduler cleanly.", exception);
        } finally {
            scheduler = null;
        }
    }

    // Scheduled task helpers

    /**
     * Executes one expiration and overstay maintenance cycle.
     */
    private void runExpirationCycle() {
        try {
            Date now = new Date();
            int graceMinutes = readGracePeriodMinutes();
            Date noShowCutoff = new Date(now.getTime() - TimeUnit.MINUTES.toMillis(graceMinutes));
            String noShowReason = "No-show: arrival exceeded the " + graceMinutes + "-minute holding period";
            int expired = getBookingDao().expireNoShowBookings(noShowCutoff, noShowReason);
            int overstay = getBookingDao().markOverstayBookings(now);
            int abandoned = getBookingDao().expireAbandonedPayments(15);
            int synced = getBookingDao().syncImminentSlotReservations(30);
            if (expired > 0 || overstay > 0 || abandoned > 0 || synced > 0) {
                LOGGER.log(Level.INFO, "Booking maintenance completed: expired={0}, overstay={1}, abandonedPayments={2}, syncedReservations={3}.",
                        new Object[] { Integer.valueOf(expired), Integer.valueOf(overstay), Integer.valueOf(abandoned), Integer.valueOf(synced) });
            }
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE, "Booking expiration scheduler failed.", exception);
        }
    }

    /**
     * Reads the configured no-show grace period, returning a safe default for
     * missing, malformed, or negative values.
     *
     * @return the non-negative grace period in minutes
     */
    private int readGracePeriodMinutes() {
        try {
            SystemConfig config = getSystemConfigDao().findSystemConfig(GRACE_PERIOD_CONFIG_KEY);
            if (config == null || config.getConfigValue() == null) {
                return DEFAULT_GRACE_PERIOD_MINUTES;
            }
            return Math.max(0, Integer.parseInt(config.getConfigValue().trim()));
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING, "Unable to read booking grace-period configuration; using default.", exception);
            return DEFAULT_GRACE_PERIOD_MINUTES;
        }
    }

    // Inner task types

    /**
     * Creates daemon scheduler threads so a failed application shutdown cannot
     * keep the server process alive.
     */
    private static final class SchedulerThreadFactory implements ThreadFactory {

        /**
         * Creates one daemon thread for the booking maintenance executor.
         *
         * @param task the task to run on the new thread
         * @return the configured daemon thread
         */
        @Override
        public Thread newThread(Runnable task) {
            Thread thread = new Thread(task, "booking-expiration-scheduler");
            thread.setDaemon(true);
            return thread;
        }
    }

    /**
     * Delegates executor invocations to the scheduler's maintenance cycle.
     */
    private final class ExpirationTask implements Runnable {

        /**
         * Runs one scheduled booking-maintenance cycle.
         */
        @Override
        public void run() {
            runExpirationCycle();
        }
    }
}
