package com.hotel.service;

import com.hotel.Idao.*;
import com.hotel.dao.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure database-independent architecture verification tests ensuring unified
 * IGenericDAO<T> / GenericDAO<T> inheritance and business-layer permanent-retention enforcement.
 */
class DaoArchitectureUnitTest {

    @Test
    @DisplayName("1. INonDeletableDAO is completely removed from the project")
    void testNonDeletableDaoRemoved() {
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("com.hotel.Idao.INonDeletableDAO", false,
                        DaoArchitectureUnitTest.class.getClassLoader()));
    }

    @Test
    @DisplayName("2. Every specialized DAO interface extends IGenericDAO directly with no extra common base interface")
    void testAllDaoInterfacesExtendGenericDaoDirectly() {
        List<Class<?>> daoInterfaces = List.of(
                IBookingDAO.class,
                IEmployeeDAO.class,
                IGuestDAO.class,
                IHousekeepingTaskDAO.class,
                IInvoiceDAO.class,
                IMaintenanceRequestDAO.class,
                IPackageDAO.class,
                IPaymentDAO.class,
                IRefundDAO.class,
                IRoleDAO.class,
                IStayDAO.class,
                IUserDAO.class
        );

        for (Class<?> daoInterface : daoInterfaces) {
            assertTrue(daoInterface.isInterface(), daoInterface.getSimpleName() + " must be an interface");
            Class<?>[] superInterfaces = daoInterface.getInterfaces();
            assertEquals(1, superInterfaces.length,
                    daoInterface.getSimpleName() + " must extend exactly one base interface");
            assertEquals(IGenericDAO.class, superInterfaces[0],
                    daoInterface.getSimpleName() + " must extend IGenericDAO directly");
        }
    }

    @Test
    @DisplayName("3. Every concrete DAO directly extends GenericDAO and implements its specialized interface")
    void testAllConcreteDaosExtendGenericDaoDirectly() {
        record DaoPair(Class<?> concreteDao, Class<?> specializedInterface) {}

        List<DaoPair> pairs = List.of(
                new DaoPair(BookingDAO.class, IBookingDAO.class),
                new DaoPair(EmployeeDAO.class, IEmployeeDAO.class),
                new DaoPair(GuestDAO.class, IGuestDAO.class),
                new DaoPair(HousekeepingTaskDAO.class, IHousekeepingTaskDAO.class),
                new DaoPair(InvoiceDAO.class, IInvoiceDAO.class),
                new DaoPair(MaintenanceRequestDAO.class, IMaintenanceRequestDAO.class),
                new DaoPair(PackageDAO.class, IPackageDAO.class),
                new DaoPair(PaymentDAO.class, IPaymentDAO.class),
                new DaoPair(RefundDAO.class, IRefundDAO.class),
                new DaoPair(RoleDAO.class, IRoleDAO.class),
                new DaoPair(StayDAO.class, IStayDAO.class),
                new DaoPair(UserDAO.class, IUserDAO.class)
        );

        for (DaoPair pair : pairs) {
            assertEquals(GenericDAO.class, pair.concreteDao().getSuperclass(),
                    pair.concreteDao().getSimpleName() + " must extend GenericDAO directly");
            assertTrue(pair.specializedInterface().isAssignableFrom(pair.concreteDao()),
                    pair.concreteDao().getSimpleName() + " must implement " + pair.specializedInterface().getSimpleName());
        }
    }

    @Test
    @DisplayName("4. Permanent-retention DAOs do not override deleteById() and their interfaces add no delete methods")
    void testPermanentEntityDaosHaveNoDeleteOverridesOrCustomDeletes() {
        List<Class<?>> permanentInterfaces = List.of(
                IPaymentDAO.class,
                IInvoiceDAO.class,
                IStayDAO.class,
                IRefundDAO.class,
                IHousekeepingTaskDAO.class,
                IMaintenanceRequestDAO.class
        );
        for (Class<?> iface : permanentInterfaces) {
            boolean hasDelete = Arrays.stream(iface.getDeclaredMethods())
                    .anyMatch(m -> m.getName().toLowerCase().contains("delete")
                            || m.getName().toLowerCase().contains("remove"));
            assertFalse(hasDelete, iface.getSimpleName() + " must not declare delete/remove methods");
        }

        List<Class<?>> permanentConcreteDaos = List.of(
                PaymentDAO.class,
                InvoiceDAO.class,
                StayDAO.class,
                RefundDAO.class,
                HousekeepingTaskDAO.class,
                MaintenanceRequestDAO.class
        );
        for (Class<?> daoClass : permanentConcreteDaos) {
            boolean overridesDelete = Arrays.stream(daoClass.getDeclaredMethods())
                    .anyMatch(m -> m.getName().equals("deleteById"));
            assertFalse(overridesDelete,
                    daoClass.getSimpleName() + " must inherit GenericDAO.deleteById rather than overriding it to throw");
        }
    }

    @Test
    @DisplayName("5. Permanent-retention services expose no delete or remove operations")
    void testPermanentServicesExposeNoDeleteMethods() {
        List<Class<?>> permanentServices = List.of(
                PaymentService.class,
                InvoiceService.class,
                StayService.class,
                RefundService.class,
                HousekeepingTaskService.class,
                MaintenanceRequestService.class
        );

        for (Class<?> serviceClass : permanentServices) {
            boolean hasDelete = Arrays.stream(serviceClass.getMethods())
                    .anyMatch(m -> m.getName().toLowerCase().contains("delete")
                            || m.getName().toLowerCase().contains("remove"));
            assertFalse(hasDelete,
                    serviceClass.getSimpleName() + " must not expose any delete or remove method");
        }
    }

    @Test
    @DisplayName("6. Legitimately deletable services preserve their delete operations and historical guards")
    void testDeletableServicesRetainDeleteMethodsAndHistoricalDependencies() {
        assertDoesNotThrow(() -> BookingService.class.getMethod("deleteBooking", int.class));
        assertDoesNotThrow(() -> RoomService.class.getMethod("deleteRoom", int.class));
        assertDoesNotThrow(() -> GuestService.class.getMethod("deleteGuest", int.class));
        assertDoesNotThrow(() -> EmployeeService.class.getMethod("deleteEmployee", int.class));
        assertDoesNotThrow(() -> UserService.class.getMethod("deleteUser", int.class));
        assertDoesNotThrow(() -> RoleService.class.getMethod("deleteRole", int.class));
        assertDoesNotThrow(() -> HotelService.class.getMethod("deleteHotel", int.class));
        assertDoesNotThrow(() -> RoomTypeService.class.getMethod("deleteRoomType", int.class));
        assertDoesNotThrow(() -> PackageService.class.getMethod("deletePackage", int.class));
        assertDoesNotThrow(() -> ServiceService.class.getMethod("deleteService", int.class));

        // Verify historical-protection DAO interfaces are wired into constructors
        Constructor<?>[] bookingCtors = BookingService.class.getConstructors();
        assertTrue(Arrays.stream(bookingCtors).anyMatch(c ->
                Arrays.asList(c.getParameterTypes()).containsAll(List.of(IPaymentDAO.class, IInvoiceDAO.class, IStayDAO.class))));

        Constructor<?>[] roomCtors = RoomService.class.getConstructors();
        assertTrue(Arrays.stream(roomCtors).anyMatch(c ->
                Arrays.asList(c.getParameterTypes()).containsAll(List.of(
                        IHousekeepingTaskDAO.class, IMaintenanceRequestDAO.class, IStayDAO.class))));

        Constructor<?>[] guestCtors = GuestService.class.getConstructors();
        assertTrue(Arrays.stream(guestCtors).anyMatch(c ->
                Arrays.asList(c.getParameterTypes()).contains(IStayDAO.class)));

        Constructor<?>[] employeeCtors = EmployeeService.class.getConstructors();
        assertTrue(Arrays.stream(employeeCtors).anyMatch(c ->
                Arrays.asList(c.getParameterTypes()).containsAll(List.of(
                        IHousekeepingTaskDAO.class, IMaintenanceRequestDAO.class))));
    }
}
