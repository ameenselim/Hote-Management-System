package com.hotel.dao;

import com.hotel.Idao.IRoleDAO;
import com.hotel.model.Role;
import com.hotel.model.enums.RoleType;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;

public class RoleDAO extends GenericDAO<Role> implements IRoleDAO {

    public RoleDAO() {
        super(Role.class);
    }

    @Override
    public Role findByRoleType(RoleType roleType) {
        if (roleType == null) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT r FROM Role r WHERE r.roleType = :roleType";
            return em.createQuery(jpql, Role.class)
                    .setParameter("roleType", roleType)
                    .getSingleResult();
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    @Override
    public long countAssignedUsers(int roleId) {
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
