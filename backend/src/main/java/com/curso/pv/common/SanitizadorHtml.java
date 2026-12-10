package com.curso.pv.common;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;

/**
 * DEFENSA (XSS): centraliza el saneamiento de HTML con OWASP Java HTML
 * Sanitizer, que usa una allowlist (solo deja pasar lo permitido).
 *
 * <ul>
 *   <li>{@link #limpiarRico(String)}: para campos que intencionalmente admiten
 *       HTML (p. ej. la descripcion de producto). Conserva el formato basico
 *       (b, strong, p, ul, li, br, enlaces http/https/mailto) y elimina
 *       scripts, imagenes, iframes y atributos como onerror u onload.</li>
 *   <li>{@link #aTextoPlano(String)}: para campos que nunca deben llevar HTML;
 *       elimina todas las etiquetas y deja solo el texto.</li>
 * </ul>
 */
public final class SanitizadorHtml {

    private static final PolicyFactory RICO =
            Sanitizers.FORMATTING.and(Sanitizers.BLOCKS).and(Sanitizers.LINKS);

    private static final PolicyFactory SOLO_TEXTO =
            new HtmlPolicyBuilder().toFactory();

    private SanitizadorHtml() {
    }

    public static String limpiarRico(String html) {
        return html == null ? null : RICO.sanitize(html);
    }

    public static String aTextoPlano(String valor) {
        return valor == null ? null : SOLO_TEXTO.sanitize(valor);
    }
}
