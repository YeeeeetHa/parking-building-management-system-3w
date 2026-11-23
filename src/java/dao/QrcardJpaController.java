package dao;

import dto.Qrcard;
import dto.Qrcardsession;
import dto.Staff;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;
import javax.persistence.LockModeType;

/**
 * JPA controller for {@link Qrcard} — fixed walk-in QR card persistence.
 */
public class QrcardJpaController extends BaseJpaDao<Qrcard, Integer> {

    private static final String FIND_BY_CARD_AND_TOKEN =
            "SELECT q FROM Qrcard q WHERE UPPER(TRIM(q.cardCode)) = ?1 AND q.qrToken = ?2";

    public QrcardJpaController(EntityManagerFactory emf) {
        super(emf, Qrcard.class);
    }

    public Qrcard findByCardCodeAndTokenLocked(String cardCode, String token) {
        return inTx(em -> em.createQuery(FIND_BY_CARD_AND_TOKEN, Qrcard.class)
                .setParameter(1, cardCode.toUpperCase().trim())
                .setParameter(2, token)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getSingleResult());
    }

    public Qrcard findByCardCodeAndToken(String cardCode, String token) {
        return queryFirst(FIND_BY_CARD_AND_TOKEN, Qrcard.class, cardCode.toUpperCase().trim(), token);
    }

    public Qrcardsession findActiveSessionByCardId(Integer cardId) {
        if (cardId == null) {
            return null;
        }
        return queryFirst(
                "SELECT s FROM Qrcardsession s JOIN FETCH s.ticket WHERE s.card.cardId = ?1 AND s.status = 'ACTIVE'",
                Qrcardsession.class, cardId);
    }

    public Qrcardsession findActiveSessionByTicketId(Integer ticketId) {
        if (ticketId == null) {
            return null;
        }
        return queryFirst(
                "SELECT s FROM Qrcardsession s JOIN FETCH s.card WHERE s.ticket.ticketId = ?1 AND s.status = 'ACTIVE'",
                Qrcardsession.class, ticketId);
    }

    /**
     * Releases a QR card and marks the corresponding session as RETURNED in one transaction.
     */
    public void releaseCard(int cardId, int ticketId, int staffId) {
        inTxVoid(em -> {
            Date now = new Date();
            List<Qrcardsession> activeSessions = em.createQuery(
                    "SELECT s FROM Qrcardsession s WHERE s.card.cardId = ?1 AND s.ticket.ticketId = ?2 AND s.status = 'ACTIVE'",
                    Qrcardsession.class)
                    .setParameter(1, cardId)
                    .setParameter(2, ticketId)
                    .getResultList();
            if (!activeSessions.isEmpty()) {
                Staff staffRef = em.getReference(Staff.class, staffId);
                for (Qrcardsession session : activeSessions) {
                    session.setStatus("RETURNED");
                    session.setReturnedAt(now);
                    session.setReturnedByStaff(staffRef);
                    em.merge(session);
                }
                Qrcard card = em.find(Qrcard.class, cardId);
                if (card != null) {
                    card.setStatus("AVAILABLE");
                    card.setUpdatedAt(now);
                    em.merge(card);
                }
            }
        });
    }
}
