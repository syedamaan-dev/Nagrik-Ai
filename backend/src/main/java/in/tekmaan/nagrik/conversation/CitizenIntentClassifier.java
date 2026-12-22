package in.tekmaan.nagrik.conversation;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class CitizenIntentClassifier {

    private static final Pattern INCOME_AMOUNT = Pattern.compile(
            "(?:₹|rs\\.?|rupees?|rupaye|రూపాయలు|रुपये)?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern MONTHLY = Pattern.compile(
            "\\b(monthly|month|per month|yearly|annual|per year|per annum)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    public CitizenIntentClassification classify(String utterance) {
        String normalized = utterance == null ? "" : utterance.toLowerCase(Locale.ROOT);
        Set<CitizenIntent> needs = new LinkedHashSet<>();

        boolean incomeCertificate = containsAny(normalized,
                "income certificate", "income cert", "income-certificate",
                "आय प्रमाण", "ఆదాయ ధృవీకరణ", "ఆదాయ సర్టిఫికేట్");
        boolean scholarship = containsAny(normalized,
                "scholarship", "post-matric", "post matric", "epass", "e-pass",
                "छात्रवृत्ति", "స్కాలర్");
        boolean financialAssistance = containsAny(normalized,
                "financial assistance", "financial aid", "financial support",
                "government benefits", "government benefit", "family income",
                "household income", "family earns", "household earns",
                "low income", "वित्तीय सहायता", "आर्थिक सहायता", "ఆర్థిక సహాయం");

        if (incomeCertificate) {
            needs.add(CitizenIntent.INCOME_CERTIFICATE);
        }
        if (scholarship) {
            needs.add(CitizenIntent.SCHOLARSHIP);
        }
        if (financialAssistance || (containsIncomeWords(normalized) && !incomeCertificate)) {
            needs.add(CitizenIntent.FINANCIAL_ASSISTANCE);
        }
        if (needs.isEmpty()) {
            needs.add(CitizenIntent.UNKNOWN);
        }

        CitizenIntentClassification.EducationContext educationContext =
                containsAny(normalized, "daughter studies", "college", "studying", "student",
                        "कॉलेज", "छात्र", "కళాశాల", "విద్యార్థి")
                        ? CitizenIntentClassification.EducationContext.COLLEGE
                        : CitizenIntentClassification.EducationContext.UNKNOWN;

        Map<String, String> candidateFacts = new LinkedHashMap<>();
        if (needs.contains(CitizenIntent.FINANCIAL_ASSISTANCE)) {
            candidateFacts.put("citizen_need_financial_assistance", "YES");
        }
        if (needs.contains(CitizenIntent.INCOME_CERTIFICATE)) {
            candidateFacts.put("citizen_need_income_certificate", "YES");
        }
        if (needs.contains(CitizenIntent.SCHOLARSHIP)) {
            candidateFacts.put("citizen_need_scholarship", "YES");
        }
        if (needs.contains(CitizenIntent.UNKNOWN)) {
            candidateFacts.put("citizen_need_unknown", "YES");
        }
        if (educationContext == CitizenIntentClassification.EducationContext.COLLEGE) {
            candidateFacts.put("education_context", "COLLEGE");
        }

        boolean hasIncomeAmount = INCOME_AMOUNT.matcher(normalized).find();
        boolean hasIncomePeriod = MONTHLY.matcher(normalized).find();
        return new CitizenIntentClassification(
                List.copyOf(needs),
                educationContext,
                hasIncomeAmount,
                hasIncomePeriod,
                Map.copyOf(candidateFacts)
        );
    }

    private boolean containsIncomeWords(String normalized) {
        return containsAny(normalized,
                "income", "earn", "salary", "aamdani", "aay", "आय", "ఆదాయం");
    }

    private boolean containsAny(String text, String... phrases) {
        for (String phrase : phrases) {
            if (text.contains(phrase)) {
                return true;
            }
        }
        return false;
    }
}
