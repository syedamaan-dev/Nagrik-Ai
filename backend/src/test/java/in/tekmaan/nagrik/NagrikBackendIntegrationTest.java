package in.tekmaan.nagrik;

import in.tekmaan.nagrik.cases.CaseFileService;
import in.tekmaan.nagrik.conversation.ConversationService;
import in.tekmaan.nagrik.dto.ApiDtos;
import in.tekmaan.nagrik.exception.ApiException;
import in.tekmaan.nagrik.facts.FactState;
import in.tekmaan.nagrik.journey.ImpactEvaluationResult;
import in.tekmaan.nagrik.persistence.entity.*;
import in.tekmaan.nagrik.persistence.repository.CitizenFactRepository;
import in.tekmaan.nagrik.persistence.repository.ClarificationEventRepository;
import in.tekmaan.nagrik.persistence.repository.FactEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NagrikBackendIntegrationTest {

    @Autowired
    private ConversationService conversationService;

    @Autowired
    private CitizenFactRepository factRepo;

    @Autowired
    private FactEventRepository factEventRepo;

    @Autowired
    private ClarificationEventRepository clarificationRepo;

    @Autowired
    private CaseFileService caseFileService;

    @Test
    void confirmsAndCorrectsFactWithImmutableEventHistory() {
        SessionEntity session = conversationService.createSession("en-IN", "WEB_TEXT", "Test Citizen", "income-residence-certificate-demo", 1);

        CitizenFactEntity serviceTypeFact = factRepo.findBySessionIdAndFactKey(session.getId(), "service_type")
                .orElseThrow();

        // Confirm initial value
        CitizenFactEntity confirmed = conversationService.confirmFactById(
                serviceTypeFact.getId(), "INCOME_CERTIFICATE", "Initial confirmation");
        assertEquals(FactState.CONFIRMED, confirmed.getState());
        assertEquals("INCOME_CERTIFICATE", confirmed.getFactValue());

        // Correct to a different valid value
        CitizenFactEntity corrected = conversationService.correctFactById(
                serviceTypeFact.getId(), "RESIDENCE_CERTIFICATE", "Citizen switched service");
        assertEquals(FactState.CONFIRMED, corrected.getState());
        assertEquals("RESIDENCE_CERTIFICATE", corrected.getFactValue());

        // Verify immutable append-only event history keeps both events
        List<FactEventEntity> history = factEventRepo.findBySessionIdOrderByCreatedAtAsc(session.getId());
        assertEquals(2, history.size());
        assertEquals("CONFIRMED", history.get(0).getEventType());
        assertEquals("INCOME_CERTIFICATE", history.get(0).getNewValue());
        assertEquals("CORRECTED", history.get(1).getEventType());
        assertEquals("INCOME_CERTIFICATE", history.get(1).getPreviousValue());
        assertEquals("RESIDENCE_CERTIFICATE", history.get(1).getNewValue());
    }

    @Test
    void rejectsInvalidEnumValueOnConfirm() {
        SessionEntity session = conversationService.createSession("en-IN", "WEB_TEXT", "Test Citizen", "income-residence-certificate-demo", 1);
        CitizenFactEntity serviceTypeFact = factRepo.findBySessionIdAndFactKey(session.getId(), "service_type")
                .orElseThrow();

        ApiException ex = assertThrows(ApiException.class, () ->
                conversationService.confirmFactById(serviceTypeFact.getId(), "INVALID_SERVICE", "bad input"));
        assertEquals("INVALID_FACT_VALUE", ex.getCode());
    }

    @Test
    void answersClarificationByIdAndUpdatesCaseFile() {
        SessionEntity session = conversationService.createSession("en-IN", "WEB_TEXT", "Test Citizen", "income-residence-certificate-demo", 1);
        List<ClarificationEventEntity> open = clarificationRepo.findBySessionIdAndStatus(session.getId(), "OPEN");
        assertFalse(open.isEmpty());

        ClarificationEventEntity first = open.getFirst();
        Map<String, Object> answerResult = conversationService.answerClarificationById(
                first.getId(), "RESIDENCE_CERTIFICATE", "Selected from clarification prompt");

        CitizenFactEntity updated = (CitizenFactEntity) answerResult.get("updatedFact");
        assertEquals(FactState.CONFIRMED, updated.getState());
        assertEquals("RESIDENCE_CERTIFICATE", updated.getFactValue());

        // Case file lookup works by both UUID and case reference
        ServiceReadinessCaseEntity caseFile = caseFileService.findBySession(session.getId()).orElseThrow();
        assertTrue(caseFileService.findByIdOrReference(caseFile.getId().toString()).isPresent());
        assertTrue(caseFileService.findByIdOrReference(caseFile.getCaseReference()).isPresent());
    }

    @Test
    void evaluatesJourneySpecDeterministicallyViaService() {
        ImpactEvaluationResult eval = conversationService.evaluateJourneySpec(new ApiDtos.EvaluateJourneyRequest(
                "income-residence-certificate-demo",
                null,
                Map.of(
                        "service_type", new ApiDtos.CandidateFactInput("RESIDENCE_CERTIFICATE", FactState.CONFIRMED, List.of()),
                        "application_mode", new ApiDtos.CandidateFactInput("FRESH", FactState.CONFIRMED, List.of()),
                        "locality_type", new ApiDtos.CandidateFactInput("RURAL", FactState.CONFIRMED, List.of())
                )
        ));
        assertEquals(ImpactEvaluationResult.DecisionStatus.SAFE_TO_PROCEED, eval.decisionStatus());
        assertFalse(eval.materialDivergenceDetected());
    }
}
