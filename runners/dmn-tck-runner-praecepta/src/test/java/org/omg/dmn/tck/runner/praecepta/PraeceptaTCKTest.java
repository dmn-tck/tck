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

package org.omg.dmn.tck.runner.praecepta;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.brunopacheco1.praecepta.tck.PraeceptaTck;
import io.github.brunopacheco1.praecepta.tck.PraeceptaTck.TestCaseResult;
import org.junit.runner.Description;
import org.junit.runner.RunWith;
import org.omg.dmn.tck.marshaller._20160719.TestCases;
import org.omg.dmn.tck.runner.junit4.DmnTckSuite;
import org.omg.dmn.tck.runner.junit4.DmnTckVendorTestSuite;
import org.omg.dmn.tck.runner.junit4.TestResult;
import org.omg.dmn.tck.runner.junit4.TestSuiteContext;

/**
 * Runs the TCK against Praecepta (https://github.com/brunopacheco1/praecepta).
 *
 * <p>Praecepta evaluates and scores a test file with {@link PraeceptaTck}, the scoring its own build runs the kit with
 * (module praecepta-tck). Each result node is evaluated through its model's decision requirements graph and compared
 * with the expected value. A test case is a success when all of its result nodes pass, an error when one fails, and
 * ignored when its model uses what Praecepta rejects by design: an external function (Java, PMML).
 */
@RunWith(DmnTckSuite.class)
public class PraeceptaTCKTest implements DmnTckVendorTestSuite {

    private static final File CL2_FOLDER = new File("../../TestCases/compliance-level-2");
    private static final File CL3_FOLDER = new File("../../TestCases/compliance-level-3");

    /** One for the whole run, so that each model is read once. */
    private static final PraeceptaTck PRAECEPTA = new PraeceptaTck();

    /** The test file being run, and its test cases' results by id. */
    private static final class PraeceptaContext implements TestSuiteContext {
        private Path directory;
        private final Map<String, Map<String, TestCaseResult>> resultsByFile = new HashMap<>();
    }

    @Override
    public List<URL> getTestCases() {
        List<URL> folders = new ArrayList<>();
        folders.addAll(folders(CL2_FOLDER));
        folders.addAll(folders(CL3_FOLDER));
        folders.sort(Comparator.comparing(URL::getPath));
        return folders;
    }

    private static List<URL> folders(File level) {
        List<URL> folders = new ArrayList<>();
        for (File folder : level.listFiles(File::isDirectory)) {
            try {
                folders.add(folder.toURI().toURL());
            } catch (MalformedURLException e) {
                throw new IllegalStateException(e);
            }
        }
        return folders;
    }

    @Override
    public TestSuiteContext createContext() {
        return new PraeceptaContext();
    }

    @Override
    public void beforeTestCases(TestSuiteContext context, TestCases testCases, URL modelURL) {
        try {
            ((PraeceptaContext) context).directory = Path.of(modelURL.toURI()).getParent();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void beforeTest(Description description, TestSuiteContext context, TestCases.TestCase testCase) {
        // nothing to prepare: the test file is run as a whole, on its first test case
    }

    @Override
    public TestResult executeTest(Description description, TestSuiteContext context, TestCases.TestCase testCase) {
        PraeceptaContext ctx = (PraeceptaContext) context;
        // the runner names a test file's tests after the file, without its extension
        String testFile = description.getClassName().replace('/', '.') + ".xml";
        Map<String, TestCaseResult> results = ctx.resultsByFile.computeIfAbsent(testFile, file -> {
            Map<String, TestCaseResult> byId = new HashMap<>();
            PRAECEPTA.run(ctx.directory.resolve(file)).forEach(result -> byId.put(result.id(), result));
            return byId;
        });
        TestCaseResult result = results.get(testCase.getId());
        if (result == null) {
            return TestResult.error("Praecepta evaluated no result node of the test case");
        }
        switch (result.verdict()) {
            case SUCCESS:
                return TestResult.success(result.message());
            case IGNORED:
                return TestResult.ignore(result.message());
            default:
                return TestResult.error(result.message());
        }
    }

    @Override
    public void afterTest(Description description, TestSuiteContext context, TestCases.TestCase testCase) {
        // nothing to clean up
    }

    @Override
    public void afterTestCase(TestSuiteContext context, TestCases testCases) {
        // nothing to clean up
    }
}
