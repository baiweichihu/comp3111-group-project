# AGENTS.md — Rules for AI agents working in this repository

This file applies to every AI agent operating in this repository. Read it before touching anything.

## 0. What this repository is

COMP 3111 F2026 group project, shared by three members: Linfeng, Jingren and Wai Kin. Everything you write is visible to the other two members and is assessed by teaching assistants. This is not a personal scratchpad. Prefer doing nothing over guessing.

## 1. Git and remote rules (hard stop)

- The git rules live in the root `README.md`; they apply to agents as well. In particular: never `git push` to `main`, never force-push any branch, and never rewrite a branch that has already been pushed.
- Never run `git reset --hard`, `git clean -fd`, `git checkout -- .`, `git restore .`, or `git rebase` on a pushed branch.
- Never change git config (`user.name`, `user.email`, hooks).
- Never create a public gist, paste, or public repository containing this code. Course rule: this code must not be published publicly.

## 2. Write scope: your owner's folder only

- Each member owns one folder: `activity1/Linfeng`, `activity1/Jingren`, `activity1/ricky` (= Wai Kin).
- Treat the other members' folders as read-only. Change a file there only when the user explicitly asks, and then only that file.
- Shared files — root `README.md`, `AGENTS.md`, `group-info.txt`, `activity1/README.md`, `activity2/README.md`, `lab7/README.md`, `activity1/CONVENTIONS.md` — change only on an explicit request, and say in the final reply which shared file changed and why.
- Every top-level folder (`activity1/`, `activity2/`, `lab7/`) keeps its own README and its own course templates. Do not move, rename or delete those templates.
- New work belongs inside the relevant activity or lab folder, and member work inside the owning member's folder. Do not scatter files, scripts or outputs at the repository root.
- The application lives in `app/` and is shared by all three members: change only the code the request is about, and do not restructure `src/`, rename packages or bump dependency versions without an explicit request. JUnit tests go in `app/src/test/java`.

## 3. Do not reformat or tidy up

- Never bulk-reformat, re-indent, re-wrap, re-sort or "beautify" Markdown, Python, LaTeX or diagram files you were not asked to change.
- Never rename or move existing files or directories as a side effect of another task.
- Keep the diff minimal: only the lines that implement the request.

## 4. Never commit generated or heavy artefacts

- Never commit build output: `target/`, `__pycache__/`, `*.pyc`, `*.aux`, `*.log`, `*.out`, `*.toc`, `*.synctex.gz`, `.DS_Store`, editor folders, temporary outputs. The root `.gitignore` already covers these; never force-add a file it ignores.
- Files already committed (`class-diagram.svg/.png`, `use-case-diagram.png`, `Activity1_Final_Submission.pdf/.tex`, the course templates in `activity2/templates/`) stay in place; do not delete them. `activity1/Linfeng/_build/` holds two cropped figures that are committed on purpose because the LaTeX build needs them — that is why `_build/` is not ignored wholesale.
- Generated diagrams and PDFs are rebuilt from their scripts, never hand-edited. Change the `.py` or the source Markdown and re-run the script; do not patch a generated file directly.

## 5. Privacy

`group-info.txt` holds names, student IDs and e-mail addresses. Do not copy its contents into new files, commit messages, or any external service.

## 6. Workflow you must follow

1. `git status` and `git pull --ff-only` before you start.
2. Work on a new branch off `main` (`feat/`, `fix/`, `docs/`, `refactor/`, `chore/` prefix) unless the user says otherwise.
3. Make the smallest change that satisfies the request.
4. Re-run the affected build or script to confirm the output still builds.
5. Show `git status` and `git diff --stat`, and report exactly what changed.
6. Commit in English, imperative mood, one concern per commit.
7. Do not merge branches and do not open pull requests on your own initiative.
