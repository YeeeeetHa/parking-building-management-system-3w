package utils;

import dao.AuditlogJpaController;
import dao.BlacklistJpaController;
import dao.BookingJpaController;
import dao.BuildingJpaController;
import dao.CustomerIssueJpaController;
import dao.CustomerJpaController;
import dao.FeedbackAttachmentJpaController;
import dao.FeedbackJpaController;
import dao.FloorJpaController;
import dao.IssueAttachmentJpaController;
import dao.MonthlyPassJpaController;
import dao.MonthlyPassPlanJpaController;
import dao.OverstayDebtJpaController;
import dao.ParkingareaJpaController;
import dao.ParkingslotJpaController;
import dao.PricingrulesJpaController;
import dao.RefundexceptionJpaController;
import dao.ShifttemplateJpaController;
import dao.SlotholdJpaController;
import dao.StaffJpaController;
import dao.StaffassignmentJpaController;
import dao.SystemConfigJpaController;
import dao.SystemNotificationJpaController;
import dao.TicketJpaController;
import dao.VehicleJpaController;
import dao.VehicleOwnershipHistoryJpaController;
import dao.VehicletypeJpaController;
import dao.WalkInJpaController;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;

/**
 * JpaFactory — singleton factory that provides access to all JPA controllers.
 *
 * <p>
 * Instead of manually instantiating each JPA controller with an
 * {@code EntityManagerFactory} everywhere, callers simply use:
 * </p>
 *
 * <pre>{@code
 *   BookingJpaController bookingDao = JpaFactory.getBookingController();
 *   CustomerJpaController customerDao = JpaFactory.getCustomerController();
 * }</pre>
 *
 * <p>
 * The underlying {@code EntityManagerFactory} is created once (lazily) and
 * shared across all controllers.
 * </p>
 *
 * @author Walter Otter
 */
public class JpaFactory {

    private static volatile EntityManagerFactory emf;
    private static final Map<Class<?>, Object> CONTROLLERS = new ConcurrentHashMap<>();

    // Prevent instantiation
    private JpaFactory() {
    }

    // ========================
    //  EntityManagerFactory
    // ========================

    /**
     * Returns the shared {@link EntityManagerFactory}, creating it on first
     * call. Uses double-checked locking for thread safety.
     *
     * @return the singleton {@code EntityManagerFactory}
     */
    public static EntityManagerFactory getEntityManagerFactory() {
        if (emf == null) {
            synchronized (JpaFactory.class) {
                if (emf == null) {
                    emf = Persistence.createEntityManagerFactory("Parking_SlotPU");
                }
            }
        }
        return emf;
    }

    /**
     * Closes the shared {@code EntityManagerFactory} and clears all cached
     * controller references. Call this on application shutdown (e.g. from a
     * {@code ServletContextListener#contextDestroyed}).
     */
    public static void closeAll() {
        synchronized (JpaFactory.class) {
            if (emf != null && emf.isOpen()) {
                emf.close();
            }
            emf = null;
            CONTROLLERS.clear();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T getController(Class<T> type, Function<EntityManagerFactory, T> creator) {
        T existing = (T) CONTROLLERS.get(type);
        if (existing != null) {
            return existing;
        }
        synchronized (JpaFactory.class) {
            existing = (T) CONTROLLERS.get(type);
            if (existing == null) {
                existing = creator.apply(getEntityManagerFactory());
                CONTROLLERS.put(type, existing);
            }
            return existing;
        }
    }

    // ========================
    //  Controller accessors
    // ========================

    public static AuditlogJpaController getAuditlogController() {
        return getController(AuditlogJpaController.class, AuditlogJpaController::new);
    }

    public static BlacklistJpaController getBlacklistController() {
        return getController(BlacklistJpaController.class, BlacklistJpaController::new);
    }

    public static OverstayDebtJpaController getOverstayDebtController() {
        return getController(OverstayDebtJpaController.class, OverstayDebtJpaController::new);
    }

    public static BookingJpaController getBookingController() {
        return getController(BookingJpaController.class, BookingJpaController::new);
    }

    public static BuildingJpaController getBuildingController() {
        return getController(BuildingJpaController.class, BuildingJpaController::new);
    }

    public static CustomerJpaController getCustomerController() {
        return getController(CustomerJpaController.class, CustomerJpaController::new);
    }

    /**
     * Returns the shared JPA controller for customer-reported issues.
     *
     * @return the lazily initialized customer-issue controller
     */
    public static CustomerIssueJpaController getCustomerIssueController() {
        return getController(CustomerIssueJpaController.class, CustomerIssueJpaController::new);
    }

    public static FeedbackAttachmentJpaController getFeedbackAttachmentController() {
        return getController(FeedbackAttachmentJpaController.class, FeedbackAttachmentJpaController::new);
    }

    public static FeedbackJpaController getFeedbackController() {
        return getController(FeedbackJpaController.class, FeedbackJpaController::new);
    }

    public static IssueAttachmentJpaController getIssueAttachmentController() {
        return getController(IssueAttachmentJpaController.class, IssueAttachmentJpaController::new);
    }

    public static ParkingareaJpaController getParkingareaController() {
        return getController(ParkingareaJpaController.class, ParkingareaJpaController::new);
    }

    public static ParkingslotJpaController getParkingslotController() {
        return getController(ParkingslotJpaController.class, ParkingslotJpaController::new);
    }

    public static PricingrulesJpaController getPricingrulesController() {
        return getController(PricingrulesJpaController.class, PricingrulesJpaController::new);
    }

    public static RefundexceptionJpaController getRefundexceptionController() {
        return getController(RefundexceptionJpaController.class, RefundexceptionJpaController::new);
    }

    public static SlotholdJpaController getSlotholdController() {
        return getController(SlotholdJpaController.class, SlotholdJpaController::new);
    }

    public static StaffJpaController getStaffController() {
        return getController(StaffJpaController.class, StaffJpaController::new);
    }

    public static StaffassignmentJpaController getStaffAssignmentController() {
        return getController(StaffassignmentJpaController.class, StaffassignmentJpaController::new);
    }

    public static ShifttemplateJpaController getShiftTemplateController() {
        return getController(ShifttemplateJpaController.class, ShifttemplateJpaController::new);
    }

    public static SystemConfigJpaController getSystemConfigController() {
        return getController(SystemConfigJpaController.class, SystemConfigJpaController::new);
    }

    public static TicketJpaController getTicketController() {
        return getController(TicketJpaController.class, TicketJpaController::new);
    }

    public static VehicleJpaController getVehicleController() {
        return getController(VehicleJpaController.class, VehicleJpaController::new);
    }

    public static VehicleOwnershipHistoryJpaController getVehicleOwnershipHistoryController() {
        return getController(VehicleOwnershipHistoryJpaController.class, VehicleOwnershipHistoryJpaController::new);
    }

    public static FloorJpaController getFloorController() {
        return getController(FloorJpaController.class, FloorJpaController::new);
    }

    public static VehicletypeJpaController getVehicletypeController() {
        return getController(VehicletypeJpaController.class, VehicletypeJpaController::new);
    }

    public static WalkInJpaController getWalkInController() {
        return getController(WalkInJpaController.class, WalkInJpaController::new);
    }

    public static MonthlyPassJpaController getMonthlyPassController() {
        return getController(MonthlyPassJpaController.class, MonthlyPassJpaController::new);
    }

    public static MonthlyPassPlanJpaController getMonthlyPassPlanController() {
        return getController(MonthlyPassPlanJpaController.class, MonthlyPassPlanJpaController::new);
    }

    public static SystemNotificationJpaController getSystemNotificationController() {
        return getController(SystemNotificationJpaController.class, SystemNotificationJpaController::new);
    }
}
