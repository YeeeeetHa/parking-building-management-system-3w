package dao;

import dto.Qrcard;
import dto.Qrcardsession;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.LockModeType;
import javax.persistence.TypedQuery;

/**
 * JPA controller for {@link Qrcard} — fixed walk-in QR card persistence.
 * Replaces the raw-JDBC logic previously in QrCardService.
 */
public class QrcardJpaController {

    private final EntityManagerFactory emf;

    public QrcardJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Finds a QR card by its card code and token, applying a pessimistic write
     * lock for concurrency-safe barrier operations.
     *
     * @param cardCode the QR card code (case-insensitive)
     * @param token    the QR token
     * @return the locked Qrcard entity
     * @throws javax.persistence.NoResultException if not found
     */
    public Qrcard findByCardCodeAndTokenLocked(String cardCode, String token) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            TypedQuery<Qrcard> query = em.createQuery(
                    "SELECT q FROM Qrcard q WHERE UPPER(TRIM(q.cardCode)) = :code AND q.qrToken = :token",
                    Qrcard.class);
            query.setParameter("code", cardCode.toUpperCase().trim());
            query.setParameter("token", token);
            query.setLockMode(LockModeType.PESSIMISTIC_WRITE);
            Qrcard result = query.getSingleResult();
            em.getTransaction().commit();
            return result;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    /**
     * Finds a QR card by card code and token (read-only, no lock).
     *
     * @param cardCode the QR card code (case-insensitive)
     * @param token    the QR token
     * @return the Qrcard entity, or null if not found
     */
    public Qrcard findByCardCodeAndToken(String cardCode, String token) {
        EntityManager em = getEntityManager();
        try {
            List<Qrcard> results = em.createQuery(
                    "SELECT q FROM Qrcard q WHERE UPPER(TRIM(q.cardCode)) = :code AND q.qrToken = :token",
                    Qrcard.class)
                    .setParameter("code", cardCode.toUpperCase().trim())
                    .setParameter("token", token)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    /**
     * Releases a QR card: sets status to AVAILABLE, clears active_ticket_id,
     * and marks the corresponding session as RETURNED — all in one transaction.
     *
     * @param cardId   the card ID
     * @param ticketId the active ticket ID to clear
     * @param staffId  the staff member performing the release
     */
    public void releaseCard(int cardId, int ticketId, int staffId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();

            // Update QR_card to AVAILABLE
            Qrcard card = em.find(Qrcard.class, cardId);
            if (card != null && card.getActiveTicketId() != null
                    && card.getActiveTicketId().intValue() == ticketId) {
                card.setStatus("AVAILABLE");
                card.setActiveTicketId(null);
                card.setUpdatedAt(new Date());
            }

            // Update QR_card_session to RETURNED
            em.createQuery(
                    "UPDATE Qrcardsession s SET s.status = 'RETURNED', "
                            + "s.returnedAt = :now, s.returnedByStaffId = :staffId "
                            + "WHERE s.cardId = :cardId AND s.ticketId = :ticketId AND s.status = 'ACTIVE'")
                    .setParameter("now", new Date())
                    .setParameter("staffId", staffId)
                    .setParameter("cardId", cardId)
                    .setParameter("ticketId", ticketId)
                    .executeUpdate();

            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    /**
     * Lists all QR cards ordered by card code.
     *
     * @return all QR cards
     */
    public List<Qrcard> findAll() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery("SELECT q FROM Qrcard q ORDER BY q.cardCode", Qrcard.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
