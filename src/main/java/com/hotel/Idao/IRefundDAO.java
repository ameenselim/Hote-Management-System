package com.hotel.Idao;

import com.hotel.model.Refund;

import java.util.List;

public interface IRefundDAO extends IGenericDAO<Refund>
{
    List<Refund> findByPaymentId(int paymentId);
}
