package com.hotel.Idao;

import com.hotel.model.Invoice;
import com.hotel.model.enums.PaymentStatus;

import java.util.List;

/**
 * Specialized DAO interface for permanent Invoice records.
 */
public interface IInvoiceDAO extends IGenericDAO<Invoice> {

    Invoice findByBookingId(int bookingId);

    boolean existsByBookingId(int bookingId);

    List<Invoice> findByStatus(PaymentStatus status);
}
