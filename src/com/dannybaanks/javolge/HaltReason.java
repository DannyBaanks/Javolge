package com.dannybaanks.javolge;

/** Halt reasons, naming-identical to Rustbolge's serde enum and Swiftbolge. */
public enum HaltReason {
    VInstruction,
    InvalidCell,
    Eof,
    StepsExhausted,
    RestoredHalted;

    public String jsonName() {
        switch (this) {
            case VInstruction:    return "VInstruction";
            case InvalidCell:     return "InvalidCell";
            case Eof:             return "Eof";
            case StepsExhausted:  return "StepsExhausted";
            case RestoredHalted:  return "RestoredHalted";
        }
        return "StepsExhausted";
    }
}