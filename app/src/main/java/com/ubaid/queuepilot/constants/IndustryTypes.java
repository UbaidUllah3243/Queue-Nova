
package com.ubaid.queuepilot.constants;

public final class IndustryTypes {

    private IndustryTypes() {
        // Prevent instantiation.
    }

    // Currently supported industry
    public static final String AUTOMOTIVE = "AUTOMOTIVE";

    // Reserved for future expansion
    public static final String HEALTHCARE = "HEALTHCARE";
    public static final String EDUCATION = "EDUCATION";
    public static final String BANKING = "BANKING";
    public static final String GOVERNMENT = "GOVERNMENT";
    public static final String RETAIL = "RETAIL";
    public static final String TELECOMMUNICATIONS = "TELECOMMUNICATIONS";
    public static final String BEAUTY_WELLNESS = "BEAUTY_WELLNESS";
    public static final String OTHER = "OTHER";

    public static final String DEFAULT_INDUSTRY = AUTOMOTIVE;

    public static boolean isSupported(String industry) {
        return AUTOMOTIVE.equals(industry);
    }
}
