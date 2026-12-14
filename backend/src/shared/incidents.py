"""Incident recovery guidance (SRS INC-003, INC-004, INC-007, FIN-009, FIN-010).

Static, reviewed guidance. It never claims to block transactions or contact a bank.
"""

from __future__ import annotations

from shared.assessments import CYBERCRIME_HELPLINE, CYBERCRIME_PORTAL

IMMEDIATE_ACTIONS = {
    "en-IN": [
        "Stop all contact with the sender and do not share any more information.",
        "Do not install apps or share your screen at anyone's request.",
        "If money was sent, call your bank using the number on your card or official app.",
    ],
    "te-IN": [
        "పంపినవారితో సంబంధాన్ని వెంటనే ఆపండి; మరింత సమాచారం ఇవ్వవద్దు.",
        "ఎవరి అభ్యర్థనపైనా యాప్‌లు ఇన్‌స్టాల్ చేయవద్దు లేదా స్క్రీన్ షేర్ చేయవద్దు.",
        "డబ్బు పంపినట్లయితే, కార్డుపై లేదా అధికారిక యాప్‌లోని నంబర్‌తో బ్యాంకుకు కాల్ చేయండి.",
    ],
}

RECOVERY_STEPS = {
    "en-IN": [
        "Change passwords for affected accounts, starting with email and banking.",
        "Turn on screen lock and two-step verification where available.",
        "Review recent transactions and note dates, amounts and reference numbers.",
        "Keep screenshots of messages and payment receipts as evidence.",
        "Remove apps you installed at the scammer's request.",
    ],
    "te-IN": [
        "ప్రభావిత ఖాతాల పాస్‌వర్డ్‌లను మార్చండి; ముందుగా ఇమెయిల్ మరియు బ్యాంకింగ్.",
        "స్క్రీన్ లాక్ మరియు రెండు-దశల ధృవీకరణను ఆన్ చేయండి.",
        "ఇటీవలి లావాదేవీలను పరిశీలించి తేదీలు, మొత్తాలు, రిఫరెన్స్ నంబర్‌లను నమోదు చేయండి.",
        "సందేశాలు మరియు చెల్లింపు రసీదుల స్క్రీన్‌షాట్‌లను సాక్ష్యంగా ఉంచండి.",
        "మోసగాడి అభ్యర్థనపై ఇన్‌స్టాల్ చేసిన యాప్‌లను తొలగించండి.",
    ],
}


def incident_recovery_guidance(severity: str, locale: str = "en-IN") -> dict[str, object]:
    key = locale if locale in IMMEDIATE_ACTIONS else "en-IN"
    return {
        "immediate_actions": IMMEDIATE_ACTIONS[key],
        "recovery_steps": RECOVERY_STEPS[key],
        "official_reporting": {
            "helpline": CYBERCRIME_HELPLINE,
            "portal": CYBERCRIME_PORTAL,
            "urgent": severity in {"high", "critical"},
        },
    }
