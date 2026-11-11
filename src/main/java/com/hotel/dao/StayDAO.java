package com.hotel.dao;

import com.hotel.Idao.IStayDAO;
import com.hotel.model.Invoice;
import com.hotel.model.Stay;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

/**
 * DAO implementation for permanent Stay entities.
 */
public class StayDAO extends GenericDAO<Stay> implements IStayDAO {

    public StayDAO() {
        super(Stay.class);
    }

    @Override
    public Stay findById(int id) {
        if (id <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT s FROM Stay s LEFT JOIN FETCH s.booking LEFT JOIN FETCH s.room LEFT JOIN FETCH s.guest WHERE s.stayId = :id";
            List<Stay> results = em.createQuery(jpql, Stay.class)
                    .setParameter("id", id)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Stay> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT s FROM Stay s LEFT JOIN FETCH s.booking LEFT JOIN FETCH s.room LEFT JOIN FETCH s.guest ORDER BY s.stayId DESC";
            return em.createQuery(jpql, Stay.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<Stay> findByBookingId(int bookingId) {
        if (bookingId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT s FROM Stay s LEFT JOIN FETCH s.booking LEFT JOIN FETCH s.room LEFT JOIN FETCH s.guest WHERE s.booking.bookingId = :bookingId ORDER BY s.stayId ASC";
            return em.createQuery(jpql, Stay.class)
                    .setParameter("bookingId", bookingId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<Stay> findByRoomId(int roomId) {
        if (roomId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT s FROM Stay s LEFT JOIN FETCH s.booking LEFT JOIN FETCH s.room LEFT JOIN FETCH s.guest WHERE s.room.roomId = :roomId ORDER BY s.stayId DESC";
            return em.createQuery(jpql, Stay.class)
                    .setParameter("roomId", roomId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<Stay> findByGuestId(int guestId) {
        if (guestId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT s FROM Stay s LEFT JOIN FETCH s.booking LEFT JOIN FETCH s.room LEFT JOIN FETCH s.guest WHERE s.guest.guestId = :guestId ORDER BY s.stayId DESC";
            return em.createQuery(jpql, Stay.class)
                    .setParameter("guestId", guestId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<Stay> findActiveStaysByRoomId(int roomId) {
        if (roomId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT s FROM Stay s LEFT JOIN FETCH s.booking LEFT JOIN FETCH s.room LEFT JOIN FETCH s.guest WHERE s.room.roomId = :roomId AND s.actualCheckOut IS NULL";
            return em.createQuery(jpql, Stay.class)
                    .setParameter("roomId", roomId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public Stay findActiveStay(int bookingId, int roomId, int guestId) {
        if (bookingId <= 0 || roomId <= 0 || guestId <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT s FROM Stay s LEFT JOIN FETCH s.booking LEFT JOIN FETCH s.room LEFT JOIN FETCH s.guest WHERE s.booking.bookingId = :bookingId "
                    + "AND s.room.roomId = :roomId AND s.guest.guestId = :guestId AND s.actualCheckOut IS NULL";
            List<Stay> results = em.createQuery(jpql, Stay.class)
                    .setParameter("bookingId", bookingId)
                    .setParameter("roomId", roomId)
                    .setParameter("guestId", guestId)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public boolean hasActiveStay(int bookingId, int roomId, int guestId) {
        return findActiveStay(bookingId, roomId, guestId) != null;
    }

    @Override
    public boolean existsByBookingId(int bookingId) {
        return countByProperty("s.booking.bookingId", bookingId);
    }

    @Override
    public boolean existsByRoomId(int roomId) {
        return countByProperty("s.room.roomId", roomId);
    }

    @Override
    public boolean existsByGuestId(int guestId) {
        return countByProperty("s.guest.guestId", guestId);
    }

    private boolean countByProperty(String path, int id) {
        if (id <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(s) FROM Stay s WHERE " + path + " = :id";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("id", id)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public Invoice checkOutStayAndGenerateInvoice(Stay stay, Invoice invoice) {
        if (stay == null) {
            throw new IllegalArgumentException("Stay cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(stay);
            if (invoice != null) {
                em.persist(invoice);
            }
            tx.commit();
            return invoice;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }
}
