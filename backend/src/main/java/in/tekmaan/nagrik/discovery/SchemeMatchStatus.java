package in.tekmaan.nagrik.discovery;

public enum SchemeMatchStatus {
    POTENTIAL_MATCH("Potential Match"),
    MORE_INFORMATION_REQUIRED("More Information Required"),
    CRITERIA_NOT_MATCHED("Criteria Not Matched"),
    OFFICIAL_VERIFICATION_REQUIRED("Official Verification Required");

    private final String label;

    SchemeMatchStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
