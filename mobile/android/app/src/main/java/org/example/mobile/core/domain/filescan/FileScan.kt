package org.example.mobile.core.domain.filescan

/**
 * Server-side file and APK scan (ClamAV, YARA rules and manifest checks).
 *
 * The verdict is deterministic: a matched signature or rule is evidence; no match is
 * [FileScanVerdict.UNKNOWN], never "safe".
 */
enum class FileScanVerdict {
    MALICIOUS,
    SUSPICIOUS,
    /** Nothing matched. This is not proof that the file is safe. */
    UNKNOWN,
    ;

    companion object {
        fun fromWire(value: String?): FileScanVerdict = when (value) {
            "malicious" -> MALICIOUS
            "suspicious" -> SUSPICIOUS
            else -> UNKNOWN
        }
    }
}

enum class FileKind {
    APK,
    ZIP,
    PDF,
    EXECUTABLE,
    OTHER,
    ;

    companion object {
        fun fromWire(value: String?): FileKind = when (value) {
            "apk", "zip_malformed" -> APK
            "zip" -> ZIP
            "pdf" -> PDF
            "windows_executable", "elf_executable" -> EXECUTABLE
            else -> OTHER
        }
    }
}

/** What one engine found. [rule] is a signature or rule name, shown as-is. */
data class FileScanFinding(val source: String, val rule: String)

data class FileScanReport(
    val verdict: FileScanVerdict,
    /** False when an engine (for example ClamAV) was unavailable, so the check is partial. */
    val complete: Boolean,
    val kind: FileKind,
    val sizeBytes: Long,
    val sha256: String,
    val findings: List<FileScanFinding>,
    val packageName: String?,
    val sensitivePermissions: List<String>,
)

object FileScanRules {
    /** Matches the server's limit; larger files are refused before upload. */
    const val MAX_BYTES = 20L * 1024 * 1024

    /** Short Android permission name: android.permission.READ_SMS -> READ_SMS. */
    fun shortPermission(name: String): String = name.substringAfterLast('.')

    /** First 12 hex characters, enough to compare with another report. */
    fun shortHash(sha256: String): String = sha256.take(12)
}
