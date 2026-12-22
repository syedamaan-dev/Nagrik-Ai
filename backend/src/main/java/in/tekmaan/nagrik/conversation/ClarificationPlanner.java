package in.tekmaan.nagrik.conversation;

import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.persistence.entity.CitizenFactEntity;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ClarificationPlanner {

    public ClarificationPlan plan(
            CitizenIntentClassification classification,
            List<CitizenFactEntity> facts
    ) {
        Map<String, CitizenFactEntity> factIndex = new LinkedHashMap<>();
        for (CitizenFactEntity fact : facts) {
            factIndex.put(fact.getFactKey(), fact);
        }

        CitizenFactEntity amount = factIndex.get("reported_income_amount");
        CitizenFactEntity period = factIndex.get("reported_income_period");
        if (classification.hasIncomeAmount()
                && amount != null
                && amount.getState() != FactState.UNOBSERVED
                && period != null
                && period.getState() == FactState.UNOBSERVED) {
            String amountValue = amount.getFactValue() != null ? amount.getFactValue() : "the stated amount";
            return new ClarificationPlan(
                    "reported_income_period",
                    "Is ₹" + amountValue + " your family's total monthly income or yearly income?",
                    List.of("MONTHLY", "ANNUAL"),
                    "The period changes how the amount is interpreted. This is citizen-reported context, "
                            + "not an official eligibility rule."
            );
        }

        if (classification.hasMultipleNeeds()) {
            CitizenFactEntity activeNeed = factIndex.get("active_citizen_need");
            if (activeNeed == null || activeNeed.getState() != FactState.CONFIRMED) {
                List<String> options = classification.needs().stream()
                        .filter(intent -> intent != CitizenIntent.UNKNOWN)
                        .map(CitizenIntent::name)
                        .toList();
                return new ClarificationPlan(
                        "active_citizen_need",
                        "Which need should we explore first: "
                                + classification.needs().stream()
                                .filter(intent -> intent != CitizenIntent.UNKNOWN)
                                .map(CitizenIntent::label)
                                .reduce((left, right) -> left + " or " + right)
                                .orElse("your request")
                                + "?",
                        options,
                        "This helps organize related requests without assuming that one need is more important."
                );
            }
        }
        return null;
    }
}
