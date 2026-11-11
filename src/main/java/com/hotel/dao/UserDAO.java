package com.hotel.dao;

import com.hotel.Idao.IUserDAO;
import com.hotel.model.User;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;

public class UserDAO extends GenericDAO<User> implements IUserDAO {

    public UserDAO() {
        super(User.class);
    }

    @Override
    public User findByUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT u FROM User u WHERE LOWER(u.username) = LOWER(:username)";
            return em.createQuery(jpql, User.class)
                    .setParameter("username", username.trim())
                    .getSingleResult();
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsByUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(u) FROM User u WHERE LOWER(u.username) = LOWER(:username)";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("username", username.trim())
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public long countUsersByRoleId(int roleId) {
        if (roleId <= 0) {
            return 0;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(u) FROM User u WHERE u.role.roleId = :roleId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("roleId", roleId)
                    .getSingleResult();
            return count != null ? count : 0;
        } finally {
            em.close();
        }
    }
}
