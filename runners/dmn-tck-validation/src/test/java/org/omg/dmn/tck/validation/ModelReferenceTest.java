package org.omg.dmn.tck.validation;

import java.io.File;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ModelReferenceTest {

    @Rule
    public TemporaryFolder suite = new TemporaryFolder();

    @Test
    public void rejectsMissingModelEvenWhenAnotherModelExists() throws Exception {
        suite.newFile("imported.dmn");
        AssertionError error = assertThrows(AssertionError.class,
                () -> validate("<modelName>missing.dmn</modelName>"));
        assertTrue(error.getMessage().contains("suite-test-01.xml"));
        assertTrue(error.getMessage().contains("missing.dmn"));
    }

    @Test
    public void rejectsOmittedModelName() throws Exception {
        suite.newFile("suite.dmn");
        AssertionError error = assertThrows(AssertionError.class, () -> validate(""));
        assertTrue(error.getMessage().contains("modelName"));
    }

    @Test
    public void acceptsExactReferenceInMultiModelSuite() throws Exception {
        suite.newFile("imported.dmn");
        suite.newFile("primary.dmn");
        validate("<modelName>primary.dmn</modelName>");
    }

    private void validate(String modelElement) throws Exception {
        File xml = suite.newFile("suite-test-01.xml");
        Files.writeString(xml.toPath(), "<testCases xmlns=\"http://www.omg.org/spec/DMN/20160719/testcase\">"
                + modelElement + "<testCase id=\"001\"/></testCases>");
        new TestCasesFiles("suite", suite.getRoot()).testCaseFileIsValid();
    }
}
