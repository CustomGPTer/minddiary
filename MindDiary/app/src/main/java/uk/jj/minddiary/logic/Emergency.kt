// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.logic

/** The number for an ambulance in the country the phone is in. */
object Emergency {
    /**
     * From the UK government's travel advice where it gives one, otherwise only where two published lists agree (last read
     * 31 December 2026). Everywhere else is 112, which mobile phones in most countries pass on to the emergency services.
     */
    private val byNumber = mapOf(
        "999" to "GB IE HK IM JE GG GI FK MY MO KE BD QA BH ZM SD SO",
        "911" to "US CA MX PH PR GU VI AS MP CR PA EC UY PY VE DO SV HN BZ AG AI BS BM KY DM GD LC TC JO LR FJ",
        "000" to "AU CX CC NF", "111" to "NZ PG",
        // Central and South America, and the Caribbean
        "106" to "PE", "123" to "CO EG", "118" to "BO", "122" to "GT IQ", "102" to "NI NP", "104" to "CU", "107" to "AR", "131" to "CL", "192" to "BR", "116" to "HT GM", "110" to "JM", "811" to "TT", "511" to "BB", "912" to "CW SX RW",
        // Europe
        "144" to "CH AT LI", "113" to "NO", "194" to "RS MK", "124" to "BA ME", "127" to "AL",
        "103" to "RU BY UA KZ UZ TJ AM MN",
        // Asia and the Middle East
        "120" to "CN", "119" to "TW JP KR KH CM GW", "995" to "SG", "991" to "BN", "1669" to "TH", "115" to "VN", "1122" to "PK", "1990" to "LK", "101" to "IL PS MR", "140" to "LB", "997" to "SA BW", "998" to "AE MW", "9999" to "OM",
        // Africa
        "15" to "MA NE", "190" to "TN", "193" to "LY", "1515" to "SN", "185" to "CI", "130" to "CV", "19" to "DJ", "907" to "ET", "977" to "SZ", "114" to "MU", "117" to "MZ",
    )
    private val byCountry: Map<String, String> = buildMap { byNumber.forEach { (n, l) -> l.split(' ').forEach { put(it, n) } } }

    /** When the phone can't say where it is, the UK number, as this is a UK app. */
    fun numberFor(country: String): String = if (country.isBlank()) "999" else byCountry[country.uppercase(java.util.Locale.ROOT)] ?: "112"
    fun isUk(country: String) = country.isBlank() || country.uppercase(java.util.Locale.ROOT) in setOf("GB", "IM", "JE", "GG")
}
