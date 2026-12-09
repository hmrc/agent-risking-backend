# Agent risking backend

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

# Shared code

This repository contains code in the `uk.gov.hmrc.agentrisking.shared` package which is meant to be shared with
the [`agent-risking-frontend`](https://github.com/hmrc/agent-risking-frontend) and [
`agent-registration-risking`](https://github.com/hmrc/agent-registration-risking) microservices.

The source code for these shared components is located under:

```
app/uk/gov/hmrc/agentriskingbackend/shared
```

## Important

This `agent-risking-backend` repository is the source of truth for the shared code. It is the **developer's
responsibility** to synchronize any changes with `agent-risking-frontend` and `agent-registration-risking` to
prevent integration issues.

The code is meant to be copied from here, and it should override all corresponding files in the frontend. The
recommended synchronization process is as follows:

### Synchronizing files

This will copy shared scala files between projects. _Hint: use intellij local history if you screw up._

```bash
./syncSharedFiles.sh BACKEND_TO_FRONTEND
```

```bash
./syncSharedFiles.sh FRONTEND_TO_BACKEND
```

```bash
./syncSharedFiles.sh BACKEND_TO_RISKING
```

```bash
./syncSharedFiles.sh RISKING_TO_BACKEND
```

### License

This code is open source software licensed under
the [Apache 2.0 License]("http://www.apache.org/licenses/LICENSE-2.0.html").
