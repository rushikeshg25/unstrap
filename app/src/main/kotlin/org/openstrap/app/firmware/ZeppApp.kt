package org.openstrap.app.firmware

/**
 * The Zepp app OpenStrap names itself as to Zepp's servers, for the firmware check and the account calls
 * ([org.openstrap.app.zepp.ZeppCloud]). The firmware server keys its answer on this version, so a new strap firmware
 * that Zepp only offers to its newer app shows up as "up to date" until this follows Zepp. One place, so both kinds of
 * call always say the same.
 */
object ZeppApp {
    /** Accounts live in one region; the global host usually answers for all, the others are tried if it doesn't. */
    val API_HOSTS = listOf(
        "https://api-mifit.zepp.com/",
        "https://api-mifit-us2.zepp.com/",
        "https://api-mifit-us3.zepp.com/",
        "https://api-mifit-de2.zepp.com/",
        "https://api-mifit-sg2.zepp.com/",
    )

    /** Only these exact HTTPS origins may receive credentials, including after loading saved settings. */
    fun trustedBase(raw: String): String? {
        val base = raw.trim().removeSuffix("/") + "/"
        return API_HOSTS.firstOrNull { it.equals(base, ignoreCase = true) }
    }

    const val ID = "428135909242707968"
    const val NAME = "com.huami.midong"

    /** Zepp 10.10.5 from Google Play, released 2026-11-04. */
    const val VERSION_NAME = "10.10.5-play"
    const val VERSION_CODE = "151997"
}
