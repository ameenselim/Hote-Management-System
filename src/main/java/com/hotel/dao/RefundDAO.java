package com.hotel.dao;

import com.hotel.Idao.IRefundDAO;
import com.hotel.model.Refund;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class RefundDAO extends GenericDAO<Refund> implements IRefundDAO {

    public RefundDAO() {
        super(Refund.class);
    }

    @Override
    public List<Refund> findByPaymentId(int paymentId) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT r FROM Refund r WHERE r.payment.paymentId = :paymentId";
            return em.createQuery(jpql, Refund.class)
                    .setParameter("paymentId", paymentId)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
