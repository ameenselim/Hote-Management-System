package com.hotel.dao;

import com.hotel.Idao.IMaintenanceRequestDAO;
import com.hotel.model.MaintenanceRequest;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.util.List;

public class MaintenanceRequestDAO extends GenericDAO<MaintenanceRequest> implements IMaintenanceRequestDAO {

    public MaintenanceRequestDAO() {
        super(MaintenanceRequest.class);
    }

    @Override
    public MaintenanceRequest findById(int id) {
        if (id <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m LEFT JOIN FETCH m.room LEFT JOIN FETCH m.assignedEmployee WHERE m.requestId = :id";
            List<MaintenanceRequest> results = em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("id", id)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<MaintenanceRequest> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m LEFT JOIN FETCH m.room LEFT JOIN FETCH m.assignedEmployee ORDER BY m.requestId DESC";
            return em.createQuery(jpql, MaintenanceRequest.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<MaintenanceRequest> findByRoomId(int roomId) {
        if (roomId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m LEFT JOIN FETCH m.room LEFT JOIN FETCH m.assignedEmployee WHERE m.room.roomId = :roomId ORDER BY m.requestId DESC";
            return em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("roomId", roomId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<MaintenanceRequest> findByEmployeeId(int employeeId) {
        if (employeeId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m LEFT JOIN FETCH m.room LEFT JOIN FETCH m.assignedEmployee WHERE m.assignedEmployee.employeeId = :employeeId ORDER BY m.requestId DESC";
            return em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("employeeId", employeeId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<MaintenanceRequest> findByStatus(MaintenanceStatus status) {
        if (status == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m LEFT JOIN FETCH m.room LEFT JOIN FETCH m.assignedEmployee WHERE m.status = :status ORDER BY m.requestId DESC";
            return em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<MaintenanceRequest> findByPriority(Priority priority) {
        if (priority == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m LEFT JOIN FETCH m.room LEFT JOIN FETCH m.assignedEmployee WHERE m.priority = :priority ORDER BY m.requestId DESC";
            return em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("priority", priority)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<MaintenanceRequest> findByCreatedDate(LocalDate date) {
        if (date == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m LEFT JOIN FETCH m.room LEFT JOIN FETCH m.assignedEmployee WHERE m.createdDate = :date ORDER BY m.requestId DESC";
            return em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("date", date)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<MaintenanceRequest> findByResolvedDate(LocalDate date) {
        if (date == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m LEFT JOIN FETCH m.room LEFT JOIN FETCH m.assignedEmployee WHERE m.resolvedDate = :date ORDER BY m.requestId DESC";
            return em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("date", date)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsByRoomId(int roomId) {
        if (roomId <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(m) FROM MaintenanceRequest m WHERE m.room.roomId = :roomId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("roomId", roomId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsByEmployeeId(int employeeId) {
        if (employeeId <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(m) FROM MaintenanceRequest m WHERE m.assignedEmployee.employeeId = :employeeId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("employeeId", employeeId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }
}

