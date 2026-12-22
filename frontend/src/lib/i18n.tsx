"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import type { ReactNode } from "react";

export type SupportedLanguage = "en-IN" | "hi-IN" | "te-IN";

export const SUPPORTED_LANGUAGES: Array<{ code: SupportedLanguage; label: string }> = [
  { code: "en-IN", label: "English (India)" },
  { code: "hi-IN", label: "हिन्दी" },
  { code: "te-IN", label: "తెలుగు" },
];

const messages: Record<string, Partial<Record<SupportedLanguage, string>>> = {
  "Decision-Safe Voice Journey Engine": {
    "hi-IN": "निर्णय-सुरक्षित वॉइस सेवा यात्रा",
    "te-IN": "నిర్ణయ-సురక్షిత వాయిస్ సేవా ప్రయాణం",
  },
  "Type in English, Hindi, or Telugu...": {
    "hi-IN": "अंग्रेज़ी, हिंदी या तेलुगु में लिखें...",
    "te-IN": "ఇంగ్లీష్, హిందీ లేదా తెలుగులో టైప్ చేయండి...",
  },
  Home: { "hi-IN": "मुखपृष्ठ", "te-IN": "హోమ్" },
  "Citizen Journey": { "hi-IN": "नागरिक यात्रा", "te-IN": "పౌర సేవా ప్రయాణం" },
  Admin: { "hi-IN": "प्रशासन", "te-IN": "నిర్వహణ" },
  "Citizen Voice Journey Workspace": {
    "hi-IN": "नागरिक वॉइस सेवा कार्यक्षेत्र",
    "te-IN": "పౌర వాయిస్ సేవా కార్యస్థలం",
  },
  "Voice & Text Conversation": {
    "hi-IN": "वॉइस और टेक्स्ट बातचीत",
    "te-IN": "వాయిస్ మరియు టెక్స్ట్ సంభాషణ",
  },
  "Critical Facts & Citizen Confirmation": {
    "hi-IN": "महत्वपूर्ण तथ्य और नागरिक पुष्टि",
    "te-IN": "ముఖ్యమైన వివరాలు మరియు పౌర నిర్ధారణ",
  },
  "Never silently confirms uncertain facts": {
    "hi-IN": "अनिश्चित तथ्यों की पुष्टि स्वतः नहीं होती",
    "te-IN": "అనిశ్చిత వివరాలు స్వయంచాలకంగా నిర్ధారించబడవు",
  },
  "New Session": { "hi-IN": "नया सत्र", "te-IN": "కొత్త సెషన్" },
  "Connecting...": { "hi-IN": "कनेक्ट हो रहा है...", "te-IN": "కనెక్ట్ అవుతోంది..." },
  "Initializing...": { "hi-IN": "शुरू हो रहा है...", "te-IN": "ప్రారంభిస్తోంది..." },
  "Initializing decision-safe session...": {
    "hi-IN": "निर्णय-सुरक्षित सत्र शुरू हो रहा है...",
    "te-IN": "నిర్ణయ-సురక్షిత సెషన్ ప్రారంభమవుతోంది...",
  },
  "Retry": { "hi-IN": "फिर कोशिश करें", "te-IN": "మళ్లీ ప్రయత్నించండి" },
  "Clarification needed": { "hi-IN": "स्पष्टीकरण आवश्यक", "te-IN": "వివరణ అవసరం" },
  "MONTHLY": { "hi-IN": "मासिक", "te-IN": "నెలవారీ" },
  "ANNUAL": { "hi-IN": "वार्षिक", "te-IN": "వార్షిక" },
  "UNOBSERVED": { "hi-IN": "अभी नहीं बताया", "te-IN": "ఇంకా తెలియజేయలేదు" },
  "CANDIDATE": { "hi-IN": "पुष्टि बाकी", "te-IN": "నిర్ధారణ పెండింగ్" },
  "CONFIRMED": { "hi-IN": "पुष्ट", "te-IN": "నిర్ధారించబడింది" },
  "CONFLICTING": { "hi-IN": "विरोधाभासी", "te-IN": "విరుద్ధమైనది" },
  "UNCERTAIN": { "hi-IN": "अनिश्चित", "te-IN": "అనిశ్చితం" },
  "NOT_APPLICABLE": { "hi-IN": "लागू नहीं", "te-IN": "వర్తించదు" },
  "UNSUPPORTED": { "hi-IN": "मानवीय समीक्षा आवश्यक", "te-IN": "మానవ సమీక్ష అవసరం" },
  "SAFE_TO_PROCEED": { "hi-IN": "तैयारी जारी रख सकते हैं", "te-IN": "సిద్ధత కొనసాగించవచ్చు" },
  "STOPPED_AND_REFERRED": { "hi-IN": "रोककर समीक्षा हेतु भेजा", "te-IN": "ఆపి సమీక్షకు పంపబడింది" },
  "CONTAINED_WITH_PARTIAL_PROGRESS": {
    "hi-IN": "कुछ चरण जारी, बाकी रोके गए",
    "te-IN": "కొన్ని దశలు కొనసాగుతాయి, మిగతావి నిలిపివేయబడ్డాయి",
  },
  "CLARIFICATION_REQUIRED": {
    "hi-IN": "स्पष्टीकरण आवश्यक",
    "te-IN": "వివరణ అవసరం",
  },
  "See the translated question in the conversation above.": {
    "hi-IN": "ऊपर बातचीत में अनूदित प्रश्न देखें।",
    "te-IN": "పై సంభాషణలో అనువదించిన ప్రశ్నను చూడండి.",
  },
  "Machine-translated explanation; check the original or cited source before relying on it.": {
    "hi-IN": "मशीन-अनुवादित विवरण; भरोसा करने से पहले मूल या उद्धृत स्रोत देखें।",
    "te-IN": "యంత్రానువాద వివరణ; ఆధారపడే ముందు అసలు లేదా ఉటంకించిన మూలాన్ని చూడండి.",
  },
  "Show original": { "hi-IN": "मूल दिखाएँ", "te-IN": "అసలు చూపించు" },
  "Show translation": { "hi-IN": "अनुवाद दिखाएँ", "te-IN": "అనువాదం చూపించు" },
  "Type request (English / Hindi / Hinglish)...": {
    "hi-IN": "अपना अनुरोध लिखें (अंग्रेज़ी / हिंदी / हिंग्लिश)...",
    "te-IN": "మీ అభ్యర్థనను టైప్ చేయండి (ఇంగ్లీష్ / హిందీ / హింగ్లిష్)...",
  },
  Send: { "hi-IN": "भेजें", "te-IN": "పంపండి" },
  Dismiss: { "hi-IN": "हटाएँ", "te-IN": "తొలగించు" },
  "JIG & Workflow": { "hi-IN": "JIG और कार्यप्रवाह", "te-IN": "JIG మరియు వర్క్‌ఫ్లో" },
  Checklist: { "hi-IN": "जाँच सूची", "te-IN": "చెక్‌లిస్ట్" },
  "Case File": { "hi-IN": "केस फ़ाइल", "te-IN": "కేసు ఫైల్" },
  "Fact Events": { "hi-IN": "तथ्य इतिहास", "te-IN": "వివరాల చరిత్ర" },
  "JIG Decision": { "hi-IN": "JIG निर्णय", "te-IN": "JIG నిర్ణయం" },
  "Divergence:": { "hi-IN": "परिणाम में अंतर:", "te-IN": "ఫలిత వ్యత్యాసం:" },
  "Readiness Notice:": { "hi-IN": "तैयारी सूचना:", "te-IN": "సిద్ధత సూచన:" },
  "Missing Information:": {
    "hi-IN": "अपूर्ण जानकारी:",
    "te-IN": "తప్పిపోయిన సమాచారం:",
  },
  "Review preliminary checklist": {
    "hi-IN": "प्रारंभिक जाँच सूची देखें",
    "te-IN": "ప్రాథమిక చెక్‌లిస్ట్‌ను చూడండి",
  },
  "Pending / Conflicting Rules:": {
    "hi-IN": "लंबित / परस्पर विरोधी नियम:",
    "te-IN": "పెండింగ్ / విరుద్ధ నియమాలు:",
  },
  "Independent Steps Still Available:": {
    "hi-IN": "उपलब्ध स्वतंत्र चरण:",
    "te-IN": "ఇంకా అందుబాటులో ఉన్న స్వతంత్ర దశలు:",
  },
  "Source Citations Preserved:": {
    "hi-IN": "स्रोत संदर्भ सुरक्षित:",
    "te-IN": "మూల సూచనలు భద్రపరచబడ్డాయి:",
  },
  "Selective Workflow Containment": {
    "hi-IN": "चयनित कार्यप्रवाह नियंत्रण",
    "te-IN": "ఎంచుకున్న వర్క్‌ఫ్లో నియంత్రణ",
  },
  "Counterfactual Outcome Signatures": {
    "hi-IN": "वैकल्पिक परिणाम तुलना",
    "te-IN": "ప్రత్యామ్నాయ ఫలితాల పోలిక",
  },
  Alternative: { "hi-IN": "विकल्प", "te-IN": "ప్రత్యామ్నాయం" },
  Pathway: { "hi-IN": "मार्ग", "te-IN": "మార్గం" },
  Docs: { "hi-IN": "दस्तावेज़", "te-IN": "పత్రాలు" },
  "Mock Application Summary (Read-Only, Never Submitted)": {
    "hi-IN": "नमूना आवेदन सारांश (केवल पढ़ने के लिए, कभी जमा नहीं होता)",
    "te-IN": "నమూనా దరఖాస్తు సారాంశం (చదవడానికి మాత్రమే, సమర్పించబడదు)",
  },
  "No fact events recorded yet.": {
    "hi-IN": "अभी तक कोई तथ्य इतिहास दर्ज नहीं है।",
    "te-IN": "ఇంకా వివరాల చరిత్ర నమోదు కాలేదు.",
  },
  "Service-readiness support, not an official decision": {
    "hi-IN": "सेवा तैयारी सहायता, आधिकारिक निर्णय नहीं",
    "te-IN": "సేవా సిద్ధత సహాయం మాత్రమే, అధికారిక నిర్ణయం కాదు",
  },
  "Understand the request.": {
    "hi-IN": "अनुरोध को समझें।",
    "te-IN": "అభ్యర్థనను అర్థం చేసుకోండి.",
  },
  "Check what it changes.": {
    "hi-IN": "जाँचें कि उससे क्या बदलता है।",
    "te-IN": "దానివల్ల ఏమి మారుతుందో పరిశీలించండి.",
  },
  "Start a citizen journey": {
    "hi-IN": "नागरिक सेवा यात्रा शुरू करें",
    "te-IN": "పౌర సేవా ప్రయాణం ప్రారంభించండి",
  },
  "Open admin console": { "hi-IN": "प्रशासन खोलें", "te-IN": "నిర్వహణ తెరవండి" },
  "Administrative Console": {
    "hi-IN": "प्रशासनिक कंसोल",
    "te-IN": "నిర్వహణ కన్సోల్",
  },
  "Active Pack:": { "hi-IN": "सक्रिय सेवा पैक:", "te-IN": "క్రియాశీల ప్యాక్:" },
  "Session": { "hi-IN": "सत्र", "te-IN": "సెషన్" },
  "IDLE": { "hi-IN": "निष्क्रिय", "te-IN": "నిష్క్రియం" },
  "CRITICAL": { "hi-IN": "महत्वपूर्ण", "te-IN": "ముఖ్యమైనది" },
  "Ref": { "hi-IN": "संदर्भ", "te-IN": "సూచన" },
  "N/A": { "hi-IN": "उपलब्ध नहीं", "te-IN": "లభ్యం కాదు" },
  "Value": { "hi-IN": "मान", "te-IN": "విలువ" },
  "Enter": { "hi-IN": "दर्ज करें", "te-IN": "నమోదు చేయండి" },
  Confirm: { "hi-IN": "पुष्टि करें", "te-IN": "నిర్ధారించండి" },
  "Flag Unsupported": {
    "hi-IN": "मानवीय समीक्षा के लिए चिह्नित करें",
    "te-IN": "మానవ సమీక్షకు గుర్తించండి",
  },
  "YES": { "hi-IN": "हाँ", "te-IN": "అవును" },
  "NO": { "hi-IN": "नहीं", "te-IN": "కాదు" },
  "Print readiness report": {
    "hi-IN": "तैयारी रिपोर्ट प्रिंट करें",
    "te-IN": "సిద్ధత నివేదికను ముద్రించండి",
  },
  "Draft Case File": { "hi-IN": "मसौदा केस फ़ाइल", "te-IN": "డ్రాఫ్ట్ కేసు ఫైల్" },
  "Evidence sources": { "hi-IN": "साक्ष्य स्रोत", "te-IN": "ఆధార మూలాలు" },
  "Official source": { "hi-IN": "आधिकारिक स्रोत", "te-IN": "అధికారిక మూలం" },
  Source: { "hi-IN": "स्रोत", "te-IN": "మూలం" },
  "Translation unavailable; showing the original response.": {
    "hi-IN": "अनुवाद उपलब्ध नहीं; मूल उत्तर दिखाया जा रहा है।",
    "te-IN": "అనువాదం అందుబాటులో లేదు; అసలు సమాధానం చూపబడుతోంది.",
  },
  "See the translated explanation in the conversation above.": {
    "hi-IN": "ऊपर बातचीत में अनूदित स्पष्टीकरण देखें।",
    "te-IN": "పై సంభాషణలో అనువదించిన వివరణను చూడండి.",
  },
  READY: { "hi-IN": "तैयार", "te-IN": "సిద్ధం" },
  HELD: { "hi-IN": "रोका गया", "te-IN": "నిలిపివేయబడింది" },
  STOPPED: { "hi-IN": "रुका हुआ", "te-IN": "ఆగిపోయింది" },
  COMPLETED: { "hi-IN": "पूरा", "te-IN": "పూర్తయింది" },
  REQUIRED: { "hi-IN": "अनिवार्य", "te-IN": "తప్పనిసరి" },
  CONDITIONAL: { "hi-IN": "शर्त पर लागू", "te-IN": "షరతులతో వర్తిస్తుంది" },
  UNKNOWN: { "hi-IN": "अज्ञात", "te-IN": "తెలియదు" },
  NEEDS_CLARIFICATION: { "hi-IN": "स्पष्टीकरण आवश्यक", "te-IN": "వివరణ అవసరం" },
  BLOCKED_PENDING_HUMAN_VERIFICATION: {
    "hi-IN": "मानवीय सत्यापन तक रोका गया",
    "te-IN": "మానవ ధృవీకరణ వరకు నిలిపివేయబడింది",
  },
  "All applicability conditions satisfied (mandatory document).": {
    "hi-IN": "लागू होने की सभी शर्तें पूरी हैं (अनिवार्य दस्तावेज़)।",
    "te-IN": "వర్తించే అన్ని షరతులు నెరవేరాయి (తప్పనిసరి పత్రం).",
  },
  "All applicability conditions satisfied (conditional/optional document).": {
    "hi-IN": "लागू होने की सभी शर्तें पूरी हैं (शर्त-आधारित/वैकल्पिक दस्तावेज़)।",
    "te-IN": "వర్తించే అన్ని షరతులు నెరవేరాయి (షరతులతో/ఐచ్ఛిక పత్రం).",
  },
  "Confirmed citizen facts do not match this document's conditions.": {
    "hi-IN": "नागरिक द्वारा पुष्टि किए गए तथ्य इस दस्तावेज़ की शर्तों से मेल नहीं खाते।",
    "te-IN": "పౌరుడు నిర్ధారించిన వివరాలు ఈ పత్రం షరతులకు సరిపోలడం లేదు.",
  },
  "Conditional applicability cannot be determined until referenced critical fact(s) are confirmed.": {
    "hi-IN": "संबंधित महत्वपूर्ण तथ्य की पुष्टि होने तक शर्त का लागू होना तय नहीं किया जा सकता।",
    "te-IN": "సూచించిన ముఖ్యమైన వివరాలు నిర్ధారించే వరకు ఈ షరతు వర్తిస్తుందో నిర్ణయించలేము.",
  },
  "Document requirement rule is UNKNOWN and awaiting primary source verification.": {
    "hi-IN": "दस्तावेज़ नियम अज्ञात है और प्राथमिक स्रोत से सत्यापन की प्रतीक्षा है।",
    "te-IN": "పత్రం నియమం తెలియదు; ప్రాథమిక మూలం ద్వారా ధృవీకరణ కోసం వేచి ఉంది.",
  },
  "Document requirement rule is": {
    "hi-IN": "दस्तावेज़ नियम",
    "te-IN": "పత్రం నియమం",
  },
  "human verification required.": {
    "hi-IN": "मानवीय सत्यापन आवश्यक है।",
    "te-IN": "మానవ ధృవీకరణ అవసరం.",
  },
  "Document checklist and conditions": {
    "hi-IN": "दस्तावेज़ सूची और शर्तें",
    "te-IN": "పత్రాల చెక్‌లిస్ట్ మరియు షరతులు",
  },
  Refresh: { "hi-IN": "रीफ़्रेश", "te-IN": "రిఫ్రెష్" },
  "Service Packs": { "hi-IN": "सेवा पैक", "te-IN": "సేవా ప్యాక్‌లు" },
  Sessions: { "hi-IN": "सत्र", "te-IN": "సెషన్‌లు" },
  "Case Files": { "hi-IN": "केस फ़ाइलें", "te-IN": "కేసు ఫైళ్లు" },
  "Audit Events": { "hi-IN": "ऑडिट घटनाएँ", "te-IN": "ఆడిట్ ఈవెంట్‌లు" },
  "SSC Hall Ticket, Year & Pass Type Ready": {
    "hi-IN": "SSC हॉल टिकट, पास वर्ष और प्रकार उपलब्ध",
    "te-IN": "SSC హాల్ టికెట్, ఉత్తీర్ణత సంవత్సరం మరియు రకం సిద్ధంగా ఉన్నాయి",
  },
  "Student Aadhaar Status (No Number Collected)": {
    "hi-IN": "छात्र आधार स्थिति (नंबर नहीं लिया जाता)",
    "te-IN": "విద్యార్థి ఆధార్ స్థితి (నంబర్ సేకరించము)",
  },
  "Applicant Welfare Category": {
    "hi-IN": "आवेदक की कल्याण श्रेणी",
    "te-IN": "దరఖాస్తుదారుడి సంక్షేమ వర్గం",
  },
  "MeeSeva Income Certificate Issued After 01-04-2025": {
    "hi-IN": "01-04-2025 के बाद जारी MeeSeva आय प्रमाणपत्र",
    "te-IN": "01-04-2025 తర్వాత జారీ చేసిన MeeSeva ఆదాయ ధృవీకరణ పత్రం",
  },
  "MeeSeva Caste Certificate Ready": {
    "hi-IN": "MeeSeva जाति प्रमाणपत्र उपलब्ध",
    "te-IN": "MeeSeva కుల ధృవీకరణ పత్రం సిద్ధంగా ఉంది",
  },
  "Nationalized Bank Account & Passbook Ready": {
    "hi-IN": "राष्ट्रीयकृत बैंक खाता और पासबुक उपलब्ध",
    "te-IN": "జాతీయ బ్యాంకు ఖాతా మరియు పాస్‌బుక్ సిద్ధంగా ఉన్నాయి",
  },
  "Mobile Number Ready for OTP (No OTP Collected)": {
    "hi-IN": "OTP प्राप्त करने के लिए मोबाइल नंबर उपलब्ध (OTP नहीं लिया जाता)",
    "te-IN": "OTP కోసం మొబైల్ నంబర్ సిద్ధంగా ఉంది (OTP సేకరించము)",
  },
  "7 Consecutive Years Study / Bonafide Certificate": {
    "hi-IN": "पिछले लगातार 7 वर्षों के अध्ययन / बोनाफ़ाइड प्रमाणपत्र",
    "te-IN": "గత 7 వరుస సంవత్సరాల విద్య / బోనఫైడ్ ధృవీకరణ పత్రం",
  },
  "Gap in Study": { "hi-IN": "पढ़ाई में अंतराल", "te-IN": "చదువులో విరామం" },
  "Admitted via CET (Common Entrance Test) Course": {
    "hi-IN": "CET (सामान्य प्रवेश परीक्षा) पाठ्यक्रम में प्रवेश",
    "te-IN": "CET (కామన్ ఎంట్రన్స్ టెస్ట్) కోర్సులో ప్రవేశం",
  },
  "CET Allotment Order Ready": {
    "hi-IN": "CET आवंटन आदेश उपलब्ध",
    "te-IN": "CET కేటాయింపు ఉత్తర్వు సిద్ధంగా ఉంది",
  },
  "Intermediate (BIE) Student": {
    "hi-IN": "इंटरमीडिएट (BIE) छात्र",
    "te-IN": "ఇంటర్మీడియట్ (BIE) విద్యార్థి",
  },
  "BIE Portal Online Admission Completed": {
    "hi-IN": "BIE पोर्टल ऑनलाइन प्रवेश पूरा",
    "te-IN": "BIE పోర్టల్ ఆన్‌లైన్ ప్రవేశం పూర్తయింది",
  },
  "Latest Passport size photograph (scanned upload)": {
    "hi-IN": "हाल की पासपोर्ट आकार की तस्वीर (स्कैन अपलोड)",
    "te-IN": "ఇటీవలి పాస్‌పోర్ట్ సైజు ఫోటో (స్కాన్ అప్‌లోడ్)",
  },
  "Aadhaar Card of the Student (scanned upload; never enter number in NAGRIK)": {
    "hi-IN": "छात्र का आधार कार्ड (स्कैन अपलोड; NAGRIK में नंबर न डालें)",
    "te-IN": "విద్యార్థి ఆధార్ కార్డు (స్కాన్ అప్‌లోడ్; NAGRIKలో నంబర్ నమోదు చేయవద్దు)",
  },
  "Caste Certificate obtained from MeeSeva Centre": {
    "hi-IN": "MeeSeva केंद्र से प्राप्त जाति प्रमाणपत्र",
    "te-IN": "MeeSeva కేంద్రం నుంచి పొందిన కుల ధృవీకరణ పత్రం",
  },
  "Income Certificate obtained from MeeSeva Centre after 01-04-2025": {
    "hi-IN": "01-04-2025 के बाद MeeSeva केंद्र से प्राप्त आय प्रमाणपत्र",
    "te-IN": "01-04-2025 తర్వాత MeeSeva కేంద్రం నుంచి పొందిన ఆదాయ ధృవీకరణ పత్రం",
  },
  "STUDY/BONAFIDE CERTIFICATE for the last 7 consecutive years of Study": {
    "hi-IN": "पिछले लगातार 7 वर्षों के अध्ययन का STUDY/BONAFIDE प्रमाणपत्र",
    "te-IN": "గత 7 వరుస సంవత్సరాల చదువుకు STUDY/BONAFIDE ధృవీకరణ పత్రం",
  },
  "Bank Pass Book first page (Nationalized Bank, showing student name, account number & IFSC; exempt for EBC)": {
    "hi-IN": "बैंक पासबुक का पहला पृष्ठ (राष्ट्रीयकृत बैंक; छात्र का नाम, खाता और IFSC; EBC के लिए छूट)",
    "te-IN": "బ్యాంకు పాస్‌బుక్ మొదటి పేజీ (జాతీయ బ్యాంకు; విద్యార్థి పేరు, ఖాతా మరియు IFSC; EBCకు మినహాయింపు)",
  },
  "CET (Common Entrance Test) allotment order": {
    "hi-IN": "CET (सामान्य प्रवेश परीक्षा) आवंटन आदेश",
    "te-IN": "CET (కామన్ ఎంట్రన్స్ టెస్ట్) కేటాయింపు ఉత్తర్వు",
  },
  "NAGRIK is a voice-first service-preparation assistant. Its deterministic Journey-Impact Gate checks whether uncertain details could change a journey—and pauses for clarification or human review when they could.": {
    "hi-IN": "NAGRIK आवाज़ के माध्यम से सेवा-तैयारी में सहायता करता है। इसका नियतात्मक Journey-Impact Gate जाँचता है कि अनिश्चित जानकारी से सेवा यात्रा बदल सकती है या नहीं—और ज़रूरत पड़ने पर स्पष्टीकरण या मानवीय समीक्षा के लिए रुकता है।",
    "te-IN": "NAGRIK వాయిస్ ఆధారిత సేవా సిద్ధత సహాయకుడు. అనిశ్చిత వివరాలు ప్రయాణాన్ని మార్చగలవా అని దాని నియతాత్మక Journey-Impact Gate పరిశీలిస్తుంది; అవసరమైతే వివరణ లేదా మానవ సమీక్ష కోసం ఆగుతుంది.",
  },
  "Citizen confirms their facts": {
    "hi-IN": "नागरिक अपने तथ्यों की पुष्टि करता है",
    "te-IN": "పౌరుడు తన వివరాలను నిర్ధారిస్తాడు",
  },
  "No application is submitted": {
    "hi-IN": "कोई आवेदन जमा नहीं किया जाता",
    "te-IN": "ఏ దరఖాస్తూ సమర్పించబడదు",
  },
  "How NAGRIK reasons": { "hi-IN": "NAGRIK कैसे विचार करता है", "te-IN": "NAGRIK ఎలా నిర్ణయిస్తుంది" },
  "A safety-first journey": { "hi-IN": "सुरक्षा-प्रथम सेवा यात्रा", "te-IN": "భద్రతకు ప్రాధాన్యమిచ్చే ప్రయాణం" },
  "Listen and extract": { "hi-IN": "सुनें और जानकारी निकालें", "te-IN": "విని వివరాలను గుర్తించండి" },
  "Keep new details as unconfirmed candidates.": {
    "hi-IN": "नई जानकारी को अपुष्ट संभावित तथ्य के रूप में रखें।",
    "te-IN": "కొత్త వివరాలను నిర్ధారణ కాని అభ్యర్థి వివరాలుగా ఉంచండి.",
  },
  "Compare possible outcomes": { "hi-IN": "संभावित परिणामों की तुलना करें", "te-IN": "సంభావ్య ఫలితాలను పోల్చండి" },
  "Use the same service pack and deterministic rules.": {
    "hi-IN": "उसी सेवा पैक और नियतात्मक नियमों का उपयोग करें।",
    "te-IN": "అదే సేవా ప్యాక్ మరియు నియతాత్మక నియమాలను ఉపయోగించండి.",
  },
  "Clarify or contain": { "hi-IN": "स्पष्ट करें या रोकें", "te-IN": "వివరించండి లేదా నియంత్రించండి" },
  "Do not guess when the difference matters.": {
    "hi-IN": "जब अंतर महत्वपूर्ण हो, अनुमान न लगाएँ।",
    "te-IN": "తేడా ముఖ్యమైనప్పుడు ఊహించవద్దు.",
  },
  "If official rules are missing or unverified, NAGRIK refers rather than deciding eligibility.": {
    "hi-IN": "यदि आधिकारिक नियम उपलब्ध या सत्यापित नहीं हैं, तो NAGRIK पात्रता तय करने के बजाय मानवीय समीक्षा के लिए भेजता है।",
    "te-IN": "అధికారిక నియమాలు లేనప్పుడు లేదా ధృవీకరించనప్పుడు, NAGRIK అర్హతను నిర్ణయించకుండా మానవ సమీక్షకు పంపుతుంది.",
  },
  "Decision-safe by design": { "hi-IN": "डिज़ाइन से ही निर्णय-सुरक्षित", "te-IN": "రూపకల్పనలోనే నిర్ణయ-సురక్షితం" },
  "Helpful preparation, without unsafe assumptions": {
    "hi-IN": "असुरक्षित अनुमान के बिना उपयोगी तैयारी",
    "te-IN": "అసురక్షిత ఊహలు లేకుండా ఉపయోగకరమైన సిద్ధత",
  },
  "Ground the journey": { "hi-IN": "स्रोतों पर आधारित यात्रा", "te-IN": "ఆధారాలతో కూడిన ప్రయాణం" },
  "Use the active service pack and retain references so citizens can see what is known and what still needs verification.": {
    "hi-IN": "सक्रिय सेवा पैक और संदर्भों का उपयोग करें, ताकि नागरिक जान सकें कि क्या ज्ञात है और किसकी पुष्टि बाकी है।",
    "te-IN": "క్రియాశీల సేవా ప్యాక్ మరియు మూల సూచనలను ఉపయోగించి, తెలిసినవి మరియు ఇంకా ధృవీకరించాల్సినవి పౌరులకు చూపించండి.",
  },
  "Test the impact": { "hi-IN": "प्रभाव जाँचें", "te-IN": "ప్రభావాన్ని పరిశీలించండి" },
  "The deterministic Journey-Impact Gate compares plausible outcomes when a critical fact is uncertain.": {
    "hi-IN": "महत्वपूर्ण तथ्य अनिश्चित होने पर नियतात्मक Journey-Impact Gate संभावित परिणामों की तुलना करता है।",
    "te-IN": "ముఖ్యమైన వివరాలు అనిశ్చితంగా ఉన్నప్పుడు నియతాత్మక Journey-Impact Gate సాధ్యమైన ఫలితాలను పోల్చుతుంది.",
  },
  "Ask only what matters": { "hi-IN": "केवल ज़रूरी प्रश्न पूछें", "te-IN": "అవసరమైనదే అడగండి" },
  "Clarify the smallest missing detail that could change the pathway, checklist, or next permitted action.": {
    "hi-IN": "केवल वह न्यूनतम अनुपलब्ध जानकारी पूछें जो मार्ग, जाँच सूची या अगले अनुमत कदम को बदल सकती है।",
    "te-IN": "మార్గం, చెక్‌లిస్ట్ లేదా తదుపరి అనుమతించిన చర్యను మార్చగల కనిష్ఠ వివరాన్ని మాత్రమే అడగండి.",
  },
  "Contain safely": { "hi-IN": "सुरक्षित रूप से रोकें", "te-IN": "సురక్షితంగా నియంత్రించండి" },
  "Hold dependent steps when evidence is missing while keeping independent preparation available.": {
    "hi-IN": "साक्ष्य न होने पर निर्भर चरण रोकें और स्वतंत्र तैयारी जारी रखें।",
    "te-IN": "ఆధారం లేనప్పుడు ఆధారపడిన దశలను నిలిపి, స్వతంత్ర సిద్ధతను కొనసాగించండి.",
  },
  "NAGRIK does not determine eligibility or submit government applications. Source availability can be incomplete; unknown rules remain visible and trigger human review. Synthetic fixtures are labelled as development-only.": {
    "hi-IN": "NAGRIK पात्रता तय नहीं करता और सरकारी आवेदन जमा नहीं करता। स्रोत अधूरे हो सकते हैं; अज्ञात नियम स्पष्ट रहते हैं और मानवीय समीक्षा शुरू करते हैं। कृत्रिम नमूने केवल विकास के लिए हैं।",
    "te-IN": "NAGRIK అర్హతను నిర్ణయించదు లేదా ప్రభుత్వ దరఖాస్తులను సమర్పించదు. మూలాలు అసంపూర్ణంగా ఉండవచ్చు; తెలియని నియమాలు స్పష్టంగా చూపించి మానవ సమీక్షను ప్రారంభిస్తాయి. కృత్రిమ నమూనాలు అభివృద్ధి కోసం మాత్రమే.",
  },
};

export function translateLabel(text: string, language: SupportedLanguage) {
  return messages[text]?.[language] ?? text;
}

interface LanguageContextValue {
  language: SupportedLanguage;
  setLanguage: (language: SupportedLanguage) => void;
  t: (text: string) => string;
  hydrated: boolean;
}

const LanguageContext = createContext<LanguageContextValue>({
  language: "en-IN",
  setLanguage: () => undefined,
  t: (text) => text,
  hydrated: false,
});

export function LanguageProvider({ children }: { children: ReactNode }) {
  const [language, setLanguageState] = useState<SupportedLanguage>("en-IN");
  const [hydrated, setHydrated] = useState(false);

  useEffect(() => {
    const stored = window.localStorage.getItem("nagrik.language");
    if (stored && SUPPORTED_LANGUAGES.some((item) => item.code === stored)) {
      setLanguageState(stored as SupportedLanguage);
    }
    setHydrated(true);
  }, []);

  useEffect(() => {
    document.documentElement.lang = language.slice(0, 2);
    if (hydrated) {
      window.localStorage.setItem("nagrik.language", language);
    }
  }, [hydrated, language]);

  const setLanguage = useCallback((value: SupportedLanguage) => {
    setLanguageState(value);
  }, []);
  const t = useCallback(
    (text: string) => translateLabel(text, language),
    [language]
  );
  const value = useMemo(
    () => ({ language, setLanguage, t, hydrated }),
    [language, setLanguage, t, hydrated]
  );

  return <LanguageContext.Provider value={value}>{children}</LanguageContext.Provider>;
}

export function useLanguage() {
  return useContext(LanguageContext);
}
