
package com.ubaid.queuepilot.constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class AutomotiveConstants {

    private AutomotiveConstants() {
    }

    public static final String DEFAULT_CURRENCY = "PKR";
    public static final String DEFAULT_TIME_ZONE = "Asia/Karachi";

    public static final class VehicleType {

        private VehicleType() {
        }

        public static final String CAR = "CAR";
        public static final String MOTORCYCLE = "MOTORCYCLE";
        public static final String SUV = "SUV";
        public static final String VAN = "VAN";
        public static final String PICKUP = "PICKUP";
        public static final String OTHER = "OTHER";

        public static final List<String> VALUES =
                Collections.unmodifiableList(Arrays.asList(
                        CAR,
                        MOTORCYCLE,
                        SUV,
                        VAN,
                        PICKUP,
                        OTHER
                ));

        public static boolean isValid(String value) {
            return VALUES.contains(value);
        }
    }

    public static final class FuelType {

        private FuelType() {
        }

        public static final String PETROL = "PETROL";
        public static final String DIESEL = "DIESEL";
        public static final String HYBRID = "HYBRID";
        public static final String ELECTRIC = "ELECTRIC";
        public static final String CNG = "CNG";
        public static final String OTHER = "OTHER";

        public static final List<String> VALUES =
                Collections.unmodifiableList(Arrays.asList(
                        PETROL,
                        DIESEL,
                        HYBRID,
                        ELECTRIC,
                        CNG,
                        OTHER
                ));

        public static boolean isValid(String value) {
            return VALUES.contains(value);
        }
    }

    public static final class CounterType {

        private CounterType() {
        }

        public static final String SERVICE_BAY = "SERVICE_BAY";
        public static final String INSPECTION_BAY = "INSPECTION_BAY";
        public static final String WASH_BAY = "WASH_BAY";
        public static final String RECEPTION = "RECEPTION";
        public static final String OTHER = "OTHER";

        public static final List<String> VALUES =
                Collections.unmodifiableList(Arrays.asList(
                        SERVICE_BAY,
                        INSPECTION_BAY,
                        WASH_BAY,
                        RECEPTION,
                        OTHER
                ));

        public static boolean isValid(String value) {
            return VALUES.contains(value);
        }
    }
}
