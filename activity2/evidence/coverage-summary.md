# Branch coverage of the automated tests

Measured with `.\mvnw.cmd -o clean test` on 2026-11-23: 15 classes, 197 tests, all green (revision
`afd3d7e`).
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
| `services` | 353 / 476 | 74.2% |
| `repository.jdbc` | 155 / 216 | 71.8% |
| `db` | 25 / 37 | 67.6% |
| `models` | 15 / 25 | 60.0% |
| `controllers.admin` | 0 / 856 | 0% |
| `controllers.seller` | 0 / 81 | 0% |
| `controllers.buyer` | 0 / 54 | 0% |
| `ui` | 0 / 42 | 0% |

## What the threshold covers

The admin part holds itself to 65% of branches over the packages that can be exercised without a
JavaFX toolkit: `services`, `repository.jdbc`, `db`, `validation`, `utils`, `models` and the assembly
root. That total is **76.0% (720 / 947)**, above the threshold.

The JavaFX packages are left out: reaching them needs a toolkit and a UI-test dependency, so their
branches stay at zero by decision rather than by oversight, and the documentation says so instead of
quietly excluding them. With them in the denominator the whole repository is 36.4% (720 / 1980),
which describes the size of the screens more than the quality of the tests.

## Regenerating

Both files have to be refreshed before submitting, because every new test or rule moves them:

```powershell
cd app
.\mvnw.cmd -o clean test
Copy-Item target\site\jacoco\jacoco.csv ..\activity2\evidence\jacoco-branch-coverage.csv
```
