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
    public Guest findById(int id) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            Guest guest = em.find(Guest.class, id);
            if (guest != null) {
                initializeGuestCollections(guest);
            }
            return guest;
        } finally {
            em.close();
        }
    }

    @Override
    public List<Guest> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT g FROM Guest g";
            List<Guest> guests = em.createQuery(jpql, Guest.class).getResultList();
            for (Guest guest : guests) {
                initializeGuestCollections(guest);
            }
            return guests;
        } finally {
            em.close();
        }
    }

    @Override
    public Guest findByNationalId(String nationalId) {
        if (nationalId == null || nationalId.trim().isEmpty()) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT g FROM Guest g WHERE g.nationalId = :nationalId";
            Guest guest = em.createQuery(jpql, Guest.class)
                    .setParameter("nationalId", nationalId.trim())
                    .getSingleResult();
            if (guest != null) {
                initializeGuestCollections(guest);
            }
            return guest;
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
            Guest guest = em.createQuery(jpql, Guest.class)
                    .setParameter("email", email.trim())
                    .getSingleResult();
            if (guest != null) {
                initializeGuestCollections(guest);
            }
            return guest;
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
            Guest guest = em.createQuery(jpql, Guest.class)
                    .setParameter("phone", phone.trim())
                    .getSingleResult();
            if (guest != null) {
                initializeGuestCollections(guest);
            }
            return guest;
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    private void initializeGuestCollections(Guest guest) {
        if (guest.getBookingGuests() != null) {
            guest.getBookingGuests().forEach(bg -> {
                if (bg.getBooking() != null) {
                    bg.getBooking().getBookingReference();
                }
            });
        }
    }
}
