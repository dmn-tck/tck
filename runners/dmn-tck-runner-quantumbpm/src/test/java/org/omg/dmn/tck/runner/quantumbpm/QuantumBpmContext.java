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

import org.omg.dmn.tck.runner.junit4.TestSuiteContext;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The DMN models of the test file being run: the model under test and the
 * other models in its folder, which it may import.
 */
public class QuantumBpmContext implements TestSuiteContext {

    /**
     * One DMN document, with its namespace, the names it gives its imports
     * and the number of output decisions of each of its decision services.
     */
    public record Model(String fileName, String xml, String namespace, Map<String, String> importNames,
                        Map<String, Integer> serviceOutputs) {

        static Model load(URL url) throws Exception {
            File file = new File(url.toURI());
            String xml = Files.readString(file.toPath());
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            Element root = factory.newDocumentBuilder().parse(file).getDocumentElement();

            Map<String, String> importNames = new LinkedHashMap<>();
            NodeList imports = root.getElementsByTagNameNS("*", "import");
            for (int i = 0; i < imports.getLength(); i++) {
                Element imp = (Element) imports.item(i);
                importNames.put(imp.getAttribute("namespace"), imp.getAttribute("name"));
            }

            Map<String, Integer> serviceOutputs = new LinkedHashMap<>();
            NodeList services = root.getElementsByTagNameNS("*", "decisionService");
            for (int i = 0; i < services.getLength(); i++) {
                Element service = (Element) services.item(i);
                serviceOutputs.put(service.getAttribute("name"), service.getElementsByTagNameNS("*", "outputDecision").getLength());
            }
            return new Model(file.getName(), xml, root.getAttribute("namespace"), importNames, serviceOutputs);
        }
    }

    private Model main;
    private final List<Model> models = new ArrayList<>();

    void load(URL mainModel, Collection<? extends URL> additionalModels) throws Exception {
        models.clear();
        main = Model.load(mainModel);
        models.add(main);
        for (URL url : additionalModels) {
            models.add(Model.load(url));
        }
    }

    Model main() {
        return main;
    }

    /** The model with the given namespace, or the model under test when the namespace is absent or unknown. */
    Model model(String namespace) {
        if (namespace == null || namespace.isEmpty()) {
            return main;
        }
        return models.stream().filter(m -> namespace.equals(m.namespace())).findFirst().orElse(main);
    }

    /**
     * Every way from a model to the model with the given namespace through
     * its imports, as the import names to follow: one empty path for the
     * model itself, none when it does not reach that namespace. An unnamed
     * import adds no name, its elements join the importing model's scope.
     */
    List<List<String>> importPaths(Model from, String namespace) {
        return importPaths(from, namespace, new HashSet<>());
    }

    private List<List<String>> importPaths(Model from, String namespace, Set<String> visiting) {
        if (namespace.equals(from.namespace())) {
            return List.of(List.of());
        }
        List<List<String>> paths = new ArrayList<>();
        if (!visiting.add(from.namespace())) {
            return paths;
        }
        for (Map.Entry<String, String> imp : from.importNames().entrySet()) {
            Model imported = models.stream().filter(m -> imp.getKey().equals(m.namespace())).findFirst().orElse(null);
            if (imported == null) {
                continue;
            }
            for (List<String> rest : importPaths(imported, namespace, visiting)) {
                List<String> path = new ArrayList<>();
                if (!imp.getValue().isEmpty()) {
                    path.add(imp.getValue());
                }
                path.addAll(rest);
                paths.add(path);
            }
        }
        visiting.remove(from.namespace());
        return paths;
    }

    /** The XML of every model except the given one, for it to import from. */
    List<String> otherXmls(Model model) {
        return models.stream().filter(m -> m != model).map(Model::xml).toList();
    }
}
