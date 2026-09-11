# Roadmap — Javolge (paridad 1:1 con Rustbolge / Swiftbolge)

Mismos milestones, mismos comandos, mismas señales de par que sus hermanos.

| # | Milestone | Señal de par | Status |
| --- | --- | --- | --- |
| M0 | Compilar sin build system (javac, sin deps) | `javac` OK | OK 2026-09-11 |
| M1 | VM Classic bit-exacta (crazy5, rotate, chain+overlay, ENCRYPT) | puerto de vm.c | OK |
| M2 | Loader idéntico (whitespace skip, byte inválido -> exit 2) | test loader | OK |
| M3 | **Gate** hello_classic | `Hello, world.` · 48 steps · a=19758 c=85 d=63 · VInstruction | OK |
| M4 | CLI paridad total (flags `--snapshot-out/--resume/--json`) | mismo shape de reporte JSON | OK |
| M5a | Snapshot/resume propio bit-exacto | one-shot == split-run | OK |
| M5b | **Snapshot cruzado** (resume el JSON de Rustbolge) | mismo final | OK |
| M5c | **Snapshot byte-idéntico**: el `.json` de Javolge en step 17 tiene el MISMO SHA-256 que el de Rustbolge | `29372AAD…FE4` | OK |
| M6 | Cross-validación contra Oracle | acuerdo exacto | OK |
| M7 | 6º backend en `malbolge-differential` (kind `javolge-cli`, vía classpath) | hello CONSISTENT, EOF: halt 128 steps idéntico | OK 2026-09-11 |
| M8 | Repo git + push público | `gh repo create` | github.com/DannyBaanks/Javolge (`6a82103`) | OK 2026-09-11 |

## M6 / M5c — evidencia

- **M5c**: `javolge … hello_classic.mal 17 --snapshot-out snap17.json` produce
  SHA-256 `29372AAD12CAA5AFD340328D6C9AFB51408A3A60A477BDA94A671A0DD79A2FE4`,
  idéntico a `Rustbolge/evidence/hello_step17_snapshot.json`. Serialización
  determinística: mismas claves, mismo orden, mismos arrays -> mismos bytes.
- **M7**: 6 backends en el harness (`engine, oracle, rust, rustbolge,
  swiftbolge, javolge`); hello_classic CONSISTENT (48 steps), truth_machine
  EOF INCONCLUSIVE con halts idénticos a 128 steps en todos los herederos de
  vm.c.

## Notas

- Sin Maven/Gradle/Jackson: JSON mínimo a mano (parser + serializer ~200
  líneas), solo números/booleanos/arrays/objetos — el schema del snapshot no
  usa strings.
- `output` se restaura a capacidad OUT_CAP (no al largo del snapshot) — bug
  real corregido en M5a.
- EOF en `/` -> HALT (linaje vm.c), no a=59048 — mismo trap que D5.