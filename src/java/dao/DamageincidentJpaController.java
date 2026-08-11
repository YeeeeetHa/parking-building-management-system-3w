package dao;

import dto.Damageincident;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import constants.SQLCommands;

/** Persistence operations for {@link Damageincident} workflow records. */
public class DamageincidentJpaController {

    private final EntityManagerFactory entityManagerFactory;

    /**
     * Creates a controller backed by the supplied factory.
     *
     * @param entityManagerFactory the shared persistence factory
     */
    public DamageincidentJpaController(EntityManagerFactory entityManagerFactory) {
        this.entityManagerFactory = entityManagerFactory;
    }

    /**
     * Opens an entity manager for one DAO operation.
     *
     * @return a new entity manager
     */
    public EntityManager getEntityManager() {
        return entityManagerFactory.createEntityManager();
    }

    /**
     * Creates a submitted damage report and returns its generated identifier.
     *
     * @param incident the incident to persist
     * @return the generated incident identifier
     */
    public Integer createIncident(Damageincident incident) {
        EntityManager em = getEntityManager();
        try {
            Date now = new Date();
            incident.setStatus("submitted");
            incident.setCreatedAt(now);
            incident.setUpdatedAt(now);
            em.getTransaction().begin();
            em.persist(incident);
            em.getTransaction().commit();
            return incident.getDamageIncidentId();
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Lists incidents, optionally restricting results to a single status. Uses
     * {@link SQLCommands#DAMAGE_INCIDENT_LIST} and
     * {@link SQLCommands#DAMAGE_INCIDENT_LIST_BY_STATUS}.
     *
     * @param status the optional status filter
     * @return matching incidents ordered by creation time descending
     */
    public List<Damageincident> findIncidents(String status) {
        EntityManager em = getEntityManager();
        try {
            if (status == null || status.trim().isEmpty()) {
                return em.createQuery(SQLCommands.DAMAGE_INCIDENT_LIST, Damageincident.class).getResultList();
            }
            return em.createQuery(SQLCommands.DAMAGE_INCIDENT_LIST_BY_STATUS, Damageincident.class)
                    .setParameter("status", status.trim())
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Retrieves one damage incident by identifier.
     *
     * @param incidentId the incident identifier
     * @return the incident, or {@code null} when it does not exist
     */
    public Damageincident findDamageincident(Integer incidentId) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Damageincident.class, incidentId);
        } finally {
            em.close();
        }
    }

    /**
     * Approves a submitted incident with a finalized charge amount.
     *
     * @param incidentId the incident identifier
     * @param reviewedBy the reviewing staff identifier
     * @param reviewNote the optional review note
     * @param finalChargeAmount the approved charge amount
     * @return {@code true} if the status transition succeeded
     */
    public boolean approveIncident(Integer incidentId, Integer reviewedBy, String reviewNote,
            BigDecimal finalChargeAmount) {
        return transitionSubmittedIncident(incidentId, reviewedBy, reviewNote, finalChargeAmount, "approved", false);
    }

    /**
     * Rejects a submitted incident and records the reviewer decision.
     *
     * @param incidentId the incident identifier
     * @param reviewedBy the reviewing staff identifier
     * @param reviewNote the optional review note
     * @return {@code true} if the status transition succeeded
     */
    public boolean rejectIncident(Integer incidentId, Integer reviewedBy, String reviewNote) {
        return transitionSubmittedIncident(incidentId, reviewedBy, reviewNote, null, "rejected", true);
    }

    /**
     * Marks an approved incident as charged and resolved.
     *
     * @param incidentId the incident identifier
     * @param reviewedBy the handling staff identifier
     * @param chargeMethod the payment collection method
     * @return {@code true} if the status transition succeeded
     */
    public boolean chargeIncident(Integer incidentId, Integer reviewedBy, String chargeMethod) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Damageincident incident = em.find(Damageincident.class, incidentId);
            if (incident == null || !"approved".equalsIgnoreCase(incident.getStatus())) {
                rollbackIfActive(em);
                return false;
            }
            Date now = new Date();
            incident.setStatus("charged");
            incident.setReviewedBy(reviewedBy);
            incident.setChargeMethod(chargeMethod);
            incident.setUpdatedAt(now);
            incident.setResolvedAt(now);
            em.getTransaction().commit();
            return true;
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Applies a submitted-incident approval or rejection transition.
     *
     * @param incidentId the incident identifier
     * @param reviewedBy the reviewing staff identifier
     * @param reviewNote the optional review note
     * @param finalChargeAmount the finalized amount for approvals
     * @param targetStatus the target status
     * @param resolve whether the transition resolves the incident
     * @return {@code true} if the status transition succeeded
     */
    private boolean transitionSubmittedIncident(Integer incidentId, Integer reviewedBy, String reviewNote,
            BigDecimal finalChargeAmount, String targetStatus, boolean resolve) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Damageincident incident = em.find(Damageincident.class, incidentId);
            if (incident == null || !"submitted".equalsIgnoreCase(incident.getStatus())) {
                rollbackIfActive(em);
                return false;
            }
            Date now = new Date();
            incident.setStatus(targetStatus);
            incident.setReviewedBy(reviewedBy);
            incident.setReviewNote(reviewNote);
            incident.setFinalChargeAmount(finalChargeAmount);
            incident.setUpdatedAt(now);
            if (resolve) {
                incident.setResolvedAt(now);
            }
            em.getTransaction().commit();
            return true;
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Rolls back an entity-manager transaction if it is still active.
     *
     * @param em the entity manager to roll back
     */
    private void rollbackIfActive(EntityManager em) {
        if (em.getTransaction().isActive()) {
            em.getTransaction().rollback();
        }
    }
}
