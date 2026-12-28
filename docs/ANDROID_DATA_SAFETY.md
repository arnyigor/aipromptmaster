# Android catalog and database safety

Legacy ZIP imports now validate every JSON record and stable ID before touching
the database. Empty archives, duplicate IDs, malformed records and path traversal
are rejected. Cancellation propagates; response bodies are closed. Missing IDs
in a legacy ZIP do not trigger deletions until a versioned completeness contract
is available.

The repository now calls the existing Room DAO transaction, including reading
local records and preserving personal content/favorite state. Remote catalog
flags cannot mark records as personal or favorite. Personal records with the
same ID are protected from remote overwrites and deletion requests.

Exported schemas 4 and 5 are identical; a missing no-op migration 4→5 is now
registered. Destructive fallback is removed. Schemas 1–3 are missing from source;
their historical migration behavior still requires verification.

Validation on Android 11: migration 4→8 preserves a saved personal prompt,
favorite and note; an in-memory Room test verifies protected personal content
and retained favorite during catalog updates. Both instrumentation tests passed.
Six new unit tests cover ZIP safety; all 33 active Android unit tests passed.
Lint and debug APK assembly passed. LLMInteractorTest is entirely commented out
and is not counted as executed chat coverage.

## Released 2.0.0 upgrade check (verified 2026-11-23)

The published 2.0.0 APK (schema v6) still registered `.fallbackToDestructiveMigration()`
and no 4→5 migration, so opening a schema v1 database wiped `prompts` (reproduced on an
emulator: seeded legacy prompt was gone, table empty, `user_version=6`, no crash).

Current sources were verified with the same scenario: installing the current build over a
seeded schema v1 database migrates to v10 and keeps the personal prompt
(`_id=seed-personal`, `user_version=10`, row present after launch).

Release gate: never ship a build with `fallbackToDestructiveMigration()`; the guard is the
instrumented `DatabaseMigrationTest` (schemas 1–3 → latest, rows preserved).

## Released 2.1.0 verification (2026-12-28)

Published tag `v2.1.0` (source `a2ac06b42688626934fb18bc424ef2c8b80df5ef`) was built through the
tagged release workflow: `versionName 2.1.0`, `versionCode 20100`, APK SHA-256
`88e16e211710b0412105387f091da99d416c0c0c276183e862b9e74d219786ed`, signed with the same
certificate as 2.0.0 (`f8485c5be4e36086dee1f3663dd3354189e395a9fd408378474a34f9474f26a8`).

Live upgrade on an Android 12 (API 31) emulator: the published 2.0.0 APK (schema v6, seeded
personal prompt with notes/favorite/variables_json, conversation with `systemPrompt`, message
with `model_id`, favorite model) was installed and then replaced with `adb install -r` by the
published 2.1.0 APK. Result: `user_version 6 → 10`, no crash, all seeded rows preserved
(`providerId` normalized to `openrouter`), catalog resynced to 932 entries + 1 personal = 933.
Instrumentation on the same AVD: 20 tests passed, including `DatabaseMigrationTest` with the
explicit 4 → latest (v10) path.

Local database reads now use `PromptStorage.decodeOrNull`/`decodeLenient`: malformed
`variables_json` (for example `[]` or broken JSON) logs a warning with the prompt id and falls
back to empty variables without failing startup or overwriting the stored row. Catalog import
and `PromptStorage.decode` remain strict so invalid catalog input is rejected at validation.
CI gates (`checks.yml`, `release.yml`) fail when `fallbackToDestructiveMigration` appears in
`app/src` or `desktop/shared/src`.
