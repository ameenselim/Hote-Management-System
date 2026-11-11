package com.hotel.dao;

import com.hotel.Idao.IStayDAO;
import com.hotel.model.Stay;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class StayDAO extends GenericDAO<Stay> implements IStayDAO {

    public StayDAO() {
        super(Stay.class);
    }

    @Override
    public Stay findByBookingId(int bookingId) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT s FROM Stay s WHERE s.booking.bookingId = :bookingId";
            List<Stay> results = em.createQuery(jpql, Stay.class)
                    .setParameter("bookingId", bookingId)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }
}
