# code-alignment — java-maven-template v26.11.17

Standing: PASS

## Identity
- Path: `/Users/sac/java-maven-template`
- Branch at generation: feature/otp-patterns-tests
- HEAD: 2beae538bf7df59d89b37bca82c6058ab621d3bb
- Tracked files: 521
- Tracked docs markdown: 73

## Build manifests (tracked at the commit above)
- `pom.xml`
- `Justfile`
- `ggen.toml`
- `CLAUDE.md`
- `README.md`

## Top-level layout (tracked file counts)
- `.`: 33
- `.claude`: 5
- `.github`: 2
- `.idea`: 1
- `.mvn`: 6
- `bin`: 4
- `docs`: 104
- `examples`: 3
- `guard-system`: 2
- `queries`: 11
- `schema`: 9
- `src`: 227
- `templates`: 112
- `tools`: 2

## Prior doc waves
- `docs/jira/v26.11.16`

## Falsifiers
- Any tracked path above absent at HEAD, or a count differing from `git ls-files`.
- HEAD sha not equal to or an ancestor of the live HEAD.

## Acceptance
```bash
python3 ~/zcode-cli/scripts/docs_v261117.py validate /Users/sac/java-maven-template
```
Expected: exit 0 and `PASS`.

## See Also
- `~/zcode-cli/scripts/docs_v261117.py`
