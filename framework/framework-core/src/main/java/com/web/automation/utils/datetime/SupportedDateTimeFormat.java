package com.web.automation.utils.datetime;

public enum SupportedDateTimeFormat {

    // =========================
    // LOCAL DATE TIME
    // =========================

    DD_MMM_YYYY_HM_A("dd MMM yyyy , h:mm a", Type.LOCAL_DATE_TIME),
    DD_MMM_YYYY_HHM_A("dd MMM yyyy , hh:mm a", Type.LOCAL_DATE_TIME),

    DD_MMM_YYYY_COMMA_HM_A("dd MMM yyyy, h:mm a", Type.LOCAL_DATE_TIME),
    DD_MMM_YYYY_HM_A_NO_COMMA("dd MMM yyyy h:mm a", Type.LOCAL_DATE_TIME),

    DD_MM_YYYY_HH_MM("dd-MM-yyyy HH:mm", Type.LOCAL_DATE_TIME),
    DD_SLASH_MM_SLASH_YYYY_HH_MM("dd/MM/yyyy HH:mm", Type.LOCAL_DATE_TIME),

    YYYY_MM_DD_HH_MM("yyyy-MM-dd HH:mm", Type.LOCAL_DATE_TIME),
    YYYY_SLASH_MM_SLASH_DD_HH_MM("yyyy/MM/dd HH:mm", Type.LOCAL_DATE_TIME),

    DD_MM_YYYY_HM_A("dd-MM-yyyy h:mm a", Type.LOCAL_DATE_TIME),
    DD_SLASH_MM_SLASH_YYYY_HM_A("dd/MM/yyyy h:mm a", Type.LOCAL_DATE_TIME),

    DD_MMM_YYYY_24HR("dd MMM yyyy HH:mm", Type.LOCAL_DATE_TIME),
    MMM_DD_YYYY_24HR("MMM dd yyyy HH:mm", Type.LOCAL_DATE_TIME),

    DD_MMM_YYYY_HM_SS_A("dd MMM yyyy h:mm:ss a", Type.LOCAL_DATE_TIME),
    DD_MMM_YYYY_HHM_SS_A("dd MMM yyyy hh:mm:ss a", Type.LOCAL_DATE_TIME),

    DD_MMM_DASH_YYYY_HM_A("dd-MMM-yyyy h:mm a", Type.LOCAL_DATE_TIME),
    DD_MMM_DASH_YYYY_HHM_A("dd-MMM-yyyy hh:mm a", Type.LOCAL_DATE_TIME),
    DD_MMM_DASH_YYYY_24HR("dd-MMM-yyyy HH:mm", Type.LOCAL_DATE_TIME),

    DD_MMM_DASH_YYYY_HM_SS_A("dd-MMM-yyyy h:mm:ss a", Type.LOCAL_DATE_TIME),
    DD_MMM_DASH_YYYY_HHM_SS_A("dd-MMM-yyyy hh:mm:ss a", Type.LOCAL_DATE_TIME),

    MMM_DD_COMMA_YYYY_HM_A("MMM dd, yyyy h:mm a", Type.LOCAL_DATE_TIME),
    MMM_DD_COMMA_YYYY_HHM_A("MMM dd, yyyy hh:mm a", Type.LOCAL_DATE_TIME),

    MMMM_DD_YYYY_HM_A("MMMM dd yyyy h:mm a", Type.LOCAL_DATE_TIME),
    MMMM_DD_YYYY_HHM_A("MMMM dd yyyy hh:mm a", Type.LOCAL_DATE_TIME),
    MMMM_DD_YYYY_24HR("MMMM dd yyyy HH:mm", Type.LOCAL_DATE_TIME),

    DD_MM_YYYY_HHM_A("dd-MM-yyyy hh:mm a", Type.LOCAL_DATE_TIME),
    DD_SLASH_MM_SLASH_YYYY_HHM_A("dd/MM/yyyy hh:mm a", Type.LOCAL_DATE_TIME),

    MM_DD_YYYY_HH_MM("MM-dd-yyyy HH:mm", Type.LOCAL_DATE_TIME),
    MM_SLASH_DD_SLASH_YYYY_HH_MM("MM/dd/yyyy HH:mm", Type.LOCAL_DATE_TIME),

    MM_DD_YYYY_HM_A("MM-dd-yyyy h:mm a", Type.LOCAL_DATE_TIME),
    MM_SLASH_DD_SLASH_YYYY_HM_A("MM/dd/yyyy h:mm a", Type.LOCAL_DATE_TIME),

    MM_DD_YYYY_HHM_A("MM-dd-yyyy hh:mm a", Type.LOCAL_DATE_TIME),
    MM_SLASH_DD_SLASH_YYYY_HHM_A("MM/dd/yyyy hh:mm a", Type.LOCAL_DATE_TIME),

    DD_DOT_MM_DOT_YYYY_HH_MM("dd.MM.yyyy HH:mm", Type.LOCAL_DATE_TIME),
    DD_DOT_MM_DOT_YYYY_HM_A("dd.MM.yyyy h:mm a", Type.LOCAL_DATE_TIME),
    DD_DOT_MM_DOT_YYYY_HHM_A("dd.MM.yyyy hh:mm a", Type.LOCAL_DATE_TIME),

    DD_MM_YYYY_HH_MM_SS("dd-MM-yyyy HH:mm:ss", Type.LOCAL_DATE_TIME),
    DD_SLASH_MM_SLASH_YYYY_HH_MM_SS("dd/MM/yyyy HH:mm:ss", Type.LOCAL_DATE_TIME),

    YYYY_MM_DD_HH_MM_SS("yyyy-MM-dd HH:mm:ss", Type.LOCAL_DATE_TIME),
    YYYY_SLASH_MM_SLASH_DD_HH_MM_SS("yyyy/MM/dd HH:mm:ss", Type.LOCAL_DATE_TIME),

    DD_MM_YYYY_HHM_SS_A("dd-MM-yyyy hh:mm:ss a", Type.LOCAL_DATE_TIME),
    DD_SLASH_MM_SLASH_YYYY_HHM_SS_A("dd/MM/yyyy hh:mm:ss a", Type.LOCAL_DATE_TIME),

    YYYY_MM_DD_HHM_SS_A("yyyy-MM-dd hh:mm:ss a", Type.LOCAL_DATE_TIME),

    YYYY_MM_DD_HH_MM_SS_MICROS("yyyy-MM-dd HH:mm:ss.SSSSSS", Type.LOCAL_DATE_TIME),

    // =========================
    // LOCAL DATE
    // =========================

    DD_MM_YYYY("dd-MM-yyyy", Type.LOCAL_DATE),
    DD_SLASH_MM_SLASH_YYYY("dd/MM/yyyy", Type.LOCAL_DATE),

    MM_DD_YYYY("MM-dd-yyyy", Type.LOCAL_DATE),
    MM_SLASH_DD_SLASH_YYYY("MM/dd/yyyy", Type.LOCAL_DATE),

    YYYY_MM_DD("yyyy-MM-dd", Type.LOCAL_DATE),
    YYYY_SLASH_MM_SLASH_DD("yyyy/MM/dd", Type.LOCAL_DATE),

    DD_DOT_MM_DOT_YYYY("dd.MM.yyyy", Type.LOCAL_DATE),

    // =========================
    // LOCAL TIME
    // =========================

    HH_MM("HH:mm", Type.LOCAL_TIME),
    HH_MM_SS("HH:mm:ss", Type.LOCAL_TIME),

    H_MM_A("h:mm a", Type.LOCAL_TIME),
    HH_MM_A("hh:mm a", Type.LOCAL_TIME),

    H_MM_SS_A("h:mm:ss a", Type.LOCAL_TIME),
    HH_MM_SS_A("hh:mm:ss a", Type.LOCAL_TIME),

    // =========================
    // SPECIAL
    // =========================

    ISO_LOCAL_DATE_TIME(null, Type.ISO_LOCAL_DATE_TIME),
    ISO_OFFSET_DATE_TIME(null, Type.ISO_OFFSET_DATE_TIME),
    ISO_ZONED_DATE_TIME(null, Type.ISO_ZONED_DATE_TIME),
    RFC_1123(null, Type.RFC_1123);

    private final String pattern;
    private final Type type;

    SupportedDateTimeFormat(String pattern, Type type) {
        this.pattern = pattern;
        this.type = type;
    }

    public String getPattern() {
        return pattern;
    }

    public Type getType() {
        return type;
    }

    public enum Type {
        LOCAL_DATE_TIME,
        LOCAL_DATE,
        LOCAL_TIME,
        ISO_LOCAL_DATE_TIME,
        ISO_OFFSET_DATE_TIME,
        ISO_ZONED_DATE_TIME,
        RFC_1123
    }
}