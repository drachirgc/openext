package org.openext.app

import org.junit.Assert.*
import org.junit.Test

class FormatsTest {
    @Test fun `Spanish headers BOM quoted comma escaped quotes and leading zeros roundtrip`() {
        val csv = "\uFEFFnombre,extensión,teléfono\r\n\"Recepción, \\\"Norte\\\"\",0300,+34 928-123-456\r\n".replace("\\\"", "\"\"")
        val report = AgendaFormats.csv(csv)
        assertTrue(report.issues.toString(), report.valid)
        assertEquals("0300", report.entries.single().extension)
        assertEquals("+34928123456", report.entries.single().number)
        assertEquals(report.entries, AgendaFormats.csv(AgendaFormats.export(report.entries)).entries)
    }
    @Test fun `supports multiline quoted names and CRLF`() {
        val r = AgendaFormats.csv("name,extension,phone\r\n\"North\nOffice\",3000,928123456\r\n")
        assertTrue(r.valid); assertEquals("North\nOffice", r.entries.single().name)
    }
    @Test fun `semicolon header does not confuse comma in name`() {
        val r = AgendaFormats.csv("nombre;extension;telefono\n\"Office, North\";3000;928123456")
        assertTrue(r.valid); assertEquals("Office, North", r.entries.single().name)
    }
    @Test fun `conflicts are errors but identical phone aliases deduplicate`() {
        val conflict = AgendaFormats.csv("name,extension,phone\nA,3000,928123456\nB,3000,828123456")
        assertFalse(conflict.valid); assertEquals("conflict", conflict.issues.single().code)
        val duplicate = AgendaFormats.csv("name,extension,phone\nA,3000,928123456\nA,3000,928123456")
        assertTrue(duplicate.valid); assertEquals(1, duplicate.entries.size); assertEquals(1, duplicate.duplicates)
    }
    @Test fun `invalid row is never silently accepted`() {
        val r = AgendaFormats.csv("name,extension,phone\nA,30ab,928123456\nB,3000,not-phone\n,3001,928123456\nToo,Few")
        assertFalse(r.valid); assertEquals(4, r.issues.size)
    }
    @Test fun `header only explicitly represents an empty agenda but empty body does not`() {
        assertTrue(AgendaFormats.csv("name,extension,phone\n").valid)
        assertTrue(AgendaFormats.csv("name,extension,phone\n").entries.isEmpty())
        assertFalse(AgendaFormats.csv("").valid)
        assertFalse(AgendaFormats.csv("<html>login</html>").valid)
    }
    @Test fun `unclosed or misplaced quotes block import`() {
        assertFalse(AgendaFormats.csv("name,extension,phone\n\"broken,3000,928123456").valid)
        assertFalse(AgendaFormats.csv("name,extension,phone\nA\"B,3000,928123456").valid)
    }
    @Test fun `vcard uses explicit extension and unfolds names`() {
        val r = AgendaFormats.parse("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:North\r\n  Office\r\nX-OPENEXT-EXTENSION:0300\r\nTEL;TYPE=WORK:tel:+34928123456\r\nEND:VCARD")
        assertTrue(r.issues.toString(), r.valid); assertEquals("0300", r.entries.single().extension)
        assertEquals("North Office", r.entries.single().name)
    }
    @Test fun `vcard can use extension prefix in FN but needs unambiguous telephone`() {
        val r = AgendaFormats.vcard("BEGIN:VCARD\nVERSION:4.0\nFN:3000 · Reception\nTEL:928123456\nEND:VCARD")
        assertTrue(r.valid); assertEquals("Reception", r.entries.single().name)
        val ambiguous = AgendaFormats.vcard("BEGIN:VCARD\nFN:3000 · Reception\nTEL:928123456\nTEL:828123456\nEND:VCARD")
        assertFalse(ambiguous.valid)
    }
    @Test fun `vcard missing extension and encoded fields require correction`() {
        assertFalse(AgendaFormats.vcard("BEGIN:VCARD\nFN:Reception\nTEL:928123456\nEND:VCARD").valid)
        assertFalse(AgendaFormats.vcard("BEGIN:VCARD\nFN;ENCODING=QUOTED-PRINTABLE:3000 · Office\nTEL:928123456\nEND:VCARD").valid)
    }
}
