package service;

import dao.BlacklistJpaController;
import dao.OverstayDebtJpaController;
import dto.OverstayDebt;

/**
 * Coordinates debt state changes with their system-owned blacklist entries.
 * The operations are intentionally idempotent so payment callbacks and
 * administrative retries can safely repeat them.
 */
public class OverstayDebtService {

    private final OverstayDebtJpaController debtDao;
    private final BlacklistJpaController blacklistDao;

    public OverstayDebtService(OverstayDebtJpaController debtDao,
            BlacklistJpaController blacklistDao) {
        if (debtDao == null || blacklistDao == null) {
            throw new IllegalArgumentException("Debt and blacklist controllers are required.");
        }
        this.debtDao = debtDao;
        this.blacklistDao = blacklistDao;
    }

    /** Marks a payable debt paid and removes only its FINANCIAL blacklist row. */
    public SettlementResult settlePaid(int debtId) {
        boolean changed = debtDao.markPaid(debtId);
        OverstayDebt debt = debtDao.findById(debtId);
        if (debt == null || !"PAID".equalsIgnoreCase(debt.getStatus())) {
            return new SettlementResult(debt, false, false, false);
        }
        boolean removed = blacklistDao.removeFinancialByDebt(debtId);
        return new SettlementResult(debt, true, changed, removed);
    }

    /** Cancels/waives a payable debt and lifts only its FINANCIAL restriction. */
    public SettlementResult cancel(int debtId) {
        boolean changed = debtDao.markCancelled(debtId);
        OverstayDebt debt = debtDao.findById(debtId);
        if (debt == null || !"CANCELLED".equalsIgnoreCase(debt.getStatus())) {
            return new SettlementResult(debt, false, false, false);
        }
        boolean removed = blacklistDao.removeFinancialByDebt(debtId);
        return new SettlementResult(debt, true, changed, removed);
    }

    public static final class SettlementResult {
        private final OverstayDebt debt;
        private final boolean settled;
        private final boolean stateChanged;
        private final boolean blacklistRemoved;

        private SettlementResult(OverstayDebt debt, boolean settled,
                boolean stateChanged, boolean blacklistRemoved) {
            this.debt = debt;
            this.settled = settled;
            this.stateChanged = stateChanged;
            this.blacklistRemoved = blacklistRemoved;
        }

        public OverstayDebt getDebt() { return debt; }
        public boolean isSettled() { return settled; }
        public boolean isStateChanged() { return stateChanged; }
        public boolean isBlacklistRemoved() { return blacklistRemoved; }
    }
}
