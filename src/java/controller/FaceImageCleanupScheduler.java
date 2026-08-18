package controller;

import java.io.File;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.persistence.EntityManager;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;

import dao.SystemConfigJpaController;
import dao.TicketJpaController;
import dto.SystemConfig;
import utils.JpaFactory;
import utils.SmartParkingConfig;

/**
 * Periodically removes gate face/exit photos older than
 * {@code FACE_IMAGE_RETENTION_DAYS} and nulls the matching
 * {@code Ticket.face_image_path} column for deleted files.
 *
 * <p>Lifecycle: starts with the web application (like
 * {@link BookingExpirationScheduler}) and has no HTTP URL pattern.</p>
 */
@WebListener
public class FaceImageCleanupScheduler implements ServletContextListener {

    private static final Logger LOGGER = Logger.getLogger(FaceImageCleanupScheduler.class.getName());

    private static final long INITIAL_DELAY_SECONDS = 60L;
    private static final long RUN_INTERVAL_SECONDS = 3600L; // hourly
    private static final long SHUTDOWN_WAIT_SECONDS = 10L;

    private ScheduledExecutorService scheduler;
    private TicketJpaController ticketDao;
    private SystemConfigJpaController systemConfigDao;

    private synchronized TicketJpaController getTicketDao() {
        if (ticketDao == null) {
            ticketDao = JpaFactory.getTicketController();
        }
        return ticketDao;
    }

    private synchronized SystemConfigJpaController getSystemConfigDao() {
        if (systemConfigDao == null) {
            systemConfigDao = JpaFactory.getSystemConfigController();
        }
        return systemConfigDao;
    }

    @Override
    public void contextInitialized(ServletContextEvent event) {
        try {
            scheduler = Executors.newSingleThreadScheduledExecutor(new CleanupThreadFactory());
            scheduler.scheduleWithFixedDelay(new CleanupTask(), INITIAL_DELAY_SECONDS,
                    RUN_INTERVAL_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE, "Unable to start face-image cleanup scheduler.", exception);
        }
    }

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
            LOGGER.log(Level.WARNING, "Unable to stop face-image cleanup scheduler cleanly.", exception);
        } finally {
            scheduler = null;
        }
    }

    private void runCleanup() {
        try {
            int retentionDays = readRetentionDays();
            long cutoffMs = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(retentionDays);
            File root = evidenceRoot();
            int deleted = root.isDirectory() ? deleteOldFiles(root, cutoffMs) : 0;
            int nulled = nullMissingFacePaths();
            if (deleted > 0 || nulled > 0) {
                LOGGER.log(Level.INFO, "Face-image cleanup: deleted={0}, nulled={1}.",
                        new Object[] { Integer.valueOf(deleted), Integer.valueOf(nulled) });
            }
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE, "Face-image cleanup failed.", exception);
        }
    }

    private int readRetentionDays() {
        try {
            SystemConfig config = getSystemConfigDao().findSystemConfig("FACE_IMAGE_RETENTION_DAYS");
            if (config == null || config.getConfigValue() == null) {
                return 30;
            }
            return Math.max(1, Integer.parseInt(config.getConfigValue().trim()));
        } catch (RuntimeException exception) {
            return 30;
        }
    }

    private File evidenceRoot() {
        String configured = SmartParkingConfig.value("SCAN_EVIDENCE_DIR");
        return configured.isEmpty()
                ? SmartParkingConfig.tomcatDataDir("scan-evidence")
                : new File(configured);
    }

    private int deleteOldFiles(File dir, long cutoffMs) {
        int count = 0;
        File[] children = dir.listFiles();
        if (children == null) {
            return 0;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                count += deleteOldFiles(child, cutoffMs);
            } else if (child.isFile() && child.lastModified() < cutoffMs) {
                if (child.delete()) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Nulls {@code Ticket.face_image_path} when the file it points to no longer
     * exists. The {@code entry_image_url} column is intentionally left untouched
     * because it may hold a URL rather than a disk path.
     */
    private int nullMissingFacePaths() {
        EntityManager em = getTicketDao().getEntityManager();
        try {
            em.getTransaction().begin();
            List<?> rows = em.createNativeQuery(
                    "SELECT ticket_id, face_image_path FROM dbo.Ticket WHERE face_image_path IS NOT NULL")
                    .getResultList();
            int updated = 0;
            for (Object rowObject : rows) {
                Object[] row = (Object[]) rowObject;
                String path = row[1] == null ? "" : row[1].toString();
                if (path.isEmpty() || !new File(path).exists()) {
                    em.createNativeQuery("UPDATE dbo.Ticket SET face_image_path = NULL WHERE ticket_id = ?")
                            .setParameter(1, row[0])
                            .executeUpdate();
                    updated++;
                }
            }
            em.getTransaction().commit();
            return updated;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    private static final class CleanupThreadFactory implements ThreadFactory {
        @Override
        public Thread newThread(Runnable task) {
            Thread thread = new Thread(task, "face-image-cleanup-scheduler");
            thread.setDaemon(true);
            return thread;
        }
    }

    private final class CleanupTask implements Runnable {
        @Override
        public void run() {
            runCleanup();
        }
    }
}
