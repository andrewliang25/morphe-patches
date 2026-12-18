---
name: app-bump
description: Add support for a new version of a patched app (LINE or any app in Constants.kt) - decompile it, apply every patch of the app, re-anchor the ones that drift, prove each site changed on every supported version, and pin the version. Use when a new app release must be supported or audited.
---

# App version bump

R8 renames an app's classes on each release, so patches break by **drift**, not by removed
features. Every fingerprint must match every version that the app pins, with no table of names
per version. This skill uses the `verify-patch` skill for each apply (`--app <APP>` selects
`COMPATIBILITY_<APP>` in `Constants.kt`) and the `device-test` skill for the phone. Read the
notes for your app at the end of this file before step 1.

## Steps

1. **Get the APK.** Put it at `../patched-apps/temp/<package>-<new>-<arch>.apk.apkm`, or a merged
   `.apk` with the same name. When the new version is on the connected phone, run
   `.agents/skills/device-test/scripts/pull-apk.sh <package>`: it pulls the splits and puts the
   `.apk.apkm` there. Otherwise ask the user for the APK (the `archive-dlurl` of the app in the
   test configs points at their archive). Read `minSdkVersion` and `versionCode` from
   `base.apk`, and check that the dex files are plain (`unzip -l base.apk | grep classes`). Done
   when the file is there and you know its minSdk.
2. **Decompile.** Unzip `base.apk` to `work/apkm-extract-<app>-<new>/`, then `apktool d` to
   `work/decompiled-<app>-<new>/apktool` and `jadx -q --no-res -j 8` to
   `work/decompiled-<app>-<new>/jadx` (jadx takes about 10 minutes, so run it in
   the background). LINE keeps its older name, `work/decompiled-line-<v>/`. Done when both
   folders exist.
3. **First apply.** On a `bump/<app>-<new>` branch off `dev`:
   `verify.sh --app <APP> --all --force --continue --no-diff -v <new>`. Done when you have the list
   of failed patches. A patch that applies can still have skipped a site: step 5 finds those.
4. **Re-anchor each failure,** one family of patches at a time, with a `verify.sh` run per family.
   Map each old anchor to the new class through a name that R8 keeps: a string literal, an enum
   constant name, a resource name, a Kotlin `toString` text, or the method shape. Read "Traps from
   earlier bumps" below first. A peer project that already supports the version (see the app notes)
   can name the drifted sites, but check each one in the decompile. Done when
   `verify.sh --app <APP> --all --force` applies every patch on every version, with 0 failed.
5. **Prove each site:**
   - Run `verify.sh --app <APP> --all --force` (with diffs) on every version to support.
   - Pair the changed methods of the versions by role. Each version must change the same number.
   - On the old version, run the released bundle
     (`verify.sh --app <APP> --all --mpp <released .mpp> --tag released -v <old>`) and compare its
     changed methods with this branch on the old version. They must be the same.
   - Read each site that uses a fixed register on the new version: the register must be dead there.
   Done when the counts match, the old version matches the release, and every sweep is OK.
6. **Check stored signer values.** Search the patches of the app for a hardcoded certificate
   (`grep -rnE '"[0-9A-Fa-f]{40}"' patches/src/main/kotlin/app/andrewliang/patches/<app>`). For each
   hit, compare it with `apksigner verify --print-certs` on the new `base.apk` (apksigner is in
   `~/Library/Android/sdk/build-tools/<newest>/`). Done when each stored value still matches, or the
   patch has the new one.
7. **Pin the version.** Add an `AppTarget` with the new version, its `versionCode` (from step 1)
   and its `minSdk` to `COMPATIBILITY_<APP>` in
   `Constants.kt`. Keep the `targets` list in ascending version order (oldest to newest, so append
   the new version at the end). Ask the user whether to keep the old version, and say why it matters
   (a minSdk increase drops older Android devices). An old version that the new version covers
   (same minSdk) adds no devices, so offer to drop it. Dropping a version is a breaking change. If
   the new version keeps a feature that has its own list (a `Compatibility` that filters the targets
   of the app), add the version to that filter too.
   Done when `verify.sh --app <APP> --all` applies with no `--force`.
8. **Device test** each version that the phone can run, with the `device-test` skill: the default
   set, and each surface that a re-anchored patch touches. Done when each re-anchored surface shows
   its change on the phone, with no crash.
9. **Update the docs** of the app (see the app notes): the new descriptor names in the sections of
   the patches that moved, the method count in "How to check a bump", each new trap in "Traps from
   earlier bumps" below, and a recheck of "Open items". The bump PR body keeps the list of what
   broke and how it was fixed. Done when no doc names a class that does not exist in a supported
   version.
10. **Commit, push, PR** as in step 6 of the procedure in AGENTS.md, with these differences: put
   the code in one `bump(<App>): add support for <App> <new>` commit (`bump:` files under
   "Updated App Support"), and the docs in separate `docs:` commits. If a version is dropped, that
   is a breaking change: ask the user first. Merge the PR as a plain merge, not a squash.

## Reference

### Traps from earlier bumps

- **When obfuscation eats your anchor, look for what R8 must keep:** Kotlin enum-constant names,
  string literals, resource names (get ids by name through `res/values/public.xml`, because ids
  change), Kotlin `@Metadata` module names (`"square-ad-impl"` located the whole AdManager wrapper
  package), inflated layout resource names, and classes kept by name for reflection (such as a
  WorkManager `ListenableWorker` subclass). Find an obfuscated class by searching for one of those
  and comparing the constant set or method shape with the old tree.
- **A hardcoded resource id** points at another view after a bump (on LINE it hid the bottom-bar
  LIVE badge). Get ids by name (`shared/ResourceIds.kt`).
- **A string literal is durable only while it stays in a method whose signature you also pin.**
  `hidepremium` anchored on `"LITE_ENJOY"` inside a `()Z` accessor. In 26.14.0 R8 deleted the
  accessor and moved the predicate into a suspend evaluator, so the fingerprint matched zero methods
  while the string still existed in the APK. Shape-based lookups worked better (`keepunsent`
  absorbed `h()` → `g()` with no edit). Prefer instruction shape over method name, and expect a
  pinned signature to be the part that breaks.
- **R8 moves code, not only names:** a field read or a lambda can move into another method, a method
  prologue, or one `packed-switch`. That move can empty a patch's "search after the guard" window
  while every descriptor in it stays valid. A method can also gain a parameter, which breaks a
  hand-built register range. When a patch fails while its fingerprint still resolves, diff the
  instruction order of the matched method across versions, not only its names.
- **A string can move into a shared lookup list,** so a fingerprint on it hits another method.
- **A string that many methods hold matches the first one in dex order.** On LINE about 70 methods
  hold the `"InitialBackupRestore"` log tag, and the premium facade came first only by luck. Add a
  shape filter so that one method matches.
- **Never blind find/replace a descriptor map across versions.** Prefix renames chain (`fg1`→`wi1`
  and `wi1`→`nl1` in the same release, so a two-pass replace produced a class that did not exist).
  Member letters do not always survive (`hg1.r`→`yi1.p`, `hg1.k`→`yi1.j`). Also, `\b` does not match
  between `L` and the prefix of a JVM descriptor, so `\bfg1/` skips every `Lfg1/…;`. Map each
  `(prefix, member)` pair in a single pass through a lookup table.
- **R8 reorders two reads in one method.** Two `fieldAccess` filters match in program order, so a swap breaks the fingerprint while both fields still exist (26.19.0, `UNAVAILABLE` and `NOT_SUBSCRIBED`). Keep the one filter that is unique, and drop the other.
- **R8 can merge a lambda with other lambdas.** The merged `invoke` starts with a `packed-switch` on
  a field, and the old body becomes one case (26.19.2, the App icon list parse). A patch that
  expects a fixed instruction at index 0 breaks. Find the instruction by its shape before the
  first match of the fingerprint.
- **R8 can swap the names of two methods in one class and inline a call.** In 26.20.0 the Intent
  builder of `OpenUriActivity$b` became `b` and the web check became `a`, and the builder no longer
  called the check. Pin a method in a kept class by its full signature, not by name or by a call.
- **R8 can rewrite a branch.** `if-eqz` over a `goto` to the exit became one `if-nez` to the exit
  (26.20.0, the keep-unsent guard). Accept both forms, and take the exit from the branch that jumps
  to it.
- **An app can redesign a feature between versions.** In 26.20.0 LINE replaced the call recording
  state enum with a sealed type and moved its gates into lambdas. Map each old gate to the new one
  by what it computes (the same interface calls), then keep both layouts in the patch with a check
  that one matched. Kotlin `toString` texts of a sealed type (`"Lab(isSupported="`) name its
  classes.
- **A `methodOrNull` site that drifts** applies with no error. Only the method diff of step 5 shows
  it.
- **Injected smali must not name an obfuscated class.** The patch applies, and the call points at a
  class that does not exist in the new version. Read the descriptor from the matched method at patch
  time.
- **An injected branch that joins existing code must keep the register types there.** If the block
  leaves a `long` in a register that the other path holds as an object, ART rejects the method.
  BranchSweep and a dump both pass. Jump past the join, or use registers that are dead on both
  paths.
- **A `check-cast` satisfies the verifier, not the run time.** BranchSweep and a dump both pass, and
  the cast throws `ClassCastException` on the phone. A Kotlin default-argument constructor can store
  its own default in the field with another type than the argument.

### LINE (`--app LINE`)

- Read "Supported versions" and "How to check a bump" in `docs/line/build-and-versions.md` for the
  supported versions and the method counts of the last bump.
- R8 also renames the Kotlin stdlib (`kotlin.Unit`, `Lazy`, function types).
- Shared helpers already absorb drift: `shared/ResourceIds.kt`, `line/shared/HomeState.kt`,
  `line/shared/AttachTile.kt`. Prefer them to a new anchor.
- Step 6 finds the two signer SHA-1s of "[Fix] Restore push notifications". `base.apk` uses
  key rotation: `docs/line/resigning.md` ("Which cert") says which of the two certificates the patch
  uses.
- Docs: `docs/line/` (`README.md` lists the files and the open items). Past bumps: 26.14.0 (16 patches
  broke), 26.15.1 (18 of 30), 26.17.1 (6 of 39 failed, and 1 applied with no change).

### Another app

Add a section here on the first bump of a new app: the docs file, the stored signer values, and
any trap that is special to the app.
