# Javolge

Classic Malbolge engine in Java (OpenJDK 26), bit-exact port of
`Malbolge-Engine/vm.c` — the Java sibling of *Rustbolge* and *Swiftbolge*.
Snapshot/resume JSON is **byte-identical** to Rustbolge's: the step-17
snapshot SHA-256 matches exactly (`29372AAD…FE4`), so snapshots are freely
swappable across all three engines.

No build tools, no dependencies: pure `javac` + hand-rolled minimal JSON
(no Jackson/Gson on this host).

Verified (see `ROADMAP.md`):

- gate: `Hello, world.`, 48 steps, HALTED, a=19758 c=85 d=63
- snapshot → resume reproduces the one-shot run exactly
- resumes Rustbolge's real step-17 snapshot to the identical final state
- self-test 4/4 PASS

## Build & test

```
javac -encoding UTF-8 -d out src\com\dannybaanks\javolge\*.java
javac -encoding UTF-8 -cp out -d out test\com\dannybaanks\javolge\JavolgeTest.java
java -cp out com.dannybaanks.javolge.JavolgeTest     # -> 4/4 PASS
```

## Usage

```
java -cp out com.dannybaanks.javolge.Main <program.mal> [max_steps] [--snapshot-out f] [--resume f] [--json] < input
```

## Limits

Classic only (59049 cells). EOF on `/` halts (vm.c lineage) — divergence D5 in
`malbolge-differential/findings/D5_eof_halt_vs_59048.md`.