package com.hotel.dao;

import com.hotel.Idao.IEmployeeDAO;
import com.hotel.model.Employee;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;

public class EmployeeDAO extends GenericDAO<Employee> implements IEmployeeDAO {

    public EmployeeDAO() {
        super(Employee.class);
    }

    @Override
    public Employee findByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT e FROM Employee e WHERE LOWER(e.email) = LOWER(:email)";
            return em.createQuery(jpql, Employee.class)
                    .setParameter("email", email.trim())
                    .getSingleResult();
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    @Override
    public Employee findByUserId(int userId) {
        if (userId <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT e FROM Employee e WHERE e.user.userId = :userId";
            return em.createQuery(jpql, Employee.class)
                    .setParameter("userId", userId)
                    .getSingleResult();
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }
}
