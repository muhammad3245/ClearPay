package com.clearpay.app.domain.statement

import com.clearpay.app.data.db.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BankStatementParserTest {

    @Test
    fun `parses headered Canadian bank CSV with separate debit and credit columns and BOM`() {
        val csv = "\uFEFF" + """
            Date,Description,Debit,Credit,Balance
            2026-12-01,"MCDONALD'S PAYROLL DIRECT DEPOSIT",,248.50,643.26
            2026-12-03,"TIM HORTONS #4421",6.45,,636.81
            2026-12-05,"INTERAC E-TRANSFER SENT",25.00,,611.81
        """.trimIndent()

        val res = BankStatementParser.parseBytes("td-statement.csv", csv.toByteArray(), emptyList()).getOrThrow()
        assertEquals(StatementFormat.CSV, res.format)
        assertEquals(3, res.entries.size)

        val pay = res.entries[0]
        assertEquals(TransactionType.INCOME, pay.type)
        assertEquals(248.50, pay.amount, 0.001)
        assertEquals("Paycheque", pay.category)

        val coffee = res.entries[1]
        assertEquals(TransactionType.EXPENSE, coffee.type)
        assertEquals(6.45, coffee.amount, 0.001)
        assertEquals("Food", coffee.category)

        val etransfer = res.entries[2]
        assertEquals("Interac e-Transfer", etransfer.paymentMethod)
        assertEquals(248.50, res.totalIncoming, 0.001)
        assertEquals(31.45, res.totalOutgoing, 0.001)
    }

    @Test
    fun `parses RBC and BMO CSVs with preamble rows and CAD dollar header`() {
        val rbcCsv = """
            Following data is valid as of 2026-12-10
            Account #: 00123-4567890

            "Account Type","Transaction Date","Description 1","Description 2","CAD$"
            "Chequing","12/04/2026","TIM HORTONS","EDMONTON AB","-6.75"
            "Chequing","12/06/2026","PAYROLL DEPOSIT","MCDONALD'S","260.40"
        """.trimIndent()

        val res = BankStatementParser.parseBytes("rbc_export.csv", rbcCsv.toByteArray(), emptyList()).getOrThrow()
        assertEquals(2, res.entries.size)
        assertEquals(TransactionType.EXPENSE, res.entries[0].type)
        assertEquals(6.75, res.entries[0].amount, 0.001)
        assertTrue(res.entries[0].title.contains("TIM HORTONS"))
        assertEquals(TransactionType.INCOME, res.entries[1].type)
        assertEquals(260.40, res.entries[1].amount, 0.001)
    }

    @Test
    fun `parses signed-amount CSV and detects duplicates on re-import`() {
        val csv = """
            Transaction Date,Merchant,Amount
            12/04/2026,ETS TRANSIT TOP UP,-18.50
            12/06/2026,MCDONALD'S WAGES,112.00
        """.trimIndent()

        val first = BankStatementParser.parseBytes("wealthsimple.csv", csv.toByteArray(), emptyList()).getOrThrow()
        assertEquals(2, first.entries.size)
        assertEquals(0, first.duplicateCount)
        assertFalse(first.entries[0].isDuplicate)

        val existing = first.entries.map { BankStatementParser.toTransactionEntity(it) }
        val second = BankStatementParser.parseBytes("wealthsimple.csv", csv.toByteArray(), existing).getOrThrow()
        assertEquals(2, second.duplicateCount)
        assertTrue(second.entries.all { it.isDuplicate && !it.selected })
    }

    @Test
    fun `parses OFX QFX bank statements accurately`() {
        val ofx = """
            <OFX><BANKMSGSRSV1><STMTTRNRS><STMTRS><BANKTRANLIST>
            <STMTTRN>
            <TRNTYPE>CREDIT
            <DTPOSTED>20261201120000
            <TRNAMT>260.62
            <FITID>1001
            <NAME>MCDONALD'S CANADA PAY
            </STMTTRN>
            <STMTTRN>
            <TRNTYPE>DEBIT
            <DTPOSTED>20261204120000
            <TRNAMT>-12.99
            <FITID>1002
            <NAME>SPOTIFY PREMIUM
            </STMTTRN>
            </BANKTRANLIST></STMTRS></STMTTRNRS></BANKMSGSRSV1></OFX>
        """.trimIndent()

        val res = BankStatementParser.parseBytes("rbc.qfx", ofx.toByteArray(), emptyList()).getOrThrow()
        assertEquals(StatementFormat.OFX_QFX, res.format)
        assertEquals(2, res.entries.size)
        assertEquals(TransactionType.INCOME, res.entries[0].type)
        assertEquals(260.62, res.entries[0].amount, 0.001)
        assertEquals(TransactionType.EXPENSE, res.entries[1].type)
        assertEquals("Subscriptions", res.entries[1].category)
    }

    @Test
    fun `reconstructs OCR bounding-box rows and stacked screenshot dates accurately`() {
        val frags = listOf(
            // Column headers
            OcrFragment("Date", 20f, 10f, 80f, 30f),
            OcrFragment("Description", 140f, 10f, 300f, 30f),
            OcrFragment("Debit", 420f, 10f, 490f, 30f),
            OcrFragment("Credit", 560f, 10f, 640f, 30f),
            // Row 1 (out of order vertically inside ML Kit blocks!)
            OcrFragment("Dec 04", 20f, 60f, 95f, 82f),
            OcrFragment("TIM HORTONS #22", 140f, 61f, 350f, 83f),
            OcrFragment("$5.40", 430f, 60f, 488f, 82f),
            // Row 2 (credit column X!)
            OcrFragment("Dec 06", 20f, 110f, 95f, 132f),
            OcrFragment("MCDONALD'S PAYROLL", 140f, 112f, 370f, 134f),
            OcrFragment("$248.50", 565f, 110f, 640f, 132f),
            // Mobile screenshot stacked date header + merchant row
            OcrFragment("December 8, 2026", 20f, 170f, 220f, 192f),
            OcrFragment("UBER TRIP", 20f, 215f, 160f, 237f),
            OcrFragment("-$14.90", 540f, 216f, 640f, 238f)
        )

        val entries = BankStatementParser.parseOcrFragments(frags)
        assertEquals(3, entries.size)
        assertEquals(TransactionType.EXPENSE, entries[0].type)
        assertEquals(5.40, entries[0].amount, 0.001)
        assertEquals(TransactionType.INCOME, entries[1].type)
        assertEquals(248.50, entries[1].amount, 0.001)
        assertEquals("2026-12-08", entries[2].dateIso)
        assertEquals(TransactionType.EXPENSE, entries[2].type)
        assertEquals(14.90, entries[2].amount, 0.001)
        assertEquals("Transportation", entries[2].category)
    }

    @Test
    fun `parses cropped screenshots, reversed signs, plain text, and UTF-16 exports`() {
        // 1. Cropped mobile screenshot without dates + multi-line merchant cards + $- sign placement
        val croppedFrags = listOf(
            OcrFragment("Spotify Canada", 20f, 30f, 200f, 50f),
            OcrFragment("$-12.40", 540f, 62f, 630f, 82f),
            OcrFragment("McDonald's Payroll", 20f, 110f, 240f, 130f),
            OcrFragment("+$248", 550f, 110f, 630f, 130f)
        )
        val cropped = BankStatementParser.parseOcrFragments(croppedFrags)
        assertEquals(2, cropped.size)
        assertEquals(TransactionType.EXPENSE, cropped[0].type)
        assertEquals(12.40, cropped[0].amount, 0.001)
        assertEquals(TransactionType.INCOME, cropped[1].type)
        assertEquals(248.0, cropped[1].amount, 0.001)

        // 2. Arbitrary plain text / email copy-paste statement fallback
        val txt = """
            14-Dec-26 | TIM HORTONS EDMONTON | -$6.25
            Dec 15th, 2026 | INTERAC E-TRANSFER RECEIVED | +$85.00
        """.trimIndent()
        val parsedTxt = BankStatementParser.parseBytes("notes.txt", txt.toByteArray(), emptyList()).getOrThrow()
        assertEquals(2, parsedTxt.entries.size)
        assertEquals(TransactionType.EXPENSE, parsedTxt.entries[0].type)
        assertEquals(6.25, parsedTxt.entries[0].amount, 0.001)
        assertEquals(TransactionType.INCOME, parsedTxt.entries[1].type)
        assertEquals(85.0, parsedTxt.entries[1].amount, 0.001)

        // 3. UTF-16LE BOM CSV export (common Excel export encoding)
        val utf16Csv = "\uFEFFDate,Description,Amount\n2026-12-12,SUBWAY,-9.80\n"
        val utf16Bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            utf16Csv.removePrefix("\uFEFF").toByteArray(Charsets.UTF_16LE)
        val parsedUtf16 = BankStatementParser.parseBytes("excel.csv", utf16Bytes, emptyList()).getOrThrow()
        assertEquals(1, parsedUtf16.entries.size)
        assertEquals("SUBWAY", parsedUtf16.entries[0].title)
        assertEquals(9.80, parsedUtf16.entries[0].amount, 0.001)
    }
}
