# Branch coverage of the automated tests

Measured with `.\mvnw.cmd -o clean test` on 2026-11-26: 16 classes, 225 tests, all green (revision
`c89b7c3`, the merge of PR #59 on `main`).
`jacoco-branch-coverage.csv` is `app/target/site/jacoco/jacoco.csv` copied verbatim — one row per
class, with `BRANCH_COVERED` and `BRANCH_MISSED` among the columns. The HTML report the plugin writes
(`app/target/site/jacoco/index.html`) is not committed, because `target/` is ignored.

The build has to be **clean**. JaCoCo appends to `target/jacoco.exec` between runs, so a second
`mvnw test` without `clean` reports the union of both runs and inflates every figure; the numbers
below were taken from a build whose `target/` had just been emptied.

## Per package

| Package | Branches covered | Share |
|---|---|---|
| `validation` | 67 / 68 | 98.5% |
| `utils` | 89 / 103 | 86.4% |
| assembly root (`AppContext`) | 16 / 22 | 72.7% |
| `db` | 35 / 49 | 71.4% |
| `repository.jdbc` | 169 / 242 | 69.8% |
| `services` | 644 / 1026 | 62.8% |
| `models` | 20 / 35 | 57.1% |
| `controllers.admin` | 0 / 862 | 0% |
| `controllers.seller` | 0 / 310 | 0% |
| `controllers.buyer` | 0 / 428 | 0% |
| `ui` | 0 / 54 | 0% |

## What the threshold covers

The project holds itself to 65% of branches over the packages that can be exercised without a
JavaFX toolkit: `services`, `repository.jdbc`, `db`, `validation`, `utils`, `models` and the assembly
root. That total is **67.3% (1040 / 1545)**, above the threshold.

The JavaFX packages are left out: reaching them needs a toolkit and a UI-test dependency, so their
branches stay at zero by decision rather than by oversight, and the documentation says so instead of
quietly excluding them. With them in the denominator the whole repository is 32.5% (1040 / 3199),
which describes the size of the screens more than the quality of the tests.

## Why the figure is lower than the 23 November snapshot

The snapshot of 23 November read 76.0% (720 / 947). The seller portal merged on 26 November (PR #59)
adds service-level rules — listing edits, seller profile updates, review replies and flags, seller
statistics — whose branches are counted here, together with the schema version 4 migration. The
tests added with that work cover the new refusals and the happy paths, not every branch of them, so
`services` moved from 353 / 476 (74.2%) to 644 / 1026 (62.8%). The threshold is still met, but the
margin is now 2.3 points rather than 11.

## Regenerating

Both files have to be refreshed before submitting, because every new test or rule moves them:

```powershell
cd app
.\mvnw.cmd -o clean test
Copy-Item target\site\jacoco\jacoco.csv ..\activity2\evidence\jacoco-branch-coverage.csv
```
