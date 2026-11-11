package com.hotel.dao;

import com.hotel.Idao.IHousekeepingTaskDAO;
import com.hotel.model.HousekeepingTask;
import com.hotel.model.enums.CleaningStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.util.List;

public class HousekeepingTaskDAO extends GenericDAO<HousekeepingTask> implements IHousekeepingTaskDAO {

    public HousekeepingTaskDAO() {
        super(HousekeepingTask.class);
    }

    @Override
    public HousekeepingTask findById(int id) {
        if (id <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h LEFT JOIN FETCH h.room LEFT JOIN FETCH h.assignedEmployee WHERE h.taskId = :id";
            List<HousekeepingTask> results = em.createQuery(jpql, HousekeepingTask.class)
                    .setParameter("id", id)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<HousekeepingTask> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h LEFT JOIN FETCH h.room LEFT JOIN FETCH h.assignedEmployee ORDER BY h.taskId DESC";
            return em.createQuery(jpql, HousekeepingTask.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<HousekeepingTask> findByRoomId(int roomId) {
        if (roomId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h LEFT JOIN FETCH h.room LEFT JOIN FETCH h.assignedEmployee WHERE h.room.roomId = :roomId ORDER BY h.taskId DESC";
            return em.createQuery(jpql, HousekeepingTask.class)
                    .setParameter("roomId", roomId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<HousekeepingTask> findByEmployeeId(int employeeId) {
        if (employeeId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h LEFT JOIN FETCH h.room LEFT JOIN FETCH h.assignedEmployee WHERE h.assignedEmployee.employeeId = :employeeId ORDER BY h.taskId DESC";
            return em.createQuery(jpql, HousekeepingTask.class)
                    .setParameter("employeeId", employeeId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<HousekeepingTask> findByStatus(CleaningStatus status) {
        if (status == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h LEFT JOIN FETCH h.room LEFT JOIN FETCH h.assignedEmployee WHERE h.cleaningStatus = :status ORDER BY h.taskId DESC";
            return em.createQuery(jpql, HousekeepingTask.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<HousekeepingTask> findByAssignedDate(LocalDate date) {
        if (date == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h LEFT JOIN FETCH h.room LEFT JOIN FETCH h.assignedEmployee WHERE h.assignedDate = :date ORDER BY h.taskId DESC";
            return em.createQuery(jpql, HousekeepingTask.class)
                    .setParameter("date", date)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<HousekeepingTask> findByCompletedDate(LocalDate date) {
        if (date == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h LEFT JOIN FETCH h.room LEFT JOIN FETCH h.assignedEmployee WHERE h.completedDate = :date ORDER BY h.taskId DESC";
            return em.createQuery(jpql, HousekeepingTask.class)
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
            String jpql = "SELECT COUNT(h) FROM HousekeepingTask h WHERE h.room.roomId = :roomId";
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
            String jpql = "SELECT COUNT(h) FROM HousekeepingTask h WHERE h.assignedEmployee.employeeId = :employeeId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("employeeId", employeeId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }
}

