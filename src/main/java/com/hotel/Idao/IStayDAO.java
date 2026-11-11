package com.hotel.Idao;

import com.hotel.model.Invoice;
import com.hotel.model.Stay;

import java.util.List;

/**
 * Specialized DAO interface for Stay records.
 * Supports permanent-retention queries and atomic final-checkout invoice generation.
 */
public interface IStayDAO extends IGenericDAO<Stay> {

    List<Stay> findByBookingId(int bookingId);

    List<Stay> findByRoomId(int roomId);

    List<Stay> findByGuestId(int guestId);

    List<Stay> findActiveStaysByRoomId(int roomId);

    Stay findActiveStay(int bookingId, int roomId, int guestId);

    boolean hasActiveStay(int bookingId, int roomId, int guestId);

    boolean existsByBookingId(int bookingId);

    boolean existsByRoomId(int roomId);

    boolean existsByGuestId(int guestId);

    /**
     * Atomically updates the Stay checkout timestamp and, when final checkout is reached,
     * persists the generated Invoice within a single database transaction.
     */
    Invoice checkOutStayAndGenerateInvoice(Stay stay, Invoice invoice);
}
