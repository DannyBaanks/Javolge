package com.dannybaanks.javolge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Dependency-free test runner (no JUnit on this host). Assertions throw. */
public final class JavolgeTest {

    public static void main(String[] args) throws Exception {
        Path fixtures = Path.of("test", "fixtures");
        int[] hello = Machine.loadProgram(
                ints(Files.readAllBytes(fixtures.resolve("hello_classic.mal"))));

        int passed = 0;

        // M3: the gate
        {
            Machine m = new Machine(hello);
            m.run(new int[0], 100_000_000L);
            eq("gate stdout", "Hello, world.", string(m));
            eq("gate steps", 48L, m.steps);
            eq("gate halt", HaltReason.VInstruction, m.haltReason);
            eq("gate a", 19758, m.a);
            eq("gate c", 85, m.c);
            eq("gate d", 63, m.d);
            passed++;
        }

        // M2: loader
        {
            boolean threw = false;
            try { Machine.loadProgram(new int[]{0x07}); } catch (Machine.LoadError e) { threw = (e.badByte == 0x07); }
            ok("loader rejects 0x07", threw);
            eq("loader skips ws", 2, Machine.loadProgram(new int[]{' ', '(', '\n', '\t', '='}).length);
            passed++;
        }

        // M5a: snapshot/resume bit-exact
        {
            Machine full = new Machine(hello);
            full.run(new int[0], 1_000_000L);

            Machine first = new Machine(hello);
            first.run(new int[0], 17L);
            String json = Json.stringify(snapshotToMap(first.snapshot()));
            Machine resumed = new Machine(snapshotFromJson(json));
            resumed.run(new int[0], 1_000_000L);

            eq("resume output", string(full), string(resumed));
            eq("resume steps", full.steps, resumed.steps);
            eq("resume a", full.a, resumed.a);
            eq("resume c", full.c, resumed.c);
            eq("resume d", full.d, resumed.d);
            passed++;
        }

        // M5b: cross-language resume — parse a REAL Rustbolge snapshot
        {
            String text = new String(Files.readAllBytes(fixtures.resolve("rust_step17_snapshot.json")));
            Snapshot snap = snapshotFromJson(text);
            eq("rust snapshot steps", 17L, snap.steps);
            eq("rust snapshot output", "Hello", string(snap));

            Machine m = new Machine(snap);
            HaltReason reason = m.run(new int[0], 1_000_000L);
            eq("cross halt", HaltReason.VInstruction, reason);
            eq("cross steps", 48L, m.steps);
            eq("cross stdout", "Hello, world.", string(m));
            eq("cross a", 19758, m.a);
            eq("cross c", 85, m.c);
            eq("cross d", 63, m.d);
            passed++;
        }

        System.out.println("JavolgeTest: " + passed + "/4 PASS");
    }

    // ---------------------------------------------------------------- helpers

    private static String string(Machine m) {
        byte[] b = new byte[m.outputLen];
        for (int i = 0; i < m.outputLen; i++) b[i] = (byte) m.output[i];
        return new String(b, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String string(Snapshot s) {
        byte[] b = new byte[s.output.length];
        for (int i = 0; i < b.length; i++) b[i] = (byte) s.output[i];
        return new String(b, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static int[] ints(byte[] b) {
        int[] a = new int[b.length];
        for (int i = 0; i < b.length; i++) a[i] = b[i] & 0xFF;
        return a;
    }

    private static java.util.Map<String, Object> snapshotToMap(Snapshot s) {
        java.util.LinkedHashMap<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("a", s.a); m.put("c", s.c); m.put("d", s.d);
        m.put("halted", s.halted); m.put("steps", s.steps); m.put("input_pos", s.inputPos);
        m.put("output", s.output); m.put("fill_start", s.fillStart);
        m.put("chain_until", s.chainUntil); m.put("chain", s.chain); m.put("overlay", s.overlay);
        return m;
    }

    private static Snapshot snapshotFromJson(String text) {
        Object root = Json.parse(text);
        java.util.Map<?, ?> m = (java.util.Map<?, ?>) root;
        Snapshot s = new Snapshot();
        s.a = ((Number) m.get("a")).intValue();
        s.c = ((Number) m.get("c")).intValue();
        s.d = ((Number) m.get("d")).intValue();
        s.halted = (Boolean) m.get("halted");
        s.steps = ((Number) m.get("steps")).longValue();
        s.inputPos = ((Number) m.get("input_pos")).longValue();
        s.output = listInts(m.get("output"));
        s.fillStart = ((Number) m.get("fill_start")).intValue();
        s.chainUntil = ((Number) m.get("chain_until")).intValue();
        s.chain = listInts(m.get("chain"));
        java.util.List<?> ov = (java.util.List<?>) m.get("overlay");
        s.overlay = new int[ov.size()][];
        int k = 0;
        for (Object pair : ov) {
            java.util.List<?> p = (java.util.List<?>) pair;
            s.overlay[k++] = new int[]{((Number) p.get(0)).intValue(),
                                       ((Number) p.get(1)).intValue()};
        }
        return s;
    }

    private static int[] listInts(Object o) {
        java.util.List<?> l = (java.util.List<?>) o;
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = ((Number) l.get(i)).intValue();
        return a;
    }

    private static void eq(String name, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError(name + ": expected " + expected + ", got " + actual);
        }
        System.out.println("  ok " + name);
    }

    private static void ok(String name, boolean cond) {
        if (!cond) throw new AssertionError(name);
        System.out.println("  ok " + name);
    }
}