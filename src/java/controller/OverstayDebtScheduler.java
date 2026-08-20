package controller;

import dao.BlacklistJpaController;
import dao.BlacklistJpaController.BlacklistException;
import dao.BlacklistJpaController.BlacklistRecord;
import dao.OverstayDebtJpaController;
import dto.OverstayDebt;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;
import utils.JpaFactory;
import service.OverstayDebtPolicy;

/** Automatically blacklists overstay debts whose payment deadline has passed. */
@WebListener
public class OverstayDebtScheduler implements ServletContextListener {

    private static final Logger LOGGER = Logger.getLogger(OverstayDebtScheduler.class.getName());
    private static final long INITIAL_DELAY_SECONDS = 30L;
    private static final long RUN_INTERVAL_SECONDS = 60L;
    private static final long SHUTDOWN_WAIT_SECONDS = 10L;

    private ScheduledExecutorService scheduler;
    private OverstayDebtJpaController debtDao;
    private BlacklistJpaController blacklistDao;

    private synchronized OverstayDebtJpaController getDebtDao() {
        if (debtDao == null) debtDao = JpaFactory.getOverstayDebtController();
        return debtDao;
    }

    private synchronized BlacklistJpaController getBlacklistDao() {
        if (blacklistDao == null) blacklistDao = JpaFactory.getBlacklistController();
        return blacklistDao;
    }

    @Override
    public void contextInitialized(ServletContextEvent event) {
        try {
            scheduler = Executors.newSingleThreadScheduledExecutor(new SchedulerThreadFactory());
            scheduler.scheduleWithFixedDelay(new DebtScanTask(), INITIAL_DELAY_SECONDS,
                    RUN_INTERVAL_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE, "Unable to start overstay-debt scheduler.", exception);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        try {
            if (scheduler == null) return;
            scheduler.shutdown();
            if (!scheduler.awaitTermination(SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            if (scheduler != null) scheduler.shutdownNow();
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING, "Unable to stop overstay-debt scheduler cleanly.", exception);
        } finally {
            scheduler = null;
        }
    }

    private void runDebtScan() {
        List<OverstayDebt> expired;
        try {
            expired = getDebtDao().findExpired();
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load expired overstay debts.", exception);
            return;
        }

        int blacklisted = 0;
        for (OverstayDebt debt : expired) {
            try {
                if (blacklistDebt(debt)) blacklisted++;
            } catch (RuntimeException exception) {
                LOGGER.log(Level.SEVERE, "Unable to blacklist overstay debt #"
                        + debt.getOverstayDebtId() + ".", exception);
            }
        }
        if (blacklisted > 0) {
            LOGGER.log(Level.INFO, "Overstay-debt scan blacklisted {0} expired debt(s).",
                    Integer.valueOf(blacklisted));
        }
    }

    private boolean blacklistDebt(OverstayDebt debt) {
        if (debt == null || debt.getOverstayDebtId() == null) return false;
        int debtId = debt.getOverstayDebtId().intValue();
        BlacklistRecord entry;
        try {
            entry = getBlacklistDao().createFinancial(debt.getCustomerName(),
                    debt.getCustomerEmail(), debt.getLicensePlate(),
                    OverstayDebtPolicy.blacklistReason(debt.getAmount(), debt.getBookingId()), debtId);
        } catch (BlacklistException exception) {
            // A payment/cancellation may win the row lock after findExpired().
            if ("DEBT_NOT_PAYABLE".equals(exception.getCode())) {
                compensateIfSettled(debtId);
                return false;
            }
            throw exception;
        }

        if (getDebtDao().markBlacklisted(debtId, entry.getBlacklistId())) return true;

        // createFinancial and markBlacklisted are separate guarded transactions.
        // If payment wins between them, remove the now-orphaned financial row.
        compensateIfSettled(debtId);
        return false;
    }

    private void compensateIfSettled(int debtId) {
        OverstayDebt current = getDebtDao().findById(debtId);
        if (current != null && ("PAID".equalsIgnoreCase(current.getStatus())
                || "CANCELLED".equalsIgnoreCase(current.getStatus()))) {
            getBlacklistDao().removeFinancialByDebt(debtId);
        }
    }

    private static final class SchedulerThreadFactory implements ThreadFactory {
        @Override
        public Thread newThread(Runnable task) {
            Thread thread = new Thread(task, "overstay-debt-scheduler");
            thread.setDaemon(true);
            return thread;
        }
    }

    private final class DebtScanTask implements Runnable {
        @Override
        public void run() {
            runDebtScan();
        }
    }
}
