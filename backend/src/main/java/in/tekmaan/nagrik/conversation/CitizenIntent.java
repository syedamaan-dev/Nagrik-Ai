package in.tekmaan.nagrik.conversation;

public enum CitizenIntent {
    FINANCIAL_ASSISTANCE("Financial assistance"),
    INCOME_CERTIFICATE("Income certificate"),
    SCHOLARSHIP("Scholarship"),
    UNKNOWN("Other request");

    private final String label;

    CitizenIntent(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
