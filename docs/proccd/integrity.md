# ProCCD integrity gates

ProCCD checks itself at start-up. A patched build must pass three gates or the app exits.

| Gate | Where | Reads | Patch |
|---|---|---|---|
| 1 | Java `zy.a` | the signing certificate (through `PackageManager`) | Bypass signature check |
| 2 | native `checkSig` in `libArmArchNewEncrypt.so` | `signatures[0].hashCode()` | Bypass signature check (internal native patch) |
| 3 | native `checkDex` in `libVAV.so` | the dex content | Bypass unofficial check |

Gates 1 and 2 are covered in [README.md](README.md) ("Integrity: the signature check"). This file
covers gate 3 in full.

## Gate 3: the native dex check

`sg::checkDex(std::map<string,string>, ReportBean*)` in `lib/<abi>/libVAV.so` hashes the dex files
and compares the hash. Any patch that edits the dex (Remove ads, Unlock premium, Disable telemetry,
Bypass signature check) changes the hash, so `checkDex` reports a mismatch. The app then shows an
"unofficial version" dialog and exits.

### Mechanism

Call chain, verified on arm64:

1. `safeguard_run` (at `0x116b0c`) calls `checkDex`, then reads `ReportBean + 0x3`.
2. `checkDex` writes `1` to `ReportBean + 0x3` on a match and `0` on a mismatch (`w20 = 1` at
   `0x114ad0`, `w20 = 0` at `0x114b28`, stored at `0x114b5c`).
3. `safeguard_run` shows the dialog when `ReportBean + 0x3 == 0`.
4. `report()` never reads `ReportBean + 0x3`, so forcing a pass there changes nothing else.

**PASS = `1` at `ReportBean + 0x3`.** The fix overwrites the `checkDex` prologue with a stub that
writes `1` to the ReportBean and returns at once. The ReportBean pointer is the third argument
(`x2` on arm64, `r2` on armeabi-v7a). The stub is the same length as the bytes it replaces, so the
file size does not change.

### Byte table

The patch reads the ELF itself (`.dynsym`/`.dynstr` for the symbol, `PT_LOAD` to map its virtual
address to a file offset, and it clears the ARM Thumb bit). It checks the prologue first, so a
version bump that moves or rewrites the function fails the build instead of corrupting the library.

| ABI | Machine | vaddr | Size | Match prologue | Stub | Length |
|---|---|---|---|---|---|---|
| arm64-v8a | AArch64 | `0x1148a0` | `0x3fc` | `ff 83 03 d1 fb 43 00 f9 fa 67 09 a9` | `28 00 80 52 48 0c 00 39 c0 03 5f d6` | 12 |
| armeabi-v7a | ARM Thumb | `0xba354` | `0x290` | `f0 b5 03 af 2d e9` | `01 20 d0 70 70 47` | 6 |

Stub disassembly:

- **arm64-v8a** — `mov w8, #1` / `strb w8, [x2, #3]` / `ret`. VERIFIED (match, stub and PASS slot all
  confirmed; no branch target lands inside the stub).
- **armeabi-v7a (Thumb)** — `movs r0, #1` / `strb r0, [r2, #3]` / `bx lr`. VERIFIED with
  `llvm-objdump --triple=thumbv7-linux-androideabi`. The 6-byte stub ends inside the 4-byte `push.w`
  at `0xba358`, so it orphans the bytes at `0xba35a`–`0xba35b`. This is safe because `bx lr` returns
  before those bytes and nothing branches into that range.

The symbol string is identical in both ABIs:
`_ZN2sg8checkDexEPNSt6__ndk13mapI…EEEEESF_P10ReportBean`. Re-dump it from `.dynstr` on a bump.

### Gate 3 in the module

Gate 2 reads the signature, which a Root Mount (module) install keeps, so gate 2 is off in the
module build. Gate 3 reads the dex, which every dex patch edits, so it fails on **both** a re-signed
install and a Root Mount install. So "Bypass unofficial check" is default on and is **not** excluded
from the module build.

The patch alone is not enough on a Root Mount install. The mount replaces only `base.apk`, but
ProCCD loads `libVAV.so` from the extracted `lib/<arch>` folder of the installed app
(`extractNativeLibs=true`). The module must also copy the patched library into that folder. To do
this, set `module-keep-libs = true` for ProCCD in the `patched-apps` configuration. Without this key,
the stock library stays and the app shows the dialog.

Keep "Bypass unofficial check" on whenever any dex patch ships. If it is off while a dex patch is on,
`checkDex` fails and the app shows the dialog.

### Dead ends

- **`notifyJavaVerifyFailed`** — zero callers. Stubbing it changes nothing.
- **Java `X.x()` neuter** — fragile. The real decision is in the native library; a Java-side change
  does not reach it.

### App-bump checklist (gate 3)

The PASS slot (`ReportBean + 0x3`) and the PASS value (`1`) are **not** guarded by the prologue
match. A bump can move the offset or flip the sense while the prologue still matches, so the stub
would write a pass the new code ignores. On a ProCCD version bump:

1. Re-dump the `checkDex` symbol string from `.dynstr` of each ABI's `libVAV.so`.
2. Re-read the `vaddr`, `size` and the match prologue for each ABI; update the byte table.
3. Re-read `safeguard_run` and `checkDex` to confirm PASS is still `1` at `ReportBean + 0x3`.
4. Confirm the stub still writes to the right register and offset (`x2`/`r2`, `+3`).
5. Re-run the v7a branch-safety check with `llvm-objdump`.
6. Device test both install types.
