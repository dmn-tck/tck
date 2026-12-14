# QuantumBPM TCK Runner

This module runs the DMN TCK against a [QuantumBPM](https://quantumbpm.com) server through the
[QuantumBPM Java SDK](https://central.sonatype.com/artifact/com.quantumbpm/quantum-client). Each test case sends its
model, the other models in its folder and its inputs to the design evaluation endpoint (`POST /dmn/evaluate/design`),
which evaluates DMN XML without storing it.

## Running the tests

1. Start the QuantumBPM devserver, a single container that needs no login:

   ```bash
   docker run --rm -p 9060:9060 hub.quantumbpm.com/quantumbpm-public/devserver:latest
   ```

2. From the `runners` folder, build the TCK modules and run this runner with its profile:

   ```bash
   mvn clean install -P quantumbpm
   ```

   To run only this runner once the TCK modules are installed, use `mvn test` in this folder.

3. The results are written to `target/tck_results.csv`. Maven reports a test case that fails as a test failure, and
   writes the results file either way.

## Configuration

Each setting is read from a system property, else from an environment variable.

| System property            | Environment variable       | Meaning                                                      |
| -------------------------- | -------------------------- | ------------------------------------------------------------ |
| `quantumbpm.url`           | `QUANTUMBPM_URL`           | API base URL, `http://localhost:9060/api` by default          |
| `quantumbpm.token`         | `QUANTUMBPM_TOKEN`         | A bearer token                                                |
| `quantumbpm.token-url`     | `QUANTUMBPM_TOKEN_URL`     | OAuth 2.0 token endpoint, for the client credentials flow     |
| `quantumbpm.client-id`     | `QUANTUMBPM_CLIENT_ID`     | Client ID for the client credentials flow                     |
| `quantumbpm.client-secret` | `QUANTUMBPM_CLIENT_SECRET` | Client secret for the client credentials flow                 |
| `dmn.tck.filter`           | `TCK_FILTER`               | Runs only the test case folders whose name contains the value |

The devserver needs no token. For a deployment with login, set the URL and either a token or the client credentials.

## How test cases map to the API

- Evaluations use the lenient error mode: a failing expression evaluates to null and the decisions around it keep
  evaluating (DMN 1.5, section 7.3.8). A test case that expects an error passes on an error or a null result.
- A result node with a `namespace` attribute is evaluated against the model with that namespace. An input node with a
  `namespace` attribute is passed under the import names that lead from the evaluated model to that namespace, for
  example `b.input001`.
- A test case of type `decisionService` invokes the service. A service with one output decision returns that decision's
  value, a service with several returns a context with an entry per output decision.
- A test case of type `bkm` invokes the business knowledge model, its parameters bound to the inputs of the same name.

## Requirements

- Java 21 or later
- Maven
- A QuantumBPM server, such as the devserver above
