package com.academicerp.fees.entity;

public enum FeeCategory {
    TUITION("Tuition"),
    HOSTEL("Hostel"),
    MESS("Mess"),
    LIBRARY("Library"),
    EXAMINATION("Examination"),
    LABORATORY("Laboratory"),
    TRANSPORT("Transport"),
    MISCELLANEOUS("Miscellaneous");

    private final String label;

    FeeCategory(String label) { this.label = label; }

    public String getLabel() { return label; }
}
