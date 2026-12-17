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

import com.quantumbpm.client.QuantumBPM;
import com.quantumbpm.client.auth.ClientCredentialsTokenProvider;
import com.quantumbpm.client.auth.StaticTokenProvider;
import com.quantumbpm.client.auth.TokenProvider;
import com.quantumbpm.client.generated.ApiException;
import com.quantumbpm.client.generated.api.DefaultApi;
import com.quantumbpm.client.generated.model.ErrorMode;
import com.quantumbpm.client.generated.model.EvaluateDesignRequest;
import com.quantumbpm.client.generated.model.EvaluationResult;
import com.quantumbpm.client.generated.model.FeelValue;
import org.junit.runner.Description;
import org.junit.runner.RunWith;
import org.omg.dmn.tck.marshaller._20160719.TestCaseType;
import org.omg.dmn.tck.marshaller._20160719.TestCases;
import org.omg.dmn.tck.runner.junit4.DmnTckSuite;
import org.omg.dmn.tck.runner.junit4.DmnTckVendorTestSuite;
import org.omg.dmn.tck.runner.junit4.TestResult;
import org.omg.dmn.tck.runner.junit4.TestSuiteContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs the DMN TCK against a QuantumBPM server through the Java SDK. Each
 * test case sends its model, the other models in its folder and its inputs
 * to the design evaluation endpoint, which evaluates XML without storing it.
 */
@RunWith(DmnTckSuite.class)
public class QuantumBpmTCKTest implements DmnTckVendorTestSuite {

    private static final Logger LOGGER = LoggerFactory.getLogger(QuantumBpmTCKTest.class);

    private final DefaultApi api;

    public QuantumBpmTCKTest() {
        String baseUrl = setting("quantumbpm.url", "QUANTUMBPM_URL", "http://localhost:9060/api");
        LOGGER.info("Running the DMN TCK against {}", baseUrl);
        QuantumBPM client = QuantumBPM.builder()
                .baseUrl(baseUrl)
                // design evaluation is not scoped to a project, but the client requires one
                .projectId(new UUID(0, 0))
                .tokenProvider(tokenProvider())
                .build();
        this.api = new DefaultApi(client.raw());
    }

    /** No token provider for the devserver, which has no login. */
    private static TokenProvider tokenProvider() {
        String token = setting("quantumbpm.token", "QUANTUMBPM_TOKEN", null);
        if (token != null) {
            return new StaticTokenProvider(token);
        }
        String tokenUrl = setting("quantumbpm.token-url", "QUANTUMBPM_TOKEN_URL", null);
        if (tokenUrl != null) {
            return new ClientCredentialsTokenProvider(tokenUrl,
                    setting("quantumbpm.client-id", "QUANTUMBPM_CLIENT_ID", null),
                    setting("quantumbpm.client-secret", "QUANTUMBPM_CLIENT_SECRET", null));
        }
        return null;
    }

    /** A system property, else an environment variable, else the default. */
    private static String setting(String property, String env, String defaultValue) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) {
            value = System.getenv(env);
        }
        return value == null || value.isBlank() ? defaultValue : value;
    }

    @Override
    public List<URL> getTestCases() {
        List<URL> testCases = new ArrayList<>();
        addTestCasesFolders(new File("../../TestCases/compliance-level-2"), testCases);
        addTestCasesFolders(new File("../../TestCases/compliance-level-3"), testCases);
        testCases.sort(Comparator.comparing(URL::toString));
        return testCases;
    }

    private void addTestCasesFolders(File folder, List<URL> testCases) {
        String filter = setting("dmn.tck.filter", "TCK_FILTER", null);
        File[] testCasesFolders = folder.listFiles(File::isDirectory);
        if (testCasesFolders == null) {
            return;
        }
        for (File file : testCasesFolders) {
            if (filter != null && !file.getName().contains(filter)) {
                continue;
            }
            try {
                testCases.add(file.toURI().toURL());
            } catch (MalformedURLException e) {
                LOGGER.error("Cannot process test folder URL: {}", file.toURI(), e);
            }
        }
    }

    @Override
    public TestSuiteContext createContext() {
        return new QuantumBpmContext();
    }

    @Override
    public void beforeTestCases(TestSuiteContext context, TestCases testCases, URL modelURL) {
        beforeTestCases(context, testCases, modelURL, Collections.emptyList());
    }

    @Override
    public void beforeTestCases(TestSuiteContext context, TestCases testCases, URL modelURL, Collection<? extends URL> additionalModels) {
        try {
            ((QuantumBpmContext) context).load(modelURL, additionalModels);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load DMN model: " + modelURL, e);
        }
    }

    @Override
    public void beforeTest(Description description, TestSuiteContext context, TestCases.TestCase testCase) {
    }

    @Override
    public TestResult executeTest(Description description, TestSuiteContext context, TestCases.TestCase testCase) {
        QuantumBpmContext ctx = (QuantumBpmContext) context;
        try {
            // a result node can belong to an imported model, named by its
            // namespace; it is evaluated with that model as the one under test
            Map<QuantumBpmContext.Model, List<TestCases.TestCase.ResultNode>> byModel = new LinkedHashMap<>();
            for (TestCases.TestCase.ResultNode resultNode : testCase.getResultNode()) {
                byModel.computeIfAbsent(ctx.model(resultNode.getNamespace()), m -> new ArrayList<>()).add(resultNode);
            }

            String service = serviceName(testCase);
            List<String> failures = new ArrayList<>();
            for (Map.Entry<QuantumBpmContext.Model, List<TestCases.TestCase.ResultNode>> entry : byModel.entrySet()) {
                QuantumBpmContext.Model model = entry.getKey();
                Map<String, EvaluationResult> results;
                try {
                    results = api.evaluateDesign(request(ctx, model, testCase, service, entry.getValue()));
                } catch (ApiException e) {
                    // code 0: the call failed in the client, with no HTTP response
                    failures.add("API call failed: " + (e.getCode() == 0 ? e.getMessage() : e.getCode() + " " + e.getResponseBody()));
                    continue;
                }
                for (TestCases.TestCase.ResultNode resultNode : entry.getValue()) {
                    String failure = service == null
                            ? checkDecision(model, resultNode, results.get(resultNode.getName()))
                            : checkServiceOutput(model, service, resultNode, results.get(service));
                    if (failure != null) {
                        failures.add(failure);
                    }
                }
            }

            if (!failures.isEmpty()) {
                return TestResult.error(escapeCsv(String.join("; ", failures)));
            }
            return TestResult.success("");
        } catch (Exception e) {
            LOGGER.error("Error executing test: {} / {}", description.getClassName(), description.getMethodName(), e);
            return TestResult.error("Exception: " + escapeCsv(e.getMessage()));
        }
    }

    /** The decision service a test case invokes directly, or null when it evaluates decisions. */
    private static String serviceName(TestCases.TestCase testCase) {
        String invocableName = testCase.getInvocableName();
        if (testCase.getType() == TestCaseType.DECISION_SERVICE && invocableName != null && !invocableName.isEmpty()) {
            return invocableName;
        }
        return null;
    }

    private EvaluateDesignRequest request(QuantumBpmContext ctx, QuantumBpmContext.Model model, TestCases.TestCase testCase,
                                          String service, List<TestCases.TestCase.ResultNode> resultNodes) {
        EvaluateDesignRequest request = new EvaluateDesignRequest();
        request.setXml(model.xml());
        request.setAdditionalXMLs(ctx.otherXmls(model));
        request.setContext(inputs(ctx, model, testCase));
        // DMN 1.5 section 7.3.8: a failing expression evaluates to null and
        // the decisions around it keep evaluating
        request.setErrorMode(ErrorMode.LENIENT);
        if (service != null) {
            request.setDecisionServices(List.of(service));
        } else {
            request.setDecisions(resultNodes.stream().map(TestCases.TestCase.ResultNode::getName).toList());
        }
        return request;
    }

    /**
     * The test case inputs for the model under test. An input that belongs to
     * an imported model goes under the import names that lead to it, as the
     * model's expressions refer to it, for example {@code b.input001}. When
     * several imports lead to that model, it goes under each of them.
     */
    private Map<String, FeelValue> inputs(QuantumBpmContext ctx, QuantumBpmContext.Model model, TestCases.TestCase testCase) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        for (TestCases.TestCase.InputNode inputNode : testCase.getInputNode()) {
            Object value = TckValueParser.parse(inputNode);
            String namespace = inputNode.getNamespace();
            List<List<String>> paths = namespace == null ? List.of() : ctx.importPaths(model, namespace);
            if (paths.isEmpty()) {
                inputs.put(inputNode.getName(), value);
            }
            for (List<String> path : paths) {
                put(inputs, path, inputNode.getName(), value);
            }
        }
        Map<String, FeelValue> context = new LinkedHashMap<>();
        inputs.forEach((name, value) -> context.put(name, FeelValue.of(value)));
        return context;
    }

    @SuppressWarnings("unchecked")
    private static void put(Map<String, Object> context, List<String> path, String name, Object value) {
        for (String importName : path) {
            context = (Map<String, Object>) context.compute(importName,
                    (n, existing) -> existing instanceof Map<?, ?> ? existing : new LinkedHashMap<String, Object>());
        }
        context.put(name, value);
    }

    /** The failure for a result node evaluated as a decision, or null when it matches. */
    private String checkDecision(QuantumBpmContext.Model model, TestCases.TestCase.ResultNode resultNode, EvaluationResult result) {
        if (result == null) {
            return "Missing result for '" + model.fileName() + ":" + resultNode.getName() + "'";
        }
        return compare(model, resultNode, valueOf(result), result.getError());
    }

    /**
     * The failure for a result node that is an output decision of the invoked
     * service, or null when it matches. A service with one output decision
     * returns that decision's value, one with several a context with an entry
     * per output decision.
     */
    private String checkServiceOutput(QuantumBpmContext.Model model, String service,
                                      TestCases.TestCase.ResultNode resultNode, EvaluationResult result) {
        if (result == null) {
            return "Missing result for '" + model.fileName() + ":" + service + "'";
        }
        Object value = valueOf(result);
        if (model.serviceOutputs().getOrDefault(service, 1) > 1) {
            value = value instanceof Map<?, ?> outputs ? outputs.get(resultNode.getName()) : null;
        }
        return compare(model, resultNode, value, result.getError());
    }

    private static Object valueOf(EvaluationResult result) {
        return result.getValue() == null ? null : result.getValue().getValue();
    }

    private String compare(QuantumBpmContext.Model model, TestCases.TestCase.ResultNode resultNode, Object actual, String error) {
        String key = model.fileName() + ":" + resultNode.getName();
        boolean failed = error != null && !error.isEmpty();

        if (resultNode.isErrorResult()) {
            // an error, or the null it evaluates to in lenient mode
            if (failed || actual == null) {
                return null;
            }
            return "Expected error for '" + key + "' but got value: " + actual;
        }

        Object expected = TckValueParser.parse(resultNode.getExpected());
        if (ValueComparator.areEqual(expected, actual)) {
            return null;
        }
        if (failed) {
            return "Unexpected error for '" + key + "': " + error;
        }
        return "Mismatch for '" + key + "': expected=" + expected + ", actual=" + actual;
    }

    @Override
    public void afterTest(Description description, TestSuiteContext context, TestCases.TestCase testCase) {
    }

    @Override
    public void afterTestCase(TestSuiteContext context, TestCases testCases) {
    }

    @Override
    public String getResultFileName() {
        return "target/tck_results.csv";
    }

    private static String escapeCsv(String text) {
        if (text == null) {
            return "null";
        }
        return text.replace("\"", "'").replace("\n", " ").replace("\r", "");
    }
}
