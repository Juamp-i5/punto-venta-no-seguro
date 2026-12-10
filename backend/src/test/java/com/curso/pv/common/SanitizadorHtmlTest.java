package com.curso.pv.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SanitizadorHtmlTest {

    private static final String PAYLOAD =
            "<img src=x onerror=alert(document.cookie)><script>alert(1)</script><b>Promocion 2x1</b>";

    @Test
    void limpiarRicoEliminaScriptsEImagenesYConservaFormatoBasico() {
        String limpio = SanitizadorHtml.limpiarRico(PAYLOAD);

        assertFalse(limpio.contains("<img"));
        assertFalse(limpio.contains("<script"));
        assertFalse(limpio.contains("onerror"));
        assertTrue(limpio.contains("<b>Promocion 2x1</b>"));
    }

    @Test
    void limpiarRicoEliminaEnlacesJavascript() {
        String limpio = SanitizadorHtml.limpiarRico("<a href=\"javascript:alert(1)\">click</a>");

        assertFalse(limpio.contains("javascript:"));
    }

    @Test
    void limpiarRicoConservaEnlacesHttp() {
        String limpio = SanitizadorHtml.limpiarRico("<a href=\"https://example.com\">sitio</a>");

        assertTrue(limpio.contains("https://example.com"));
        assertTrue(limpio.contains("rel=\"nofollow\""));
    }

    @Test
    void limpiarRicoRetornaNullParaNull() {
        assertNull(SanitizadorHtml.limpiarRico(null));
    }

    @Test
    void aTextoPlanoEliminaTodasLasEtiquetas() {
        String limpio = SanitizadorHtml.aTextoPlano("<img src=x onerror=alert(1)><b>hola</b>");

        assertFalse(limpio.contains("<img"));
        assertFalse(limpio.contains("<b>"));
        assertFalse(limpio.contains("onerror"));
        assertEquals("hola", limpio);
    }

    @Test
    void aTextoPlanoRetornaNullParaNull() {
        assertNull(SanitizadorHtml.aTextoPlano(null));
    }
}
