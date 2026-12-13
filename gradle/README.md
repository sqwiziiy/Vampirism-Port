# GameTest suites

GameTests live under `src/gametest/<suite>/` and remain split into isolated source sets and server runs. The suite list, legacy task aliases, and exact expected XML testcase IDs are defined in `gametest-suites.json`. When adding, removing, or renaming a GameTest, update that suite's `expectedTestcases`; the runner fails on missing or unexpected IDs.

Run the selected regression set, one semantic suite, or the separately retained profession suite:

```sh
python3 gradle/run-gametests.py selected
python3 gradle/run-gametests.py hunter-progression
python3 gradle/run-gametests.py villager-professions
```

The runner creates a new evidence directory under `Reports/runtime-evidence/`, gives every suite a fresh run directory, checks the GameTest JVM working directory, collects XML and logs, and returns a failing exit status for failed/missing reports, duplicate IDs, missing or unexpected testcase IDs, failed/skipped cases, or runtime-directory mismatches. To choose the evidence directory explicitly, pass a fresh child path:

```sh
python3 gradle/run-gametests.py selected --evidence-root Reports/runtime-evidence/your-new-run-name
```

The explicit evidence directory must not already contain files. Do not pass an external profile or save path. For task routing without launching a server, add `--dry-run`.
