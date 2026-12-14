package io.github.karasichek.cl0udly

import io.github.karasichek.cl0udly.ui.components.parseCsv
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {
    @Test fun plainRows() {
        assertEquals(listOf(listOf("a", "b"), listOf("1", "2")), parseCsv("a,b\n1,2\n", ','))
    }

    @Test fun quotesCommasAndBreaks() {
        val rows = parseCsv("name,note\r\n\"Smith, J\",\"said \"\"hi\"\"\nthen left\"\r\n", ',')
        assertEquals(listOf("name", "note"), rows[0])
        assertEquals(listOf("Smith, J", "said \"hi\"\nthen left"), rows[1])
        assertEquals(2, rows.size)
    }

    @Test fun tabsAndEmptyCells() {
        assertEquals(listOf(listOf("x", "", "z")), parseCsv("x\t\tz", '\t'))
    }

    @Test fun quoteInsideAnUnquotedCellStaysLiteral() {
        assertEquals(listOf(listOf("5\" pipe", " blue"), listOf("next", "row")), parseCsv("5\" pipe, blue\nnext,row", ','))
        assertEquals(listOf(listOf("a\"b", "c\"d")), parseCsv("a\"b,c\"d", ','))
    }

    @Test fun unclosedQuotedCellKeepsTheRestAsOneCell() {
        assertEquals(listOf(listOf("unfinished,then\nnext,row")), parseCsv("\"unfinished,then\nnext,row", ','))
        assertEquals(listOf(listOf("ok", "open")), parseCsv("ok,\"open", ','))
    }
}
