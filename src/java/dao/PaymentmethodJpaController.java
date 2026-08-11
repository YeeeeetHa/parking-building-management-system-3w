package dao;

import dao.exceptions.IllegalOrphanException;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Payment;
import dto.Paymentmethod;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Query;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 * JPA controller for managing {@link Paymentmethod} entity persistence.
 * Handles database CRUD operations and manages entity relationships with associated {@link Payment} entities,
 * enforcing relational integrity constraints.
 */
public class PaymentmethodJpaController implements Serializable {

    /* ── Persistence & Initialization ───────────────────────────────────────── */

    private EntityManagerFactory emf = null;

    /**
     * Constructs controller with the specified {@link EntityManagerFactory}.
     *
     * @param emf entity manager factory for managing persistence contexts
     */
    public PaymentmethodJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    /**
     * Creates and returns a new {@link EntityManager} instance.
     *
     * @return newly created EntityManager
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Entity Persistence Operations ──────────────────────────────────────── */

    /**
     * Persists a new {@link Paymentmethod} entity in the database.
     * Attaches associated {@link Payment} entities within an active transaction block.
     *
     * @param paymentmethod payment method entity instance to persist
     * @throws PreexistingEntityException if a payment method with the same ID already exists
     * @throws Exception if transaction failure occurs during persistence
     */
    public void create(Paymentmethod paymentmethod) throws PreexistingEntityException, Exception {
        if (paymentmethod.getPaymentList() == null) {
            paymentmethod.setPaymentList(new ArrayList<Payment>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            List<Payment> attachedPaymentList = new ArrayList<Payment>();
            for (Payment paymentListPaymentToAttach : paymentmethod.getPaymentList()) {
                paymentListPaymentToAttach = em.getReference(paymentListPaymentToAttach.getClass(), paymentListPaymentToAttach.getPaymentId());
                attachedPaymentList.add(paymentListPaymentToAttach);
            }
            paymentmethod.setPaymentList(attachedPaymentList);
            em.persist(paymentmethod);
            for (Payment paymentListPayment : paymentmethod.getPaymentList()) {
                Paymentmethod oldPaymentMethodIdOfPaymentListPayment = paymentListPayment.getPaymentMethodId();
                paymentListPayment.setPaymentMethodId(paymentmethod);
                paymentListPayment = em.merge(paymentListPayment);
                if (oldPaymentMethodIdOfPaymentListPayment != null) {
                    oldPaymentMethodIdOfPaymentListPayment.getPaymentList().remove(paymentListPayment);
                    oldPaymentMethodIdOfPaymentListPayment = em.merge(oldPaymentMethodIdOfPaymentListPayment);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findPaymentmethod(paymentmethod.getPaymentMethodId()) != null) {
                throw new PreexistingEntityException("Paymentmethod " + paymentmethod + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing {@link Paymentmethod} entity in the database.
     * Validates that non-nullable payment associations are maintained before committing the transaction.
     *
     * @param paymentmethod entity instance with updated fields
     * @throws IllegalOrphanException if an associated payment record would be left without a payment method reference
     * @throws NonexistentEntityException if the payment method entity no longer exists
     * @throws Exception if transaction failure occurs during update
     */
    public void edit(Paymentmethod paymentmethod) throws IllegalOrphanException, NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Paymentmethod persistentPaymentmethod = em.find(Paymentmethod.class, paymentmethod.getPaymentMethodId());
            List<Payment> paymentListOld = persistentPaymentmethod.getPaymentList();
            List<Payment> paymentListNew = paymentmethod.getPaymentList();
            List<String> illegalOrphanMessages = null;
            for (Payment paymentListOldPayment : paymentListOld) {
                if (!paymentListNew.contains(paymentListOldPayment)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Payment " + paymentListOldPayment + " since its paymentMethodId field is not nullable.");
                }
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            List<Payment> attachedPaymentListNew = new ArrayList<Payment>();
            for (Payment paymentListNewPaymentToAttach : paymentListNew) {
                paymentListNewPaymentToAttach = em.getReference(paymentListNewPaymentToAttach.getClass(), paymentListNewPaymentToAttach.getPaymentId());
                attachedPaymentListNew.add(paymentListNewPaymentToAttach);
            }
            paymentListNew = attachedPaymentListNew;
            paymentmethod.setPaymentList(paymentListNew);
            paymentmethod = em.merge(paymentmethod);
            for (Payment paymentListNewPayment : paymentListNew) {
                if (!paymentListOld.contains(paymentListNewPayment)) {
                    Paymentmethod oldPaymentMethodIdOfPaymentListNewPayment = paymentListNewPayment.getPaymentMethodId();
                    paymentListNewPayment.setPaymentMethodId(paymentmethod);
                    paymentListNewPayment = em.merge(paymentListNewPayment);
                    if (oldPaymentMethodIdOfPaymentListNewPayment != null && !oldPaymentMethodIdOfPaymentListNewPayment.equals(paymentmethod)) {
                        oldPaymentMethodIdOfPaymentListNewPayment.getPaymentList().remove(paymentListNewPayment);
                        oldPaymentMethodIdOfPaymentListNewPayment = em.merge(oldPaymentMethodIdOfPaymentListNewPayment);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = paymentmethod.getPaymentMethodId();
                if (findPaymentmethod(id) == null) {
                    throw new NonexistentEntityException("The paymentmethod with id " + id + " no longer exists.");
                }
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Deletes a {@link Paymentmethod} entity by primary key ID.
     * Verifies that no dependent {@link Payment} entities exist prior to deletion.
     *
     * @param id primary key identifier of entity to delete
     * @throws IllegalOrphanException if dependent payment records remain linked
     * @throws NonexistentEntityException if entity is not found
     */
    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Paymentmethod paymentmethod;
            try {
                paymentmethod = em.getReference(Paymentmethod.class, id);
                paymentmethod.getPaymentMethodId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The paymentmethod with id " + id + " no longer exists.", enfe);
            }
            List<String> illegalOrphanMessages = null;
            List<Payment> paymentListOrphanCheck = paymentmethod.getPaymentList();
            for (Payment paymentListOrphanCheckPayment : paymentListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Paymentmethod (" + paymentmethod + ") cannot be destroyed since the Payment " + paymentListOrphanCheckPayment + " in its paymentList field has a non-nullable paymentMethodId field.");
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            em.remove(paymentmethod);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Query & Retrieval Operations ────────────────────────────────────────── */

    /**
     * Retrieves all {@link Paymentmethod} entities.
     *
     * @return list of all payment method entities
     */
    public List<Paymentmethod> findPaymentmethodEntities() {
        return findPaymentmethodEntities(true, -1, -1);
    }

    /**
     * Retrieves a paginated list of {@link Paymentmethod} entities.
     *
     * @param maxResults  maximum number of records to return
     * @param firstResult index of first result record
     * @return paginated list of payment method entities
     */
    public List<Paymentmethod> findPaymentmethodEntities(int maxResults, int firstResult) {
        return findPaymentmethodEntities(false, maxResults, firstResult);
    }

    private List<Paymentmethod> findPaymentmethodEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Paymentmethod.class));
            Query q = em.createQuery(cq);
            if (!all) {
                q.setMaxResults(maxResults);
                q.setFirstResult(firstResult);
            }
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Finds a single {@link Paymentmethod} entity by primary key ID.
     *
     * @param id primary key identifier
     * @return matching entity or null if not found
     */
    public Paymentmethod findPaymentmethod(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Paymentmethod.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Returns the total count of {@link Paymentmethod} entities in the database.
     *
     * @return total record count
     */
    public int getPaymentmethodCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Paymentmethod> rt = cq.from(Paymentmethod.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
}

