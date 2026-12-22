package in.tekmaan.nagrik.conversation;

import java.util.List;
import java.util.Map;

public record CitizenIntentClassification(
        List<CitizenIntent> needs,
        EducationContext educationContext,
        boolean hasIncomeAmount,
        boolean hasIncomePeriod,
        Map<String, String> candidateFacts
) {
    public boolean hasMultipleNeeds() {
        return needs.size() > 1;
    }

    public boolean hasNeed(CitizenIntent intent) {
        return needs.contains(intent);
    }

    public boolean isScholarshipIntent() {
        return hasNeed(CitizenIntent.SCHOLARSHIP);
    }

    public boolean isStandaloneIncomeCertificateIntent() {
        return hasNeed(CitizenIntent.INCOME_CERTIFICATE)
                && !hasNeed(CitizenIntent.SCHOLARSHIP)
                && !hasNeed(CitizenIntent.FINANCIAL_ASSISTANCE);
    }

    public enum EducationContext {
        COLLEGE,
        OTHER,
        UNKNOWN
    }
}
