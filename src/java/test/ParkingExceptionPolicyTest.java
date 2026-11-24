package test;

import java.time.LocalDateTime;
import utils.ParkingExceptionPolicy;
import utils.ParkingExceptionPolicy.ArrivalDecision;

public class ParkingExceptionPolicyTest {
    public static void main(String[] args) {
        LocalDateTime target = LocalDateTime.of(2026, 7, 14, 10, 0);
        expect(ArrivalDecision.TOO_EARLY, ParkingExceptionPolicy.evaluateArrival(target.minusMinutes(16), target, 15));
        expect(ArrivalDecision.ALLOWED, ParkingExceptionPolicy.evaluateArrival(target.minusMinutes(15), target, 15));
        expect(ArrivalDecision.ALLOWED, ParkingExceptionPolicy.evaluateArrival(target.plusMinutes(15), target, 15));
        expect(ArrivalDecision.NO_SHOW, ParkingExceptionPolicy.evaluateArrival(target.plusMinutes(16), target, 15));
        expect(ArrivalDecision.TOO_EARLY, ParkingExceptionPolicy.evaluateArrival(target.minusMinutes(31), target, 30, 15));
        expect(ArrivalDecision.ALLOWED, ParkingExceptionPolicy.evaluateArrival(target.minusMinutes(30), target, 30, 15));
        expect(true, ParkingExceptionPolicy.plateMatches("59-A1 123.45", "59A1-12345"));
        expect(false, ParkingExceptionPolicy.plateMatches("59-A1 12345", "59-A1 99999"));
        expect(true, ParkingExceptionPolicy.slotMatches("A-01", "a-01"));
        expect(true, ParkingExceptionPolicy.vehicleTypeMatches("Sedan", "Car"));
        expect(true, ParkingExceptionPolicy.slotFitsVehicle("SUV", "Truck"));
        expect(false, ParkingExceptionPolicy.slotFitsVehicle("Sedan", "Truck"));
        expect(true, ParkingExceptionPolicy.windowsOverlap(target, target.plusHours(2),
                target.plusHours(1), target.plusHours(3)));
        expect(false, ParkingExceptionPolicy.windowsOverlap(target, target.plusHours(2),
                target.plusHours(2), target.plusHours(3)));
        expect(false, ParkingExceptionPolicy.windowsOverlap(target, target,
                target, target.plusHours(1)));
        expect(true, ParkingExceptionPolicy.duplicateVehicleWindow("59-A1 123.45", target,
                target.plusHours(2), "59A1-12345", target.plusHours(1), target.plusHours(3)));
        expect(false, ParkingExceptionPolicy.duplicateVehicleWindow("59-A1 123.45", target,
                target.plusHours(2), "59A1-12345", target.plusHours(2), target.plusHours(3)));
        System.out.println("ParkingExceptionPolicyTest: PASS");
    }

    private static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + " but was " + actual);
    }
}
