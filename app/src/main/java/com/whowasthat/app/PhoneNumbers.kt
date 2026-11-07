package com.whowasthat.app

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

internal object PhoneNumbers {
    private val util by lazy { PhoneNumberUtil.getInstance() }
    private val phoneCharacters = Regex("""[+\p{Nd}\p{Zs}().\-\t]+""")
    const val maxSharedLength = 8_192
    const val maxNumberLength = 80

    fun defaultRegion(locale: Locale = Locale.getDefault()): String =
        locale.country.takeIf(::supportsRegion).orEmpty()

    fun supportsRegion(region: String): Boolean =
        region.uppercase(Locale.ROOT) in util.supportedRegions

    fun normalize(input: String, region: String): String? {
        val number = input.trim()
        if (number.isEmpty() || number.length > maxNumberLength ||
            !phoneCharacters.matches(number) || '+' in number.drop(1)
        ) return null

        val regionCode = region.uppercase(Locale.ROOT)
        if (!number.startsWith('+') && !supportsRegion(regionCode)) return null
        return try {
            val parsed = util.parse(number, regionCode)
            if (parsed.hasExtension() || !util.isValidNumber(parsed)) return null
            util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164)
                .takeIf { it.length <= 16 }
        } catch (_: NumberParseException) {
            null
        }
    }

    fun international(e164: String): String = util.format(
        util.parse(e164, null),
        PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL,
    )

    fun fromSharedText(text: CharSequence, region: String): List<String> {
        val bounded = text.take(maxSharedLength).toString()
        normalize(bounded, region)?.let { return listOf(it) }
        // Convert wa.me URL path segments so the matcher treats the digits as international.
        val forMatching = bounded.replace(
            Regex("""(?i)\bhttps://wa\.me/([1-9][0-9]{6,14})(?=$|[?#\s.,)])"""),
            " +$1 ",
        )
        return util.findNumbers(
            forMatching,
            region.uppercase(Locale.ROOT),
            PhoneNumberUtil.Leniency.VALID,
            120,
        ).asSequence()
            .mapNotNull { normalize(it.rawString(), region) }
            .distinct()
            .take(8)
            .toList()
    }

    fun searchDigits(query: String): String? = query
        .takeIf { phoneCharacters.matches(it) }
        ?.let(PhoneNumberUtil::normalizeDigitsOnly)
        ?.takeIf { it.isNotEmpty() }
}

internal object LookupLinks {
    const val truecaller = "https://www.truecaller.com/reverse-phone-number-lookup"
    private val e164 = Regex("""\+[1-9][0-9]{1,14}""")

    fun whatsapp(number: String): String {
        require(e164.matches(number))
        return "https://wa.me/${number.drop(1)}"
    }
}
