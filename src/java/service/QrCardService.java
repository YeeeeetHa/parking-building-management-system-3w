package service;

import dao.QrcardJpaController;
import dto.Qrcard;
import utils.JpaFactory;
import utils.QRUtils;

import javax.persistence.EntityManager;

/**
 * QrCardService — persistence operations for fixed walk-in QR cards.
 *
 * <p>Uses {@link QrcardJpaController} (JPA/EclipseLink) for all database access.
 * Migrated from raw JDBC (DbUtils).</p>
 */
public class QrCardService {

    private final QrcardJpaController dao = new QrcardJpaController(
            JpaFactory.getEntityManagerFactory());

    /* ── Result types ─────────────────────────────────────────────────────── */

    public static class WalkInCardScan {
        public final int cardId;
        public final String cardCode;
        public final int ticketId;
        public final String ticketToken;

        public WalkInCardScan(int cardId, String cardCode, int ticketId, String ticketToken) {
            this.cardId = cardId;
            this.cardCode = cardCode;
            this.ticketId = ticketId;
            this.ticketToken = ticketToken;
        }
    }

    public static class CardTicket {
        public final String cardCode;
        public final int ticketId;
        public final String ticketToken;

        public CardTicket(String cardCode, int ticketId, String ticketToken) {
            this.cardCode = cardCode;
            this.ticketId = ticketId;
            this.ticketToken = ticketToken;
        }
    }

    public static class QrCardException extends Exception {
        public final int httpStatus;
        public final String code;

        public QrCardException(int httpStatus, String code, String message) {
            super(message);
            this.httpStatus = httpStatus;
            this.code = code;
        }
    }

    /* ── Database operations ───────────────────────────────────────────────── */

    public WalkInCardScan resolveForScan(QRUtils.ParsedWalkInCard parsedCard) throws Exception {
        Qrcard card;
        try {
            card = dao.findByCardCodeAndTokenLocked(
                    parsedCard.getCardCode(), parsedCard.getToken());
        } catch (javax.persistence.NoResultException e) {
            throw new QrCardException(400, "QR_CARD_INVALID",
                    "This fixed QR card is not registered.");
        }

        validateCardForScan(card);

        String ticketToken = fetchTicketToken(card.getActiveTicketId());
        return new WalkInCardScan(card.getCardId(), card.getCardCode(),
                card.getActiveTicketId(), ticketToken);
    }

    public CardTicket resolveForPreview(QRUtils.ParsedWalkInCard parsedCard) throws Exception {
        Qrcard card = dao.findByCardCodeAndToken(
                parsedCard.getCardCode(), parsedCard.getToken());
        if (card == null) {
            throw new QrCardException(400, "QR_CARD_INVALID",
                    "This fixed QR card is not registered.");
        }

        validateCardForScan(card);

        String ticketToken = fetchTicketToken(card.getActiveTicketId());
        return new CardTicket(card.getCardCode(), card.getActiveTicketId(), ticketToken);
    }

    public void releaseCard(WalkInCardScan cardScan, int staffId) {
        dao.releaseCard(cardScan.cardId, cardScan.ticketId, staffId);
    }

    /* ── Helpers ───────────────────────────────────────────────────────────── */

    private void validateCardForScan(Qrcard card) throws QrCardException {
        String status = card.getStatus();
        Integer ticketId = card.getActiveTicketId();

        if ("LOST".equalsIgnoreCase(status) || "DISABLED".equalsIgnoreCase(status)) {
            throw new QrCardException(409, "QR_CARD_UNAVAILABLE",
                    "This fixed QR card is unavailable and cannot be used for checkout.");
        }
        if (!"IN_USE".equalsIgnoreCase(status) || ticketId == null || ticketId <= 0) {
            throw new QrCardException(409, "QR_CARD_NOT_IN_USE",
                    "This fixed QR card is not assigned to an active vehicle.");
        }
    }

    private String fetchTicketToken(int ticketId) throws QrCardException {
        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            String ticketCode = (String) em.createNativeQuery(
                    "SELECT ticket_code FROM dbo.Ticket WHERE ticket_id = ?")
                    .setParameter(1, ticketId)
                    .getSingleResult();
            String token = QRUtils.deriveToken(ticketCode);
            if (token == null || token.isEmpty()) {
                throw new QrCardException(409, "QR_CARD_TICKET_MISSING",
                        "This QR card assignment is incomplete and requires staff review.");
            }
            return token;
        } catch (javax.persistence.NoResultException e) {
            throw new QrCardException(409, "QR_CARD_TICKET_MISSING",
                    "This QR card assignment is incomplete and requires staff review.");
        } finally {
            em.close();
        }
    }
}
