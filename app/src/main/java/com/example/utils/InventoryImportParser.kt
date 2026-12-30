package com.example.utils

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.ColorPresets
import com.example.data.ImportColumnMapping
import com.example.data.ParsedImportRow
import com.example.data.ParsedImportTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

object InventoryImportParser {

    suspend fun parseUri(context: Context, uri: Uri): Result<ParsedImportTable> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = getDisplayName(context, uri) ?: "archivo"
                val mimeType = context.contentResolver.getType(uri).orEmpty().lowercase()
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("No se pudo leer el archivo seleccionado.")
                if (bytes.isEmpty()) error("El archivo está vacío.")

                val lowerName = fileName.lowercase()
                val isZip = bytes.size >= 4 &&
                    bytes[0] == 'P'.code.toByte() &&
                    bytes[1] == 'K'.code.toByte()
                val isLikelyEncryptedOrBinaryIunci = lowerName.endsWith(".iunci") ||
                    lowerName.endsWith(".db") ||
                    lowerName.endsWith(".enc") ||
                    lowerName.endsWith(".bak") ||
                    lowerName.endsWith(".sqlite") ||
                    (!isZip && !lowerName.endsWith(".json") && looksLikeBinary(bytes))

                if (isLikelyEncryptedOrBinaryIunci) {
                    error(
                        "Este archivo parece ser una copia cifrada o binaria de IUNCI y no puede leerse directamente. " +
                            "Abre IUNCI → Inventario → Exportar y guárdalo como Excel (.xlsx) o CSV (.csv) antes de importarlo aquí."
                    )
                }

                val table = try {
                    when {
                        lowerName.endsWith(".xlsx") || mimeType.contains("spreadsheetml") || isZip -> {
                            parseXlsx(bytes, fileName)
                        }
                        lowerName.endsWith(".json") || mimeType.contains("json") -> {
                            parseJson(bytes.toString(Charsets.UTF_8), fileName)
                        }
                        else -> {
                            val text = bytes.toString(Charsets.UTF_8)
                            val trimmed = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
                            if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
                                parseJson(text, fileName)
                            } else {
                                parseCsv(text, fileName)
                            }
                        }
                    }
                } catch (e: Exception) {
                    val msg = e.message.orEmpty()
                    if (lowerName.contains("iunci") || msg.contains("ZIP", ignoreCase = true) || msg.contains("hoja", ignoreCase = true)) {
                        error(
                            "No se pudo leer \"$fileName\". Si proviene de IUNCI y está cifrado o protegido, " +
                                "expórtalo desde IUNCI en formato Excel (.xlsx) o CSV (.csv) e inténtalo de nuevo."
                        )
                    } else {
                        throw e
                    }
                }

                if (table.headers.isEmpty() || table.rows.isEmpty()) {
                    error("No se encontraron filas con datos en \"$fileName\".")
                }
                table
            }
        }

    private fun looksLikeBinary(bytes: ByteArray): Boolean {
        val sampleLen = bytes.size.coerceAtMost(512)
        var suspicious = 0
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0 || (b < 0x09) || (b in 0x0E..0x1F)) {
                suspicious++
            }
        }
        return sampleLen > 0 && suspicious > (sampleLen / 12).coerceAtLeast(3)
    }

    fun guessMapping(headers: List<String>): ImportColumnMapping {
        fun findMatch(vararg keywords: String): Int? {
            val normalized = headers.map { normalizeHeader(it) }
            // Exact match first
            for (kw in keywords) {
                val idx = normalized.indexOfFirst { it == kw }
                if (idx >= 0) return idx
            }
            // Substring match
            for (kw in keywords) {
                val idx = normalized.indexOfFirst { it.contains(kw) }
                if (idx >= 0) return idx
            }
            return null
        }

        // Expanded auto-mapping recognizing AlionShop, Excel/CSV, and IUNCI column exports
        val nameIdx = findMatch(
            "producto_nombre", "producto", "nombre", "name", "product", "articulo",
            "descripcion", "titulo", "title", "item"
        )
        val priceIdx = findMatch(
            "precio_venta", "precio_usd", "precio", "pvp", "price", "venta",
            "valor", "priceusd", "monto_venta"
        )
        val stockIdx = findMatch(
            "stock_total", "stock_cantidad", "stock", "cantidad", "existencia",
            "disponible", "qty", "quantity", "unidades", "inventario"
        )
        val catIdx = findMatch(
            "categoria", "category", "grupo", "departamento", "linea", "rubro", "tipo"
        )
        val costIdx = findMatch(
            "precio_costo", "costo_usd", "costo", "cost", "costousd", "compra", "cost_usd"
        )
        val skuIdx = findMatch(
            "codigo", "sku", "codigo_barras", "code", "barcode", "barras", "referencia", "ref"
        )

        return ImportColumnMapping(
            nameCol = nameIdx ?: 0,
            priceCol = priceIdx ?: if (headers.size > 1) 1 else null,
            stockCol = stockIdx,
            categoryCol = catIdx,
            colorCol = null,
            costCol = costIdx,
            skuCol = skuIdx
        )
    }

    fun buildRows(
        table: ParsedImportTable,
        mapping: ImportColumnMapping,
        fallbackCategory: String
    ): List<ParsedImportRow> {
        val nameCol = mapping.nameCol ?: return emptyList()
        return table.rows.mapNotNull { row ->
            val rawName = row.getOrNull(nameCol)?.trim().orEmpty()
            if (rawName.isBlank()) return@mapNotNull null

            val rawPrice = mapping.priceCol?.let { row.getOrNull(it) }.orEmpty()
            val priceUsd = parseNumber(rawPrice).coerceAtLeast(0.0)

            val rawStock = mapping.stockCol?.let { row.getOrNull(it) }.orEmpty()
            val stockQty = parseNumber(rawStock).toInt().coerceAtLeast(0)

            val rawCat = mapping.categoryCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val category = rawCat.ifBlank { fallbackCategory }

            val rawCost = mapping.costCol?.let { row.getOrNull(it) }.orEmpty()
            val costUsd = parseNumber(rawCost).coerceAtLeast(0.0)

            val sku = mapping.skuCol?.let { row.getOrNull(it)?.trim() }.orEmpty()

            ParsedImportRow(
                name = rawName,
                priceUsd = priceUsd,
                stockQty = stockQty,
                category = category,
                colorSpec = emptyList(),
                rawColorLabel = "",
                costUsd = costUsd,
                sku = sku
            )
        }
    }

    private fun parseColorCell(rawColor: String, fallbackStock: Int): List<Pair<String, Int>> {
        if (rawColor.isBlank()) return emptyList()
        val parts = rawColor.split("|", ";", "/").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()

        // Supports AlionShop CSV format like "Negro:#18181B:4 | Rosa:#D69AA4:3"
        // or simple formats like "Negro:4", "Negro (4)", or plain "Negro".
        val parsed = parts.mapNotNull { part ->
            when {
                part.count { it == ':' } >= 2 -> {
                    val segs = part.split(":")
                    val cName = segs[0].trim()
                    val cQty = parseNumber(segs.getOrNull(2).orEmpty()).toInt().coerceAtLeast(0)
                    if (cName.isNotEmpty()) cName to cQty else null
                }
                part.contains(':') -> {
                    val segs = part.split(":")
                    val cName = segs[0].trim()
                    val maybeHex = segs[1].trim()
                    val cQty = if (maybeHex.startsWith("#")) fallbackStock else parseNumber(maybeHex).toInt().coerceAtLeast(0)
                    if (cName.isNotEmpty()) cName to cQty else null
                }
                else -> {
                    val parenMatch = Regex("""^(.+?)\s*\((\d+)\)$""").find(part)
                    if (parenMatch != null) {
                        parenMatch.groupValues[1].trim() to (parenMatch.groupValues[2].toIntOrNull() ?: 0)
                    } else {
                        part to -1
                    }
                }
            }
        }
        if (parsed.isEmpty()) return emptyList()
        return if (parsed.any { it.second < 0 }) {
            // Plain color names without explicit quantities: distribute stock across them
            val count = parsed.size
            val each = if (count > 0) fallbackStock / count else 0
            val rem = if (count > 0) fallbackStock % count else 0
            parsed.mapIndexed { idx, pair ->
                pair.first to if (pair.second >= 0) pair.second else each + if (idx < rem) 1 else 0
            }
        } else {
            parsed
        }
    }

    fun resolveColorHex(colorName: String): String {
        val norm = normalizeHeader(colorName)
        ColorPresets.ALL.firstOrNull { normalizeHeader(it.name) == norm }?.let { return it.hex }
        ColorPresets.ALL.firstOrNull { norm.contains(normalizeHeader(it.name)) }?.let { return it.hex }
        return when {
            norm.contains("red") || norm.contains("rojo") -> "#9E5A47"
            norm.contains("pink") || norm.contains("rosado") -> "#D69AA4"
            norm.contains("black") -> "#18181B"
            norm.contains("white") -> "#F5F2EB"
            norm.contains("blue") || norm.contains("celeste") -> "#2C4A6E"
            norm.contains("green") -> "#355E4B"
            norm.contains("gold") || norm.contains("oro") || norm.contains("bronce") -> "#B68D5C"
            norm.contains("silver") || norm.contains("plateado") || norm.contains("gray") -> "#6B6B70"
            norm.contains("brown") || norm.contains("cafe") -> "#7E4F33"
            norm.contains("purple") || norm.contains("morado") -> "#9B86B8"
            else -> "#6B6B70"
        }
    }

    private fun parseNumber(raw: String): Double {
        var cleaned = raw.trim()
            .replace("$", "")
            .replace("Bs.", "", ignoreCase = true)
            .replace("Bs", "", ignoreCase = true)
            .replace("USD", "", ignoreCase = true)
            .replace(" ", "")
        if (cleaned.isEmpty()) return 0.0
        // Handle European "1.250,50" vs US "1,250.50" vs simple "22,50"
        val lastComma = cleaned.lastIndexOf(',')
        val lastDot = cleaned.lastIndexOf('.')
        cleaned = when {
            lastComma > lastDot && lastDot >= 0 -> cleaned.replace(".", "").replace(",", ".")
            lastDot > lastComma && lastComma >= 0 -> cleaned.replace(",", "")
            lastComma >= 0 -> cleaned.replace(",", ".")
            else -> cleaned
        }
        return cleaned.toDoubleOrNull() ?: 0.0
    }

    private fun normalizeHeader(value: String): String {
        return value.trim().lowercase()
            .replace("á", "a").replace("é", "e").replace("í", "i")
            .replace("ó", "o").replace("ú", "u").replace("ñ", "n")
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
    }

    private fun getDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment
    }

    // --- CSV Parser ---
    internal fun parseCsv(rawText: String, fileName: String): ParsedImportTable {
        val text = rawText.removePrefix("\uFEFF")
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return ParsedImportTable(fileName, emptyList(), emptyList())
        val delimiter = listOf(';', ',', '\t').maxByOrNull { delim ->
            firstLine.count { it == delim }
        } ?: ','

        val allRows = parseCsvRecords(text, delimiter).filter { row -> row.any { it.isNotBlank() } }
        if (allRows.isEmpty()) return ParsedImportTable(fileName, emptyList(), emptyList())

        val headers = allRows.first().mapIndexed { idx, h -> h.trim().ifBlank { "Columna ${idx + 1}" } }
        val width = headers.size
        val rows = allRows.drop(1).map { r ->
            if (r.size >= width) r.take(width) else r + List(width - r.size) { "" }
        }
        return ParsedImportTable(fileName, headers, rows)
    }

    private fun parseCsvRecords(text: String, delimiter: Char): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    currentRow.add(field.toString().trim())
                    field.clear()
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(field.toString().trim())
                    field.clear()
                    if (currentRow.any { it.isNotBlank() }) records.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString().trim())
            if (currentRow.any { it.isNotBlank() }) records.add(currentRow.toList())
        }
        return records
    }

    // --- JSON Parser ---
    internal fun parseJson(rawText: String, fileName: String): ParsedImportTable {
        val clean = rawText.removePrefix("\uFEFF").trim()
        val array = if (clean.startsWith("[")) {
            JSONArray(clean)
        } else {
            val root = JSONObject(clean)
            val preferredKeys = listOf("products", "productos", "items", "inventario", "inventory", "data")
            preferredKeys.firstNotNullOfOrNull { root.optJSONArray(it) }
                ?: run {
                    val keys = root.keys()
                    var found: JSONArray? = null
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val arr = root.optJSONArray(k)
                        if (arr != null && arr.length() > 0 && arr.optJSONObject(0) != null) {
                            found = arr
                            break
                        }
                    }
                    found ?: error("El archivo JSON no contiene una lista de productos válida.")
                }
        }

        val headerOrder = linkedSetOf<String>()
        val objects = mutableListOf<JSONObject>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            objects.add(o)
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                // Ignore binary/heavy fields like base64 photos during mapping preview
                if (k.equals("imageBase64", ignoreCase = true) || k.equals("drawableResName", ignoreCase = true)) continue
                headerOrder.add(k)
            }
        }
        val headers = headerOrder.toList()
        val rows = objects.map { obj ->
            headers.map { key ->
                val v = obj.opt(key)
                when {
                    v == null || v == JSONObject.NULL -> ""
                    v is JSONArray -> {
                        // Flatten variants array like [{"colorName":"Negro","quantity":4}]
                        (0 until v.length()).mapNotNull { idx ->
                            val vo = v.optJSONObject(idx)
                            if (vo != null) {
                                val cn = vo.optString("colorName", vo.optString("name", ""))
                                val q = vo.optInt("quantity", vo.optInt("qty", vo.optInt("stock", 0)))
                                if (cn.isNotBlank()) "$cn:$q" else null
                            } else {
                                v.optString(idx).takeIf { it.isNotBlank() }
                            }
                        }.joinToString(" | ")
                    }
                    else -> v.toString().trim()
                }
            }
        }
        return ParsedImportTable(fileName, headers, rows)
    }

    // --- Pure Kotlin XLSX Parser (ZIP + XmlPullParser, zero heavy deps) ---
    internal fun parseXlsx(bytes: ByteArray, fileName: String): ParsedImportTable {
        var sharedStringsBytes: ByteArray? = null
        var sheetBytes: ByteArray? = null
        var firstSheetEntryName: String? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.replace('\\', '/')
                when {
                    name.equals("xl/sharedStrings.xml", ignoreCase = true) -> {
                        sharedStringsBytes = zis.readBytes()
                    }
                    name.equals("xl/worksheets/sheet1.xml", ignoreCase = true) -> {
                        sheetBytes = zis.readBytes()
                        firstSheetEntryName = name
                    }
                    sheetBytes == null && name.startsWith("xl/worksheets/sheet", ignoreCase = true) && name.endsWith(".xml", ignoreCase = true) -> {
                        if (firstSheetEntryName == null || name < firstSheetEntryName!!) {
                            sheetBytes = zis.readBytes()
                            firstSheetEntryName = name
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val targetSheet = sheetBytes ?: error("No se encontró ninguna hoja de cálculo en el archivo Excel (.xlsx).")
        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(ByteArrayInputStream(it)) } ?: emptyList()
        val rawRows = parseWorksheetXml(ByteArrayInputStream(targetSheet), sharedStrings)
            .filter { row -> row.any { it.isNotBlank() } }

        if (rawRows.isEmpty()) return ParsedImportTable(fileName, emptyList(), emptyList())

        val maxCols = rawRows.maxOf { it.size }
        val headerRow = rawRows.first()
        val headers = (0 until maxCols).map { idx ->
            headerRow.getOrNull(idx)?.trim().orEmpty().ifBlank { "Columna ${idx + 1}" }
        }
        val rows = rawRows.drop(1).map { r ->
            if (r.size >= maxCols) r.take(maxCols) else r + List(maxCols - r.size) { "" }
        }
        return ParsedImportTable(fileName, headers, rows)
    }

    private fun parseSharedStrings(input: InputStream): List<String> {
        val list = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        var inSi = false
        var inT = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (localName(parser.name)) {
                        "si" -> {
                            inSi = true
                            current.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (localName(parser.name)) {
                        "t" -> inT = false
                        "si" -> {
                            inSi = false
                            list.add(current.toString())
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(input: InputStream, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        var inRow = false
        var inCell = false
        var inValue = false
        var inInlineText = false
        var cellType = ""
        var cellColIndex = 0
        var nextSequentialCol = 0
        val currentRow = mutableListOf<String>()
        val cellText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (localName(parser.name)) {
                        "row" -> {
                            inRow = true
                            currentRow.clear()
                            nextSequentialCol = 0
                        }
                        "c" -> if (inRow) {
                            inCell = true
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            val ref = parser.getAttributeValue(null, "r")
                            cellColIndex = if (!ref.isNullOrBlank()) colRefToIndex(ref) else nextSequentialCol
                            nextSequentialCol = cellColIndex + 1
                            cellText.clear()
                        }
                        "v" -> if (inCell) inValue = true
                        "t" -> if (inCell && cellType == "inlineStr") inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) cellText.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (localName(parser.name)) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> if (inCell) {
                            inCell = false
                            val raw = cellText.toString().trim()
                            val resolved = when (cellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                "b" -> if (raw == "1") "true" else "false"
                                else -> raw
                            }
                            while (currentRow.size <= cellColIndex) currentRow.add("")
                            currentRow[cellColIndex] = resolved.trim()
                        }
                        "row" -> if (inRow) {
                            inRow = false
                            rows.add(currentRow.toList())
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun colRefToIndex(ref: String): Int {
        var result = 0
        for (ch in ref) {
            if (ch.isLetter()) {
                result = result * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return (result - 1).coerceAtLeast(0)
    }

    private fun localName(tagName: String): String {
        val colon = tagName.indexOf(':')
        return if (colon >= 0) tagName.substring(colon + 1) else tagName
    }
}
