# Agent risking backend

# Shared code

This repository participates in the following shared packages;

* `app/uk/gov/hmrc/agentriskingbackend/shared` - shared code for agent-registration and agent-registration-frontend
* `app/uk/gov/hmrc/common/shared` - shared code for common functionality

## Important

The `agent-registration-risking` repository is the source of truth for the shared code. It is the **developer's
responsibility** to synchronize any changes with `agent-risking-frontend` and `agent-risking-backend` to
prevent integration issues. For more information, see [Syncing shared
files](https://github.com/hmrc/agent-registration-risking/blob/-/README.md#syncing-shared-files).

## Running the Service

To start the service, use the following commands:

- `sbt runTestOnly` - this enables extra test endpoints
- `sbt run` to launch the service normally.

Ensure that all dependent applications, including MongoDB and other microservices, are also running.
To start/stop these dependent services, use the Service Manager commands:

```bash
sm2 --start AGENT_RISKING_ALL \
&& sm2 -s
```

```bash
sm2 -stop-all \
&& sm2 -s
```

## Project Setup in IntelliJ

When importing a project into IntelliJ IDEA, it is recommended to configure your setup as follows to optimize the
development process:

1. **SBT Shell Integration**: Utilize the sbt shell for project reloads and builds. This integration automates project
   discovery and reduces issues when running individual tests from the IDE.

2. **Enable Debugging**: Ensure that the "Enable debugging" option is selected. This allows you to set breakpoints and
   use the debugger to troubleshoot and fine-tune your code.

3. **Library and SBT Sources**: For those working on SBT project definitions, make sure to include "library sources"
   and "sbt sources." These settings enhance code navigation and comprehension by providing access to the underlying SBT
   and library code.

## Project specific sbt commands

### Turn off strict building

In sbt command in intellij:

```
sbt> relax
```

This will turn off strict building for this sbt session.
When you restart it, or you build on jenkins, this will be turned on.

### Run with test only endpoints

```
sbt> runTestOnly
```

### Run tests before check in

```
sbt> clean test
```

### License

This code is open source software licensed under
the [Apache 2.0 License]("http://www.apache.org/licenses/LICENSE-2.0.html").
