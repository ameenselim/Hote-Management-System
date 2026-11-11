package com.hotel.dao;

import com.hotel.Idao.IGuestDAO;
import com.hotel.model.Guest;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;

import java.util.List;

public class GuestDAO extends GenericDAO<Guest> implements IGuestDAO {

    public GuestDAO() {
        super(Guest.class);
    }

    @Override
    public Guest findByNationalId(String nationalId) {
        if (nationalId == null || nationalId.trim().isEmpty()) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT g FROM Guest g WHERE g.nationalId = :nationalId";
            return em.createQuery(jpql, Guest.class)
                    .setParameter("nationalId", nationalId.trim())
                    .getSingleResult();
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    @Override
    public Guest findByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT g FROM Guest g WHERE LOWER(g.email) = LOWER(:email)";
            return em.createQuery(jpql, Guest.class)
                    .setParameter("email", email.trim())
                    .getSingleResult();
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    @Override
    public Guest findByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT g FROM Guest g WHERE g.phone = :phone";
            return em.createQuery(jpql, Guest.class)
                    .setParameter("phone", phone.trim())
                    .getSingleResult();
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean hasBookingHistory(int guestId) {
        if (guestId <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(bg) FROM BookingGuest bg WHERE bg.guest.guestId = :guestId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("guestId", guestId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsByNationalId(String nationalId, int excludeGuestId) {
        if (nationalId == null || nationalId.trim().isEmpty()) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(g) FROM Guest g WHERE g.nationalId = :nationalId AND g.guestId <> :excludeId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("nationalId", nationalId.trim())
                    .setParameter("excludeId", excludeGuestId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsByEmail(String email, int excludeGuestId) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(g) FROM Guest g WHERE LOWER(g.email) = LOWER(:email) AND g.guestId <> :excludeId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("email", email.trim())
                    .setParameter("excludeId", excludeGuestId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsByPhone(String phone, int excludeGuestId) {
        if (phone == null || phone.trim().isEmpty()) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(g) FROM Guest g WHERE g.phone = :phone AND g.guestId <> :excludeId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("phone", phone.trim())
                    .setParameter("excludeId", excludeGuestId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }
}
