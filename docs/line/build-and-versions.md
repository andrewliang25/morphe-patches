# LINE build and supported versions

The supported LINE versions, the anchors that survive a version bump, and the offline build and apply recipe. See [README.md](README.md) for the other LINE docs.

## Supported versions (26.19.0, 26.19.2 and 26.20.0)

26.19.0, 26.19.2 and 26.20.0 need Android 11 (API 30). The bundle dropped 26.16.0, 26.17.1 and 26.18.2,
because 26.19.0 covers the same phones: 26.16.0 also needed API 30, and 26.17.1 and 26.18.2 needed
API 32. The two VOOM patches went with them, because 26.19.0 has no VOOM. Each target in
`Constants.kt` (`COMPATIBILITY_LINE.targets`, ascending order) pins the version, its `versionCode`
and its `minSdk`. All splits of a LINE bundle share one `versionCode`, so the single-`Int` form of
`AppTarget` applies it to every ABI.

| Version | versionCode | minSdk |
|---|---|---|
| 26.19.0 | 261900178 | 30 |
| 26.19.2 | 261920183 | 30 |
| 26.20.0 | 262000117 | 30 |

Each fingerprint must match every version, so no patch has a table of names per version. Each
anchor is a name that R8 keeps:

- String literals, Kotlin `toString` text and Thrift operation names.
- Kotlin enum-constant names, read with `sget-object`.
- Resource names. Get the id at patch time with `resourceId(type, name)` in
  `shared/ResourceIds.kt`. Put it in a lazy filter, `literal({ resourceId("string", "...") })`, and
  add `resourceIdsPatch` to `dependsOn`.
- Method shape: return type, parameter count, and instruction order.
- Classes that LINE does not obfuscate (`ChatHistoryMenuFragment`, `UnsendMessageLdsDialog`,
  `HeaderButton`).

### Shared helpers

| Helper | What it finds | Used by |
|---|---|---|
| `shared/ResourceIds.kt` | A resource id from its name in `res/values/public.xml` | Nine patches |
| `line/shared/HomeState.kt` | The Home state class from its `PageData(modules=` text, the element type from the generic signature of its list field, and the module field as the one field whose type has `getType()` | Hide Home modules, Hide Home content feed, Disable LINE Premium, Hide calendar buttons |
| `line/shared/AttachTile.kt` | The set of "+" menu tile types that LINE shows: the `()LinkedHashSet` method that walks the tile-type enum | Hide LINE GIFT, Hide Transfer, Hide calendar buttons |

`HomeState.addModuleFilter` adds one `filterName(List)List` method and one branchless call at the
top of the state constructor. A filter with a switch returns the input list while the switch is off.

### How to check a bump

A clean apply does not prove that each site changed. Nine sites of *Hide new item badges* are
best-effort (`methodOrNull`), so a drifted anchor skips its site with no error. Compare the patched
dex with the original dex method by method:

1. List the methods that each version adds or changes.
2. Pair the two lists by role. Each version must change the same number of methods.
3. On the old version, compare the list with the list of the released bundle. It must be the same.
4. Run `BranchSweep` on each patched dex.
5. Read each site that reuses a register on the new version. The register must be dead there.

26.19.0 needs Android 11 (API 30) again, like 26.16.0. It removed VOOM (the `TIMELINE` main tab and
`LineVoomActivity` are gone). On the 26.19.0 bump,
26.19.0 changed 105 LINE methods, 26.16.0 changed 107, and 26.17.1 and 26.18.2 changed 106. On
26.18.2 the changed methods were the same as those of the released v4.2.0-dev.1 bundle. The one
26.19.0 method above the expected 104 was not traced.

On the 26.20.0 bump, 26.19.0 and 26.19.2 each changed 104 LINE methods, byte for byte the same as
before the bump. 26.20.0 changed 105: the call recording gates are three methods there in place of
two (see `calls.md`, "The 26.20.0 layout"). Five patches broke. *Open links in external browser*:
R8 swapped two method names in `OpenUriActivity$b` and inlined the web check, so the fingerprint
now pins only the signature. *Keep unsent messages*: the guard branch became one `if-nez`. The
three `[Call]` patches: LINE reworked the feature gates and moved the upload classes. 26.20.0 has
the same minSdk (30) as 26.19.x.

On the 26.19.2 bump, 26.19.0 and 26.19.2 each changed 104 LINE methods, with the same edits.
26.16.0 changed 107, and 26.17.1 and 26.18.2 changed 106. On 26.19.0 the changed methods were the
same as those of the released v4.3.0-dev.1 bundle. 26.19.2 has the same minSdk (30) as 26.19.0.
Only *Unlock app icons* broke: R8 merged its list parse lambda with another lambda behind a
`packed-switch`.

On the 26.18.2 bump, 26.17.1 and 26.18.2 each changed 105 LINE methods, and 26.16.0 changed 106. On
26.16.0 and 26.17.1 the changed methods and their edits were the same as those of the released
v3.13.0-dev.3 bundle. The traps from earlier bumps are in the `app-bump` skill.

---

## Local build & verify without GitHub Packages credentials

Building normally needs a PAT for `maven.pkg.github.com/MorpheApp/registry`. If the artifacts are
already in the Gradle cache you can work **fully offline** — the `app.morphe.patches` settings
plugin only needs the credential values to be *non-null*, not valid, when nothing is fetched:

```bash
# Compile + build the bundle offline (dummy creds satisfy the non-null credential block)
rm -rf patches/build/libs
./gradlew :patches:buildAndroid --offline --no-daemon -Pgpr.user=dummy -Pgpr.key=dummy

# List patches in the built bundle (confirm name/description/registration)
java -jar work/morphe-desktop-*.jar list-patches --patches patches/build/libs/patches-*.mpp

# Apply ONE patch exclusively against the real APK (fingerprints resolve here, not at build time)
java -jar work/morphe-desktop-*.jar patch \
  -p patches/build/libs/patches-*.mpp \
  --exclusive -e "<patch name>" \
  -o work/out.apk -t "$TMPDIR/scratch" \
  work/apkm-extract/base.apk
```

The apply log's `Writing N new classes` is **the number of classes your patch modified** — a fast
sanity check (Calendar touches 5, attach-tools 1).

**Disassembling the result.** No `baksmali` CLI ships: the Morphe/apktool jars carry only the smali
*assembler* and a shrunk `baksmali` library. `apktool d` works but is slow. Fast path — STRIP_FAST
(the default) writes every modified class into a fresh small `classes.dex`, so unzip just that and
read it with **dexlib2** (Gradle cache jar `smali-dexlib2-*.jar`):

```java
// javac -cp smali-dexlib2-*.jar:smali-util-*.jar Dump.java && java -cp .:...:... Dump
var dex = DexBackedDexFile.fromInputStream(Opcodes.getDefault(),
              new BufferedInputStream(new FileInputStream("classes.dex")));
for (ClassDef c : dex.getClasses())
    for (Method m : c.getMethods()) { /* inspect m.getImplementation().getInstructions() */ }
```

Cast instructions to `OneRegisterInstruction` / `TwoRegisterInstruction` /
`NarrowLiteralInstruction` / `ReferenceInstruction` to print registers, literals, and field/method
references.
