package in.tekmaan.nagrik.service;

public enum ServiceNavigationStatus {
    READY_FOR_PREPARATION("Ready for Preparation"),
    MORE_INFORMATION_REQUIRED("More Information Required"),
    OFFICIAL_VERIFICATION_REQUIRED("Official Verification Required"),
    UNSUPPORTED("Unsupported"),
    NOT_APPLICABLE("Not Applicable");

    private final String label;

    ServiceNavigationStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
