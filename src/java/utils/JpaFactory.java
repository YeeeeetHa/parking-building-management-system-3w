package utils;

import dao.AuditlogJpaController;
import dao.BlacklistJpaController;
import dao.BookingJpaController;
import dao.BuildingJpaController;
import dao.CustomerIssueJpaController;
import dao.CustomerJpaController;
import dao.FeedbackAttachmentJpaController;
import dao.FeedbackJpaController;
import dao.IssueAttachmentJpaController;
import dao.LicenseplateocrlogJpaController;
import dao.MonthlyPassJpaController;
import dao.MonthlyPassPlanJpaController;
import dao.OverstayDebtJpaController;
import dao.ParkingareaJpaController;
import dao.FloorJpaController;
import dao.ParkinglogJpaController;
import dao.ParkingslotJpaController;
import dao.PaymentJpaController;
import dao.PaymentmethodJpaController;
import dao.PricingrulesJpaController;
import dao.QrcardJpaController;
import dao.RefundexceptionJpaController;
import dao.RevenueadjustmentJpaController;
import dao.SlotholdJpaController;
import dao.StaffJpaController;
import dao.StaffassignmentJpaController;
import dao.ShifttemplateJpaController;
import dao.SystemConfigJpaController;
import dao.SystemNotificationJpaController;
import dao.TicketJpaController;
import dao.VehicleJpaController;
import dao.VehicleOwnershipHistoryJpaController;
import dao.VehicletypeJpaController;
import dao.WalkInJpaController;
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

    // ---------- Lazy singleton controllers ----------

    private static volatile AuditlogJpaController auditlogController;
    private static volatile BlacklistJpaController blacklistController;
    private static volatile BookingJpaController bookingController;
    private static volatile BuildingJpaController buildingController;
    private static volatile CustomerJpaController customerController;
    private static volatile CustomerIssueJpaController customerIssueController;
    private static volatile FeedbackAttachmentJpaController feedbackAttachmentController;
    private static volatile FeedbackJpaController feedbackController;
    private static volatile IssueAttachmentJpaController issueAttachmentController;
    private static volatile MonthlyPassJpaController monthlyPassController;
    private static volatile MonthlyPassPlanJpaController monthlyPassPlanController;
    private static volatile OverstayDebtJpaController overstayDebtController;
    private static volatile ParkingareaJpaController parkingareaController;
    private static volatile FloorJpaController floorController;
    private static volatile ParkinglogJpaController parkinglogController;
    private static volatile ParkingslotJpaController parkingslotController;
    private static volatile PaymentJpaController paymentController;
    private static volatile PaymentmethodJpaController paymentmethodController;
    private static volatile PricingrulesJpaController pricingrulesController;
    private static volatile RefundexceptionJpaController refundexceptionController;
    private static volatile RevenueadjustmentJpaController revenueadjustmentController;
    private static volatile SlotholdJpaController slotholdController;
    private static volatile StaffJpaController staffController;
    private static volatile StaffassignmentJpaController staffAssignmentController;
    private static volatile ShifttemplateJpaController shiftTemplateController;
    private static volatile SystemConfigJpaController systemConfigController;
    private static volatile SystemNotificationJpaController systemNotificationController;
    private static volatile TicketJpaController ticketController;
    private static volatile VehicleJpaController vehicleController;
    private static volatile VehicleOwnershipHistoryJpaController vehicleOwnershipHistoryController;
    private static volatile VehicletypeJpaController vehicletypeController;
    private static volatile WalkInJpaController walkInController;
    private static volatile QrcardJpaController qrcardController;
    private static volatile LicenseplateocrlogJpaController licenseplateocrlogController;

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
     * Closes the shared {@code EntityManagerFactory} and nulls all cached
     * controller references. Call this on application shutdown (e.g. from a
     * {@code ServletContextListener#contextDestroyed}).
     */
    public static void closeAll() {
        synchronized (JpaFactory.class) {
            if (emf != null && emf.isOpen()) {
                emf.close();
            }
            emf = null;

            auditlogController = null;
            blacklistController = null;
            bookingController = null;
            buildingController = null;
            customerController = null;
            customerIssueController = null;
            feedbackAttachmentController = null;
            feedbackController = null;
            issueAttachmentController = null;
            monthlyPassController = null;
            monthlyPassPlanController = null;
            overstayDebtController = null;
            parkingareaController = null;
            parkinglogController = null;
            parkingslotController = null;
            paymentController = null;
            paymentmethodController = null;
            pricingrulesController = null;
            refundexceptionController = null;
            revenueadjustmentController = null;
            slotholdController = null;
            staffController = null;
            staffAssignmentController = null;
            shiftTemplateController = null;
            systemConfigController = null;
            ticketController = null;
            vehicleController = null;
            vehicleOwnershipHistoryController = null;
            vehicletypeController = null;
            walkInController = null;
        }
    }

    // ========================
    //  Controller accessors
    // ========================

    public static AuditlogJpaController getAuditlogController() {
        if (auditlogController == null) {
            synchronized (JpaFactory.class) {
                if (auditlogController == null) {
                    auditlogController = new AuditlogJpaController(getEntityManagerFactory());
                }
            }
        }
        return auditlogController;
    }

    public static BlacklistJpaController getBlacklistController() {
        if (blacklistController == null) {
            synchronized (JpaFactory.class) {
                if (blacklistController == null) {
                    blacklistController = new BlacklistJpaController(getEntityManagerFactory());
                }
            }
        }
        return blacklistController;
    }

    public static OverstayDebtJpaController getOverstayDebtController() {
        if (overstayDebtController == null) {
            synchronized (JpaFactory.class) {
                if (overstayDebtController == null) {
                    overstayDebtController = new OverstayDebtJpaController(getEntityManagerFactory());
                }
            }
        }
        return overstayDebtController;
    }

    public static BookingJpaController getBookingController() {
        if (bookingController == null) {
            synchronized (JpaFactory.class) {
                if (bookingController == null) {
                    bookingController = new BookingJpaController(getEntityManagerFactory());
                }
            }
        }
        return bookingController;
    }

    public static BuildingJpaController getBuildingController() {
        if (buildingController == null) {
            synchronized (JpaFactory.class) {
                if (buildingController == null) {
                    buildingController = new BuildingJpaController(getEntityManagerFactory());
                }
            }
        }
        return buildingController;
    }

    public static CustomerJpaController getCustomerController() {
        if (customerController == null) {
            synchronized (JpaFactory.class) {
                if (customerController == null) {
                    customerController = new CustomerJpaController(getEntityManagerFactory());
                }
            }
        }
        return customerController;
    }

    /**
     * Returns the shared JPA controller for customer-reported issues.
     *
     * @return the lazily initialized customer-issue controller
     */
    public static CustomerIssueJpaController getCustomerIssueController() {
        if (customerIssueController == null) {
            synchronized (JpaFactory.class) {
                if (customerIssueController == null) {
                    customerIssueController = new CustomerIssueJpaController(getEntityManagerFactory());
                }
            }
        }
        return customerIssueController;
    }

    public static FeedbackAttachmentJpaController getFeedbackAttachmentController() {
        if (feedbackAttachmentController == null) {
            synchronized (JpaFactory.class) {
                if (feedbackAttachmentController == null) {
                    feedbackAttachmentController = new FeedbackAttachmentJpaController(getEntityManagerFactory());
                }
            }
        }
        return feedbackAttachmentController;
    }

    public static FeedbackJpaController getFeedbackController() {
        if (feedbackController == null) {
            synchronized (JpaFactory.class) {
                if (feedbackController == null) {
                    feedbackController = new FeedbackJpaController(getEntityManagerFactory());
                }
            }
        }
        return feedbackController;
    }

    public static IssueAttachmentJpaController getIssueAttachmentController() {
        if (issueAttachmentController == null) {
            synchronized (JpaFactory.class) {
                if (issueAttachmentController == null) {
                    issueAttachmentController = new IssueAttachmentJpaController(getEntityManagerFactory());
                }
            }
        }
        return issueAttachmentController;
    }

    public static ParkingareaJpaController getParkingareaController() {
        if (parkingareaController == null) {
            synchronized (JpaFactory.class) {
                if (parkingareaController == null) {
                    parkingareaController = new ParkingareaJpaController(getEntityManagerFactory());
                }
            }
        }
        return parkingareaController;
    }

    public static ParkinglogJpaController getParkinglogController() {
        if (parkinglogController == null) {
            synchronized (JpaFactory.class) {
                if (parkinglogController == null) {
                    parkinglogController = new ParkinglogJpaController(getEntityManagerFactory());
                }
            }
        }
        return parkinglogController;
    }

    public static ParkingslotJpaController getParkingslotController() {
        if (parkingslotController == null) {
            synchronized (JpaFactory.class) {
                if (parkingslotController == null) {
                    parkingslotController = new ParkingslotJpaController(getEntityManagerFactory());
                }
            }
        }
        return parkingslotController;
    }

    public static PaymentJpaController getPaymentController() {
        if (paymentController == null) {
            synchronized (JpaFactory.class) {
                if (paymentController == null) {
                    paymentController = new PaymentJpaController(getEntityManagerFactory());
                }
            }
        }
        return paymentController;
    }

    public static PaymentmethodJpaController getPaymentmethodController() {
        if (paymentmethodController == null) {
            synchronized (JpaFactory.class) {
                if (paymentmethodController == null) {
                    paymentmethodController = new PaymentmethodJpaController(getEntityManagerFactory());
                }
            }
        }
        return paymentmethodController;
    }

    public static PricingrulesJpaController getPricingrulesController() {
        if (pricingrulesController == null) {
            synchronized (JpaFactory.class) {
                if (pricingrulesController == null) {
                    pricingrulesController = new PricingrulesJpaController(getEntityManagerFactory());
                }
            }
        }
        return pricingrulesController;
    }

    public static RefundexceptionJpaController getRefundexceptionController() {
        if (refundexceptionController == null) {
            synchronized (JpaFactory.class) {
                if (refundexceptionController == null) {
                    refundexceptionController = new RefundexceptionJpaController(getEntityManagerFactory());
                }
            }
        }
        return refundexceptionController;
    }

    public static RevenueadjustmentJpaController getRevenueadjustmentController() {
        if (revenueadjustmentController == null) {
            synchronized (JpaFactory.class) {
                if (revenueadjustmentController == null) {
                    revenueadjustmentController = new RevenueadjustmentJpaController(getEntityManagerFactory());
                }
            }
        }
        return revenueadjustmentController;
    }

    public static SlotholdJpaController getSlotholdController() {
        if (slotholdController == null) {
            synchronized (JpaFactory.class) {
                if (slotholdController == null) {
                    slotholdController = new SlotholdJpaController(getEntityManagerFactory());
                }
            }
        }
        return slotholdController;
    }

    public static StaffJpaController getStaffController() {
        if (staffController == null) {
            synchronized (JpaFactory.class) {
                if (staffController == null) {
                    staffController = new StaffJpaController(getEntityManagerFactory());
                }
            }
        }
        return staffController;
    }

    public static StaffassignmentJpaController getStaffAssignmentController() {
        if (staffAssignmentController == null) {
            synchronized (JpaFactory.class) {
                if (staffAssignmentController == null) {
                    staffAssignmentController = new StaffassignmentJpaController(getEntityManagerFactory());
                }
            }
        }
        return staffAssignmentController;
    }

    public static ShifttemplateJpaController getShiftTemplateController() {
        if (shiftTemplateController == null) {
            synchronized (JpaFactory.class) {
                if (shiftTemplateController == null) {
                    shiftTemplateController = new ShifttemplateJpaController(getEntityManagerFactory());
                }
            }
        }
        return shiftTemplateController;
    }

    public static SystemConfigJpaController getSystemConfigController() {
        if (systemConfigController == null) {
            synchronized (JpaFactory.class) {
                if (systemConfigController == null) {
                    systemConfigController = new SystemConfigJpaController(getEntityManagerFactory());
                }
            }
        }
        return systemConfigController;
    }

    public static TicketJpaController getTicketController() {
        if (ticketController == null) {
            synchronized (JpaFactory.class) {
                if (ticketController == null) {
                    ticketController = new TicketJpaController(getEntityManagerFactory());
                }
            }
        }
        return ticketController;
    }

    public static VehicleJpaController getVehicleController() {
        if (vehicleController == null) {
            synchronized (JpaFactory.class) {
                if (vehicleController == null) {
                    vehicleController = new VehicleJpaController(getEntityManagerFactory());
                }
            }
        }
        return vehicleController;
    }

    public static VehicleOwnershipHistoryJpaController getVehicleOwnershipHistoryController() {
        if (vehicleOwnershipHistoryController == null) {
            synchronized (JpaFactory.class) {
                if (vehicleOwnershipHistoryController == null) {
                    vehicleOwnershipHistoryController = new VehicleOwnershipHistoryJpaController(getEntityManagerFactory());
                }
            }
        }
        return vehicleOwnershipHistoryController;
    }

    public static FloorJpaController getFloorController() {
        if (floorController == null) {
            synchronized (JpaFactory.class) {
                if (floorController == null) {
                    floorController = new FloorJpaController(getEntityManagerFactory());
                }
            }
        }
        return floorController;
    }

    public static VehicletypeJpaController getVehicletypeController() {
        if (vehicletypeController == null) {
            synchronized (JpaFactory.class) {
                if (vehicletypeController == null) {
                    vehicletypeController = new VehicletypeJpaController(getEntityManagerFactory());
                }
            }
        }
        return vehicletypeController;
    }

    public static WalkInJpaController getWalkInController() {
        if (walkInController == null) {
            synchronized (JpaFactory.class) {
                if (walkInController == null) {
                    walkInController = new WalkInJpaController(getEntityManagerFactory());
                }
            }
        }
        return walkInController;
    }

    public static MonthlyPassJpaController getMonthlyPassController() {
        if (monthlyPassController == null) {
            synchronized (JpaFactory.class) {
                if (monthlyPassController == null) {
                    monthlyPassController = new MonthlyPassJpaController(getEntityManagerFactory());
                }
            }
        }
        return monthlyPassController;
    }

    public static MonthlyPassPlanJpaController getMonthlyPassPlanController() {
        if (monthlyPassPlanController == null) {
            synchronized (JpaFactory.class) {
                if (monthlyPassPlanController == null) {
                    monthlyPassPlanController = new MonthlyPassPlanJpaController(getEntityManagerFactory());
                }
            }
        }
        return monthlyPassPlanController;
    }

    public static QrcardJpaController getQrcardController() {
        if (qrcardController == null) {
            synchronized (JpaFactory.class) {
                if (qrcardController == null) {
                    qrcardController = new QrcardJpaController(getEntityManagerFactory());
                }
            }
        }
        return qrcardController;
    }

    public static LicenseplateocrlogJpaController getLicenseplateocrlogController() {
        if (licenseplateocrlogController == null) {
            synchronized (JpaFactory.class) {
                if (licenseplateocrlogController == null) {
                    licenseplateocrlogController = new LicenseplateocrlogJpaController(getEntityManagerFactory());
                }
            }
        }
        return licenseplateocrlogController;
    }

    public static SystemNotificationJpaController getSystemNotificationController() {
        if (systemNotificationController == null) {
            synchronized (JpaFactory.class) {
                if (systemNotificationController == null) {
                    systemNotificationController = new SystemNotificationJpaController(getEntityManagerFactory());
                }
            }
        }
        return systemNotificationController;
    }
}
