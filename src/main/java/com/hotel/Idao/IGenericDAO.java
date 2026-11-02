package com.hotel.Idao;

import java.util.List;

public interface IGenericDAO <T>
{
    void save(T entity);
    T findById(int id);
    List<T> findAll();
    T update(T entity);
    void deleteById(int id);
}
