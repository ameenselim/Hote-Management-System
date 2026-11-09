package com.hotel.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public class TestRunner {

    public static void main(String[] args) {
        Class<?>[] testClasses = new Class<?>[] {
                BookingServiceUnitTest.class,
                InvoiceUnitTest.class,
                PaymentUnitTest.class,
                RefundUnitTest.class,
                StayUnitTest.class,
                MaintenanceRequestUnitTest.class,
                HousekeepingTaskUnitTest.class
        };

        int totalTests = 0;
        int passedTests = 0;
        int failedTests = 0;
        List<String> failures = new ArrayList<>();

        System.out.println("==================================================");
        System.out.println("  RUNNING HOTEL MANAGEMENT SYSTEM UNIT TESTS");
        System.out.println("==================================================");

        for (Class<?> testClass : testClasses) {
            System.out.println("\n[SUITE] " + testClass.getSimpleName());

            // Collect @BeforeEach methods
            List<Method> beforeMethods = new ArrayList<>();
            for (Method m : testClass.getDeclaredMethods()) {
                if (m.isAnnotationPresent(BeforeEach.class)) {
                    m.setAccessible(true);
                    beforeMethods.add(m);
                }
            }

            // Run @Test methods
            for (Method m : testClass.getDeclaredMethods()) {
                if (m.isAnnotationPresent(Test.class)) {
                    totalTests++;
                    String displayName = m.isAnnotationPresent(DisplayName.class)
                            ? m.getAnnotation(DisplayName.class).value()
                            : m.getName();

                    try {
                        Object instance = testClass.getDeclaredConstructor().newInstance();
                        for (Method b : beforeMethods) {
                            b.invoke(instance);
                        }
                        m.setAccessible(true);
                        m.invoke(instance);

                        passedTests++;
                        System.out.println("  PASS: " + displayName);
                    } catch (InvocationTargetException ite) {
                        failedTests++;
                        Throwable cause = ite.getCause();
                        String errorMsg = testClass.getSimpleName() + "." + m.getName()
                                + " - " + cause.getClass().getSimpleName() + ": " + cause.getMessage();
                        failures.add(errorMsg);
                        System.err.println("  FAIL: " + displayName);
                        System.err.println("        Error: " + cause.getMessage());
                    } catch (Exception e) {
                        failedTests++;
                        failures.add(testClass.getSimpleName() + "." + m.getName() + " - " + e.getMessage());
                        System.err.println("  ERROR: " + displayName);
                    }
                }
            }
        }

        System.out.println("\n==================================================");
        System.out.println("  TEST EXECUTION SUMMARY");
        System.out.println("==================================================");
        System.out.println("Total Tests Run : " + totalTests);
        System.out.println("Passed          : " + passedTests);
        System.out.println("Failed          : " + failedTests);

        if (!failures.isEmpty()) {
            System.err.println("\nFAILURES:");
            for (String f : failures) {
                System.err.println("  * " + f);
            }
            System.exit(1);
        } else {
            System.out.println("\nALL UNIT TESTS PASSED SUCCESSFULLY! (100% SUCCESS RATE)");
        }
    }
}
