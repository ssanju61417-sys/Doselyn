package com.example.data.remote

import com.example.data.catalog.LocalMedicineCatalog
import com.example.data.model.Medicine
import com.example.data.model.MedicineLookupResult
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.time.YearMonth
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OpenFdaNdcResponse(
    val results: List<OpenFdaNdcItem>? = null
)

@JsonClass(generateAdapter = true)
data class OpenFdaNdcItem(
    @Json(name = "brand_name") val brandName: String? = null,
    @Json(name = "generic_name") val genericName: String? = null,
    @Json(name = "labeler_name") val labelerName: String? = null,
    @Json(name = "dosage_form") val dosageForm: String? = null,
    @Json(name = "route") val route: List<String>? = null,
    @Json(name = "active_ingredients") val activeIngredients: List<ActiveIngredient>? = null
)

@JsonClass(generateAdapter = true)
data class ActiveIngredient(
    val name: String? = null,
    val strength: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenFdaLabelResponse(
    val results: List<OpenFdaLabelItem>? = null
)

@JsonClass(generateAdapter = true)
data class OpenFdaLabelItem(
    val openfda: OpenFdaMeta? = null,
    val purpose: List<String>? = null,
    @Json(name = "indications_and_usage") val indicationsAndUsage: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class OpenFdaMeta(
    @Json(name = "brand_name") val brandName: List<String>? = null,
    @Json(name = "generic_name") val genericName: List<String>? = null,
    @Json(name = "manufacturer_name") val manufacturerName: List<String>? = null,
    val route: List<String>? = null,
    @Json(name = "dosage_form") val dosageForm: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class OpenFoodFactsResponse(
    val status: Int? = null,
    val product: OpenFoodFactsProduct? = null
)

@JsonClass(generateAdapter = true)
data class OpenFoodFactsProduct(
    @Json(name = "product_name") val productName: String? = null,
    @Json(name = "generic_name") val genericName: String? = null,
    val brands: String? = null,
    val quantity: String? = null,
    val categories: String? = null
)

@JsonClass(generateAdapter = true)
data class UpcItemDbResponse(
    val code: String? = null,
    val items: List<UpcItemDbItem>? = null
)

@JsonClass(generateAdapter = true)
data class UpcItemDbItem(
    val title: String? = null,
    val brand: String? = null,
    val category: String? = null,
    val description: String? = null
)

interface OpenFdaApi {
    @GET("drug/ndc.json")
    suspend fun searchNdc(
        @Query("search") search: String,
        @Query("limit") limit: Int = 1
    ): OpenFdaNdcResponse

    @GET("drug/label.json")
    suspend fun searchLabel(
        @Query("search") search: String,
        @Query("limit") limit: Int = 1
    ): OpenFdaLabelResponse
}

interface OpenFactsApi {
    @GET("api/v2/product/{barcode}.json")
    suspend fun getProduct(@Path("barcode") barcode: String): OpenFoodFactsResponse
}

interface UpcItemDbApi {
    @GET("prod/trial/lookup")
    suspend fun lookup(@Query("upc") upc: String): UpcItemDbResponse
}

class MedicineLookupService {
    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val openFdaApi: OpenFdaApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.fda.gov/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenFdaApi::class.java)
    }

    private val openFactsApi: OpenFactsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://world.openfoodfacts.org/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenFactsApi::class.java)
    }

    private val openProductsFactsApi: OpenFactsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://world.openproductsfacts.org/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenFactsApi::class.java)
    }

    private val openBeautyFactsApi: OpenFactsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://world.openbeautyfacts.org/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenFactsApi::class.java)
    }

    private val upcItemDbApi: UpcItemDbApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.upcitemdb.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(UpcItemDbApi::class.java)
    }

    /**
     * Parses GS1 / UPC / EAN / NDC barcodes into normalized lookup candidates and
     * queries public OpenFDA, OpenFoodFacts, OpenProductsFacts, OpenBeautyFacts, and UPCitemdb APIs.
     */
    suspend fun lookupBarcode(rawBarcode: String): MedicineLookupResult = withContext(Dispatchers.IO) {
        val normalized = normalizeBarcode(rawBarcode)
        val gs1Expiry = extractGs1ExpiryIso(rawBarcode)
        if (normalized.isBlank()) {
            return@withContext MedicineLookupResult(
                found = false,
                barcode = rawBarcode,
                detectedExpiryIso = gs1Expiry
            )
        }

        // 0. Instant offline check in bundled MediTrack Medicine Catalog
        LocalMedicineCatalog.findByBarcode(normalized)?.let { match ->
            return@withContext match.toLookupResult(barcode = normalized, detectedExpiryIso = gs1Expiry)
        }

        // 1. Try OpenFDA Drug Label by UPC
        val upcCandidates = buildUpcCandidates(normalized)
        for (upc in upcCandidates) {
            val labelHit = runCatching {
                openFdaApi.searchLabel(search = "openfda.upc:\"$upc\"")
            }.getOrNull()?.results?.firstOrNull()
            if (labelHit != null) {
                val meta = labelHit.openfda
                val brand = meta?.brandName?.firstOrNull()
                val generic = meta?.genericName?.firstOrNull()
                if (!brand.isNullOrBlank() || !generic.isNullOrBlank()) {
                    return@withContext MedicineLookupResult(
                        found = true,
                        barcode = normalized,
                        name = brand ?: generic.orEmpty(),
                        genericName = generic,
                        manufacturer = meta?.manufacturerName?.firstOrNull(),
                        dosageForm = meta?.dosageForm?.firstOrNull(),
                        purposeOrRoute = labelHit.purpose?.firstOrNull() ?: meta?.route?.firstOrNull(),
                        lookupSource = "OpenFDA"
                    )
                }
            }
        }

        // 2. Try OpenFDA Drug NDC by extracting NDC segments from 10/11/12/13-digit drug barcodes
        val ndcCandidates = buildNdcCandidates(normalized)
        for (ndc in ndcCandidates) {
            val ndcHit = runCatching {
                openFdaApi.searchNdc(search = "package_ndc:\"$ndc\" OR product_ndc:\"$ndc\"")
            }.getOrNull()?.results?.firstOrNull()
            if (ndcHit != null) {
                val ingredients = ndcHit.activeIngredients
                    ?.mapNotNull { ing ->
                        val n = ing.name?.trim().orEmpty()
                        val s = ing.strength?.trim().orEmpty()
                        when {
                            n.isNotEmpty() && s.isNotEmpty() -> "$n ($s)"
                            n.isNotEmpty() -> n
                            else -> null
                        }
                    }
                    ?.joinToString(", ")
                    ?.takeIf { it.isNotBlank() }

                val firstStrength = ndcHit.activeIngredients?.firstOrNull()?.strength
                return@withContext MedicineLookupResult(
                    found = true,
                    barcode = normalized,
                    name = ndcHit.brandName ?: ndcHit.genericName ?: "Medicine ($normalized)",
                    genericName = ndcHit.genericName,
                    manufacturer = ndcHit.labelerName,
                    dosageForm = ndcHit.dosageForm,
                    strength = firstStrength,
                    activeIngredients = ingredients,
                    purposeOrRoute = ndcHit.route?.joinToString(", "),
                    lookupSource = "OpenFDA"
                )
            }
        }

        // 3. Try OpenFoodFacts, OpenProductsFacts, and OpenBeautyFacts for OTC/health/global EANs
        val factsSources = listOf(
            "OpenFoodFacts" to openFactsApi,
            "OpenProductsFacts" to openProductsFactsApi,
            "OpenBeautyFacts" to openBeautyFactsApi
        )
        for ((sourceName, api) in factsSources) {
            val factsHit = runCatching { api.getProduct(normalized) }.getOrNull()
            val product = factsHit?.product
            if (factsHit?.status == 1 && product != null && !product.productName.isNullOrBlank()) {
                return@withContext MedicineLookupResult(
                    found = true,
                    barcode = normalized,
                    name = product.productName,
                    genericName = product.genericName,
                    manufacturer = product.brands,
                    strength = product.quantity,
                    purposeOrRoute = product.categories,
                    lookupSource = sourceName,
                    detectedExpiryIso = gs1Expiry
                )
            }
        }

        // 4. Try UPCitemdb global retail/pharmacy barcode lookup
        for (candidate in upcCandidates) {
            val upcHit = runCatching { upcItemDbApi.lookup(candidate) }.getOrNull()
            val item = upcHit?.items?.firstOrNull()
            if (item != null && !item.title.isNullOrBlank()) {
                return@withContext MedicineLookupResult(
                    found = true,
                    barcode = normalized,
                    name = item.title,
                    manufacturer = item.brand,
                    purposeOrRoute = item.category ?: item.description,
                    lookupSource = "UPCitemdb",
                    detectedExpiryIso = gs1Expiry
                )
            }
        }

        MedicineLookupResult(
            found = false,
            barcode = normalized,
            lookupSource = "Manual",
            detectedExpiryIso = gs1Expiry
        )
    }

    /**
     * Searches medicines by name across the offline MediTrack Catalog, NIH RxTerms API,
     * and OpenFDA Drug NDC API (for medicines without a barcode or QR code).
     */
    suspend fun searchByName(query: String): List<MedicineLookupResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        val localMatches = LocalMedicineCatalog.searchByName(clean, limit = 15)
            .map { it.toLookupResult(barcode = it.barcodes.firstOrNull() ?: "NO-BARCODE") }

        if (clean.length < 2) {
            return@withContext localMatches
        }

        val combined = linkedMapOf<String, MedicineLookupResult>()
        localMatches.forEach { item ->
            combined[item.name.lowercase()] = item
        }

        // Live NIH NLM ClinicalTables RxTerms API (global generic & brand drug names + strengths)
        runCatching {
            val encoded = java.net.URLEncoder.encode(clean, "UTF-8")
            val request = Request.Builder()
                .url("https://clinicaltables.nlm.nih.gov/api/rxterms/v3/search?terms=$encoded&ef=STRENGTHS_AND_FORMS&maxList=10")
                .get()
                .build()
            okHttpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val arr = org.json.JSONArray(body)
                    val names = arr.optJSONArray(1)
                    val extra = arr.optJSONObject(2)
                    val strengthsArr = extra?.optJSONArray("STRENGTHS_AND_FORMS")
                    if (names != null) {
                        for (i in 0 until names.length()) {
                            val displayName = names.optString(i).trim()
                            if (displayName.isNotEmpty() && !combined.containsKey(displayName.lowercase())) {
                                val firstStrength = strengthsArr?.optJSONArray(i)?.optString(0)?.trim()
                                combined[displayName.lowercase()] = MedicineLookupResult(
                                    found = true,
                                    barcode = "NO-BARCODE",
                                    name = displayName,
                                    genericName = displayName.substringBefore(" (").trim(),
                                    strength = firstStrength?.takeIf { it.isNotEmpty() },
                                    lookupSource = "NIH RxTerms"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live OpenFDA NDC brand / generic name search
        runCatching {
            val safeTerm = clean.replace("\"", "").trim()
            val fdaResp = openFdaApi.searchNdc(
                search = "brand_name:\"$safeTerm\" OR generic_name:\"$safeTerm\"",
                limit = 8
            )
            fdaResp.results.orEmpty().forEach { ndcItem ->
                val title = ndcItem.brandName ?: ndcItem.genericName ?: return@forEach
                if (!combined.containsKey(title.lowercase())) {
                    val ingredients = ndcItem.activeIngredients
                        ?.mapNotNull { ing ->
                            val n = ing.name?.trim().orEmpty()
                            val s = ing.strength?.trim().orEmpty()
                            if (n.isNotEmpty() && s.isNotEmpty()) "$n ($s)" else n.takeIf { it.isNotEmpty() }
                        }
                        ?.joinToString(", ")
                    combined[title.lowercase()] = MedicineLookupResult(
                        found = true,
                        barcode = "NO-BARCODE",
                        name = title,
                        genericName = ndcItem.genericName,
                        manufacturer = ndcItem.labelerName,
                        dosageForm = ndcItem.dosageForm,
                        strength = ndcItem.activeIngredients?.firstOrNull()?.strength,
                        activeIngredients = ingredients,
                        purposeOrRoute = ndcItem.route?.joinToString(", "),
                        lookupSource = "OpenFDA"
                    )
                }
            }
        }

        combined.values.toList()
    }

    /**
     * Optional real-time push to user-configured Companion Website / Python FastAPI/Flask URL.
     */
    suspend fun pushScanWebhook(baseUrl: String, userId: String, barcode: String, format: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val cleanBase = baseUrl.trim().trimEnd('/')
            if (cleanBase.isBlank()) return@withContext Result.success(Unit)
            runCatching {
                val json = JSONObject().apply {
                    put("userId", userId)
                    put("barcode", barcode)
                    put("barcodeFormat", format)
                    put("scannedAtEpochMillis", System.currentTimeMillis())
                }
                val request = Request.Builder()
                    .url("$cleanBase/api/scan")
                    .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("Webhook responded HTTP ${response.code}")
                    }
                }
            }
        }

    suspend fun pushMedicineWebhook(baseUrl: String, medicine: Medicine): Result<Unit> =
        withContext(Dispatchers.IO) {
            val cleanBase = baseUrl.trim().trimEnd('/')
            if (cleanBase.isBlank()) return@withContext Result.success(Unit)
            runCatching {
                val json = JSONObject().apply {
                    put("id", medicine.id)
                    put("userId", medicine.userId)
                    put("barcode", medicine.barcode)
                    put("name", medicine.name)
                    put("genericName", medicine.genericName)
                    put("manufacturer", medicine.manufacturer)
                    put("expiryDateIso", medicine.expiryDateIso)
                    put("expiryEpochMillis", medicine.expiryEpochMillis)
                    put("reminderDaysBefore", medicine.reminderDaysBefore)
                    put("quantity", medicine.quantity)
                    put("status", medicine.status)
                }
                val request = Request.Builder()
                    .url("$cleanBase/api/medicines")
                    .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("Webhook responded HTTP ${response.code}")
                    }
                }
            }
        }

    suspend fun testWebhookHealth(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a backend URL first"))
        runCatching {
            val request = Request.Builder().url("$cleanBase/health").get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                "Connected (HTTP ${response.code})"
            }
        }
    }

    internal fun normalizeBarcode(raw: String): String {
        val trimmed = raw.trim()
        // Support GS1 DataMatrix strings containing (01)<14-digit GTIN> or 01<14-digit GTIN>
        val gs1Parens = Regex("""\(01\)(\d{14})""").find(trimmed)
        if (gs1Parens != null) return gs1Parens.groupValues[1]
        if (trimmed.startsWith("01") && trimmed.length >= 16 && trimmed.substring(2, 16).all { it.isDigit() }) {
            return trimmed.substring(2, 16)
        }
        return trimmed.filter { it.isLetterOrDigit() || it == '-' }
    }

    internal fun extractGs1ExpiryIso(raw: String): String? {
        val parensMatch = Regex("""\(17\)(\d{6})""").find(raw)
        val rawDigits = parensMatch?.groupValues?.get(1) ?: run {
            val cleaned = raw.trim().replace("\u001D", "")
            if (cleaned.startsWith("01") && cleaned.length >= 24 && cleaned.substring(16, 18) == "17") {
                cleaned.substring(18, 24)
            } else {
                null
            }
        } ?: return null

        val year = 2000 + (rawDigits.substring(0, 2).toIntOrNull() ?: return null)
        val month = rawDigits.substring(2, 4).toIntOrNull() ?: return null
        val dayRaw = rawDigits.substring(4, 6).toIntOrNull() ?: return null
        if (month !in 1..12) return null
        val ym = runCatching { YearMonth.of(year, month) }.getOrNull() ?: return null
        val day = if (dayRaw == 0) ym.lengthOfMonth() else dayRaw
        if (day !in 1..ym.lengthOfMonth()) return null
        return ym.atDay(day).toString()
    }

    private fun buildUpcCandidates(code: String): List<String> {
        val digits = code.filter { it.isDigit() }
        val candidates = linkedSetOf<String>()
        if (digits.isNotEmpty()) {
            candidates.add(digits)
            if (digits.length == 13 && digits.startsWith("0")) {
                candidates.add(digits.substring(1))
            }
            if (digits.length == 14 && digits.startsWith("00")) {
                candidates.add(digits.substring(2))
            }
            if (digits.length == 12) {
                candidates.add("0$digits")
            }
        }
        return candidates.toList()
    }

    private fun buildNdcCandidates(code: String): List<String> {
        val candidates = linkedSetOf<String>()
        if (code.contains("-")) {
            candidates.add(code)
        }
        val digits = code.filter { it.isDigit() }
        val tenDigitCore = when {
            digits.length == 10 -> digits
            digits.length == 12 && digits.startsWith("3") -> digits.substring(1, 11)
            digits.length == 13 && digits.startsWith("03") -> digits.substring(2, 12)
            digits.length == 14 && digits.startsWith("003") -> digits.substring(3, 13)
            else -> null
        }
        if (tenDigitCore != null && tenDigitCore.length == 10) {
            val l4 = tenDigitCore.substring(0, 4)
            val p4 = tenDigitCore.substring(4, 8)
            val k2 = tenDigitCore.substring(8, 10)
            // Standard FDA 4-4-2, 5-3-2, 5-4-1 product & package NDC segmentations
            candidates.add("$l4-$p4-$k2")
            candidates.add("$l4-$p4")
            val l5 = tenDigitCore.substring(0, 5)
            val p3 = tenDigitCore.substring(5, 8)
            candidates.add("$l5-$p3-$k2")
            candidates.add("$l5-$p3")
            val p4b = tenDigitCore.substring(5, 9)
            val k1 = tenDigitCore.substring(9, 10)
            candidates.add("$l5-$p4b-$k1")
            candidates.add("$l5-$p4b")
        }
        return candidates.toList()
    }
}
