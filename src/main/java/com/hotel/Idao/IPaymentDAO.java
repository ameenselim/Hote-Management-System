package com.hotel.Idao;

import com.hotel.model.Payment;

import java.util.List;

public interface IPaymentDAO extends IGenericDAO<Payment>
{
    List<Payment> findByInvoiceId(int invoiceId);
}
