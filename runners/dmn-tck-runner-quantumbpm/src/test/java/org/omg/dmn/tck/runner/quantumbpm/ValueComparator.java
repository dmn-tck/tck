/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.omg.dmn.tck.runner.quantumbpm;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Compares an expected TCK value with a value returned by the API. Both are
 * JSON shapes: null, Number, Boolean, String, List or Map. JSON carries no
 * date or duration type, so those are compared as ISO 8601 strings.
 */
public final class ValueComparator {

    private static final BigDecimal NUMBER_PRECISION = new BigDecimal("0.00000001");

    private ValueComparator() {
    }

    public static boolean areEqual(Object expected, Object actual) {
        if (expected == null || actual == null) {
            return expected == null && actual == null;
        }
        if (expected instanceof Number e && actual instanceof Number a) {
            return areNumbersEqual(toBigDecimal(e), toBigDecimal(a));
        }
        if (expected instanceof String e && actual instanceof String a) {
            return areStringsEqual(e, a);
        }
        if (expected instanceof Boolean e && actual instanceof Boolean a) {
            return e.equals(a);
        }
        if (expected instanceof List<?> e && actual instanceof List<?> a) {
            return areListsEqual(e, a);
        }
        if (expected instanceof Map<?, ?> e && actual instanceof Map<?, ?> a) {
            return areContextsEqual(e, a);
        }

        // a number or boolean the API returned as a string, or the reverse
        if (expected instanceof Number e && actual instanceof String a) {
            return isStringNumber(toBigDecimal(e), a);
        }
        if (expected instanceof String e && actual instanceof Number a) {
            return isStringNumber(toBigDecimal(a), e);
        }
        if (expected instanceof Boolean e && actual instanceof String a) {
            return a.equalsIgnoreCase(e.toString());
        }
        return Objects.equals(expected, actual);
    }

    private static BigDecimal toBigDecimal(Number number) {
        return number instanceof BigDecimal d ? d : new BigDecimal(number.toString());
    }

    private static boolean areNumbersEqual(BigDecimal expected, BigDecimal actual) {
        return expected.subtract(actual).abs().compareTo(NUMBER_PRECISION) < 0;
    }

    private static boolean isStringNumber(BigDecimal number, String text) {
        try {
            return areNumbersEqual(number, new BigDecimal(text));
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean areListsEqual(List<?> expected, List<?> actual) {
        if (expected.size() != actual.size()) {
            return false;
        }
        for (int i = 0; i < expected.size(); i++) {
            if (!areEqual(expected.get(i), actual.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean areContextsEqual(Map<?, ?> expected, Map<?, ?> actual) {
        if (expected.size() != actual.size()) {
            return false;
        }
        for (Map.Entry<?, ?> entry : expected.entrySet()) {
            if (!actual.containsKey(entry.getKey()) || !areEqual(entry.getValue(), actual.get(entry.getKey()))) {
                return false;
            }
        }
        return true;
    }

    private static boolean areStringsEqual(String expected, String actual) {
        if (expected.equals(actual)) {
            return true;
        }
        // Z and +00:00 are the same offset
        if (normalizeUtc(expected).equals(normalizeUtc(actual))) {
            return true;
        }
        return areDurationsEqual(expected, actual);
    }

    private static String normalizeUtc(String value) {
        return value.endsWith("Z") ? value.substring(0, value.length() - 1) + "+00:00" : value;
    }

    private static boolean areDurationsEqual(String expected, String actual) {
        try {
            return Duration.parse(expected).equals(Duration.parse(actual));
        } catch (DateTimeParseException e) {
            // not both days and time durations
        }
        try {
            return Period.parse(expected).normalized().equals(Period.parse(actual).normalized());
        } catch (DateTimeParseException e) {
            // not both years and months durations
        }
        if (isZeroDuration(expected) && isZeroDuration(actual)) {
            return true;
        }
        return areSecondsEqualAtExpectedPrecision(expected, actual);
    }

    private static boolean isZeroDuration(String value) {
        try {
            return Duration.parse(value).isZero();
        } catch (DateTimeParseException e) {
            // try a years and months duration
        }
        try {
            return Period.parse(value).isZero();
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /** A duration whose seconds carry more fractional digits than expected, truncated to the expected digits. */
    private static boolean areSecondsEqualAtExpectedPrecision(String expected, String actual) {
        if (!expected.endsWith("S") || !actual.endsWith("S")) {
            return false;
        }
        int expectedStart = secondsStart(expected);
        int actualStart = secondsStart(actual);
        if (expectedStart < 0 || actualStart < 0) {
            return false;
        }
        try {
            BigDecimal expectedSeconds = new BigDecimal(expected.substring(expectedStart, expected.length() - 1));
            BigDecimal actualSeconds = new BigDecimal(actual.substring(actualStart, actual.length() - 1));
            if (actualSeconds.scale() <= expectedSeconds.scale()) {
                return false;
            }
            String truncated = actual.substring(0, actualStart)
                    + actualSeconds.setScale(expectedSeconds.scale(), RoundingMode.DOWN).toPlainString() + "S";
            return Duration.parse(expected).equals(Duration.parse(truncated));
        } catch (NumberFormatException | DateTimeParseException e) {
            return false;
        }
    }

    private static int secondsStart(String duration) {
        for (int i = duration.length() - 2; i >= 0; i--) {
            char c = duration.charAt(i);
            if (!Character.isDigit(c) && c != '.') {
                return i + 1;
            }
        }
        return -1;
    }
}
