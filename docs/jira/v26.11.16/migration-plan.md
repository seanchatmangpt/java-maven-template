# java-maven-template migration plan v26.11.16

Standing: UNVERIFIED

## Identity
- Path: /Users/sac/java-maven-template
- Remote: https://github.com/seanchatmangpt/java-maven-template
- Branch: feature/otp-patterns-tests@ed5b937 (upstream GONE); main behind 27
- Last commit: 2026-03-09; commits: 172; size: 1250 MB (.git 690 MB, yawl 342 MB, docs 215 MB)
- Languages/build: Java/Maven (Justfile, .mvn/mvnd.properties), Containerfiles, ggen.toml
- Nested repos: yawl (submodule @d40eda7, heads/master, 342 MB, shows modified)

## Observed state
- Dirty 18: mostly `src/test/**` (13), src/main, Justfile, CHANGELOG.md, .java-version,
  .claude/settings.json, .claude/setup.sh, .mvn/mvnd.properties, yawl pointer.
- Untracked 58: src/test/java, src/main/java, docs/jotp/, Justfile pieces, CHANGELOG.md.
- Stash 0. Upstream of current branch deleted on origin. No target/ present.
- `.env.cloud.example` only (template, not a secret).

## What it is
Java/Maven project template with Atlas OTP and reactive messaging test patterns, container
tooling (dx.sh, Containerfile.*) and docs site. Many "Quicksave." commits.

## Classification
DORMANT (census agrees).

## Migration risk
HIGH. 18 modified + 58 untracked source/test files on a branch whose remote is gone; the
yawl submodule has local drift. 690 MB .git likely from committed binaries/docs.

## Recommended action
COMMIT-PUSH
1. `cd /Users/sac/java-maven-template && git add -A && git commit -m "wip: otp pattern tests"`
2. `git push -u origin feature/otp-patterns-tests` (recreates the deleted remote branch)
3. DECISION: yawl submodule drift — commit pointer or reset; and is yawl (342 MB) needed?
4. CLONE-FRESH on new machine; skip `--recurse-submodules` unless yawl is wanted.

## First commands on the new machine
`just check` (or `mvnd -q verify`)

## See Also
- /Users/sac/docs/jira/v26.11.16/README.md
