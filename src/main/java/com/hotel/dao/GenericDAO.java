package com.hotel.dao;

import com.hotel.Idao.IGenericDAO;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class GenericDAO<T> implements IGenericDAO<T> {

    private final Class<T> entityClass;

    public GenericDAO(Class<T> entityClass) {
        this.entityClass = entityClass;
    }

    // CREATE
    public void save(T entity) {
        EntityManager em = JPAUtil.getEntityManagerFactory()
                .createEntityManager();

        EntityTransaction transaction = em.getTransaction();

        try {
            transaction.begin();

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

    // READ BY ID
    public T findById(int id) {
        EntityManager em = JPAUtil.getEntityManagerFactory()
                .createEntityManager();

        try {
            return em.find(entityClass, id);

        } finally {
            em.close();
        }
    }

    // READ ALL
    public List<T> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory()
                .createEntityManager();

        try {
            String jpql = "SELECT e FROM "
                    + entityClass.getSimpleName() + " e";

            return em.createQuery(jpql, entityClass)
                    .getResultList();

        } finally {
            em.close();
        }
    }

    // UPDATE
    public T update(T entity) {
        EntityManager em = JPAUtil.getEntityManagerFactory()
                .createEntityManager();

        EntityTransaction transaction = em.getTransaction();

        try {
            transaction.begin();

            T updatedEntity = em.merge(entity);

            transaction.commit();

            return updatedEntity;

        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw e;

        } finally {
            em.close();
        }
    }

    // DELETE BY ID
    public void deleteById(int id) {
        EntityManager em = JPAUtil.getEntityManagerFactory()
                .createEntityManager();

        EntityTransaction transaction = em.getTransaction();

        try {
            transaction.begin();

            T entity = em.find(entityClass, id);

            if (entity != null) {
                em.remove(entity);
            }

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
}