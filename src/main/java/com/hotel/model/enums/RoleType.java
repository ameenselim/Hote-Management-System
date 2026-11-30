package com.hotel.model.enums;

import java.util.List;

public enum RoleType {
    ADMINISTRATOR,
    MANAGER,
    RECEPTIONIST,
    ACCOUNTANT,
    HOUSEKEEPING,
    MAINTENANCE;

    //
    public List<String> getPermissions() {
        return switch (this) {
            case ADMINISTRATOR -> List.of(
                    "ALL_PERMISSIONS",
                    "MANAGE_USERS",
                    "MANAGE_ROLES",
                    "MANAGE_ROOMS",
                    "MANAGE_BOOKINGS",
                    "MANAGE_EMPLOYEES",
                    "MANAGE_SERVICES",
                    "VIEW_REPORTS",
                    "MANAGE_FINANCES"
            );
            case MANAGER -> List.of(
                    "MANAGE_ROOMS",
                    "MANAGE_BOOKINGS",
                    "MANAGE_EMPLOYEES",
                    "MANAGE_SERVICES",
                    "VIEW_REPORTS"
            );
            case RECEPTIONIST -> List.of(
                    "VIEW_ROOMS",
                    "MANAGE_BOOKINGS",
                    "CHECK_IN",
                    "CHECK_OUT",
                    "ADD_SERVICES",
                    "VIEW_GUESTS"
            );
            case ACCOUNTANT -> List.of(
                    "VIEW_BOOKINGS",
                    "MANAGE_INVOICES",
                    "PROCESS_PAYMENTS",
                    "PROCESS_REFUNDS",
                    "VIEW_REPORTS"
            );
            case HOUSEKEEPING -> List.of(
                    "VIEW_ROOMS",
                    "VIEW_HOUSEKEEPING_TASKS",
                    "UPDATE_CLEANING_STATUS"
            );
            case MAINTENANCE -> List.of(
                    "VIEW_ROOMS",
                    "VIEW_MAINTENANCE_REQUESTS",
                    "UPDATE_MAINTENANCE_STATUS"
            );
        };
    }
}
