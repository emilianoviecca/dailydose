package com.emilianoviecca.dailydose.data

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Un foglio: nome + righe (la prima riga è l'intestazione). Celle: String, Number o null. */
data class Sheet(val name: String, val rows: List<List<Any?>>)

/** Scrittura/lettura minimale di file .xlsx (Office Open XML) senza dipendenze esterne. */
object Xlsx {

    fun write(out: OutputStream, sheets: List<Sheet>) {
        ZipOutputStream(out).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name)); zip.write(content.toByteArray(Charsets.UTF_8)); zip.closeEntry()
            }
            put("[Content_Types].xml", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                append("""<Default Extension="xml" ContentType="application/xml"/>""")
                append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
                append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
                sheets.indices.forEach {
                    append("""<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
                }
                append("</Types>")
            })
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
                sheets.forEachIndexed { i, s ->
                    append("""<sheet name="${esc(s.name.take(31))}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
                }
                append("</sheets></workbook>")
            })
            put("xl/_rels/workbook.xml.rels", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                sheets.indices.forEach {
                    append("""<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""")
                }
                append("""<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
                append("</Relationships>")
            })
            // stile 0 = normale, stile 1 = intestazione in grassetto
            put("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>""")
            sheets.forEachIndexed { i, s -> put("xl/worksheets/sheet${i + 1}.xml", sheetXml(s)) }
        }
    }

    private fun sheetXml(s: Sheet): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        val cols = s.rows.maxOfOrNull { it.size } ?: 0
        if (cols > 0) {
            append("<cols>")
            for (c in 0 until cols) {
                val w = (s.rows.maxOfOrNull { (it.getOrNull(c)?.toString()?.length ?: 0) } ?: 8).coerceIn(8, 50) + 2
                append("""<col min="${c + 1}" max="${c + 1}" width="$w" customWidth="1"/>""")
            }
            append("</cols>")
        }
        append("<sheetData>")
        s.rows.forEachIndexed { r, row ->
            append("""<row r="${r + 1}">""")
            row.forEachIndexed { c, v ->
                val ref = colName(c) + (r + 1)
                val style = if (r == 0) """ s="1"""" else ""
                when (v) {
                    null -> {}
                    is Number -> append("""<c r="$ref"$style><v>${v.toDouble().let { if (it == Math.floor(it) && !it.isInfinite() && Math.abs(it) < 1e15) it.toLong().toString() else it.toString() }}</v></c>""")
                    is Boolean -> append("""<c r="$ref" t="inlineStr"$style><is><t>${if (v) "Sì" else "No"}</t></is></c>""")
                    else -> append("""<c r="$ref" t="inlineStr"$style><is><t xml:space="preserve">${esc(v.toString())}</t></is></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun colName(index: Int): String {
        var i = index; val sb = StringBuilder()
        do { sb.insert(0, ('A' + i % 26)); i = i / 26 - 1 } while (i >= 0)
        return sb.toString()
    }

    private fun esc(s: String) = buildString {
        for (ch in s) when {
            ch == '&' -> append("&amp;")
            ch == '<' -> append("&lt;")
            ch == '>' -> append("&gt;")
            ch == '"' -> append("&quot;")
            ch.code < 0x20 && ch != '\n' && ch != '\t' && ch != '\r' -> {}
            else -> append(ch)
        }
    }

    // ------------------------------------------------------------------ lettura

    /** Legge tutti i fogli come mappa nome -> righe di stringhe (celle vuote = ""). */
    fun read(input: InputStream): Map<String, List<List<String>>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                if (!e.isDirectory) entries[e.name.removePrefix("/")] = zip.readBytes()
                e = zip.nextEntry
            }
        }
        val shared = entries["xl/sharedStrings.xml"]?.let { parseShared(it) } ?: emptyList()
        val wb = entries["xl/workbook.xml"] ?: error("File non valido: workbook mancante")
        val rels = entries["xl/_rels/workbook.xml.rels"]?.let { parseRels(it) } ?: emptyMap()
        val result = LinkedHashMap<String, List<List<String>>>()
        parseWorkbook(wb).forEach { (name, rid) ->
            val target = rels[rid] ?: return@forEach
            val path = if (target.startsWith("/")) target.removePrefix("/") else "xl/" + target.removePrefix("./")
            entries[path]?.let { result[name] = parseSheet(it, shared) }
        }
        return result
    }

    private fun dom(bytes: ByteArray): Element {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return f.newDocumentBuilder().parse(ByteArrayInputStream(bytes)).documentElement
    }

    /** Tutti i discendenti con il nome locale indicato (ignora i namespace). */
    private fun Element.all(local: String): List<Element> {
        val nl = getElementsByTagNameNS("*", local)
        return (0 until nl.length).map { nl.item(it) as Element }
    }

    private fun Element.children(local: String): List<Element> {
        val out = mutableListOf<Element>()
        var n = firstChild
        while (n != null) {
            if (n is Element && (n.localName ?: n.nodeName.substringAfter(':')) == local) out += n
            n = n.nextSibling
        }
        return out
    }

    private fun Element.attrLocal(local: String): String? {
        val a = attributes
        for (i in 0 until a.length) {
            val n = a.item(i)
            if ((n.localName ?: n.nodeName.substringAfter(':')) == local) return n.nodeValue
        }
        return null
    }

    private fun parseShared(bytes: ByteArray): List<String> =
        dom(bytes).children("si").map { si -> si.all("t").joinToString("") { it.textContent } }

    private fun parseRels(bytes: ByteArray): Map<String, String> =
        dom(bytes).all("Relationship").mapNotNull { r ->
            val id = r.getAttribute("Id"); val t = r.getAttribute("Target")
            if (id.isNullOrEmpty() || t.isNullOrEmpty()) null else id to t
        }.toMap()

    private fun parseWorkbook(bytes: ByteArray): List<Pair<String, String>> =
        dom(bytes).all("sheet").mapNotNull { sh ->
            val name = sh.getAttribute("name"); val rid = sh.attrLocal("id")
            if (name.isNullOrEmpty() || rid == null) null else name to rid
        }

    private fun colIndex(ref: String): Int {
        var n = 0
        for (ch in ref) { if (ch.isLetter()) n = n * 26 + (ch.uppercaseChar() - 'A' + 1) else break }
        return n - 1
    }

    private fun parseSheet(bytes: ByteArray, shared: List<String>): List<List<String>> =
        dom(bytes).all("row").map { row ->
            val cells = mutableMapOf<Int, String>()
            var next = 0
            row.children("c").forEach { c ->
                val r = c.getAttribute("r")
                val col = if (r.isNullOrEmpty()) next else colIndex(r)
                next = col + 1
                val type = c.getAttribute("t")
                val text = when (type) {
                    "s" -> c.children("v").firstOrNull()?.textContent?.trim()?.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                    "inlineStr" -> c.all("t").joinToString("") { it.textContent }
                    else -> c.children("v").firstOrNull()?.textContent ?: ""
                }
                cells[col] = text
            }
            val size = (cells.keys.maxOrNull() ?: -1) + 1
            List(size) { cells[it] ?: "" }
        }
}
