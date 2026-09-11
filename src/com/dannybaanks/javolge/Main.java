package com.dannybaanks.javolge;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * javolge CLI — flag-for-flag compatible with rustbolge / swiftbolge:
 *
 *   javolge <program.mal> [max_steps] [--snapshot-out f] [--resume f] [--json] < input
 */
public final class Main {

    public static void main(String[] args) throws Exception {
        String programPath = null;
        long maxSteps = 100_000_000L;
        String snapshotOut = null;
        String resumePath = null;
        boolean jsonReport = false;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--snapshot-out": snapshotOut = args[++i]; break;
                case "--resume": resumePath = args[++i]; break;
                case "--json": jsonReport = true; break;
                default:
                    if (!arg.startsWith("--")) {
                        if (programPath == null) {
                            programPath = arg;
                        } else {
                            long v = Long.parseLong(arg);
                            if (v > 0) maxSteps = v;
                        }
                    }
            }
        }

        Machine machine;
        if (resumePath != null) {
            String text;
            try {
                text = new String(readAll(new File(resumePath)));
            } catch (IOException e) {
                die("cannot read snapshot " + resumePath, 2);
                return;
            }
            machine = new Machine(snapshotFromJson(text));
        } else {
            if (programPath == null) {
                die("usage: javolge <program.mal> [max_steps] [--snapshot-out f] [--resume f] [--json] < input", 1);
                return;
            }
            int[] rawBytes;
            try {
                rawBytes = bytesToInts(readAll(new File(programPath)));
            } catch (IOException e) {
                die("cannot open " + programPath, 2);
                return;
            }
            int[] cells;
            try {
                cells = Machine.loadProgram(rawBytes);
            } catch (Machine.LoadError e) {
                die(String.format("invalid character 0x%02x in program", e.badByte), 2);
                return;
            }
            machine = new Machine(cells);
        }

        int[] input = bytesToInts(readAll(System.in));
        HaltReason reason = machine.run(input, maxSteps);

        // raw stdout, then one framing newline exactly like rustbolge/swiftbolge
        OutputStream out = System.out;
        for (int i = 0; i < machine.outputLen; i++) out.write(machine.output[i]);
        out.flush();
        if (machine.outputLen > 0) { System.out.print('\n'); System.out.flush(); }

        boolean timeout = reason == HaltReason.StepsExhausted;
        String status = timeout ? "TIMEOUT" : "HALTED";
        if (jsonReport) {
            Map<String, Object> finalRegs = new LinkedHashMap<>();
            finalRegs.put("a", machine.a);
            finalRegs.put("c", machine.c);
            finalRegs.put("d", machine.d);
            LinkedHashMap<String, Object> report = new LinkedHashMap<>();
            report.put("final", finalRegs);
            report.put("halt_reason", reason.jsonName());
            report.put("output_len", machine.outputLen);
            report.put("status", status);
            report.put("steps", machine.steps);
            System.err.println(Json.stringify(report));
        } else {
            System.err.println("steps: " + machine.steps + " | status: " + status);
        }

        if (snapshotOut != null) {
            writeAll(new File(snapshotOut), Json.stringify(snapshotToJson(machine.snapshot())).getBytes("UTF-8"));
        }
    }

    // ----------------------------------------------------------- snapshot map

    private static Map<String, Object> snapshotToJson(Snapshot s) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("a", s.a);
        m.put("c", s.c);
        m.put("d", s.d);
        m.put("halted", s.halted);
        m.put("steps", s.steps);
        m.put("input_pos", s.inputPos);
        m.put("output", s.output);
        m.put("fill_start", s.fillStart);
        m.put("chain_until", s.chainUntil);
        m.put("chain", s.chain);
        m.put("overlay", s.overlay);
        return m;
    }

    private static Snapshot snapshotFromJson(String text) {
        Object root = Json.parse(text);
        Map<?, ?> m = (Map<?, ?>) root;
        Snapshot s = new Snapshot();
        s.a = ((Number) m.get("a")).intValue();
        s.c = ((Number) m.get("c")).intValue();
        s.d = ((Number) m.get("d")).intValue();
        s.halted = (Boolean) m.get("halted");
        s.steps = ((Number) m.get("steps")).longValue();
        s.inputPos = ((Number) m.get("input_pos")).longValue();
        s.output = mapInts(m.get("output"));
        s.fillStart = ((Number) m.get("fill_start")).intValue();
        s.chainUntil = ((Number) m.get("chain_until")).intValue();
        s.chain = mapInts(m.get("chain"));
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

    private static int[] mapInts(Object o) {
        java.util.List<?> l = (java.util.List<?>) o;
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = ((Number) l.get(i)).intValue();
        return a;
    }

    // ------------------------------------------------------------- io helpers

    private static byte[] readAll(File f) throws IOException {
        return java.nio.file.Files.readAllBytes(f.toPath());
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toByteArray();
    }

    private static int[] bytesToInts(byte[] b) {
        int[] a = new int[b.length];
        for (int i = 0; i < b.length; i++) a[i] = b[i] & 0xFF;
        return a;
    }

    private static void writeAll(File f, byte[] data) throws IOException {
        java.nio.file.Files.write(f.toPath(), data);
    }

    private static void die(String msg, int code) {
        System.err.println("error: " + msg);
        System.exit(code);
    }
}