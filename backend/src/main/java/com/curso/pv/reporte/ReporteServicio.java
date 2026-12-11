package com.curso.pv.reporte;

import com.curso.pv.common.FiltrosConsulta;
import com.curso.pv.venta.Venta;
import com.curso.pv.venta.VentaRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReporteServicio {

    private static final Logger log = LoggerFactory.getLogger(ReporteServicio.class);
    private static final String ERROR_GENERICO = "No se pudo generar el reporte";
    private static final LocalDateTime DESDE_POR_DEFECTO = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime HASTA_POR_DEFECTO = LocalDateTime.of(2100, 1, 1, 0, 0);

    private final VentaRepositorio ventas;
    private final DataSource dataSource;

    public ReporteServicio(VentaRepositorio ventas, DataSource dataSource) {
        this.ventas = ventas;
        this.dataSource = dataSource;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> ventasPorPeriodo(String desde, String hasta, String estado) {
        List<Map<String, Object>> resultado = new ArrayList<>();

        LocalDateTime inicio = FiltrosConsulta.fecha(desde, DESDE_POR_DEFECTO);
        LocalDateTime fin = finDelPeriodo(hasta);
        String estadoValido = FiltrosConsulta.opcional(estado, FiltrosConsulta.ESTADOS_VENTA);

        String sql = "SELECT v.id, v.folio, v.total, v.estado, v.creada_en "
                + "FROM ventas v "
                + "WHERE v.creada_en >= ? AND v.creada_en < ? "
                + (estadoValido == null ? "" : "AND v.estado = ? ")
                + "ORDER BY v.creada_en DESC";

        try (Connection conexion = dataSource.getConnection();
             PreparedStatement statement = conexion.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(inicio));
            statement.setTimestamp(2, Timestamp.valueOf(fin));
            if (estadoValido != null) {
                statement.setString(3, estadoValido);
            }
            ResultSet rs = statement.executeQuery();
            while (rs.next()) {
                Map<String, Object> fila = new HashMap<>();
                fila.put("id", rs.getLong("id"));
                fila.put("folio", rs.getString("folio"));
                fila.put("total", rs.getBigDecimal("total"));
                fila.put("estado", rs.getString("estado"));
                fila.put("fecha", rs.getTimestamp("creada_en"));
                resultado.add(fila);
            }
        } catch (Exception error) {
            log.error("Error al generar el reporte de ventas", error);
            resultado.add(Map.of("error", ERROR_GENERICO));
        }

        return resultado;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> resumen() {
        Map<String, Object> resumen = new HashMap<>();
        List<Venta> todas = ventas.findAll();

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal anuladas = BigDecimal.ZERO;
        for (Venta venta : todas) {
            if ("ANULADA".equals(venta.getEstado())) {
                anuladas = anuladas.add(venta.getTotal());
            } else {
                total = total.add(venta.getTotal());
            }
        }

        resumen.put("cantidadVentas", todas.size());
        resumen.put("totalVendido", total);
        resumen.put("totalAnulado", anuladas);
        return resumen;
    }

    /**
     * DEFENSA (XSS): el reporte se construye con concatenacion de strings, pero
     * los valores dinamicos se escapan con HtmlUtils.htmlEscape para que no
     * puedan inyectar etiquetas ni ejecutar scripts en el navegador.
     */
    @Transactional(readOnly = true)
    public String exportarHtml(String nombreCliente, String estado) {
        StringBuilder html = new StringBuilder();
        html.append("<h2>Reporte de ventas</h2>");
        html.append("<p>Filtro: cliente=").append(nombreCliente == null ? "" : HtmlUtils.htmlEscape(nombreCliente))
                .append(", estado=").append(estado == null ? "" : HtmlUtils.htmlEscape(estado)).append("</p>");
        html.append("<table border='1'><tr><th>Folio</th><th>Total</th><th>Estado</th></tr>");

        String estadoValido = FiltrosConsulta.opcional(estado, FiltrosConsulta.ESTADOS_VENTA);
        String sql = "SELECT folio, total, estado FROM ventas "
                + (estadoValido == null ? "" : "WHERE estado = ? ")
                + "ORDER BY creada_en DESC";
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement statement = conexion.prepareStatement(sql)) {
            if (estadoValido != null) {
                statement.setString(1, estadoValido);
            }
            ResultSet rs = statement.executeQuery();
            while (rs.next()) {
                html.append("<tr><td>").append(HtmlUtils.htmlEscape(rs.getString("folio"))).append("</td>")
                        .append("<td>").append(HtmlUtils.htmlEscape(String.valueOf(rs.getBigDecimal("total")))).append("</td>")
                        .append("<td>").append(HtmlUtils.htmlEscape(rs.getString("estado"))).append("</td></tr>");
            }
        } catch (Exception error) {
            log.error("Error al exportar el reporte a HTML", error);
            html.append("<tr><td colspan='3'>").append(ERROR_GENERICO).append("</td></tr>");
        }

        html.append("</table>");
        return html.toString();
    }

    /**
     * DEFENSA (CSV / formula injection): cada valor pasa por {@link #celdaCsv}
     * que neutraliza formulas y escapa comas, comillas y saltos de linea.
     */
    @Transactional(readOnly = true)
    public String exportarCsv(String estado) {
        StringBuilder csv = new StringBuilder("folio,total,estado\n");

        String estadoValido = FiltrosConsulta.opcional(estado, FiltrosConsulta.ESTADOS_VENTA);
        String sql = "SELECT folio, total, estado FROM ventas"
                + (estadoValido == null ? "" : " WHERE estado = ?");
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement statement = conexion.prepareStatement(sql)) {
            if (estadoValido != null) {
                statement.setString(1, estadoValido);
            }
            ResultSet rs = statement.executeQuery();
            while (rs.next()) {
                BigDecimal totalVenta = rs.getBigDecimal("total");
                csv.append(celdaCsv(rs.getString("folio"))).append(",")
                        .append(celdaCsv(totalVenta == null ? null : totalVenta.toPlainString())).append(",")
                        .append(celdaCsv(rs.getString("estado"))).append("\n");
            }
        } catch (Exception error) {
            log.error("Error al exportar el reporte a CSV", error);
            csv.append("ERROR,").append(ERROR_GENERICO).append("\n");
        }
        return csv.toString();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> ventasPorUsuario(Long usuarioId) {
        Map<String, Object> resultado = new HashMap<>();
        List<Venta> lista = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (Venta venta : ventas.findAll()) {
            if (usuarioId.equals(venta.getUsuarioId())) {
                lista.add(venta);
                total = total.add(venta.getTotal());
            }
        }

        resultado.put("ventas", lista);
        resultado.put("total", total);
        resultado.put("generadoEn", LocalDateTime.now());
        return resultado;
    }

    /**
     * Convierte un valor en una celda CSV segura:
     * - Si empieza con =, +, -, @, tabulador o retorno de carro, se antepone una
     *   comilla simple para que Excel/LibreOffice lo traten como texto (OWASP).
     *   Los numeros negativos validos se dejan intactos.
     * - Si contiene comas, comillas o saltos de linea, se encierra entre comillas
     *   dobles y las comillas internas se duplican (RFC 4180).
     */
    static String celdaCsv(String valor) {
        if (valor == null) {
            return "";
        }
        String celda = valor;
        if (!celda.isEmpty() && "=+-@\t\r".indexOf(celda.charAt(0)) >= 0 && !esNumero(celda)) {
            celda = "'" + celda;
        }
        if (celda.contains(",") || celda.contains("\"") || celda.contains("\n") || celda.contains("\r")) {
            celda = "\"" + celda.replace("\"", "\"\"") + "\"";
        }
        return celda;
    }

    private static boolean esNumero(String valor) {
        return valor.matches("-?\\d+(\\.\\d+)?");
    }

    /** Limite exclusivo: si "hasta" es solo una fecha, se incluye el dia completo. */
    private static LocalDateTime finDelPeriodo(String hasta) {
        LocalDateTime fin = FiltrosConsulta.fecha(hasta, HASTA_POR_DEFECTO);
        boolean soloFecha = hasta != null && hasta.trim().length() == 10;
        return soloFecha ? fin.plusDays(1) : fin;
    }
}
