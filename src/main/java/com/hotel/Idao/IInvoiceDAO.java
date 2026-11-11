package com.hotel.Idao;

import com.hotel.model.Invoice;

import java.util.List;

public interface IInvoiceDAO extends IGenericDAO<Invoice>
{
    Invoice findByInvoiceNumber(String invoiceNumber);
    List<Invoice> findByBookingId(int bookingId);
}
