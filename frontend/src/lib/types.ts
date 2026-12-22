export type FactState =
  | "UNOBSERVED"
  | "CANDIDATE"
  | "CONFIRMED"
  | "CONFLICTING"
  | "UNCERTAIN"
  | "NOT_APPLICABLE"
  | "UNSUPPORTED";

export type DecisionStatus =
  | "SAFE_TO_PROCEED"
  | "CLARIFICATION_REQUIRED"
  | "CONTAINED_WITH_PARTIAL_PROGRESS"
  | "STOPPED_AND_REFERRED";

export interface SessionRecord {
  id: string;
  sessionToken: string;
  journeyKey?: string | null;
  servicePackVersion?: number | null;
  preferredLanguage: string;
  channel: string;
  status: string;
  currentPathway?: string | null;
  citizenDisplayName?: string | null;
  createdAt: string;
}

export interface ConversationMessage {
  id: string;
  sender: "CITIZEN" | "ASSISTANT" | "SYSTEM";
  modality: "VOICE" | "TEXT" | "ACTION";
  content: string;
  originalTranscript?: string | null;
  originalContent?: string | null;
  translationStatus?: string | null;
  languageCode?: string | null;
  sttProvider?: string | null;
  citationsJson?: string;
  createdAt: string;
}

export interface CitizenFact {
  id: string;
  factKey: string;
  label: string;
  valueType: string;
  factValue?: string | null;
  candidateValuesJson?: string;
  state: FactState;
  critical: boolean;
  sourceReference?: string | null;
  notes?: string | null;
  updatedBy: string;
}

export interface FactEvent {
  id: string;
  factKey: string;
  eventType: string;
  previousState?: string | null;
  newState: string;
  previousValue?: string | null;
  newValue?: string | null;
  actor: string;
  reason?: string | null;
  createdAt: string;
}

export interface WorkflowNode {
  id: string;
  nodeKey: string;
  title: string;
  description?: string | null;
  sequenceOrder: number;
  dependsOnFactsCsv?: string | null;
  status: string;
  holdReason?: string | null;
  canProceedIndependently: boolean;
}

export interface OutputSignature {
  pathway: string;
  requiredInformation: string[];
  documentChecklist: string[];
  mockApplicationFields: Record<string, string>;
  nextPermittedAction: string;
  evaluatedDocuments?: EvaluatedDocument[];
  citations?: SourceCitation[];
}

export interface EvaluatedDocument {
  documentKey: string;
  title: string;
  status: string;
  reason: string;
  sourceReference?: string | null;
  citation?: SourceCitation | null;
}

export interface ScenarioOutcome {
  scenarioLabel: string;
  variedFactKey: string;
  variedFactValue: string;
  signature: OutputSignature;
}

export interface ClarificationPrompt {
  factKey: string;
  questionText: string;
  options: string[];
  impactSummary: string;
}

export interface SourceCitation {
  sourceId?: string | null;
  sourceUrl?: string | null;
  sourceTitle?: string | null;
  sectionRef?: string | null;
  excerpt?: string | null;
  verifiedAt?: string | null;
  associatedId?: string | null;
}

export interface ImpactEvaluationResult {
  decisionStatus: DecisionStatus;
  materialDivergenceDetected: boolean;
  affectedFactKeys: string[];
  scenarios: ScenarioOutcome[];
  resolvedSignature: OutputSignature;
  heldNodeKeys: string[];
  runnableNodeKeys: string[];
  nodeHoldReasons: Record<string, string>;
  minimumClarification?: ClarificationPrompt | null;
  explanation: string;
  citizenExplanation?: string;
  citizenClarification?: ClarificationPrompt | null;
  citations?: SourceCitation[];
  containedRuleKeys?: string[];
  packKey?: string | null;
  packVersion?: string | null;
  syntheticPack?: boolean;
}

export interface ClarificationEvent {
  id: string;
  factKey: string;
  questionText: string;
  optionsJson?: string;
  impactSummary?: string | null;
  status: string;
  citizenResponse?: string | null;
}

export interface ServiceReadinessCase {
  id: string;
  caseReference: string;
  readinessStatus: string;
  pathway?: string | null;
  casePayloadJson: string;
  safetyDisclaimer: string;
  referralNote?: string | null;
  updatedAt: string;
}

export interface ServicePack {
  id: string;
  packKey: string;
  version: number;
  name: string;
  description?: string | null;
  serviceCategory?: string | null;
  synthetic: boolean;
  approvalStatus: string;
  publicationStatus?: string | null;
  sourceAuthority?: string | null;
  createdAt: string;
}

export interface AuditEvent {
  id: string;
  sessionId?: string | null;
  actorId?: string | null;
  actorRole: string;
  eventCategory: string;
  eventAction: string;
  resourceType?: string | null;
  resourceId?: string | null;
  detailsJson?: string;
  createdAt: string;
}

export interface SessionSnapshot {
  session: SessionRecord;
  messages: ConversationMessage[];
  facts: CitizenFact[];
  factEvents: FactEvent[];
  workflowNodes: WorkflowNode[];
  latestImpact?: {
    id: string;
    decisionStatus: DecisionStatus;
    materialDivergenceDetected: boolean;
    affectedFactsCsv?: string;
    heldNodesCsv?: string;
    runnableNodesCsv?: string;
    scenariosJson?: string;
    explanation?: string;
  } | null;
  latestImpactEvaluation?: ImpactEvaluationResult | null;
  openClarifications: ClarificationEvent[];
  caseFile?: ServiceReadinessCase | null;
}
