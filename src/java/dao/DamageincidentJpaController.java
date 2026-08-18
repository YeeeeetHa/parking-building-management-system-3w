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
     * Creates an open damage report and returns its generated identifier.
     *
     * @param incident the incident to persist
     * @return the generated incident identifier
     */
    public Integer createIncident(Damageincident incident) {
        EntityManager em = getEntityManager();
        try {
            Date now = new Date();
            incident.setStatus("open");
            if (incident.getDamageType() == null || incident.getDamageType().trim().isEmpty()) {
                incident.setDamageType("vehicle");
            }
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
     * Lists incidents filtered by status and damage type, each optional.
     * Uses {@link SQLCommands#DAMAGE_INCIDENT_LIST},
     * {@link SQLCommands#DAMAGE_INCIDENT_LIST_BY_STATUS},
     * {@link SQLCommands#DAMAGE_INCIDENT_LIST_BY_TYPE}, and
     * {@link SQLCommands#DAMAGE_INCIDENT_LIST_BY_STATUS_TYPE}.
     *
     * @param status the optional status filter
     * @param damageType the optional damage type filter
     * @return matching incidents ordered by creation time descending
     */
    public List<Damageincident> findIncidents(String status, String damageType) {
        EntityManager em = getEntityManager();
        try {
            boolean hasStatus = status != null && !status.trim().isEmpty();
            boolean hasType = damageType != null && !damageType.trim().isEmpty();
            if (hasStatus && hasType) {
                return em.createQuery(SQLCommands.DAMAGE_INCIDENT_LIST_BY_STATUS_TYPE, Damageincident.class)
                        .setParameter("status", status.trim())
                        .setParameter("damageType", damageType.trim())
                        .getResultList();
            }
            if (hasStatus) {
                return em.createQuery(SQLCommands.DAMAGE_INCIDENT_LIST_BY_STATUS, Damageincident.class)
                        .setParameter("status", status.trim())
                        .getResultList();
            }
            if (hasType) {
                return em.createQuery(SQLCommands.DAMAGE_INCIDENT_LIST_BY_TYPE, Damageincident.class)
                        .setParameter("damageType", damageType.trim())
                        .getResultList();
            }
            return em.createQuery(SQLCommands.DAMAGE_INCIDENT_LIST, Damageincident.class).getResultList();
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
     * Resolves an open incident, optionally recording a final charge amount and
     * payment method. The single transition in the 2-state lifecycle
     * ({@code open -> resolved}).
     *
     * @param incidentId the incident identifier
     * @param reviewedBy the handling staff identifier
     * @param reviewNote the optional review note
     * @param finalChargeAmount the optional finalized charge amount
     * @param chargeMethod the optional payment collection method
     * @return {@code true} if the status transition succeeded
     */
    public boolean resolveIncident(Integer incidentId, Integer reviewedBy, String reviewNote,
            BigDecimal finalChargeAmount, String chargeMethod) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Damageincident incident = em.find(Damageincident.class, incidentId);
            if (incident == null || !"open".equalsIgnoreCase(incident.getStatus())) {
                rollbackIfActive(em);
                return false;
            }
            Date now = new Date();
            incident.setStatus("resolved");
            incident.setReviewedBy(reviewedBy);
            incident.setReviewNote(reviewNote);
            if (finalChargeAmount != null) {
                incident.setFinalChargeAmount(finalChargeAmount);
            }
            if (chargeMethod != null && !chargeMethod.trim().isEmpty()) {
                incident.setChargeMethod(chargeMethod);
            }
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
