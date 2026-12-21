# Contributing

Thanks for looking at Romagram.

## Before you open a pull request

- **Open an issue first** for anything larger than a fix. A design that is discussed in an issue costs less than a design that is discovered to be wrong after it is already built.
- **One concern per pull request.** A fix and a refactor belong in two pull requests.
- **Match the existing code.** Read a file in full before changing it, and follow the conventions you find there rather than the ones you would choose.
- **Keep large binaries and private data out of pull requests.** APKs, `work/`, `out/`, `tools/` and private account screenshots are excluded from git; release binaries are attached to GitHub Releases or the project site instead.

## House rules for the pull request

- `README.md` still describes what the project actually does. If your change alters behavior, the README changes in the same pull request.
- `CHANGELOG.md` has an entry under `Unreleased` if the change is visible to a user.
- New behavior comes with a test. Site, translation and asset checks live in `tests/` and run with the Python standard library.
- Hooks stay anchored to documented Instagram 459.1.0.56.68 classes and include a comment explaining why the anchor exists.
- No new dependency without a reason written down next to it. The module intentionally uses only Xposed API 82 and DexKit 2.3.1.
- No emojis in any file. The house-style checker fails the build on them.

## Running the checks

```bash
# Site, translation and repository tests
python3 -m unittest discover -s tests -v

# Module build (requires JDK 17+ and Android SDK 35)
./gradlew :app:assembleDebug

# House-style check, when a sibling golden-repo checkout exists
python3 ../golden-repo/scripts/housecheck.py --strict .
```

The `house style` workflow runs the standard check on every pull request and push. The `ci` workflow runs the Python tests.

## Commit messages

```
<area>: <what changed, in the imperative>

<why it changed, and what it rules out>
```

The subject says what the change does. The body says why, and it is the part that matters: a commit message is the only place the reasoning survives after everyone has forgotten it.

## Code of conduct

By participating you agree to abide by the [Code of Conduct](CODE_OF_CONDUCT.md).
