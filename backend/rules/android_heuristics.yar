// Heuristics over decompressed DEX code. Legitimate apps can match these, so every rule
// here is "suspicious" only. Tune and review before relying on them; they are not
// calibrated against a labelled sample set.

rule android_sms_interception
{
    meta:
        severity = "suspicious"
        description = "Reads incoming SMS and suppresses the broadcast (one-time code theft pattern)"
    strings:
        $received = "android.provider.Telephony.SMS_RECEIVED"
        $pdus = "pdus"
        $abort = "abortBroadcast"
        $inbox = "content://sms"
    condition:
        uint32(0) == 0x0a786564 and $received and $pdus and ($abort or $inbox)
}

rule android_accessibility_overlay
{
    meta:
        severity = "suspicious"
        description = "Accessibility automation combined with screen overlays (banking trojan pattern)"
    strings:
        $service = "android/accessibilityservice/AccessibilityService"
        $global = "performGlobalAction"
        $overlay = "TYPE_APPLICATION_OVERLAY"
        $alert = "SYSTEM_ALERT_WINDOW"
    condition:
        uint32(0) == 0x0a786564 and $service and $global and ($overlay or $alert)
}

rule android_hidden_launcher_icon
{
    meta:
        severity = "suspicious"
        description = "Hides its own launcher icon and uses device admin APIs"
    strings:
        $disable = "COMPONENT_ENABLED_STATE_DISABLED"
        $setstate = "setComponentEnabledSetting"
        $admin = "android/app/admin/DevicePolicyManager"
    condition:
        uint32(0) == 0x0a786564 and $disable and $setstate and $admin
}
