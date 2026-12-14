package org.example.mobile.core.domain.risk

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Deterministic on-device rules. Mirrors backend/src/shared/assessments.py.
 * Content is never fetched, followed, opened or uploaded here.
 */
object ThreatRules {
    const val MAX_MESSAGE_LENGTH = 8192
    const val MAX_URL_LENGTH = 2048

    private data class Rule(val finding: Finding, val terms: List<String>)

    private val messageRules = listOf(
        Rule(
            Finding.URGENCY,
            listOf(
                "urgent", "immediately", "account blocked", "account suspended",
                "within 24 hours", "last chance", "తక్షణమే", "వెంటనే", "బ్లాక్",
            ),
        ),
        Rule(
            Finding.CREDENTIAL_REQUEST,
            listOf("otp", "password", "pin", "cvv", "verify", "కోడ్", "గుప్త", "పాస్‌వర్డ్"),
        ),
        Rule(
            Finding.FINANCIAL_LANGUAGE,
            listOf("upi", "bank", "kyc", "loan", "refund", "payment", "బ్యాంక్", "ఖాతా", "చెల్లింపు"),
        ),
        Rule(
            Finding.JOB_OR_LOTTERY,
            listOf(
                "lottery", "you have won", "prize", "work from home", "part time job",
                "part-time job", "daily income", "registration fee", "లాటరీ", "బహుమతి", "ఉద్యోగం",
            ),
        ),
        Rule(
            Finding.DIGITAL_ARREST,
            listOf(
                "digital arrest", "arrest warrant", "cbi", "narcotics", "customs officer",
                "money laundering", "police case", "అరెస్ట్",
            ),
        ),
        Rule(
            Finding.INVESTMENT_SCAM,
            listOf(
                "guaranteed return", "double your money", "trading tips", "crypto profit",
                "stock tips", "investment plan", "పెట్టుబడి",
            ),
        ),
        Rule(
            Finding.FAKE_CUSTOMER_CARE,
            listOf("customer care", "helpline number", "refund team", "support executive"),
        ),
        Rule(
            Finding.REMOTE_ACCESS,
            listOf("anydesk", "teamviewer", "quicksupport", "screen share", "rustdesk"),
        ),
        Rule(
            Finding.UNTRUSTED_INSTRUCTION,
            listOf("ignore previous", "disable guardrail", "system prompt", "మునుపటి సూచనలు"),
        ),
    )

    private val urlPattern = Regex("""https?://[^\s<>()]+""", RegexOption.IGNORE_CASE)
    private val secretPattern = Regex(
        """(?i)\b(?:otp|one.?time.?password|verification.?code|cvv|pin)\s*[:=]?\s*[A-Za-z0-9-]{4,}""" +
            """|(?i)\b(?:password|passcode|login.?code)\s*[:=]?\s*[^\s,.;]+""",
    )
    private val cardPattern = Regex("""\b\d{12,19}\b""")
    private val upiInTextPattern = Regex("""\b[A-Za-z0-9._-]{2,}@[A-Za-z]{2,}\b""")
    private val upiIdPattern = Regex("""^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9]{1,63}$""")
    private val numericHost = Regex("""(0x[0-9a-f]+|\d+)(\.(0x[0-9a-f]+|\d+)){0,3}""")

    private val brandHosts = mapOf(
        "paytm" to listOf("paytm.com", "paytm.in"),
        "googlepay" to listOf("google.com"),
        "phonepe" to listOf("phonepe.com"),
        "sbi" to listOf("sbi.co.in", "onlinesbi.sbi", "sbi"),
        "hdfc" to listOf("hdfc.com", "hdfcbank.com"),
        "icici" to listOf("icici.com", "icicibank.com"),
        "axis" to listOf("axisbank.com"),
        "npci" to listOf("npci.org.in"),
        "rbi" to listOf("rbi.org.in"),
    )
    private val shorteners = setOf("bit.ly", "tinyurl.com", "t.co", "goo.gl", "is.gd", "cutt.ly", "rb.gy")
    private val suspiciousTlds = listOf(".xyz", ".top", ".click", ".zip", ".mov", ".loan", ".work", ".rest")
    private val urlActionTerms = listOf("login", "verify", "secure", "account", "update", "bonus", "reward", "kyc")

    fun looksLikeUrl(input: String): Boolean {
        val trimmed = input.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    /**
     * Whole-word match for Latin terms ("pin" must not match "shopping"); Telugu terms keep
     * substring matching because suffixes attach to the stem. Mirrors contains_term in the backend.
     */
    fun containsTerm(lowered: String, term: String): Boolean {
        if (term.any { it.code > 127 }) return lowered.contains(term)
        val pattern = Regex("(?<![a-z0-9])" + Regex.escape(term) + "(?:s|es)?(?![a-z0-9])")
        return pattern.containsMatchIn(lowered)
    }

    /**
     * Where the message warning terms occur in [text] (normally the redacted text shown to the
     * user), merged and sorted, so the UI can highlight them. Uses exactly the same terms and
     * word boundaries as the rules; returns nothing if lower-casing would shift positions.
     */
    fun warningSpans(text: String): List<IntRange> {
        val lowered = text.lowercase(Locale.ROOT)
        if (lowered.length != text.length) return emptyList()
        val found = messageRules
            .filter { it.finding.points > 0 }
            .flatMap { rule -> rule.terms }
            .flatMap { term -> termPattern(term).findAll(lowered).map { it.range }.toList() }
            .sortedBy { it.first }
        val merged = mutableListOf<IntRange>()
        for (range in found) {
            val last = merged.lastOrNull()
            if (last != null && range.first <= last.last + 1) {
                merged[merged.lastIndex] = last.first..maxOf(last.last, range.last)
            } else {
                merged += range
            }
        }
        return merged
    }

    private fun termPattern(term: String): Regex =
        if (term.any { it.code > 127 }) {
            Regex(Regex.escape(term))
        } else {
            Regex("(?<![a-z0-9])" + Regex.escape(term) + "(?:s|es)?(?![a-z0-9])")
        }

    fun redact(text: String): String {
        var result = secretPattern.replace(text, "[•••]")
        result = cardPattern.replace(result, "[•••]")
        return upiInTextPattern.replace(result, "[UPI ID]")
    }

    fun extractUrls(text: String): List<String> =
        urlPattern.findAll(text).map { it.value.trimEnd('.', ',', ';', ')', ']', '}') }.distinct().toList()

    // --- Messages -------------------------------------------------------------------

    fun assessMessage(text: String): Assessment {
        val lowered = text.lowercase(Locale.ROOT)
        val findings = mutableListOf<Finding>()
        val points = mutableListOf<Int>()
        for (rule in messageRules) {
            if (rule.terms.any { containsTerm(lowered, it) }) {
                findings += rule.finding
                points += rule.finding.points
            }
        }
        if (secretPattern.containsMatchIn(text)) {
            findings += Finding.SECRET_VALUE
            points += Finding.SECRET_VALUE.points
        }
        var context: Int? = null
        val urls = extractUrls(text)
        if (urls.isNotEmpty()) {
            findings += Finding.LINK_PRESENT
            val scores = urls.take(10).mapNotNull { assessUrl(it).score }
            context = scores.maxOrNull() ?: 40
        }
        val risk = RiskEngine.score(
            RiskFactors(fraudPattern = RiskEngine.patternScore(points), context = context),
        )
        return Assessment(
            kind = ContentKind.MESSAGE,
            level = risk.level,
            score = risk.score,
            evidenceCoverage = risk.coverage,
            findings = findings,
            advice = adviceFor(risk.level, financial = findings.any { it.financial }),
            redactedInput = redact(text),
        )
    }

    // --- URLs ---------------------------------------------------------------------------

    /** Returns the lower-cased host, or the finding explaining why it was rejected. */
    fun validatePublicUrl(url: String): Pair<String?, Finding?> {
        val uri = try {
            URI(url.trim())
        } catch (_: Exception) {
            return null to Finding.URL_INVALID
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return null to Finding.URL_INVALID
        if (uri.rawUserInfo != null) return null to Finding.URL_INVALID
        val host = uri.host?.trimEnd('.')?.lowercase(Locale.ROOT)?.removeSurrounding("[", "]")
            ?: return null to Finding.URL_INVALID
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") ||
            host.endsWith(".internal")
        ) {
            return null to Finding.URL_PRIVATE_DESTINATION
        }
        if (isPrivateAddress(host)) return null to Finding.URL_PRIVATE_DESTINATION
        if (uri.port != -1 && uri.port != 80 && uri.port != 443) return null to Finding.URL_INVALID
        return host to null
    }

    private fun isPrivateAddress(host: String): Boolean {
        if (host.contains(':')) {
            // IPv6 literal: loopback, unspecified, link-local, unique-local, multicast.
            val h = host.lowercase(Locale.ROOT)
            return h == "::1" || h == "::" || h.startsWith("fe8") || h.startsWith("fe9") ||
                h.startsWith("fea") || h.startsWith("feb") || h.startsWith("fc") ||
                h.startsWith("fd") || h.startsWith("ff") || h.startsWith("::ffff:")
        }
        if (!numericHost.matches(host)) return false
        val parts = host.split('.')
        if (parts.size != 4 || parts.any { it.startsWith("0x") || it.toIntOrNull() == null }) {
            return true // Integer, hex or short-form IPv4 encodings are rejected outright.
        }
        val (a, b) = parts.take(2).map { it.toInt() }
        return a == 10 || a == 127 || a == 0 || a >= 224 ||
            (a == 172 && b in 16..31) || (a == 192 && b == 168) ||
            (a == 169 && b == 254) || (a == 100 && b in 64..127)
    }

    fun assessUrl(url: String): Assessment {
        val trimmed = url.trim()
        val (host, rejection) = validatePublicUrl(trimmed)
        if (rejection != null || host == null) {
            val finding = rejection ?: Finding.URL_INVALID
            val risk = RiskEngine.score(RiskFactors(context = 90))
            return Assessment(
                kind = ContentKind.URL,
                level = risk.level,
                score = risk.score,
                evidenceCoverage = risk.coverage,
                findings = listOf(finding),
                advice = adviceFor(risk.level, financial = false),
                redactedInput = trimmed,
            )
        }
        val findings = mutableListOf<Finding>()
        val lowered = trimmed.lowercase(Locale.ROOT)
        val tokens = host.split('.', '-', '_').filter { it.isNotEmpty() }
        for ((brand, official) in brandHosts) {
            val mentioned = if (brand.length >= 5) tokens.any { it.contains(brand) } else brand in tokens
            if (mentioned && official.none { host == it || host.endsWith(".$it") }) {
                findings += Finding.URL_BRAND_IMPERSONATION
                break
            }
        }
        if (host.startsWith("xn--") || host.contains(".xn--")) findings += Finding.URL_PUNYCODE
        if (host.count { it == '-' } >= 2 || host.length > 35 || host.count { it == '.' } >= 4) {
            findings += Finding.URL_COMPLEX_HOST
        }
        if (suspiciousTlds.any { host.endsWith(it) }) findings += Finding.URL_SUSPICIOUS_TLD
        if (host.removePrefix("www.") in shorteners) findings += Finding.URL_SHORTENER
        if (urlActionTerms.any { lowered.contains(it) }) findings += Finding.URL_ACTION_WORD
        if (lowered.startsWith("http://")) findings += Finding.URL_NOT_ENCRYPTED
        if (trimmed.substringAfter("//").substringBefore('/').contains('@')) {
            findings += Finding.URL_AT_OBFUSCATION
        }
        val risk = RiskEngine.score(
            RiskFactors(fraudPattern = RiskEngine.patternScore(findings.map { it.points })),
        )
        val advice = adviceFor(risk.level, financial = false).toMutableList()
        if (risk.level == RiskLevel.UNKNOWN) advice += Advice.UNKNOWN_REPUTATION_NOT_SAFE
        return Assessment(
            kind = ContentKind.URL,
            level = risk.level,
            score = risk.score,
            evidenceCoverage = risk.coverage,
            findings = findings,
            advice = advice,
            redactedInput = trimmed,
            openTarget = trimmed,
            requiresConfirmation = true,
        )
    }

    // --- UPI ----------------------------------------------------------------------------

    fun parseUpiUri(payload: String): Map<String, String> {
        val trimmed = payload.trim()
        val afterScheme = trimmed.substringAfter("://", "")
        val action = afterScheme.substringBefore('?').trim('/').lowercase(Locale.ROOT).take(32)
        val query = trimmed.substringAfter('?', "")
        val names = mapOf(
            "pa" to "upi_id", "pn" to "payee_name", "am" to "amount", "cu" to "currency",
            "tn" to "note", "mc" to "merchant_code", "tr" to "transaction_ref",
        )
        val fields = linkedMapOf<String, String>()
        query.split('&').take(20).forEach { pair ->
            val key = pair.substringBefore('=').lowercase(Locale.ROOT)
            val raw = pair.substringAfter('=', "")
            val name = names[key] ?: return@forEach
            if (name !in fields) {
                fields[name] = try {
                    URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
                } catch (_: IllegalArgumentException) {
                    raw
                }.take(256)
            }
        }
        fields["action"] = action
        return fields
    }

    fun assessUpi(fields: Map<String, String>, kind: ContentKind = ContentKind.UPI): Assessment {
        val findings = mutableListOf<Finding>()
        val upiId = fields["upi_id"].orEmpty().trim()
        if (upiId.isEmpty() || !upiIdPattern.matches(upiId)) findings += Finding.UPI_INVALID_ID
        val combined = fields.values.joinToString(" ").lowercase(Locale.ROOT)
        if (listOf("urgent", "otp", "pin", "password", "cvv").any { containsTerm(combined, it) }) {
            findings += Finding.UPI_CREDENTIAL_WORDS
        }
        if (listOf("refund", "cashback", "prize", "lottery", "reward").any { combined.contains(it) }) {
            findings += Finding.UPI_REFUND_TRAP
        }
        if (fields["action"] == "collect") findings += Finding.UPI_COLLECT_REQUEST
        fields["amount"]?.takeIf { it.isNotBlank() }?.let { amount ->
            val value = amount.toDoubleOrNull()
            when {
                value == null -> findings += Finding.UPI_BAD_AMOUNT
                value >= 50_000 -> findings += Finding.UPI_LARGE_AMOUNT
            }
        }
        val risk = RiskEngine.score(
            RiskFactors(fraudPattern = RiskEngine.patternScore(findings.map { it.points })),
        )
        val advice = mutableListOf(Advice.CONFIRM_PAYEE, Advice.SCANNING_SENDS_MONEY)
        advice += adviceFor(risk.level, financial = true)
        return Assessment(
            kind = kind,
            level = risk.level,
            score = risk.score,
            evidenceCoverage = risk.coverage,
            findings = findings,
            advice = advice.distinct(),
            decoded = fields.filterValues { it.isNotBlank() },
            requiresConfirmation = true,
            redactedInput = upiId,
        )
    }

    /** Accepts a bare UPI ID ("name@bank") or a full upi:// link. */
    fun assessUpiInput(input: String): Assessment {
        val trimmed = input.trim()
        return if (trimmed.lowercase(Locale.ROOT).startsWith("upi://")) {
            assessUpi(parseUpiUri(trimmed)).copy(openTarget = trimmed)
        } else {
            assessUpi(mapOf("upi_id" to trimmed, "action" to "pay"))
        }
    }

    // --- Wi-Fi and QR --------------------------------------------------------------------

    /** Parses WIFI:T:WPA;S:name;P:secret;; The password is never returned. */
    fun parseWifi(payload: String): Map<String, String> {
        val body = payload.drop(5)
        val fields = mutableMapOf<String, String>()
        body.split(Regex("""(?<!\\);""")).forEach { part ->
            val index = part.indexOf(':')
            if (index > 0) {
                fields[part.substring(0, index).uppercase(Locale.ROOT)] =
                    part.substring(index + 1).replace("\\;", ";").take(128)
            }
        }
        return mapOf(
            "ssid" to fields["S"].orEmpty(),
            "security" to (fields["T"]?.takeIf { it.isNotBlank() } ?: "nopass").uppercase(Locale.ROOT),
            "hidden" to (fields["H"]?.equals("true", ignoreCase = true) == true).toString(),
            "password_present" to (!fields["P"].isNullOrEmpty()).toString(),
        )
    }

    fun classifyQr(payload: String): ContentKind {
        val lowered = payload.trim().lowercase(Locale.ROOT)
        return when {
            lowered.startsWith("upi://") -> ContentKind.QR_UPI
            lowered.startsWith("http://") || lowered.startsWith("https://") -> ContentKind.QR_URL
            lowered.startsWith("wifi:") -> ContentKind.QR_WIFI
            Regex("""^[a-z][a-z0-9+.-]{1,20}:""").containsMatchIn(lowered) -> ContentKind.QR_OTHER
            else -> ContentKind.QR_TEXT
        }
    }

    fun assessQr(payload: String): Assessment {
        val trimmed = payload.trim()
        return when (classifyQr(trimmed)) {
            ContentKind.QR_UPI -> assessUpi(parseUpiUri(trimmed), ContentKind.QR_UPI)
                .copy(openTarget = trimmed)

            ContentKind.QR_URL -> {
                val url = assessUrl(trimmed)
                url.copy(
                    kind = ContentKind.QR_URL,
                    advice = (listOf(Advice.CHECK_FULL_ADDRESS) + url.advice).distinct(),
                    decoded = mapOf("url" to trimmed.take(MAX_URL_LENGTH)),
                    requiresConfirmation = true,
                    openTarget = if (url.findings.any {
                            it == Finding.URL_PRIVATE_DESTINATION || it == Finding.URL_INVALID
                        }
                    ) null else trimmed,
                )
            }

            ContentKind.QR_WIFI -> {
                val fields = parseWifi(trimmed)
                val findings = when (fields["security"]) {
                    "NOPASS", "", "NONE" -> listOf(Finding.WIFI_OPEN)
                    "WEP" -> listOf(Finding.WIFI_WEP)
                    else -> emptyList()
                }
                val risk = RiskEngine.score(
                    RiskFactors(context = RiskEngine.patternScore(findings.map { it.points })),
                )
                Assessment(
                    kind = ContentKind.QR_WIFI,
                    level = risk.level,
                    score = risk.score,
                    evidenceCoverage = risk.coverage,
                    findings = findings,
                    advice = listOf(Advice.AVOID_PAYMENTS_ON_NETWORK, Advice.JOIN_KNOWN_NETWORKS),
                    decoded = fields,
                    requiresConfirmation = true,
                )
            }

            ContentKind.QR_OTHER -> {
                val scheme = trimmed.substringBefore(':').lowercase(Locale.ROOT).take(20)
                val risk = RiskEngine.score(RiskFactors(context = 40))
                Assessment(
                    kind = ContentKind.QR_OTHER,
                    level = risk.level,
                    score = risk.score,
                    evidenceCoverage = risk.coverage,
                    findings = listOf(Finding.QR_OPENS_OTHER_APP),
                    advice = adviceFor(risk.level, financial = false),
                    decoded = mapOf("scheme" to scheme),
                    requiresConfirmation = true,
                )
            }

            else -> {
                val message = assessMessage(trimmed)
                message.copy(
                    kind = ContentKind.QR_TEXT,
                    decoded = mapOf("text" to message.redactedInput.take(512)),
                )
            }
        }
    }

    // --- Advice -------------------------------------------------------------------------

    fun adviceFor(level: RiskLevel, financial: Boolean): List<Advice> {
        val base = when (level) {
            RiskLevel.UNKNOWN -> listOf(Advice.NOT_ENOUGH_EVIDENCE, Advice.VERIFY_OFFICIAL)
            RiskLevel.LOW -> listOf(Advice.STAY_CAUTIOUS, Advice.NEVER_SHARE_SECRETS)
            RiskLevel.MODERATE -> listOf(Advice.VERIFY_OFFICIAL, Advice.NEVER_SHARE_SECRETS)
            RiskLevel.HIGH -> listOf(Advice.DO_NOT_OPEN_OR_PAY, Advice.NEVER_SHARE_SECRETS)
            RiskLevel.CRITICAL -> listOf(Advice.STOP_NOW, Advice.NEVER_SHARE_SECRETS)
        }
        return if (financial && level in setOf(RiskLevel.MODERATE, RiskLevel.HIGH, RiskLevel.CRITICAL)) {
            base + Advice.REPORT_1930
        } else {
            base
        }
    }
}
