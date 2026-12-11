package com.curso.pv.reporte;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReporteServicioCsvTest {

    @Test
    void neutralizaFormulas() {
        assertEquals("'=1+1", ReporteServicio.celdaCsv("=1+1"));
        assertEquals("\"'=HYPERLINK(\"\"http://x\"\")\"", ReporteServicio.celdaCsv("=HYPERLINK(\"http://x\")"));
        assertEquals("'+1+1", ReporteServicio.celdaCsv("+1+1"));
        assertEquals("'@SUM(A1)", ReporteServicio.celdaCsv("@SUM(A1)"));
        assertEquals("'-2+3", ReporteServicio.celdaCsv("-2+3"));
    }

    @Test
    void escapaComasYComillas() {
        assertEquals("\"a,b\"", ReporteServicio.celdaCsv("a,b"));
        assertEquals("\"di \"\"hola\"\"\"", ReporteServicio.celdaCsv("di \"hola\""));
        assertEquals("\"linea1\nlinea2\"", ReporteServicio.celdaCsv("linea1\nlinea2"));
    }

    @Test
    void conservaValoresNormales() {
        assertEquals("F-001", ReporteServicio.celdaCsv("F-001"));
        assertEquals("-15.50", ReporteServicio.celdaCsv("-15.50"));
        assertEquals("", ReporteServicio.celdaCsv(null));
    }
}
