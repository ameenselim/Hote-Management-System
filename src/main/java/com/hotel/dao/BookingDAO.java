package com.hotel.dao;

import com.hotel.Idao.IBookingDAO;
import com.hotel.model.Booking;
import com.hotel.model.enums.BookingStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.time.LocalDate;
import java.util.List;

public class BookingDAO extends GenericDAO<Booking> implements IBookingDAO{

    public BookingDAO()
    {
        super(Booking.class);
    }

    @Override
    public Booking findById(int id) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            Booking booking = em.find(Booking.class, id);
            //` Initialize collections to avoid LazyInitializationException
            if (booking != null) {
                initializeBookingCollections(booking);
            }
            return booking;
        } finally {
            em.close();
        }
    }

    @Override
    public List<Booking> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT b FROM Booking b";
            List<Booking> bookings = em.createQuery(jpql, Booking.class).getResultList();
            for (Booking booking : bookings) {
                initializeBookingCollections(booking);
            }
            return bookings;
        } finally {
            em.close();
        }
    }

    private void initializeBookingCollections(Booking booking) {
        if (booking.getBookingRooms() != null) {
            booking.getBookingRooms().forEach(br -> {
                if (br.getRoom() != null) {
                    br.getRoom().getRoomNumber();
                }
            });
        }
        if (booking.getBookingPackages() != null) {
            booking.getBookingPackages().forEach(bp -> {
                if (bp.getPackageEntity() != null) {
                    bp.getPackageEntity().getName();
                }
            });
        }
        if (booking.getBookingServices() != null) {
            booking.getBookingServices().forEach(bs -> {
                if (bs.getService() != null) {
                    bs.getService().getName();
                }
            });
        }
        if (booking.getBookingGuests() != null) {
            booking.getBookingGuests().forEach(bg -> {
                if (bg.getGuest() != null) {
                    bg.getGuest().getId();
                }
            });
        }
    }

    public boolean existsOverlap(int roomId, LocalDate checkIn, LocalDate checkOut, int excludeBookingId) {
        if (checkIn == null || checkOut == null) {
            return false;
        }

        EntityManager em = JPAUtil.getEntityManagerFactory()
                .createEntityManager();

        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();

            String jpql = """
                    SELECT COUNT(b) FROM Booking b
                    JOIN b.bookingRooms br
                    WHERE br.room.roomId = :roomId
                      AND b.bookingId <> :excludeId
                      AND b.bookingStatus <> :cancelled
                      AND b.checkInDate < :checkOut
                      AND b.checkOutDate > :checkIn
                    """;
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("roomId", roomId)
                    .setParameter("excludeId", excludeBookingId)
                    .setParameter("cancelled", BookingStatus.CANCELLED)
                    .setParameter("checkIn", checkIn)
                    .setParameter("checkOut", checkOut)
                    .getSingleResult();

            transaction.commit();
            return count != null && count > 0;

        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw e;

        } finally {
            em.close();
        }
    }

    @Override
    public boolean hasActiveOrFutureBookings(int roomId, LocalDate fromDate) {
        if (fromDate == null) {
            return false;
        }

        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();

            String jpql = """
                    SELECT COUNT(b) FROM Booking b
                    JOIN b.bookingRooms br
                    WHERE br.room.roomId = :roomId
                      AND b.bookingStatus <> :cancelled
                      AND b.checkOutDate > :fromDate
                    """;
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("roomId", roomId)
                    .setParameter("cancelled", BookingStatus.CANCELLED)
                    .setParameter("fromDate", fromDate)
                    .getSingleResult();

            transaction.commit();
            return count != null && count > 0;

        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw e;

        } finally {
            em.close();
        }
    }

    @Override
    public boolean hasBookingHistory(int roomId) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();

            String jpql = """
                    SELECT COUNT(br) FROM BookingRoom br
                    WHERE br.room.roomId = :roomId
                    """;
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("roomId", roomId)
                    .getSingleResult();

            transaction.commit();
            return count != null && count > 0;

        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw e;

        } finally {
            em.close();
        }
    }
}
