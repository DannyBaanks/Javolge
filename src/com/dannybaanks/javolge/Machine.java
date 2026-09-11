package com.dannybaanks.javolge;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

/**
 * Classic Malbolge engine (59049 ternary cells), bit-exact port of
 * Malbolge-Engine vm.c — identical to what Rustbolge and Swiftbolge ported:
 * crazy5 split-chunk table, lazy crazy chain fill at block granularity,
 * write-through shadow overlay, and the same instruction decode
 * {@code (mem[c] + c) % 94}.
 */
public final class Machine {

    public static final int MEM_SIZE = 59049;
    public static final int LAST = MEM_SIZE - 1;
    public static final int POW9 = 19683;
    public static final int HALF = 243;
    public static final int BLOCK_SIZE = 243;
    public static final int OUT_CAP = 65536;

    private static final String ENCRYPT_STR =
        "5z]&gqtyfr$(we4{WP)H-Zn,[%\\3dL+Q;>U!pJS72FhOA1CB6v^=I_0/8|jsb9m<.TVac`uY*MK'X~xDl}REokN:#?G\"i@";
    private static final int[] ENCRYPT = ENCRYPT_STR.codePoints().toArray();

    private static final int[][] CRAZY_TBL = {
        {1, 0, 0}, {1, 0, 2}, {2, 2, 1}
    };

    public int a, c, d;
    public boolean halted;
    public HaltReason haltReason;
    public long steps;
    public int inputPos;
    public int[] output = new int[OUT_CAP];
    public int outputLen;

    private int fillStart;
    private int chainUntil;
    private final int[] chain = new int[MEM_SIZE];
    private final Map<Integer, Integer> overlay = new HashMap<>();
    private final int[][] crazy5;

    public Machine(int[] cells) {
        fillStart = cells.length > 2 ? cells.length : 2;
        chainUntil = fillStart;
        for (int i = 0; i < cells.length; i++) overlay.put(i, cells[i]);
        crazy5 = buildCrazy5();
        this.a = 0; this.c = 0; this.d = 0;
    }

    public Machine(Snapshot s) {
        this.a = s.a; this.c = s.c; this.d = s.d;
        this.halted = s.halted;
        this.haltReason = s.halted ? HaltReason.RestoredHalted : null;
        this.steps = s.steps;
        this.inputPos = (int) s.inputPos;
        this.output = new int[OUT_CAP];
        this.outputLen = s.output.length;
        System.arraycopy(s.output, 0, this.output, 0, s.output.length);
        this.fillStart = s.fillStart;
        this.chainUntil = s.chainUntil;
        System.arraycopy(s.chain, 0, this.chain, 0, s.chain.length);
        for (int[] pair : s.overlay) overlay.put(pair[0], pair[1]);
        crazy5 = buildCrazy5();
    }

    public Snapshot snapshot() {
        Snapshot s = new Snapshot();
        s.a = a; s.c = c; s.d = d;
        s.halted = halted;
        s.steps = steps;
        s.inputPos = inputPos;
        s.output = java.util.Arrays.copyOf(output, outputLen);
        s.fillStart = fillStart;
        s.chainUntil = chainUntil;
        s.chain = java.util.Arrays.copyOf(chain, chainUntil);
        TreeSet<Integer> keys = new TreeSet<>(overlay.keySet());
        s.overlay = new int[keys.size()][];
        int k = 0;
        for (int key : keys) s.overlay[k++] = new int[]{key, overlay.get(key)};
        return s;
    }

    public static int crazy(int a, int b) {
        int[][] t = CrazyHolder.CRAZY5;
        return t[a % HALF][b % HALF] + HALF * t[a / HALF][b / HALF];
    }

    private static int[][] buildCrazy5() {
        int[][] t = new int[HALF][HALF];
        for (int a5 = 0; a5 < HALF; a5++) {
            for (int b5 = 0; b5 < HALF; b5++) {
                int r = 0, p = 1, aa = a5, bb = b5;
                for (int k = 0; k < 5; k++) {
                    r += CRAZY_TBL[bb % 3][aa % 3] * p;
                    aa /= 3; bb /= 3; p *= 3;
                }
                t[a5][b5] = r;
            }
        }
        return t;
    }

    /** Static single copy for the public {@link #crazy(int, int)}. */
    private static final class CrazyHolder {
        static final int[][] CRAZY5 = buildCrazy5();
    }

    public static int rotate(int n) {
        return POW9 * (n % 3) + n / 3;
    }

    private int memGet(int x) {
        Integer v = overlay.get(x);
        if (v != null) return v;
        if (x < fillStart) return 0;
        if (x >= chainUntil) ensureFilled(x);
        return chain[x];
    }

    private void ensureFilled(int x) {
        int blockEnd = (x / BLOCK_SIZE + 1) * BLOCK_SIZE;
        int tailEnd = (fillStart / BLOCK_SIZE + 1) * BLOCK_SIZE;

        int i, p1, p2;
        if (chainUntil == fillStart) {
            p1 = overlay.getOrDefault(fillStart - 1, 0);
            p2 = overlay.getOrDefault(fillStart - 2, 0);
            i = fillStart;
        } else {
            i = chainUntil;
            p1 = chain[i - 1];
            p2 = chain[i - 2];
        }

        while (i < blockEnd) {
            int nxt;
            if (i == tailEnd) {
                nxt = crazy(memGet(i - 1), memGet(i - 2));
            } else if (i == tailEnd + 1) {
                nxt = crazy(p1, memGet(i - 2));
            } else {
                nxt = crazy(p1, p2);
            }
            chain[i] = nxt;
            p2 = p1;
            p1 = nxt;
            i++;
        }
        chainUntil = blockEnd;
    }

    /** Run up to {@code maxSteps} more instructions. Returns the halt reason. */
    public HaltReason run(int[] input, long maxSteps) {
        long executed = 0;
        while (!halted && executed < maxSteps) {
            executed++;
            int ins = memGet(c);
            if (ins < 33 || ins > 126) {
                halted = true; haltReason = HaltReason.InvalidCell; break;
            }
            int v = (ins + c) % 94;
            switch (v) {
                case 4:
                    c = memGet(d); break;
                case 5:
                    if (outputLen < OUT_CAP) output[outputLen++] = a % 256;
                    break;
                case 23:
                    if (inputPos < input.length) {
                        a = input[inputPos++];
                    } else {
                        halted = true; haltReason = HaltReason.Eof; break;
                    }
                    break;
                case 39: {
                    int r = rotate(memGet(d));
                    overlay.put(d, r);
                    a = r;
                    break;
                }
                case 40:
                    d = memGet(d); break;
                case 62: {
                    int r = crazy(a, memGet(d));
                    overlay.put(d, r);
                    a = r;
                    break;
                }
                case 81:
                    halted = true; haltReason = HaltReason.VInstruction; break;
                default:
                    break;
            }
            if (halted) break;
            int enc = memGet(c);
            if (enc >= 33 && enc <= 126) overlay.put(c, ENCRYPT[enc - 33]);
            c = c == LAST ? 0 : c + 1;
            d = d == LAST ? 0 : d + 1;
        }
        steps += executed;
        return haltReason != null ? haltReason : HaltReason.StepsExhausted;
    }

    /** Loader compatible with malbolge.c / Rustbolge / Swiftbolge. */
    public static int[] loadProgram(int[] source) throws LoadError {
        int[] cells = new int[MEM_SIZE];
        int n = 0;
        for (int ch : source) {
            if (ch == 10 || ch == 13 || ch == 32 || ch == 9) continue;
            if (ch < 33 || ch > 126) throw new LoadError(ch);
            if (n < MEM_SIZE) cells[n++] = ch;
        }
        return java.util.Arrays.copyOf(cells, n);
    }

    public static final class LoadError extends Exception {
        public final int badByte;
        LoadError(int badByte) { this.badByte = badByte; }
    }
}