package mini_project;

/**
 * Small validation helpers shared by the console app and the GUI so both
 * front ends reject bad input the same way, before it ever reaches SQL.
 */
public final class ValidationUtils {

    private ValidationUtils() {}

    public static class ValidationException extends RuntimeException {
        public ValidationException(String message) {
            super(message);
        }
    }

    public static void requireNonBlank(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(fieldName + " cannot be empty.");
        }
    }

    public static int requirePositiveInt(String rawValue, String fieldName) {
        int value = requireInt(rawValue, fieldName);
        if (value <= 0) {
            throw new ValidationException(fieldName + " must be greater than zero.");
        }
        return value;
    }

    public static int requireInt(String rawValue, String fieldName) {
        requireNonBlank(rawValue, fieldName);
        try {
            return Integer.parseInt(rawValue.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(fieldName + " must be a whole number.");
        }
    }

    public static double requireNonNegativeDouble(String rawValue, String fieldName) {
        requireNonBlank(rawValue, fieldName);
        double value;
        try {
            value = Double.parseDouble(rawValue.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(fieldName + " must be a number.");
        }
        if (value < 0) {
            throw new ValidationException(fieldName + " cannot be negative.");
        }
        return value;
    }

    /** YYYY-MM-DD, the format every DAO date method expects. */
    public static void requireValidDateFormat(String rawValue, String fieldName) {
        requireNonBlank(rawValue, fieldName);
        if (!rawValue.trim().matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new ValidationException(fieldName + " must be in YYYY-MM-DD format.");
        }
    }
}
