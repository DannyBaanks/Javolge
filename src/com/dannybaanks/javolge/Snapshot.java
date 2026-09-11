package com.dannybaanks.javolge;

/**
 * Full VM state, JSON-schema-identical (same keys, same array-of-ints encoding)
 * to Rustbolge's serde `Snapshot` and Swiftbolge's `Snapshot`. A snapshot
 * written by any of the three engines resumes under any other.
 */
public final class Snapshot {
    public int a, c, d;
    public boolean halted;
    public long steps;
    public long inputPos;
    public int[] output;
    public int fillStart;
    public int chainUntil;
    public int[] chain;
    public int[][] overlay; // [[addr, value], ...] sorted by addr
}