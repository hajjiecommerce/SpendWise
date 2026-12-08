package com.example.domain.model

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Supported world currency descriptor with reference exchange rate relative to 1 USD.
 */
data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val flag: String,
    val nameEn: String,
    val nameAr: String,
    val rateFromUsd: Double
) {
    fun localizedName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
}

/**
 * Multi-currency catalog with USD (US Dollar) as the base pivot currency (1.00 USD)
 * against global country currencies, plus deterministic conversion and formatting.
 */
object CurrencyCatalog {
    const val BASE_CURRENCY_CODE = "USD"

    val supported: List<CurrencyInfo> = listOf(
        // Base currency
        CurrencyInfo("USD", "$", "🇺🇸", "US Dollar (United States)", "دولار أمريكي (الولايات المتحدة)", 1.0),

        // Arab & MENA currencies
        CurrencyInfo("SAR", "﷼", "🇸🇦", "Saudi Riyal (Saudi Arabia)", "ريال سعودي (السعودية)", 3.75),
        CurrencyInfo("AED", "د.إ", "🇦🇪", "UAE Dirham (United Arab Emirates)", "درهم إماراتي (الإمارات)", 3.6725),
        CurrencyInfo("EGP", "E£", "🇪🇬", "Egyptian Pound (Egypt)", "جنيه مصري (مصر)", 49.50),
        CurrencyInfo("KWD", "د.ك", "🇰🇼", "Kuwaiti Dinar (Kuwait)", "دينار كويتي (الكويت)", 0.307),
        CurrencyInfo("QAR", "ر.ق", "🇶🇦", "Qatari Riyal (Qatar)", "ريال قطري (قطر)", 3.64),
        CurrencyInfo("BHD", ".د.ب", "🇧🇭", "Bahraini Dinar (Bahrain)", "دينار بحريني (البحرين)", 0.376),
        CurrencyInfo("OMR", "ر.ع.", "🇴🇲", "Omani Rial (Oman)", "ريال عماني (عُمان)", 0.3845),
        CurrencyInfo("JOD", "د.أ", "🇯🇴", "Jordanian Dinar (Jordan)", "دينار أردني (الأردن)", 0.709),
        CurrencyInfo("LBP", "ل.ل", "🇱🇧", "Lebanese Pound (Lebanon)", "ليرة لبنانية (لبنان)", 89500.0),
        CurrencyInfo("SYP", "ل.س", "🇸🇾", "Syrian Pound (Syria)", "ليرة سورية (سوريا)", 13000.0),
        CurrencyInfo("IQD", "ع.د", "🇮🇶", "Iraqi Dinar (Iraq)", "دينار عراقي (العراق)", 1310.0),
        CurrencyInfo("MAD", "د.م.", "🇲🇦", "Moroccan Dirham (Morocco)", "درهم مغربي (المغرب)", 9.95),
        CurrencyInfo("DZD", "د.ج", "🇩🇿", "Algerian Dinar (Algeria)", "دينار جزائري (الجزائر)", 133.5),
        CurrencyInfo("TND", "د.ت", "🇹🇳", "Tunisian Dinar (Tunisia)", "دينار تونسي (تونس)", 3.12),
        CurrencyInfo("LYD", "ل.د", "🇱🇾", "Libyan Dinar (Libya)", "دينار ليبي (ليبيا)", 4.88),
        CurrencyInfo("SDG", "ج.س", "🇸🇩", "Sudanese Pound (Sudan)", "جنيه سوداني (السودان)", 601.5),
        CurrencyInfo("YER", "﷼", "🇾🇪", "Yemeni Rial (Yemen)", "ريال يمني (اليمن)", 250.0),
        CurrencyInfo("MRU", "UM", "🇲🇷", "Mauritanian Ouguiya (Mauritania)", "أوقية موريتانية (موريتانيا)", 39.8),
        CurrencyInfo("SOS", "Sh", "🇸🇴", "Somali Shilling (Somalia)", "شلن صومالي (الصومال)", 571.0),
        CurrencyInfo("DJF", "Fdj", "🇩🇯", "Djiboutian Franc (Djibouti)", "فرنك جيبوتي (جيبوتي)", 177.72),
        CurrencyInfo("KMF", "CF", "🇰🇲", "Comorian Franc (Comoros)", "فرنك قمري (جزر القمر)", 452.0),
        CurrencyInfo("TRY", "₺", "🇹🇷", "Turkish Lira (Turkey)", "ليرة تركية (تركيا)", 34.80),
        CurrencyInfo("IRR", "﷼", "🇮🇷", "Iranian Rial (Iran)", "ريال إيراني (إيران)", 42000.0),
        CurrencyInfo("ILS", "₪", "🇵🇸", "New Shekel", "شيكل جديد", 3.65),

        // Major global currencies
        CurrencyInfo("EUR", "€", "🇪🇺", "Euro (Eurozone)", "يورو (منطقة اليورو)", 0.92),
        CurrencyInfo("GBP", "£", "🇬🇧", "British Pound (United Kingdom)", "جنيه إسترليني (بريطانيا)", 0.79),
        CurrencyInfo("CHF", "CHF", "🇨🇭", "Swiss Franc (Switzerland)", "فرنك سويسري (سويسرا)", 0.88),
        CurrencyInfo("JPY", "¥", "🇯🇵", "Japanese Yen (Japan)", "ين ياباني (اليابان)", 154.0),
        CurrencyInfo("CNY", "¥", "🇨🇳", "Chinese Yuan (China)", "يوان صيني (الصين)", 7.24),
        CurrencyInfo("CAD", "CA$", "🇨🇦", "Canadian Dollar (Canada)", "دولار كندي (كندا)", 1.40),
        CurrencyInfo("AUD", "A$", "🇦🇺", "Australian Dollar (Australia)", "دولار أسترالي (أستراليا)", 1.54),
        CurrencyInfo("NZD", "NZ$", "🇳🇿", "New Zealand Dollar (New Zealand)", "دولار نيوزيلندي (نيوزيلندا)", 1.69),

        // Europe (Non-Euro)
        CurrencyInfo("SEK", "kr", "🇸🇪", "Swedish Krona (Sweden)", "كرونة سويدية (السويد)", 10.85),
        CurrencyInfo("NOK", "kr", "🇳🇴", "Norwegian Krone (Norway)", "كرونة نرويجية (النرويج)", 11.05),
        CurrencyInfo("DKK", "kr", "🇩🇰", "Danish Krone (Denmark)", "كرونة دنماركية (الدنمارك)", 6.87),
        CurrencyInfo("ISK", "kr", "🇮🇸", "Icelandic Krona (Iceland)", "كرونة أيسلندية (أيسلندا)", 138.0),
        CurrencyInfo("PLN", "zł", "🇵🇱", "Polish Zloty (Poland)", "زلوتي بولندي (بولندا)", 4.02),
        CurrencyInfo("CZK", "Kč", "🇨🇿", "Czech Koruna (Czechia)", "كرونة تشيكية (التشيك)", 23.6),
        CurrencyInfo("HUF", "Ft", "🇭🇺", "Hungarian Forint (Hungary)", "فورنت مجري (المجر)", 385.0),
        CurrencyInfo("RON", "lei", "🇷🇴", "Romanian Leu (Romania)", "ليو روماني (رومانيا)", 4.58),
        CurrencyInfo("BGN", "лв", "🇧🇬", "Bulgarian Lev (Bulgaria)", "ليف بلغاري (بلغاريا)", 1.80),
        CurrencyInfo("RSD", "дин", "🇷🇸", "Serbian Dinar (Serbia)", "دينار صربي (صربيا)", 108.0),
        CurrencyInfo("BAM", "KM", "🇧🇦", "Convertible Mark (Bosnia & Herzegovina)", "مارك بوسني (البوسنة والهرسك)", 1.80),
        CurrencyInfo("ALL", "L", "🇦🇱", "Albanian Lek (Albania)", "ليك ألباني (ألبانيا)", 91.0),
        CurrencyInfo("MKD", "ден", "🇲🇰", "Macedonian Denar (North Macedonia)", "دينار مقدوني (مقدونيا)", 56.8),
        CurrencyInfo("MDL", "L", "🇲🇩", "Moldovan Leu (Moldova)", "ليو مولدوفي (مولدوفا)", 18.1),
        CurrencyInfo("UAH", "₴", "🇺🇦", "Ukrainian Hryvnia (Ukraine)", "هريفنا أوكرانية (أوكرانيا)", 41.4),
        CurrencyInfo("BYN", "Br", "🇧🇾", "Belarusian Ruble (Belarus)", "روبل بيلاروسي (بيلاروسيا)", 3.27),
        CurrencyInfo("RUB", "₽", "🇷🇺", "Russian Ruble (Russia)", "روبل روسي (روسيا)", 98.5),
        CurrencyInfo("GEL", "₾", "🇬🇪", "Georgian Lari (Georgia)", "لاري جورجي (جورجيا)", 2.74),
        CurrencyInfo("AMD", "֏", "🇦🇲", "Armenian Dram (Armenia)", "درام أرميني (أرمينيا)", 388.0),
        CurrencyInfo("AZN", "₼", "🇦🇿", "Azerbaijani Manat (Azerbaijan)", "مانات أذربيجاني (أذربيجان)", 1.70),

        // Asia & Pacific
        CurrencyInfo("INR", "₹", "🇮🇳", "Indian Rupee (India)", "روبية هندية (الهند)", 84.5),
        CurrencyInfo("PKR", "₨", "🇵🇰", "Pakistani Rupee (Pakistan)", "روبية باكستانية (باكستان)", 278.0),
        CurrencyInfo("BDT", "৳", "🇧🇩", "Bangladeshi Taka (Bangladesh)", "تاكا بنغلاديشية (بنغلاديش)", 119.5),
        CurrencyInfo("LKR", "Rs", "🇱🇰", "Sri Lankan Rupee (Sri Lanka)", "روبية سريلانكية (سريلانكا)", 292.0),
        CurrencyInfo("NPR", "₨", "🇳🇵", "Nepalese Rupee (Nepal)", "روبية نيبالية (نيبال)", 135.2),
        CurrencyInfo("AFN", "؋", "🇦🇫", "Afghan Afghani (Afghanistan)", "أفغاني (أفغانستان)", 68.5),
        CurrencyInfo("MVR", "Rf", "🇲🇻", "Maldivian Rufiyaa (Maldives)", "روفيه مالديفية (المالديف)", 15.4),
        CurrencyInfo("BTN", "Nu", "🇧🇹", "Bhutanese Ngultrum (Bhutan)", "نغولترم بوتاني (بوتان)", 84.5),
        CurrencyInfo("KRW", "₩", "🇰🇷", "South Korean Won (South Korea)", "وون كوري جنوبي (كوريا الجنوبية)", 1395.0),
        CurrencyInfo("HKD", "HK$", "🇭🇰", "Hong Kong Dollar (Hong Kong)", "دولار هونغ كونغ (هونغ كونغ)", 7.78),
        CurrencyInfo("TWD", "NT$", "🇹🇼", "New Taiwan Dollar (Taiwan)", "دولار تايواني (تايوان)", 32.4),
        CurrencyInfo("SGD", "S$", "🇸🇬", "Singapore Dollar (Singapore)", "دولار سنغافوري (سنغافورة)", 1.34),
        CurrencyInfo("MYR", "RM", "🇲🇾", "Malaysian Ringgit (Malaysia)", "رينغيت ماليزي (ماليزيا)", 4.46),
        CurrencyInfo("IDR", "Rp", "🇮🇩", "Indonesian Rupiah (Indonesia)", "روبية إندونيسية (إندونيسيا)", 15850.0),
        CurrencyInfo("THB", "฿", "🇹🇭", "Thai Baht (Thailand)", "بات تايلاندي (تايلاند)", 34.4),
        CurrencyInfo("PHP", "₱", "🇵🇭", "Philippine Peso (Philippines)", "بيزو فلبيني (الفلبين)", 58.6),
        CurrencyInfo("VND", "₫", "🇻🇳", "Vietnamese Dong (Vietnam)", "دونغ فيتنامي (فيتنام)", 25380.0),
        CurrencyInfo("MMK", "K", "🇲🇲", "Myanmar Kyat (Myanmar)", "كيات ميانماري (ميانمار)", 2100.0),
        CurrencyInfo("KHR", "៛", "🇰🇭", "Cambodian Riel (Cambodia)", "ريال كمبودي (كمبوديا)", 4050.0),
        CurrencyInfo("LAK", "₭", "🇱🇦", "Lao Kip (Laos)", "كيب لاوي (لاوس)", 21900.0),
        CurrencyInfo("BND", "B$", "🇧🇳", "Brunei Dollar (Brunei)", "دولار بروناي (بروناي)", 1.34),
        CurrencyInfo("MNT", "₮", "🇲🇳", "Mongolian Tugrik (Mongolia)", "توغروغ منغولي (منغوليا)", 3410.0),
        CurrencyInfo("KZT", "₸", "🇰🇿", "Kazakhstani Tenge (Kazakhstan)", "تينغي كازاخستاني (كازاخستان)", 495.0),
        CurrencyInfo("UZS", "so'm", "🇺🇿", "Uzbekistani Som (Uzbekistan)", "سوم أوزبكستاني (أوزبكستان)", 12800.0),
        CurrencyInfo("KGS", "с", "🇰🇬", "Kyrgyzstani Som (Kyrgyzstan)", "سوم قيرغيزستاني (قيرغيزستان)", 86.5),
        CurrencyInfo("TJS", "SM", "🇹🇯", "Tajikistani Somoni (Tajikistan)", "سوموني طاجيكستاني (طاجيكستان)", 10.7),
        CurrencyInfo("TMT", "m", "🇹🇲", "Turkmenistani Manat (Turkmenistan)", "مانات تركمانستاني (تركمانستان)", 3.50),
        CurrencyInfo("MOP", "MOP$", "🇲🇴", "Macanese Pataca (Macau)", "باتاكا ماكاوية (ماكاو)", 8.01),
        CurrencyInfo("FJD", "FJ$", "🇫🇯", "Fijian Dollar (Fiji)", "دولار فيجي (فيجي)", 2.26),
        CurrencyInfo("PGK", "K", "🇵🇬", "Papua New Guinean Kina (Papua New Guinea)", "كينا بابوا غينيا الجديدة", 3.98),
        CurrencyInfo("WST", "WS$", "🇼🇸", "Samoan Tala (Samoa)", "تالا ساموي (ساموا)", 2.76),
        CurrencyInfo("TOP", "T$", "🇹🇴", "Tongan Paʻanga (Tonga)", "بانغا تونغي (تونغا)", 2.36),
        CurrencyInfo("VUV", "VT", "🇻🇺", "Vanuatu Vatu (Vanuatu)", "فاتو فانواتي (فانواتو)", 120.5),
        CurrencyInfo("SBD", "SI$", "🇸🇧", "Solomon Islands Dollar (Solomon Islands)", "دولار جزر سليمان", 8.48),

        // Americas & Caribbean
        CurrencyInfo("MXN", "MX$", "🇲🇽", "Mexican Peso (Mexico)", "بيزو مكسيكي (المكسيك)", 20.2),
        CurrencyInfo("BRL", "R$", "🇧🇷", "Brazilian Real (Brazil)", "ريال برازيلي (البرازيل)", 5.80),
        CurrencyInfo("ARS", "AR$", "🇦🇷", "Argentine Peso (Argentina)", "بيزو أرجنتيني (الأرجنتين)", 1005.0),
        CurrencyInfo("CLP", "CL$", "🇨🇱", "Chilean Peso (Chile)", "بيزو تشيلي (تشيلي)", 972.0),
        CurrencyInfo("COP", "CO$", "🇨🇴", "Colombian Peso (Colombia)", "بيزو كولومبي (كولومبيا)", 4410.0),
        CurrencyInfo("PEN", "S/", "🇵🇪", "Peruvian Sol (Peru)", "سول بيروفي (بيرو)", 3.78),
        CurrencyInfo("UYU", "\$U", "🇺🇾", "Uruguayan Peso (Uruguay)", "بيزو أوروغواياني (أوروغواي)", 42.5),
        CurrencyInfo("PYG", "₲", "🇵🇾", "Paraguayan Guarani (Paraguay)", "غواراني باراغواياني (باراغواي)", 7800.0),
        CurrencyInfo("BOB", "Bs", "🇧🇴", "Bolivian Boliviano (Bolivia)", "بوليفيانو بوليفي (بوليفيا)", 6.91),
        CurrencyInfo("VES", "Bs.S", "🇻🇪", "Venezuelan Bolivar (Venezuela)", "بوليفار فنزويلي (فنزويلا)", 46.5),
        CurrencyInfo("GTQ", "Q", "🇬🇹", "Guatemalan Quetzal (Guatemala)", "كيتزال غواتيمالي (غواتيمالا)", 7.72),
        CurrencyInfo("HNL", "L", "🇭🇳", "Honduran Lempira (Honduras)", "ليمبيرا هندوراسي (هندوراس)", 25.3),
        CurrencyInfo("NIO", "C$", "🇳🇮", "Nicaraguan Cordoba (Nicaragua)", "كوردوبا نيكاراغوي (نيكاراغوا)", 36.8),
        CurrencyInfo("CRC", "₡", "🇨🇷", "Costa Rican Colon (Costa Rica)", "كولون كوستاريكي (كوستاريكا)", 510.0),
        CurrencyInfo("PAB", "B/.", "🇵🇦", "Panamanian Balboa (Panama)", "بالبوا بنمي (بنما)", 1.0),
        CurrencyInfo("DOP", "RD$", "🇩🇴", "Dominican Peso (Dominican Republic)", "بيزو دومينيكاني (الدومينيكان)", 60.2),
        CurrencyInfo("CUP", "$", "🇨🇺", "Cuban Peso (Cuba)", "بيزو كوبي (كوبا)", 24.0),
        CurrencyInfo("JMD", "J$", "🇯🇲", "Jamaican Dollar (Jamaica)", "دولار جامايكي (جامايكا)", 158.0),
        CurrencyInfo("TTD", "TT$", "🇹🇹", "Trinidad & Tobago Dollar", "دولار ترينيداد وتوباغو", 6.78),
        CurrencyInfo("BBD", "Bds$", "🇧🇧", "Barbadian Dollar (Barbados)", "دولار بربادوسي (بربادوس)", 2.0),
        CurrencyInfo("BSD", "B$", "🇧🇸", "Bahamian Dollar (Bahamas)", "دولار باهامي (الباهاماس)", 1.0),
        CurrencyInfo("BZD", "BZ$", "🇧🇿", "Belize Dollar (Belize)", "دولار بليزي (بليز)", 2.0),
        CurrencyInfo("HTG", "G", "🇭🇹", "Haitian Gourde (Haiti)", "غورد هايتي (هايتي)", 131.5),
        CurrencyInfo("GYD", "G$", "🇬🇾", "Guyanese Dollar (Guyana)", "دولار غياني (غيانا)", 209.0),
        CurrencyInfo("SRD", "SRD", "🇸🇷", "Surinamese Dollar (Suriname)", "دولار سورينامي (سورينام)", 35.2),
        CurrencyInfo("XCD", "EC$", "🇦🇬", "East Caribbean Dollar", "دولار شرق الكاريبي", 2.70),

        // Sub-Saharan Africa
        CurrencyInfo("ZAR", "R", "🇿🇦", "South African Rand (South Africa)", "راند جنوب أفريقي (جنوب أفريقيا)", 18.0),
        CurrencyInfo("NGN", "₦", "🇳🇬", "Nigerian Naira (Nigeria)", "نايرا نيجيري (نيجيريا)", 1660.0),
        CurrencyInfo("KES", "KSh", "🇰🇪", "Kenyan Shilling (Kenya)", "شلن كيني (كينيا)", 129.0),
        CurrencyInfo("GHS", "GH₵", "🇬🇭", "Ghanaian Cedi (Ghana)", "سيدي غاني (غانا)", 15.8),
        CurrencyInfo("ETB", "Br", "🇪🇹", "Ethiopian Birr (Ethiopia)", "بير إثيوبي (إثيوبيا)", 122.0),
        CurrencyInfo("TZS", "TSh", "🇹🇿", "Tanzanian Shilling (Tanzania)", "شلن تنزاني (تنزانيا)", 2650.0),
        CurrencyInfo("UGX", "USh", "🇺🇬", "Ugandan Shilling (Uganda)", "شلن أوغندي (أوغندا)", 3670.0),
        CurrencyInfo("RWF", "FRw", "🇷🇼", "Rwandan Franc (Rwanda)", "فرنك رواندي (رواندا)", 1370.0),
        CurrencyInfo("BIF", "FBu", "🇧🇮", "Burundian Franc (Burundi)", "فرنك بوروندي (بوروندي)", 2900.0),
        CurrencyInfo("CDF", "FC", "🇨🇩", "Congolese Franc (DR Congo)", "فرنك كونغولي (الكونغو)", 2850.0),
        CurrencyInfo("XOF", "CFA", "🇸🇳", "West African CFA Franc", "فرنك غرب أفريقيا", 603.0),
        CurrencyInfo("XAF", "FCFA", "🇨🇲", "Central African CFA Franc", "فرنك وسط أفريقيا", 603.0),
        CurrencyInfo("AOA", "Kz", "🇦🇴", "Angolan Kwanza (Angola)", "كوانزا أنغولي (أنغولا)", 915.0),
        CurrencyInfo("ZMW", "ZK", "🇿🇲", "Zambian Kwacha (Zambia)", "كواشا زامبي (زامبيا)", 27.2),
        CurrencyInfo("MWK", "MK", "🇲🇼", "Malawian Kwacha (Malawi)", "كواشا ملاوي (ملاوي)", 1735.0),
        CurrencyInfo("MZN", "MT", "🇲🇿", "Mozambican Metical (Mozambique)", "ميتيكال موزمبيقي (موزمبيق)", 63.9),
        CurrencyInfo("BWP", "P", "🇧🇼", "Botswana Pula (Botswana)", "بولا بوتسواني (بوتسوانا)", 13.6),
        CurrencyInfo("NAD", "N$", "🇳🇦", "Namibian Dollar (Namibia)", "دولار ناميبي (ناميبيا)", 18.0),
        CurrencyInfo("SZL", "L", "🇸🇿", "Swazi Lilangeni (Eswatini)", "ليلانغيني إسواتيني", 18.0),
        CurrencyInfo("LSL", "L", "🇱🇸", "Lesotho Loti (Lesotho)", "لوتي ليسوتو", 18.0),
        CurrencyInfo("MUR", "₨", "🇲🇺", "Mauritian Rupee (Mauritius)", "روبية موريشيوسية (موريشيوس)", 46.5),
        CurrencyInfo("SCR", "₨", "🇸🇨", "Seychellois Rupee (Seychelles)", "روبية سيشيلية (سيشل)", 14.2),
        CurrencyInfo("MGA", "Ar", "🇲🇬", "Malagasy Ariary (Madagascar)", "أرياري مدغشقري (مدغشقر)", 4620.0),
        CurrencyInfo("GMD", "D", "🇬🇲", "Gambian Dalasi (Gambia)", "دالاسي غامبي (غامبيا)", 71.5),
        CurrencyInfo("GNF", "FG", "🇬🇳", "Guinean Franc (Guinea)", "فرنك غيني (غينيا)", 8620.0),
        CurrencyInfo("SLE", "Le", "🇸🇱", "Sierra Leonean Leone (Sierra Leone)", "ليون سيراليوني", 22.6),
        CurrencyInfo("LRD", "L$", "🇱🇷", "Liberian Dollar (Liberia)", "دولار ليبيري (ليبيريا)", 192.0),
        CurrencyInfo("CVE", "$", "🇨🇻", "Cape Verdean Escudo (Cabo Verde)", "إيسكودو الرأس الأخضر", 101.5),
        CurrencyInfo("SSP", "£", "🇸🇸", "South Sudanese Pound (South Sudan)", "جنيه جنوب السودان", 3450.0),
        CurrencyInfo("ERN", "Nfk", "🇪🇷", "Eritrean Nakfa (Eritrea)", "ناكفا إريتري (إريتريا)", 15.0),
        CurrencyInfo("STN", "Db", "🇸🇹", "Sao Tome Dobra", "دوبرا ساو تومي", 22.5)
    )

    private val byCode = supported.associateBy { it.code }

    /** Looks up a [CurrencyInfo] by ISO code, falling back to USD (base currency). */
    fun find(code: String): CurrencyInfo = byCode[code.uppercase()] ?: supported.first()

    /** Searches world currencies by code, symbol, English name/country, or Arabic name/country. */
    fun search(query: String): List<CurrencyInfo> {
        val q = query.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) return supported
        return supported.filter {
            it.code.lowercase(Locale.getDefault()).contains(q) ||
                it.symbol.lowercase(Locale.getDefault()).contains(q) ||
                it.nameEn.lowercase(Locale.getDefault()).contains(q) ||
                it.nameAr.contains(query.trim())
        }
    }

    /**
     * Converts [amount] from [fromCode] to [toCode] using USD as the base currency (1.0 USD).
     */
    fun convert(amount: Double, fromCode: String, toCode: String): Double {
        if (fromCode.equals(toCode, ignoreCase = true)) return amount
        val from = find(fromCode)
        val to = find(toCode)
        val inUsd = amount / from.rateFromUsd
        return inUsd * to.rateFromUsd
    }

    /** Converts [amount] from any currency into the USD base currency. */
    fun toUsd(amount: Double, fromCode: String): Double = convert(amount, fromCode, BASE_CURRENCY_CODE)

    /** Formats a monetary value cleanly with the target currency symbol. */
    fun format(amount: Double, currencyCode: String, decimals: Int = 2): String {
        val info = find(currencyCode)
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }
        val sign = if (amount < 0) "-" else ""
        return "$sign${info.symbol}${nf.format(abs(amount))}"
    }

    /** Formats an exchange rate string such as "1 USD = 3.75 SAR". */
    fun exchangeRateLabel(fromCode: String, toCode: String): String {
        val rate = convert(1.0, fromCode, toCode)
        val maxDecimals = when {
            rate >= 100.0 -> 2
            rate >= 1.0 -> 3
            else -> 4
        }
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = maxDecimals
        }
        return "1 ${fromCode.uppercase()} = ${nf.format(rate)} ${toCode.uppercase()}"
    }

    /** Formats the currency's rate relative to 1 USD (e.g., "1 USD = 49.50 EGP"). */
    fun rateAgainstUsdLabel(code: String): String = exchangeRateLabel(BASE_CURRENCY_CODE, code)
}
