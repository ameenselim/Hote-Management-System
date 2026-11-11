package com.hotel.dao;

import com.hotel.Idao.IHousekeepingTaskDAO;
import com.hotel.model.HousekeepingTask;
import com.hotel.model.enums.CleaningStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class HousekeepingTaskDAO extends GenericDAO<HousekeepingTask>
        implements IHousekeepingTaskDAO {

    public HousekeepingTaskDAO() {
        super(HousekeepingTask.class);
    }

    @Override
    public List<HousekeepingTask> findByRoomId(int roomId) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h WHERE h.room.roomId = :roomId";
            return em.createQuery(jpql, HousekeepingTask.class)
                    .setParameter("roomId", roomId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<HousekeepingTask> findByStatus(CleaningStatus status) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT h FROM HousekeepingTask h WHERE h.cleaningStatus = :status";
            return em.createQuery(jpql, HousekeepingTask.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
