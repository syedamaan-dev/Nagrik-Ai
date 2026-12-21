package in.tekmaan.nagrik.journey;

import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.facts.FactValueType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Provides clearly labelled synthetic DEVELOPMENT ONLY fixtures until the official
 * EY-approved service pack is loaded.
 */
@Component
public class SyntheticJourneyCatalog {

    public static final String DEMO_JOURNEY_KEY = "income-residence-certificate-demo";
    public static final String DEMO_JOURNEY_VERSION = "0.1.0-synthetic-dev";
    public static final String DEVELOPMENT_ONLY_NOTICE =
            "DEVELOPMENT ONLY: Synthetic fixture used for local development and testing. "
                    + "Does NOT represent official EY-approved service requirements.";

    public JourneySpecDefinition getDemoSpec() {
        return new JourneySpecDefinition(
                DEMO_JOURNEY_KEY,
                DEMO_JOURNEY_VERSION,
                "[DEVELOPMENT ONLY — SYNTHETIC DEMO] Income / Residence Certificate Readiness Journey",
                true,
                DEVELOPMENT_ONLY_NOTICE,
                List.of(
                        new JourneySpecDefinition.FactDefinition(
                                "service_type",
                                "Certificate Service Type",
                                FactValueType.ENUM,
                                true,
                                List.of("INCOME_CERTIFICATE", "RESIDENCE_CERTIFICATE"),
                                "SYN-DEMO-001 §1",
                                "Are you preparing for an Income Certificate or a Residence Certificate?",
                                "Determines the entire document checklist and mock application form.",
                                List.of()
                        ),
                        new JourneySpecDefinition.FactDefinition(
                                "application_mode",
                                "Application Mode",
                                FactValueType.ENUM,
                                true,
                                List.of("FRESH", "RENEWAL"),
                                "SYN-DEMO-001 §1",
                                "Is this a fresh certificate preparation or a renewal of an earlier certificate?",
                                "Renewal requires previous certificate reference details.",
                                List.of("service_type")
                        ),
                        new JourneySpecDefinition.FactDefinition(
                                "income_source",
                                "Primary Income Source",
                                FactValueType.ENUM,
                                true,
                                List.of("SALARIED", "SELF_EMPLOYED"),
                                "SYN-DEMO-001 §2",
                                "Is your primary income from salaried employment or self-employment/daily wage?",
                                "Salaried applicants prepare employer salary slips; self-employed applicants prepare a self-declaration and bank summary.",
                                List.of("service_type"),
                                Map.of("service_type", "INCOME_CERTIFICATE")
                        ),
                        new JourneySpecDefinition.FactDefinition(
                                "locality_type",
                                "Residential Locality Type",
                                FactValueType.ENUM,
                                true,
                                List.of("RURAL", "URBAN"),
                                "SYN-DEMO-001 §3",
                                "Do you reside in a rural (Panchayat/Tehsil) area or an urban (Municipal Ward) area?",
                                "Changes the local verification checklist and referral office note.",
                                List.of()
                        ),
                        new JourneySpecDefinition.FactDefinition(
                                "applicant_full_name",
                                "Applicant Full Name",
                                FactValueType.STRING,
                                false,
                                List.of(),
                                "SYN-DEMO-001 §1",
                                "What is the applicant's full name as on ID proof?",
                                "Used only in the mock application summary draft.",
                                List.of()
                        )
                ),
                List.of(
                        new JourneySpecDefinition.WorkflowNodeDefinition(
                                "identity_intake",
                                "Basic Intake & Language Setup",
                                "Capture preferred language and basic citizen context (independent step).",
                                1,
                                List.of(),
                                true
                        ),
                        new JourneySpecDefinition.WorkflowNodeDefinition(
                                "pathway_selection",
                                "Confirm Service Pathway",
                                "Lock the Income vs Residence and Fresh vs Renewal pathway.",
                                2,
                                List.of("service_type", "application_mode"),
                                false
                        ),
                        new JourneySpecDefinition.WorkflowNodeDefinition(
                                "document_checklist",
                                "Build Document Checklist",
                                "Compile source-grounded documents required for the confirmed pathway.",
                                3,
                                List.of("service_type", "income_source", "locality_type"),
                                false
                        ),
                        new JourneySpecDefinition.WorkflowNodeDefinition(
                                "mock_application_draft",
                                "Generate Mock Application Summary",
                                "Populate read-only mock fields for citizen review (never submitted).",
                                4,
                                List.of("service_type", "application_mode", "income_source", "locality_type"),
                                false
                        ),
                        new JourneySpecDefinition.WorkflowNodeDefinition(
                                "human_referral_ready",
                                "Prepare Referral & Case File",
                                "Bundle verified citations, open questions, and readiness note.",
                                5,
                                List.of(),
                                true
                        )
                ),
                List.of(
                        new JourneySpecDefinition.RuleDefinition(
                                "rule_renewal_info",
                                "[DEV] Renewal requires prior certificate details",
                                Map.of("application_mode", "RENEWAL"),
                                List.of("Previous certificate reference number & issue date"),
                                List.of("[DEMO] Copy of prior certificate"),
                                Map.of(),
                                "SYN-DEMO-001 §1"
                        ),
                        new JourneySpecDefinition.RuleDefinition(
                                "rule_income_salaried",
                                "[DEV] Salaried income requires salary slips",
                                Map.of("service_type", "INCOME_CERTIFICATE", "income_source", "SALARIED"),
                                List.of(),
                                List.of("[DEMO] Employer salary slips (last 3 months)"),
                                Map.of("income_proof_type", "SALARY_SLIPS"),
                                "SYN-DEMO-001 §2"
                        ),
                        new JourneySpecDefinition.RuleDefinition(
                                "rule_income_self_employed",
                                "[DEV] Self-employed income requires self-declaration and bank summary",
                                Map.of("service_type", "INCOME_CERTIFICATE", "income_source", "SELF_EMPLOYED"),
                                List.of(),
                                List.of("[DEMO] Income self-declaration summary", "[DEMO] Recent bank passbook / statement summary"),
                                Map.of("income_proof_type", "SELF_DECLARATION_AND_BANK_SUMMARY"),
                                "SYN-DEMO-001 §2"
                        ),
                        new JourneySpecDefinition.RuleDefinition(
                                "rule_residence_docs",
                                "[DEV] Residence certificate requires utility or tenancy proof",
                                Map.of("service_type", "RESIDENCE_CERTIFICATE"),
                                List.of(),
                                List.of("[DEMO] Utility bill or tenancy/ownership proof"),
                                Map.of("residence_proof_type", "UTILITY_OR_TENANCY"),
                                "SYN-DEMO-001 §2"
                        ),
                        new JourneySpecDefinition.RuleDefinition(
                                "rule_locality_rural",
                                "[DEV] Rural locality requires Panchayat / Village verification note",
                                Map.of("locality_type", "RURAL"),
                                List.of(),
                                List.of("[DEMO] Panchayat / Village verification note"),
                                Map.of("local_office_type", "PANCHAYAT_TEHSIL"),
                                "SYN-DEMO-001 §3"
                        ),
                        new JourneySpecDefinition.RuleDefinition(
                                "rule_locality_urban",
                                "[DEV] Urban locality requires Municipal Ward confirmation note",
                                Map.of("locality_type", "URBAN"),
                                List.of(),
                                List.of("[DEMO] Municipal Ward confirmation note"),
                                Map.of("local_office_type", "MUNICIPAL_WARD"),
                                "SYN-DEMO-001 §3"
                        )
                ),
                List.of(
                        new JourneySpecDefinition.DocumentRequirement(
                                "identity_proof",
                                "[DEMO] Identity Proof (e.g., Government photo ID)",
                                Map.of(),
                                "SYN-DEMO-001 §1"
                        ),
                        new JourneySpecDefinition.DocumentRequirement(
                                "address_proof",
                                "[DEMO] Address Proof matching current residence",
                                Map.of(),
                                "SYN-DEMO-001 §1"
                        ),
                        new JourneySpecDefinition.DocumentRequirement(
                                "salary_slips",
                                "[DEMO] Employer salary slips (last 3 months)",
                                Map.of("service_type", "INCOME_CERTIFICATE", "income_source", "SALARIED"),
                                "SYN-DEMO-001 §2"
                        ),
                        new JourneySpecDefinition.DocumentRequirement(
                                "self_declaration",
                                "[DEMO] Income self-declaration summary",
                                Map.of("service_type", "INCOME_CERTIFICATE", "income_source", "SELF_EMPLOYED"),
                                "SYN-DEMO-001 §2"
                        ),
                        new JourneySpecDefinition.DocumentRequirement(
                                "residence_utility_proof",
                                "[DEMO] Utility bill or tenancy/ownership proof",
                                Map.of("service_type", "RESIDENCE_CERTIFICATE"),
                                "SYN-DEMO-001 §2"
                        ),
                        new JourneySpecDefinition.DocumentRequirement(
                                "prior_certificate_copy",
                                "[DEMO] Copy of prior certificate",
                                Map.of("application_mode", "RENEWAL"),
                                "SYN-DEMO-001 §1"
                        )
                ),
                List.of("SYN-DEMO-001 §1", "SYN-DEMO-001 §2", "SYN-DEMO-001 §3"),
                List.of("ASK_MINIMUM_CLARIFICATION", "PREPARE_MOCK_CASE_FILE", "REFER_TO_HUMAN"),
                List.of(
                        "Direct submission to any government portal",
                        "Legally binding eligibility guarantee or certificate issuance",
                        "Unverified document fabrication or bypass requests",
                        "Out-of-scope certificate types not defined in the active service pack"
                )
        );
    }

    public Optional<JourneySpecDefinition> findByKey(String journeyKey) {
        if (journeyKey == null || journeyKey.isBlank() || DEMO_JOURNEY_KEY.equals(journeyKey)) {
            return Optional.of(getDemoSpec());
        }
        return Optional.empty();
    }

    public boolean isFactResolved(FactState state) {
        return state == FactState.CONFIRMED || state == FactState.NOT_APPLICABLE;
    }
}
