# 8. Scan the lock file with OSV-Scanner, and run CI on demand

Date: 2026-12-29

## Status

Accepted. Supersedes the scanner choice in ADR 0006; its dependency locking stands. Amends
ADR 0004: the coverage check on changed lines runs on a branch's CI run, not on a pull request.

## Context

The weekly OWASP dependency-check run took about 41 minutes on average. Nearly all of it was
downloading the NVD database, and three failures in ADR 0006's Consequences came from that
download. It also needs an API key, and does nothing without one.

CI ran on every push and pull request, though the git hooks had already run the same lint and
unit tests.

## Decision

- `dependency-scan.yml` runs OSV-Scanner on `app/gradle.lockfile`. The lock file already names
  every resolved version, so the scan looks them up at osv.dev and finishes in about a minute.
  Only what goes into the release APKs is scanned: the release runtime and the desugaring library. The others belong to the Android build
  tools, never reach a phone, and get their versions from the Android plugin. The scan needs no key, no database and no build. Its database takes Maven advisories from GitHub's
  Advisory Database, matched by package and version rather than by guessing a product name.
- It fails on an advisory of any severity. An accepted one goes in `osv-scanner.toml` with its
  reason.
- `ci.yml` is started by hand, and runs everything. Once a week it runs by itself if `main`
  changed since it last passed. The hooks stay as they are.

## Consequences

- The OWASP plugin, its suppression file and the `NVD_API_KEY` secret are no longer used. The
  secret can be deleted.
- An advisory that only NVD has, with no package named in it, is not found.
- Start CI on a branch before merging it (`gh workflow run ci.yml --ref <branch>`): only CI runs
  the instrumented tests and the coverage check on changed lines.
