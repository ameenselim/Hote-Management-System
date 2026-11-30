package com.hotel.dao;

import com.hotel.Idao.IBookingDAO;
import com.hotel.model.Booking;
import com.hotel.model.BookingRoom;
import com.hotel.model.Room;
import com.hotel.model.enums.BookingStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.List;

public class BookingDAO extends GenericDAO<Booking> implements IBookingDAO{

    public BookingDAO()
    {
        super(Booking.class);
    }

    @Override
    public void save(Booking entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            validateReferenceAndRoomLocksInTransaction(em, entity, 0);
            em.persist(entity);
            transaction.commit();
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
    public Booking update(Booking entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            validateReferenceAndRoomLocksInTransaction(em, entity, entity.getBookingId());
            Booking merged = em.merge(entity);
            initializeBookingCollections(merged);
            transaction.commit();
            return merged;
        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    // Validate booking reference uniqueness and room availability within a transaction
    private void validateReferenceAndRoomLocksInTransaction(EntityManager em, Booking booking, int excludeBookingId) {
        if (booking.getBookingReference() != null && !booking.getBookingReference().trim().isEmpty()) {
            String refJpql = "SELECT COUNT(b) FROM Booking b WHERE LOWER(b.bookingReference) = LOWER(:ref) AND b.bookingId <> :excludeId";
            Long refCount = em.createQuery(refJpql, Long.class)
                    .setParameter("ref", booking.getBookingReference().trim())
                    .setParameter("excludeId", excludeBookingId)
                    .getSingleResult();
            if (refCount != null && refCount > 0) {
                throw new IllegalStateException("Booking reference '" + booking.getBookingReference().trim() + "' already exists.");
            }
        }

        // Check for overlapping bookings for each room in the booking
        if (booking.getBookingStatus() != BookingStatus.CANCELLED
                && booking.getBookingRooms() != null
                && booking.getCheckInDate() != null
                && booking.getCheckOutDate() != null) {
            for (BookingRoom br : booking.getBookingRooms()) {
                if (br == null || br.getRoom() == null || br.getRoom().getRoomId() <= 0) {
                    continue;
                }
                int roomId = br.getRoom().getRoomId();
                Room lockedRoom = em.find(Room.class, roomId, LockModeType.PESSIMISTIC_WRITE);
                if (lockedRoom == null) {
                    throw new IllegalArgumentException("Room not found with ID: " + roomId);
                }
                String overlapJpql = """
                        SELECT COUNT(b) FROM Booking b
                        JOIN b.bookingRooms br
                        WHERE br.room.roomId = :roomId
                          AND b.bookingId <> :excludeId
                          AND b.bookingStatus <> :cancelled
                          AND b.checkInDate < :checkOut
                          AND b.checkOutDate > :checkIn
                        """;
                Long count = em.createQuery(overlapJpql, Long.class)
                        .setParameter("roomId", roomId)
                        .setParameter("excludeId", excludeBookingId)
                        .setParameter("cancelled", BookingStatus.CANCELLED)
                        .setParameter("checkIn", booking.getCheckInDate())
                        .setParameter("checkOut", booking.getCheckOutDate())
                        .getSingleResult();
                if (count != null && count > 0) {
                    throw new IllegalStateException("Room " + lockedRoom.getRoomNumber() + " is already booked during this period.");
                }
            }
        }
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

    // Helper method to initialize collections in Booking entity to avoid LazyInitializationException
    private void initializeBookingCollections(Booking booking) {
        if (booking.getBookingRooms() != null) {
            booking.getBookingRooms().forEach(br -> {
                if (br.getRoom() != null) {
                    br.getRoom().getRoomNumber();
                    if (br.getRoom().getRoomType() != null) {
                        br.getRoom().getRoomType().getName();
                    }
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
                    bg.getGuest().getFirstName();
                }
            });
        }
    }

    // Check if there are overlapping bookings for a specific room within a date range, excluding a specific booking ID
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

    // Check if there are any active or future bookings for a specific room starting from a given date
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

    // Check if there is any booking history for a specific room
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

    @Override
    public boolean hasPackageBookingHistory(int packageId) {
        if (packageId <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(bp) FROM BookingPackage bp WHERE bp.packageEntity.packageId = :packageId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("packageId", packageId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean hasServiceBookingHistory(int serviceId) {
        if (serviceId <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(bs) FROM BookingService bs WHERE bs.service.serviceId = :serviceId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("serviceId", serviceId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    // Check if a booking reference exists, excluding a specific booking ID
    @Override
    public boolean existsByBookingReference(String bookingReference, int excludeBookingId) {
        if (bookingReference == null || bookingReference.trim().isEmpty()) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(b) FROM Booking b WHERE LOWER(b.bookingReference) = LOWER(:ref) AND b.bookingId <> :excludeId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("ref", bookingReference.trim())
                    .setParameter("excludeId", excludeBookingId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }
}
