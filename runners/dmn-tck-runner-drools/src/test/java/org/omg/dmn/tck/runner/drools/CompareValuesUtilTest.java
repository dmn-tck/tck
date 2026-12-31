package org.omg.dmn.tck.runner.drools;

import org.junit.Test;

import java.util.Map;

import static java.util.Collections.singletonMap;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.omg.dmn.tck.runner.drools.CompareValuesUtil.areEqual;

public class CompareValuesUtilTest {

    @Test
    public void differentKeysWithNullValuesAreNotEqual() {
        assertFalse(areEqual(singletonMap("a", null), singletonMap("b", null)));
    }

    @Test
    public void matchingKeysWithNullValuesAreEqual() {
        assertTrue(areEqual(singletonMap("a", null), singletonMap("a", null)));
    }

    @Test
    public void nestedContextsMustAlsoHaveMatchingKeys() {
        assertFalse(areEqual(Map.of("customer", singletonMap("name", null)),
                             Map.of("customer", singletonMap("address", null))));
    }
}
