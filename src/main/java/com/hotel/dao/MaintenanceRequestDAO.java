package com.hotel.dao;

import com.hotel.Idao.IMaintenanceRequestDAO;
import com.hotel.model.MaintenanceRequest;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class MaintenanceRequestDAO extends GenericDAO<MaintenanceRequest>
        implements IMaintenanceRequestDAO {

    public MaintenanceRequestDAO() {
        super(MaintenanceRequest.class);
    }

    @Override
    public List<MaintenanceRequest> findByRoomId(int roomId) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m WHERE m.room.roomId = :roomId";
            return em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("roomId", roomId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<MaintenanceRequest> findByStatus(MaintenanceStatus status) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT m FROM MaintenanceRequest m WHERE m.status = :status";
            return em.createQuery(jpql, MaintenanceRequest.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
