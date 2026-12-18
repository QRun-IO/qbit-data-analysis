# AGENTS.md

This file provides guidance to Codex when working with code in this repository.

## Project Overview

**QBit Data Analysis**: statistical analysis and data dives on any table, filter or saved view. Design: [QRun-IO/qqq#1137](https://github.com/QRun-IO/qqq/pull/1137), `docs/DATA-ANALYSIS.md` in QQQ. Repository phase: metadata, permissions and Analyses home summary. Computation and UI phases a-f are planned.

## Build Commands

```bash
./mvnw compile
./mvnw test
./mvnw verify  # Checkstyle, tests, JaCoCo: 70% instructions, 90% classes
```

Always use the wrapper (Maven 3.9.11); Maven 3.10 cannot read the parent POM.

## Architecture

Entry point: `DataAnalysisQBitProducer implements QBitMetaDataProducer<DataAnalysisQBitConfig>` in `com.kingsrook.qbits.dataanalysis`. Component producers are scanned only in `metadata`. Tables live in `model`, widgets in `app`, permission helpers in `permissions`.

## Invariants

- Queries use the current user's session and enforced permissions.
- Saved analyses remain owner-locked; the shared flag does not broaden READ yet. See README Security.
- Hosts populate `data_analysis_user` with the session user id; only administrators get the `data_analysis.admin` all-access security key.
- Real counts only. Schedules and stars are children of saved analyses. No processes in navigation.

## Naming

- Tables: `data_analysis_<name>`; SQL names equal QQQ table names. Table PVS use the table name.
- Permissions: `data_analysis.saved.*`, `data_analysis.watch.*`, `data_analysis.settings.*`, `data_analysis.run.*` (standard rules, no custom checker), `data_analysis.admin` (lock all-access key), plus `<effective table permission base>.analyze` per analyzed table.
- Data lives in visible standard QQQ tables with permissions and record locks.

## Code Style

- Copy the Apache header from existing Java files; 3-space indent, Allman braces, `return (x);`.
- Flower-box Javadoc on every class and method; fluent `withX()` setters.
- Wrapper types in config and entities; JUnit 5 and AssertJ tests.

## Dependencies

Use Java 21 and stage `com.kingsrook:qbit-build-parent:3.0.0-RC.1` and QQQ `4.3.0-RC.1` locally. Middleware Javalin is optional. RDBMS, H2, the PostgreSQL driver and Testcontainers are test dependencies.

## Release

The pinned Gitea workflow verifies this candidate with `publish: false`. No manual publishing.
