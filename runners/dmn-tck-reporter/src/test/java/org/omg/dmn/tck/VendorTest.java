package org.omg.dmn.tck;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

public class VendorTest {

    @Test
    public void fileNameIdEscapesPathSeparatorsWithoutChangingTheDisplayName() {
        Vendor vendor = vendor( "openwerk/dmn", "1.0.0" );

        assertEquals( "openwerk~2Fdmn_1.0.0", vendor.getFileNameId() );
        assertEquals( "openwerk/dmn", vendor.getProduct() );
        assertNotEquals( vendor.getFileNameId(), vendor( "openwerk~2Fdmn", "1.0.0" ).getFileNameId() );
    }

    @Test
    public void fileNameIdEscapesSeparatorsInBothComponents() {
        assertEquals( "a~5Cb_1~2F2", vendor( "a\\b", "1/2" ).getFileNameId() );
    }

    @Test
    public void fileNameIdPreservesExistingReportLinks() {
        assertEquals( "Camunda's DMN-Scala engine_1.9.0", vendor( "Camunda's DMN-Scala engine", "1.9.0" ).getFileNameId() );
    }

    private Vendor vendor(String product, String version) {
        return new Vendor( "vendor", "", product, "", version, "", null, null, null );
    }
}
