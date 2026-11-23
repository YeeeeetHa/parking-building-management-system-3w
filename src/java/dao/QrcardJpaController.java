package dao;

import dto.Qrcard;
import java.util.Date;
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

    /**
     * Releases a QR card and marks the corresponding session as RETURNED in one transaction.
     */
    public void releaseCard(int cardId, int ticketId, int staffId) {
        inTxVoid(em -> {
            Qrcard card = em.find(Qrcard.class, cardId);
            if (card != null && card.getActiveTicketId() != null
                    && card.getActiveTicketId().intValue() == ticketId) {
                card.setStatus("AVAILABLE");
                card.setActiveTicketId(null);
                card.setUpdatedAt(new Date());
            }
            executeUpdate(em,
                    "UPDATE Qrcardsession s SET s.status = 'RETURNED', s.returnedAt = ?1, s.returnedByStaffId = ?2 "
                    + "WHERE s.cardId = ?3 AND s.ticketId = ?4 AND s.status = 'ACTIVE'",
                    new Date(), staffId, cardId, ticketId);
        });
    }
}
