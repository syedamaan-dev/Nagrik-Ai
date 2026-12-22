package in.tekmaan.nagrik.knowledge;

import in.tekmaan.nagrik.config.NagrikProperties;
import in.tekmaan.nagrik.journey.JourneySpecDefinition;
import in.tekmaan.nagrik.journey.ServicePackLoaderService;
import in.tekmaan.nagrik.journey.SyntheticJourneyCatalog;
import in.tekmaan.nagrik.persistence.entity.ServicePackEntity;
import in.tekmaan.nagrik.persistence.entity.SourceChunkEntity;
import in.tekmaan.nagrik.persistence.entity.SourceDocumentEntity;
import in.tekmaan.nagrik.persistence.repository.ServicePackRepository;
import in.tekmaan.nagrik.persistence.repository.SourceChunkRepository;
import in.tekmaan.nagrik.persistence.repository.SourceDocumentRepository;
import in.tekmaan.nagrik.service.ServiceNavigationLoaderService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Manages persisted service packs, source documents, and source chunks in PostgreSQL.
 * Seeds the source-grounded Telangana ePASS 2026-27 pack idempotently on startup,
 * and seeds the synthetic demo fixture ONLY when nagrik.packs.allow-synthetic-dev=true.
 */
@Service
@DependsOn("databaseMigrationRunner")
public class KnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);
    public static final String EPASS_PACK_KEY = "telangana-epass-pms-fresh-2026-27";
    public static final String EPASS_RESOURCE_PATH = "datasets/telangana/epass/pms-fresh-2026-27/service-pack.v1.json";
    public static final String INCOME_CERTIFICATE_PACK_KEY = "telangana-income-certificate";
    public static final String INCOME_CERTIFICATE_RESOURCE_PATH =
            "datasets/telangana/income-certificate/service-pack.v1.json";

    private final ServicePackRepository packRepo;
    private final SourceDocumentRepository docRepo;
    private final SourceChunkRepository chunkRepo;
    private final ServicePackLoaderService packLoader;
    private final SyntheticJourneyCatalog syntheticCatalog;
    private final NagrikProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final ServiceNavigationLoaderService serviceNavigationLoader;

    public KnowledgeService(
            ServicePackRepository packRepo,
            SourceDocumentRepository docRepo,
            SourceChunkRepository chunkRepo,
            ServicePackLoaderService packLoader,
            SyntheticJourneyCatalog syntheticCatalog,
            NagrikProperties properties,
            PlatformTransactionManager transactionManager,
            ServiceNavigationLoaderService serviceNavigationLoader
    ) {
        this.packRepo = packRepo;
        this.docRepo = docRepo;
        this.chunkRepo = chunkRepo;
        this.packLoader = packLoader;
        this.syntheticCatalog = syntheticCatalog;
        this.properties = properties;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.serviceNavigationLoader = serviceNavigationLoader;
    }

    @PostConstruct
    public void seedPacksIfMissing() {
        transactionTemplate.executeWithoutResult(status -> {
            seedEpassPackIdempotently();
            seedIncomeCertificatePackIdempotently();
            seedSyntheticFixtureIfAllowedAndMissing();
        });
    }

    private void seedIncomeCertificatePackIdempotently() {
        if (packRepo.findByPackKeyAndVersion(INCOME_CERTIFICATE_PACK_KEY, 1).isPresent()) {
            return;
        }
        ClassPathResource resource = new ClassPathResource(INCOME_CERTIFICATE_RESOURCE_PATH);
        if (!resource.exists()) {
            throw new IllegalStateException(
                    "Required income-certificate service resource not found at "
                            + INCOME_CERTIFICATE_RESOURCE_PATH
            );
        }
        String json;
        try {
            json = resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Failed to read income-certificate service resource "
                            + INCOME_CERTIFICATE_RESOURCE_PATH,
                    ex
            );
        }
        ServicePackEntity pack =
                serviceNavigationLoader.saveValidatedPack(
                        INCOME_CERTIFICATE_PACK_KEY,
                        1,
                        json
                );
        log.info("Seeded source-grounded income-certificate service '{}' v1 (checksum={})",
                INCOME_CERTIFICATE_PACK_KEY,
                pack.getChecksum() != null ? pack.getChecksum().substring(0, 12) : "n/a");
    }

    private void seedEpassPackIdempotently() {
        if (packRepo.findByPackKeyAndVersion(EPASS_PACK_KEY, 1).isPresent()) {
            return;
        }
        ClassPathResource resource = new ClassPathResource(EPASS_RESOURCE_PATH);
        if (!resource.exists()) {
            throw new IllegalStateException("Required ePASS service-pack resource not found at " + EPASS_RESOURCE_PATH);
        }
        String json;
        try {
            json = resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read ePASS service-pack resource " + EPASS_RESOURCE_PATH, ex);
        }
        ServicePackEntity pack = packLoader.saveValidatedPack(EPASS_PACK_KEY, 1, json, true, null);

        SourceDocumentEntity doc1 = new SourceDocumentEntity();
        doc1.setServicePackId(pack.getId());
        doc1.setTitle("Fresh Registration 2026-27 Pre-Requisites (telanganaepass.cgg.gov.in)");
        doc1.setDocumentCode("SRC-TG-EPASS-FRESH-202627");
        doc1.setExtractionStatus("VERIFIED");
        doc1.setMimeType("text/html");
        doc1.setRawText("Official Telangana ePASS Fresh Registration 2026-27 pre-requisites and upload list.");
        doc1 = docRepo.save(doc1);

        saveChunk(pack.getId(), doc1.getId(), 1, "FreshRegistration202627.do §1-§6",
                "Official 2026-27 Pre-Requisites: SSC hall ticket/year/pass type; Student Aadhaar (no number collected in NAGRIK); MeeSeva Caste Certificate; MeeSeva Income Certificate issued after 01-04-2025; Nationalized Bank account (not required for EBC students); Mobile number for OTP.",
                "ssc,aadhaar,caste,income,bank,ebc,otp,fresh,epass,scholarship");
        saveChunk(pack.getId(), doc1.getId(), 2, "FreshRegistration202627.do §7-§11",
                "7 consecutive years Study/Bonafide certificate; CET allotment order for CET courses; Intermediate students require BIE online admission by College Principal; Study gap residence determined by MRO; Fresh deadline notice on epassonlinelinks.jsp: 31-03-2027.",
                "study,bonafide,seven,cet,allotment,intermediate,bie,gap,mro,deadline");

        log.info("Seeded source-grounded pack '{}' v1 (checksum={})", EPASS_PACK_KEY,
                pack.getChecksum() != null ? pack.getChecksum().substring(0, 12) : "n/a");
    }

    private void seedSyntheticFixtureIfAllowedAndMissing() {
        boolean allowSynthetic = properties != null && properties.packs() != null && properties.packs().allowSyntheticDev();
        if (!allowSynthetic) {
            return;
        }
        JourneySpecDefinition demoSpec = syntheticCatalog.getDemoSpec();
        if (packRepo.findByPackKeyAndVersion(demoSpec.journeyKey(), 1).isPresent()) {
            return;
        }
        String specJson = packLoader.serialize(demoSpec);
        ServicePackEntity pack = packLoader.saveValidatedPack(demoSpec.journeyKey(), 1, specJson, true, null);

        SourceDocumentEntity doc = new SourceDocumentEntity();
        doc.setServicePackId(pack.getId());
        doc.setTitle("[DEVELOPMENT ONLY — SYNTHETIC DEMO] Fixture Guidelines for Income & Residence Preparation");
        doc.setDocumentCode("SYN-DEMO-001");
        doc.setExtractionStatus("VERIFIED");
        doc.setMimeType("text/plain");
        doc.setRawText("Synthetic demo document used solely to verify citation grounding and RAG retrieval.");
        doc = docRepo.save(doc);

        saveChunk(pack.getId(), doc.getId(), 1, "SYN-DEMO-001 §1",
                "Synthetic Fixture Note: Choose between Income Certificate preparation or Residence Certificate preparation, and Fresh vs Renewal mode.",
                "income,residence,certificate,fresh,renewal,service");
    }

    private void saveChunk(UUID packId, UUID docId, int index, String ref, String content, String keywords) {
        SourceChunkEntity c = new SourceChunkEntity();
        c.setServicePackId(packId);
        c.setSourceDocumentId(docId);
        c.setChunkIndex(index);
        c.setSectionRef(ref);
        c.setContent(content);
        c.setKeywordsCsv(keywords);
        chunkRepo.save(c);
    }

    public List<SourceChunkEntity> retrieveRelevantChunks(UUID servicePackId, String query) {
        List<SourceChunkEntity> pool = servicePackId != null
                ? chunkRepo.findByServicePackId(servicePackId)
                : chunkRepo.findAll();
        if (query == null || query.isBlank()) {
            return pool.stream().limit(2).toList();
        }
        String q = query.toLowerCase(Locale.ROOT);
        return pool.stream()
                .map(chunk -> Map.entry(chunk, score(chunk, q)))
                .filter(e -> e.getValue() > 0)
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(3)
                .map(Map.Entry::getKey)
                .toList();
    }

    private int score(SourceChunkEntity chunk, String q) {
        int s = 0;
        if (chunk.getKeywordsCsv() != null) {
            for (String kw : chunk.getKeywordsCsv().split(",")) {
                if (!kw.isBlank() && q.contains(kw.trim().toLowerCase(Locale.ROOT))) {
                    s += 2;
                }
            }
        }
        return s;
    }

    public List<ServicePackEntity> listVisiblePacks() {
        boolean allowSynthetic = properties != null && properties.packs() != null && properties.packs().allowSyntheticDev();
        List<String> allowed = allowSynthetic ? List.of("APPROVED", "SYNTHETIC_DEMO") : List.of("APPROVED");
        return packRepo.findByApprovalStatusIn(allowed);
    }

    public List<ServicePackEntity> listAllPacks() {
        return packRepo.findAll();
    }

    public ServicePackEntity getDefaultPack() {
        List<ServicePackEntity> visible = listVisiblePacks();
        return visible.isEmpty() ? null : visible.getFirst();
    }
}
