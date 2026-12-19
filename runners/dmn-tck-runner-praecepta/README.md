# DMN TCK Praecepta runner

This runner runs the DMN TCK against [Praecepta](https://github.com/brunopacheco1/praecepta), a DMN 1.5 engine for
Java.

## How to build and execute this runner

The runner needs Java 21 or later. From the parent directory (`runners/`), with Maven:

```
$ mvn clean install -Ppraecepta -Dmaven.test.failure.ignore=true
```

Alternatively, once the parent project is installed, from this directory (`dmn-tck-runner-praecepta/`):

```
$ mvn clean test -Dmaven.test.failure.ignore=true
```

The run writes `tck_results.csv` in this directory, the file of `TestResults/Praecepta/<version>/`. Test cases that
Praecepta fails are reported as failing tests, which `maven.test.failure.ignore` keeps from stopping the build.

For the full list of running options, see the
[general DMN TCK runners manual](https://github.com/dmn-tck/tck/tree/master/runners#how-to-buildexecute-test-for-a-vendors-engine).

## Details on the DMN TCK Praecepta runner

The runner tests the Praecepta release that `praecepta.version` names in `pom.xml`, from Maven Central. To run
another release: `-Dpraecepta.version=<version>`.

It runs every test case of compliance levels 2 and 3 with `praecepta-tck`'s `PraeceptaTck`, the scoring Praecepta's
own build runs the kit with, so both give the same results:

- Each result node is evaluated through its model's decision requirements graph, with the models of its directory
  that it imports, and compared with the expected value.
- `SUCCESS`: every result node of the test case passes. `ERROR`: at least one fails; the message names each with what
  the kit expects and what Praecepta gives. `IGNORED`: the model uses an external function (Java, PMML), which
  Praecepta rejects by design.

How results are compared, and the known failures, are in
[praecepta-tck's README](https://github.com/brunopacheco1/praecepta/blob/main/praecepta-tck/README.md).
