package dev.meloda.fast.network

enum class ValidationType(val value: String) {
    APP("2fa_app"),
    SMS("sms"),
    SMS2("2fa_sms"),
    CALL_RESET("2fa_callreset"),
    UNKNOWN("unknown");

    companion object {
        fun parse(value: String): ValidationType =
            entries.firstOrNull { it.value == value }
                ?: entries.firstOrNull { it.value == "2fa_$value" }
                ?: UNKNOWN
    }
}
